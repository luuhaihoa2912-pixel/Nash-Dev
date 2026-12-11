package com.example.engine

import com.example.model.RefreshRateMode
import com.example.model.TouchCurveType
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Hybrid Kotlin + C++ JNI performance calculation bridge.
 * Attempts to load native libnash_engine.so when compiled with Android NDK,
 * and seamlessly uses deterministic Kotlin math fallback when running in non-NDK builds.
 */
object NashNativeEngine {

    val isNativeLoaded: Boolean = try {
        System.loadLibrary("nash_engine")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    private external fun nativeComputeAdaptiveHz(
        requestedModeOrdinal: Int,
        currentTempC: Float,
        thermalCeilingC: Float,
        maxHardwareHz: Float,
        smartAntiLag: Boolean
    ): Float

    private external fun nativeScaleTouchDelta(
        rawDelta: Float,
        axisMultiplier: Float,
        curveOrdinal: Int
    ): Float

    private external fun nativeComputeFrameStability(
        frameTimesMs: FloatArray
    ): Int

    fun computeAdaptiveTargetHz(
        mode: RefreshRateMode,
        currentTempC: Float,
        thermalCeilingC: Float,
        maxHardwareHz: Float,
        smartAntiLag: Boolean
    ): Float {
        if (isNativeLoaded) {
            return nativeComputeAdaptiveHz(
                requestedModeOrdinal = mode.ordinal,
                currentTempC = currentTempC,
                thermalCeilingC = thermalCeilingC,
                maxHardwareHz = maxHardwareHz,
                smartAntiLag = smartAntiLag
            )
        }
        val clampedMax = maxHardwareHz.coerceIn(60f, 120f)
        return when (mode) {
            RefreshRateMode.LOCK_60HZ -> 60f
            RefreshRateMode.LOCK_90HZ -> {
                if (smartAntiLag && currentTempC >= thermalCeilingC + 1.5f) {
                    60f
                } else {
                    minOf(90f, clampedMax)
                }
            }
            RefreshRateMode.ADAPTIVE_SMART -> {
                when {
                    currentTempC >= thermalCeilingC -> 60f
                    clampedMax >= 90f -> 90f
                    else -> 60f
                }
            }
        }
    }

    fun scaleTouchDelta(
        rawDelta: Float,
        axisMultiplier: Float,
        curveType: TouchCurveType
    ): Float {
        if (isNativeLoaded) {
            return nativeScaleTouchDelta(rawDelta, axisMultiplier, curveType.ordinal)
        }
        val normalized = abs(rawDelta) / 40f
        val curved = when (curveType) {
            TouchCurveType.LINEAR -> rawDelta
            TouchCurveType.EXPONENTIAL -> {
                val boost = 1f + (normalized.coerceIn(0f, 1.5f)).pow(1.25f) * 0.45f
                rawDelta * boost
            }
            TouchCurveType.SNIPER -> {
                val factor = if (normalized < 0.35f) 0.72f else 1.08f
                rawDelta * factor
            }
        }
        return curved * axisMultiplier
    }

    fun computeFrameStabilityScore(frameTimesMs: List<Float>): Int {
        if (frameTimesMs.isEmpty()) return 100
        if (isNativeLoaded) {
            return nativeComputeFrameStability(frameTimesMs.toFloatArray())
        }
        val avg = frameTimesMs.average().toFloat().coerceAtLeast(1f)
        var varianceSum = 0f
        for (ft in frameTimesMs) {
            val diff = ft - avg
            varianceSum += diff * diff
        }
        val stdDev = kotlin.math.sqrt(varianceSum / frameTimesMs.size)
        return (100f - (stdDev * 4.5f)).roundToInt().coerceIn(25, 100)
    }

    fun evaluateCurveResponse(
        normalizedInput: Float,
        sensitivity: Float,
        curveType: TouchCurveType
    ): Float {
        val x = normalizedInput.coerceIn(0f, 1f)
        val base = when (curveType) {
            TouchCurveType.LINEAR -> x
            TouchCurveType.EXPONENTIAL -> x.pow(0.82f) * (1f + 0.2f * x)
            TouchCurveType.SNIPER -> (x.pow(1.38f) * 0.85f + x * 0.15f)
        }
        return (base * (sensitivity / 1.5f)).coerceIn(0f, 1f) * sign(1f)
    }
}
