package com.example.engine

import android.content.Context
import android.util.DisplayMetrics
import android.view.WindowManager
import com.example.model.FreeFireEdition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

data class XyHardwareScanResult(
    val xdpi: Float,
    val ydpi: Float,
    val widthPx: Int,
    val heightPx: Int,
    val pointerSpeed: Int,
    val recommendedX: Float,
    val recommendedY: Float
)

/**
 * Scans actual display X/Y DPI geometry and maps 0.50x..5.00x Nebula-style sensitivity
 * to system pointer_speed + Free Fire profile via Shizuku IPC.
 */
object TouchScannerEngine {

    fun scanDeviceXyGeometry(context: Context): XyHardwareScanResult {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm?.defaultDisplay?.getRealMetrics(dm)

        val xdpi = dm.xdpi.takeIf { it > 40f } ?: (dm.densityDpi.toFloat().coerceAtLeast(160f))
        val ydpi = dm.ydpi.takeIf { it > 40f } ?: (dm.densityDpi.toFloat().coerceAtLeast(160f))
        val ratio = (xdpi / ydpi).coerceIn(0.85f, 1.25f)

        // Calibrate baseline Free Fire headshot ratio: slightly higher vertical drag boost
        val recX = (1.90f * ratio).coerceIn(1.20f, 5.00f)
        val recY = (2.65f / ratio).coerceIn(1.50f, 5.00f)
        val ptrSpeed = android.provider.Settings.System.getInt(
            context.contentResolver,
            "pointer_speed",
            0
        )

        return XyHardwareScanResult(
            xdpi = (xdpi * 10f).roundToInt() / 10f,
            ydpi = (ydpi * 10f).roundToInt() / 10f,
            widthPx = dm.widthPixels.coerceAtLeast(720),
            heightPx = dm.heightPixels.coerceAtLeast(1280),
            pointerSpeed = ptrSpeed.coerceIn(-7, 7),
            recommendedX = (recX * 100f).roundToInt() / 100f,
            recommendedY = (recY * 100f).roundToInt() / 100f
        )
    }

    fun mapSensitivityToPointerSpeed(sensX: Float, sensY: Float): Int {
        val avg = ((sensX + sensY) * 0.5f).coerceIn(0.50f, 5.00f)
        // Map 0.50..5.00 -> -2..7 Android pointer_speed scale
        val normalized = (avg - 0.50f) / 4.50f
        return (-2 + (normalized * 9f)).roundToInt().coerceIn(-7, 7)
    }

    suspend fun applySystemTouchSensitivity(
        context: Context,
        edition: FreeFireEdition,
        sensX: Float,
        sensY: Float,
        touchSamplingBoost: Boolean
    ): Pair<Boolean, Int> = withContext(Dispatchers.IO) {
        val pointerSpeed = mapSensitivityToPointerSpeed(sensX, sensY)
        val shizuku = NashAppContainer.shizuku(context)
        val ok = shizuku.applyTouchPointerTuning(
            edition = edition,
            pointerSpeed = pointerSpeed,
            touchBoost = touchSamplingBoost
        )
        ok to pointerSpeed
    }
}
