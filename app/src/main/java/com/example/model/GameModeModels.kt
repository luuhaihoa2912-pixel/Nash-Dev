package com.example.model

enum class DeviceBrandType(val label: String) {
    VIVO("Vivo"),
    SAMSUNG("Samsung"),
    OTHER("Android")
}

enum class FreeFireEdition(
    val packageName: String,
    val displayName: String,
    val shortCode: String
) {
    FREE_FIRE("com.dts.freefireth", "Free Fire", "FF"),
    FREE_FIRE_MAX("com.dts.freefiremax", "Free Fire MAX", "FF MAX")
}

enum class RefreshRateMode(
    val title: String,
    val shortLabel: String,
    val targetHz: Float
) {
    LOCK_60HZ("ECO 60Hz", "60Hz", 60f),
    ADAPTIVE_SMART("SMART 60-90", "AUTO", 90f),
    LOCK_90HZ("VIP BEAST", "MAX", 90f)
}

enum class ThermalStatusLevel(val label: String) {
    NOMINAL("Mát"),
    WARM("Ấm"),
    THROTTLED("Nóng")
}

enum class TouchCurveType(val title: String) {
    LINEAR("1:1 Chuẩn"),
    EXPONENTIAL("Kéo Tâm"),
    SNIPER("AWM Aim")
}

enum class CrosshairStyle(val label: String) {
    DOT("Chấm"),
    CROSS("Chữ Thập"),
    CIRCLE("Vòng"),
    T_AIM("T-Aim")
}

enum class CrosshairColorPreset(val label: String, val argb: Long) {
    CYAN("Cyan", 0xFF00F0FF),
    RED("Đỏ", 0xFFFF2A5F),
    GREEN("Xanh", 0xFF00E676),
    YELLOW("Vàng", 0xFFFFD600)
}

enum class KeyTriggerBinding(val label: String) {
    VOLUME_UP("Phím Vol+"),
    VOLUME_DOWN("Phím Vol-"),
    FLOATING_KEY("Nút K1 Nổi")
}

enum class ShizukuAuthStatus(val label: String, val badge: String) {
    NOT_INSTALLED("Chưa cài Shizuku", "CHƯA CÀI"),
    SERVICE_STOPPED("Shizuku chưa chạy", "CHƯA BẬT"),
    PERMISSION_REQUIRED("Chờ cấp quyền", "CẤP QUYỀN"),
    BINDING("Đang nối IPC...", "KẾT NỐI"),
    AUTHORIZED("Shizuku sẵn sàng", "ACTIVE"),
    UNSUPPORTED_PRE_V11("Shizuku quá cũ", "CẬP NHẬT")
}

enum class RecordResolution(val label: String, val width: Int, val height: Int) {
    HD_720P("720p", 1280, 720),
    FHD_1080P("1080p", 1920, 1080)
}

data class FreeFireInstallState(
    val edition: FreeFireEdition,
    val isInstalled: Boolean
)

data class TelemetrySnapshot(
    val currentFps: Int = 60,
    val onePercentLowFps: Int = 58,
    val frameTimeMs: Float = 16.6f,
    val temperatureCelsius: Float = 34.0f,
    val thermalStatus: ThermalStatusLevel = ThermalStatusLevel.NOMINAL,
    val activeRefreshRateHz: Float = 60f,
    val maxSupportedHz: Float = 90f,
    val availableRamMb: Long = 3200L,
    val totalRamMb: Long = 8192L,
    val batteryPercent: Int = 100,
    val pingMs: Int = -1,
    val brandType: DeviceBrandType = DeviceBrandType.OTHER,
    val deviceModel: String = "Android",
    val nativeCppLoaded: Boolean = false
)

data class ShizukuState(
    val status: ShizukuAuthStatus = ShizukuAuthStatus.SERVICE_STOPPED,
    val versionCode: Int = 0,
    val isUserServiceBound: Boolean = false,
    val shellIdentity: String = "",
    val lastCommandLog: String = "Chưa kết nối Shizuku"
)

data class TuningProfile(
    val selectedEdition: FreeFireEdition = FreeFireEdition.FREE_FIRE,
    val targetHzMode: RefreshRateMode = RefreshRateMode.ADAPTIVE_SMART,
    val smartAntiLagEnabled: Boolean = true,
    val thermalCeilingC: Float = 41.5f,
    val dndEnabled: Boolean = false,
    val sensitivityX: Float = 1.85f,
    val sensitivityY: Float = 2.45f,
    val touchCurveType: TouchCurveType = TouchCurveType.EXPONENTIAL,
    val touchSamplingBoost: Boolean = true,
    val xyScanDone: Boolean = false,
    val scannedXdpi: Float = 0f,
    val scannedYdpi: Float = 0f,
    val scannedTouchHz: Int = 0,
    val gfxBlurLevel: Float = 0.35f,
    val renderScale: Float = 0.85f,
    val crosshairEnabled: Boolean = false,
    val crosshairStyle: CrosshairStyle = CrosshairStyle.CROSS,
    val crosshairColor: CrosshairColorPreset = CrosshairColorPreset.CYAN,
    val crosshairSizeDp: Int = 18,
    val triggerEnabled: Boolean = false,
    val triggerCps: Int = 12,
    val triggerNormX: Float = 0.78f,
    val triggerNormY: Float = 0.72f,
    val keyModeEnabled: Boolean = false,
    val keyBinding: KeyTriggerBinding = KeyTriggerBinding.VOLUME_UP,
    val recordTargetFps: Int = 60,
    val recordBitrateMbps: Int = 14,
    val recordResolution: RecordResolution = RecordResolution.FHD_1080P,
    val recordMicAudio: Boolean = false,
    val soundFxEnabled: Boolean = true,
    val floatingHudEnabled: Boolean = false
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
    val shizukuApplied: Boolean,
    val targetHz: Int,
    val timestampText: String
)

data class RecorderState(
    val isRecording: Boolean = false,
    val elapsedSeconds: Int = 0,
    val activeFps: Int = 60,
    val statusMessage: String = "Sẵn sàng quay MP4"
)
