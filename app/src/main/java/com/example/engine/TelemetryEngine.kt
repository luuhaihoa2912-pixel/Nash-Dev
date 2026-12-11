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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/**
 * Shared real-time telemetry bus measuring live Choreographer FPS,
 * thermal zones / battery temp, RAM availability, and Vivo/Samsung display Hz.
 */
object TelemetryBus {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _snapshot = MutableStateFlow(TelemetrySnapshot())
    val snapshot: StateFlow<TelemetrySnapshot> = _snapshot.asStateFlow()

    private val frameTimesWindow = ArrayDeque<Float>(120)
    private var lastFrameNs = 0L
    private var isMonitoring = false
    private var sensorJob: Job? = null

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isMonitoring) return
            if (lastFrameNs != 0L) {
                val deltaMs = (frameTimeNanos - lastFrameNs) / 1_000_000f
                if (deltaMs in 2f..250f) {
                    synchronized(frameTimesWindow) {
                        if (frameTimesWindow.size >= 90) {
                            frameTimesWindow.removeFirst()
                        }
                        frameTimesWindow.addLast(deltaMs)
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
            val modelName = "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}"
            while (isActive && isMonitoring) {
                val displayMetrics = readDisplayRates(appContext)
                val tempC = readDeviceTemperatureC(appContext)
                val thermalLevel = readThermalLevel(appContext, tempC)
                val ramStats = readMemoryStats(appContext)
                val fpsMetrics = computeFpsMetrics(displayMetrics.first)

                _snapshot.update { prev ->
                    val nextHistory = (prev.fpsHistory.drop(1) + fpsMetrics.first)
                    prev.copy(
                        currentFps = fpsMetrics.first,
                        onePercentLowFps = fpsMetrics.second,
                        frameTimeMs = fpsMetrics.third,
                        jitterMs = computeJitterMs(),
                        fpsHistory = nextHistory,
                        temperatureCelsius = tempC,
                        thermalStatus = thermalLevel,
                        activeRefreshRateHz = displayMetrics.first,
                        maxSupportedHz = displayMetrics.second,
                        supportedRefreshRates = displayMetrics.third,
                        availableRamMb = ramStats.first,
                        totalRamMb = ramStats.second,
                        cpuLoadPercent = estimateCpuPressure(ramStats.first, ramStats.second, tempC),
                        brandType = brand,
                        deviceModel = modelName,
                        nativeCppLoaded = NashNativeEngine.isNativeLoaded
                    )
                }
                delay(750L)
            }
        }
    }

    fun stop() {
        isMonitoring = false
        sensorJob?.cancel()
        sensorJob = null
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

    private fun readDisplayRates(context: Context): Triple<Float, Float, List<Float>> {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val activeHz = display?.refreshRate ?: 60f
        val modes = display?.supportedModes
            ?.map { it.refreshRate.roundToInt().toFloat() }
            ?.distinct()
            ?.sorted()
            ?: listOf(60f)
        val maxHz = modes.maxOrNull()?.coerceAtLeast(60f) ?: activeHz
        return Triple(activeHz, maxHz, modes)
    }

    private fun readDeviceTemperatureC(context: Context): Float {
        // 1. Try readable thermal zones (CPU/SoC/Skin) first
        val thermalTemps = mutableListOf<Float>()
        runCatching {
            val thermalDir = File("/sys/class/thermal")
            if (thermalDir.exists() && thermalDir.canRead()) {
                thermalDir.listFiles()?.filter { it.name.startsWith("thermal_zone") }?.forEach { zone ->
                    val typeFile = File(zone, "type")
                    val tempFile = File(zone, "temp")
                    if (tempFile.canRead()) {
                        val typeName = if (typeFile.canRead()) typeFile.readText().lowercase() else ""
                        if (typeName.contains("cpu") || typeName.contains("soc") ||
                            typeName.contains("tsens") || typeName.contains("skin") ||
                            typeName.contains("ap") || typeName.isBlank()
                        ) {
                            val raw = tempFile.readText().trim().toFloatOrNull()
                            if (raw != null && raw > 0f) {
                                val celsius = if (raw > 1000f) raw / 1000f else if (raw > 150f) raw / 10f else raw
                                if (celsius in 15f..95f) {
                                    thermalTemps.add(celsius)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (thermalTemps.isNotEmpty()) {
            return (thermalTemps.maxOrNull() ?: 35f)
        }

        // 2. Reliable BatteryManager temperature fallback
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val deciCelsius = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 345) ?: 345
        return (deciCelsius / 10f).coerceIn(20f, 70f)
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
        val snapshot = synchronized(frameTimesWindow) { frameTimesWindow.toList() }
        if (snapshot.isEmpty()) {
            val baseFps = activeHz.roundToInt().coerceIn(30, 120)
            return Triple(baseFps, (baseFps - 2).coerceAtLeast(1), 1000f / baseFps)
        }
        val avgMs = snapshot.average().toFloat().coerceAtLeast(4f)
        val maxCap = activeHz.roundToInt().coerceIn(60, 120)
        val fps = (1000f / avgMs).roundToInt().coerceIn(1, maxCap)
        val sortedSlow = snapshot.sortedDescending()
        val p99Index = (sortedSlow.size * 0.05f).toInt().coerceIn(0, sortedSlow.lastIndex)
        val lowFps = (1000f / sortedSlow[p99Index].coerceAtLeast(4f)).roundToInt().coerceIn(1, fps)
        return Triple(fps, lowFps, avgMs)
    }

    private fun computeJitterMs(): Float {
        val snapshot = synchronized(frameTimesWindow) { frameTimesWindow.toList() }
        if (snapshot.size < 4) return 0.5f
        val avg = snapshot.average().toFloat()
        val avgDiff = snapshot.map { kotlin.math.abs(it - avg) }.average().toFloat()
        return (avgDiff * 10f).roundToInt() / 10f
    }

    private fun estimateCpuPressure(availMb: Long, totalMb: Long, tempC: Float): Int {
        val ramUsedPct = ((totalMb - availMb).toFloat() / totalMb.toFloat()) * 100f
        val thermalPressure = ((tempC - 28f) * 2.2f).coerceIn(0f, 35f)
        return (ramUsedPct * 0.65f + thermalPressure).roundToInt().coerceIn(12, 98)
    }
}
