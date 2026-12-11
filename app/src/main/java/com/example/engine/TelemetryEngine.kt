package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.view.Choreographer
import android.view.Display
import com.example.model.DeviceBrandType
import com.example.model.TelemetrySnapshot
import com.example.model.ThermalStatusLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.roundToInt

/**
 * Lightweight, allocation-free telemetry bus measuring live Choreographer FPS,
 * SoC/Battery temperature, RAM, display Hz, battery %, and TCP ping latency.
 */
object TelemetryBus {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _snapshot = MutableStateFlow(TelemetrySnapshot())
    val snapshot: StateFlow<TelemetrySnapshot> = _snapshot.asStateFlow()

    private const val WINDOW_CAP = 48
    private val frameDeltas = FloatArray(WINDOW_CAP)
    private var frameCount = 0
    private var writeIndex = 0
    private var lastFrameNs = 0L

    @Volatile
    private var isMonitoring = false
    private var sensorJob: Job? = null
    private var lastPingCheckMs = 0L
    private var cachedPingMs = -1

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isMonitoring) return
            if (lastFrameNs != 0L) {
                val deltaMs = (frameTimeNanos - lastFrameNs) / 1_000_000f
                if (deltaMs in 2f..250f) {
                    synchronized(frameDeltas) {
                        frameDeltas[writeIndex] = deltaMs
                        writeIndex = (writeIndex + 1) % WINDOW_CAP
                        if (frameCount < WINDOW_CAP) frameCount++
                    }
                }
            }
            lastFrameNs = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun start(context: Context) {
        if (isMonitoring) return
        isMonitoring = true
        lastFrameNs = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)

        val appContext = context.applicationContext
        sensorJob?.cancel()
        sensorJob = scope.launch {
            val brand = detectBrand()
            val modelName = "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}".trim()
            while (isActive && isMonitoring) {
                val displayMetrics = readDisplayRates(appContext)
                val (tempC, batteryPct) = readBatteryAndThermal(appContext)
                val thermalLevel = readThermalLevel(appContext, tempC)
                val ramStats = readMemoryStats(appContext)
                val fpsMetrics = computeFpsMetrics(displayMetrics.first)

                val now = System.currentTimeMillis()
                if (now - lastPingCheckMs >= 4500L || cachedPingMs < 0) {
                    lastPingCheckMs = now
                    cachedPingMs = measurePingMs()
                }

                _snapshot.value = TelemetrySnapshot(
                    currentFps = fpsMetrics.first,
                    onePercentLowFps = fpsMetrics.second,
                    frameTimeMs = fpsMetrics.third,
                    temperatureCelsius = tempC,
                    thermalStatus = thermalLevel,
                    activeRefreshRateHz = displayMetrics.first,
                    maxSupportedHz = displayMetrics.second,
                    availableRamMb = ramStats.first,
                    totalRamMb = ramStats.second,
                    batteryPercent = batteryPct,
                    pingMs = cachedPingMs,
                    brandType = brand,
                    deviceModel = modelName,
                    nativeCppLoaded = NashNativeEngine.isNativeLoaded
                )
                delay(1200L)
            }
        }
    }

    suspend fun refreshPingNow(): Int = withContext(Dispatchers.IO) {
        val ms = measurePingMs()
        cachedPingMs = ms
        lastPingCheckMs = System.currentTimeMillis()
        _snapshot.value = _snapshot.value.copy(pingMs = ms)
        ms
    }

    fun stop() {
        isMonitoring = false
        sensorJob?.cancel()
        sensorJob = null
    }

    private fun measurePingMs(): Int {
        val endpoints = listOf("1.1.1.1" to 53, "8.8.8.8" to 53)
        for ((host, port) in endpoints) {
            val measured = runCatching {
                val socket = Socket()
                val startNs = System.nanoTime()
                socket.connect(InetSocketAddress(host, port), 850)
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt()
                socket.close()
                elapsedMs.coerceIn(1, 999)
            }.getOrNull()
            if (measured != null) return measured
        }
        return -1
    }

    private fun detectBrand(): DeviceBrandType {
        val mfg = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        return when {
            mfg.contains("vivo") || mfg.contains("iqoo") || brand.contains("vivo") || brand.contains("iqoo") ->
                DeviceBrandType.VIVO
            mfg.contains("samsung") || brand.contains("samsung") ->
                DeviceBrandType.SAMSUNG
            else -> DeviceBrandType.OTHER
        }
    }

    private fun readDisplayRates(context: Context): Pair<Float, Float> {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val activeHz = display?.refreshRate ?: 60f
        val maxHz = display?.supportedModes
            ?.maxOfOrNull { it.refreshRate.roundToInt().toFloat() }
            ?.coerceAtLeast(60f)
            ?: activeHz
        return activeHz to maxHz
    }

    private fun readBatteryAndThermal(context: Context): Pair<Float, Int> {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 100
        val battDeciC = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 340) ?: 340
        val battTempC = (battDeciC / 10f).coerceIn(20f, 70f)

        var maxThermal = 0f
        runCatching {
            val thermalDir = File("/sys/class/thermal")
            if (thermalDir.exists() && thermalDir.canRead()) {
                thermalDir.listFiles()?.forEach { zone ->
                    if (!zone.name.startsWith("thermal_zone")) return@forEach
                    val typeFile = File(zone, "type")
                    val tempFile = File(zone, "temp")
                    if (!tempFile.canRead()) return@forEach
                    val typeName = if (typeFile.canRead()) typeFile.readText().lowercase() else ""
                    if (typeName.contains("cpu") || typeName.contains("soc") ||
                        typeName.contains("tsens") || typeName.contains("skin") ||
                        typeName.contains("ap") || typeName.isBlank()
                    ) {
                        val raw = tempFile.readText().trim().toFloatOrNull() ?: return@forEach
                        val c = if (raw > 1000f) raw / 1000f else if (raw > 150f) raw / 10f else raw
                        if (c in 15f..95f && c > maxThermal) maxThermal = c
                    }
                }
            }
        }
        val finalTemp = if (maxThermal > 0f) maxThermal else battTempC
        return finalTemp to batteryPct.coerceIn(0, 100)
    }

    private fun readThermalLevel(context: Context, tempC: Float): ThermalStatusLevel {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val status = pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
            if (status >= PowerManager.THERMAL_STATUS_SEVERE) return ThermalStatusLevel.THROTTLED
            if (status >= PowerManager.THERMAL_STATUS_MODERATE) return ThermalStatusLevel.WARM
        }
        return when {
            tempC >= 42.0f -> ThermalStatusLevel.THROTTLED
            tempC >= 38.0f -> ThermalStatusLevel.WARM
            else -> ThermalStatusLevel.NOMINAL
        }
    }

    private fun readMemoryStats(context: Context): Pair<Long, Long> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1024L)
        return availMb to totalMb
    }

    private fun computeFpsMetrics(activeHz: Float): Triple<Int, Int, Float> {
        val maxCap = activeHz.roundToInt().coerceIn(60, 120)
        var count = 0
        var sumMs = 0f
        var maxDeltaMs = 0f
        synchronized(frameDeltas) {
            count = frameCount
            for (i in 0 until count) {
                val d = frameDeltas[i]
                sumMs += d
                if (d > maxDeltaMs) maxDeltaMs = d
            }
        }
        if (count == 0) {
            return Triple(maxCap, (maxCap - 2).coerceAtLeast(1), 1000f / maxCap)
        }
        val avgMs = (sumMs / count).coerceAtLeast(4f)
        val fps = (1000f / avgMs).roundToInt().coerceIn(1, maxCap)
        val lowFps = (1000f / maxDeltaMs.coerceAtLeast(avgMs)).roundToInt().coerceIn(1, fps)
        return Triple(fps, lowFps, avgMs)
    }
}
