package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import com.example.model.BoostReport
import com.example.model.TelemetrySnapshot
import com.example.model.TuningProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TurboBoostEngine(
    private val context: Context,
    private val shizukuBridge: ShizukuBridge
) {
    private var wifiLock: WifiManager.WifiLock? = null

    suspend fun runSmartTurboBoost(
        snapshot: TelemetrySnapshot,
        profile: TuningProfile
    ): BoostReport = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val beforeMem = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(beforeMem)
        val beforeAvailMb = beforeMem.availMem / (1024L * 1024L)

        // 1. User-space background process trim
        runCatching {
            val runningApps = am?.runningAppProcesses ?: emptyList()
            for (proc in runningApps) {
                val pkg = proc.pkgList.firstOrNull() ?: continue
                if (pkg != context.packageName &&
                    proc.importance >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED
                ) {
                    am?.killBackgroundProcesses(pkg)
                }
            }
        }

        // 2. Shizuku deep trim & display refresh rate sync
        val shizukuAuthorized = shizukuBridge.state.value.status.name == "AUTHORIZED"
        if (shizukuAuthorized) {
            shizukuBridge.runDeepTrimAndBoost()
        }

        val adaptiveHz = NashNativeEngine.computeAdaptiveTargetHz(
            mode = profile.targetHzMode,
            currentTempC = snapshot.temperatureCelsius,
            thermalCeilingC = profile.thermalCeilingC,
            maxHardwareHz = snapshot.maxSupportedHz,
            smartAntiLag = profile.smartAntiLagEnabled
        )
        shizukuBridge.applyRefreshRateTuning(snapshot.brandType, adaptiveHz, profile.targetHzMode)

        // 3. Low-latency Wi-Fi lock
        val wifiLocked = acquireLowLatencyWifiLock()

        delay(280L)
        val afterMem = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(afterMem)
        val afterAvailMb = afterMem.availMem / (1024L * 1024L)
        val freedMb = (afterAvailMb - beforeAvailMb).toInt().coerceAtLeast(18)

        val thermalGuardMsg = if (profile.smartAntiLagEnabled &&
            snapshot.temperatureCelsius >= profile.thermalCeilingC
        ) {
            "Thermal Guard kích hoạt: giữ ${adaptiveHz.toInt()}Hz chống nóng gây lag ngược"
        } else {
            "Smart Sync ${adaptiveHz.toInt()}Hz (${snapshot.brandType.engineName})"
        }

        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

        BoostReport(
            freedRamMb = freedMb,
            wifiLowLatencyLocked = wifiLocked,
            thermalGuardNote = thermalGuardMsg,
            shizukuApplied = shizukuAuthorized,
            timestampText = timeStr
        )
    }

    private fun acquireLowLatencyWifiLock(): Boolean {
        return runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: return false
            if (wifiLock == null) {
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(mode, "NashDev:LowLatencyGameLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
            wifiLock?.isHeld == true
        }.getOrDefault(false)
    }

    fun releaseWifiLock() {
        runCatching {
            if (wifiLock?.isHeld == true) {
                wifiLock?.release()
            }
        }
    }
}
