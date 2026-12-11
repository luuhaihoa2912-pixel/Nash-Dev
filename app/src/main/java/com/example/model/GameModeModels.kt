package com.example.model

enum class DeviceBrandType(val labelVi: String, val engineName: String) {
    VIVO("Vivo Device", "Origin / Funtouch Smart Sync"),
    SAMSUNG("Samsung Device", "One UI / GOS Thermal Guard"),
    OTHER("Android Device", "Adaptive SurfaceFlinger Sync")
}

enum class RefreshRateMode(
    val title: String,
    val subtitleVi: String,
    val targetHz: Float
) {
    ADAPTIVE_SMART("SMART 60-90Hz", "Tự động cân bằng theo nhiệt độ, chống lag ngược", 90f),
    LOCK_60HZ("60Hz ECO", "Khóa 60Hz mát máy, ổn định FPS đường dài", 60f),
    LOCK_90HZ("90Hz PRO", "Ưu tiên 90Hz siêu mượt khi nhiệt dưới ngưỡng", 90f)
}

enum class ThermalStatusLevel(val labelVi: String) {
    NOMINAL("Mát / Optimal"),
    WARM("Ấm / Balanced"),
    THROTTLED("Nóng / Guard Active")
}

enum class TouchCurveType(val title: String, val descVi: String) {
    LINEAR("Linear 1:1", "Phản hồi tuyến tính chuẩn thi đấu"),
    EXPONENTIAL("Turbo Flick", "Tăng tốc vuốt nhanh, giữ tâm mượt"),
    SNIPER("Micro Aim", "Hãm rung tâm nhỏ, ghìm tâm chính xác")
}

enum class ShizukuAuthStatus(val titleVi: String, val badgeText: String) {
    NOT_INSTALLED("Chưa cài app Shizuku", "MISSING"),
    SERVICE_STOPPED("Shizuku chưa chạy nền", "STOPPED"),
    PERMISSION_REQUIRED("Chờ cấp quyền ủy quyền", "REQUEST"),
    AUTHORIZED("Đã ủy quyền Shizuku IPC", "ACTIVE"),
    UNSUPPORTED_PRE_V11("Phiên bản Shizuku quá cũ", "OUTDATED")
}

enum class RecordResolution(val label: String, val width: Int, val height: Int) {
    HD_720P("720p HD", 1280, 720),
    FHD_1080P("1080p FHD", 1920, 1080)
}

data class TelemetrySnapshot(
    val currentFps: Int = 60,
    val onePercentLowFps: Int = 58,
    val frameTimeMs: Float = 16.6f,
    val jitterMs: Float = 0.8f,
    val fpsHistory: List<Int> = List(36) { 60 },
    val temperatureCelsius: Float = 34.5f,
    val thermalStatus: ThermalStatusLevel = ThermalStatusLevel.NOMINAL,
    val activeRefreshRateHz: Float = 60f,
    val maxSupportedHz: Float = 90f,
    val supportedRefreshRates: List<Float> = listOf(60f, 90f),
    val availableRamMb: Long = 3200L,
    val totalRamMb: Long = 8192L,
    val cpuLoadPercent: Int = 28,
    val brandType: DeviceBrandType = DeviceBrandType.OTHER,
    val deviceModel: String = "Android",
    val nativeCppLoaded: Boolean = false
)

data class ShizukuState(
    val status: ShizukuAuthStatus = ShizukuAuthStatus.SERVICE_STOPPED,
    val versionCode: Int = 0,
    val lastCommandLog: String = "Sẵn sàng kiểm tra Shizuku Provider IPC"
)

data class TuningProfile(
    val targetHzMode: RefreshRateMode = RefreshRateMode.ADAPTIVE_SMART,
    val smartAntiLagEnabled: Boolean = true,
    val thermalCeilingC: Float = 41.5f,
    val sensitivityX: Float = 1.25f,
    val sensitivityY: Float = 1.15f,
    val touchCurveType: TouchCurveType = TouchCurveType.EXPONENTIAL,
    val touchSamplingBoost: Boolean = true,
    val gfxBlurEnabled: Boolean = true,
    val gfxBlurIntensity: Float = 14f,
    val renderScale: Float = 0.85f,
    val textureLodBalanced: Boolean = true,
    val recordTargetFps: Int = 60,
    val recordBitrateMbps: Int = 14,
    val recordResolution: RecordResolution = RecordResolution.FHD_1080P,
    val recordMicAudio: Boolean = false,
    val soundFxEnabled: Boolean = true,
    val floatingHudEnabled: Boolean = false,
    val pinnedGamePackages: Set<String> = emptySet()
)

data class GameAppEntry(
    val packageName: String,
    val appName: String,
    val isGameCategory: Boolean,
    val isPinned: Boolean
)

data class RecordedClip(
    val uriString: String,
    val displayName: String,
    val sizeMb: Float,
    val dateAddedSeconds: Long
)

data class BoostReport(
    val freedRamMb: Int,
    val wifiLowLatencyLocked: Boolean,
    val thermalGuardNote: String,
    val shizukuApplied: Boolean,
    val timestampText: String
)

data class RecorderState(
    val isRecording: Boolean = false,
    val elapsedSeconds: Int = 0,
    val activeFps: Int = 60,
    val statusMessage: String = "Sẵn sàng quay không lag (Hardware Surface)"
)
