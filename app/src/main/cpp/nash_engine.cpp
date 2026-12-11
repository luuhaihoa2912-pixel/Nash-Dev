#include <jni.h>
#include <cmath>
#include <algorithm>

extern "C" {

JNIEXPORT jfloat JNICALL
Java_com_example_engine_NashNativeEngine_nativeComputeAdaptiveHz(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint requestedModeOrdinal,
    jfloat currentTempC,
    jfloat thermalCeilingC,
    jfloat maxHardwareHz,
    jboolean smartAntiLag
) {
    const float clampedMax = std::max(60.0f, std::min(maxHardwareHz, 120.0f));
    if (requestedModeOrdinal == 1) { // LOCK_60HZ
        return 60.0f;
    }
    if (requestedModeOrdinal == 2) { // LOCK_90HZ
        if (smartAntiLag && currentTempC >= (thermalCeilingC + 1.5f)) {
            return 60.0f;
        }
        return std::min(90.0f, clampedMax);
    }
    // ADAPTIVE_SMART
    if (currentTempC >= thermalCeilingC) {
        return 60.0f;
    }
    return clampedMax >= 90.0f ? 90.0f : 60.0f;
}

JNIEXPORT jfloat JNICALL
Java_com_example_engine_NashNativeEngine_nativeScaleTouchDelta(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jfloat rawDelta,
    jfloat axisMultiplier,
    jint curveOrdinal
) {
    const float absDelta = std::fabs(rawDelta);
    const float normalized = std::min(absDelta / 40.0f, 1.5f);
    float curved = rawDelta;
    if (curveOrdinal == 1) { // EXPONENTIAL
        const float boost = 1.0f + std::pow(normalized, 1.25f) * 0.45f;
        curved = rawDelta * boost;
    } else if (curveOrdinal == 2) { // SNIPER
        const float factor = (normalized < 0.35f) ? 0.72f : 1.08f;
        curved = rawDelta * factor;
    }
    return curved * axisMultiplier;
}

JNIEXPORT jint JNICALL
Java_com_example_engine_NashNativeEngine_nativeComputeFrameStability(
    JNIEnv* env,
    jobject /* thiz */,
    jfloatArray frameTimesMs
) {
    const jsize count = env->GetArrayLength(frameTimesMs);
    if (count <= 0) return 100;
    jfloat* data = env->GetFloatArrayElements(frameTimesMs, nullptr);
    if (!data) return 100;

    double sum = 0.0;
    for (jsize i = 0; i < count; ++i) {
        sum += data[i];
    }
    const double avg = std::max(1.0, sum / count);
    double variance = 0.0;
    for (jsize i = 0; i < count; ++i) {
        const double diff = data[i] - avg;
        variance += diff * diff;
    }
    env->ReleaseFloatArrayElements(frameTimesMs, data, JNI_ABORT);

    const double stdDev = std::sqrt(variance / count);
    const int score = static_cast<int>(std::round(100.0 - stdDev * 4.5));
    return std::max(25, std::min(score, 100));
}

}
