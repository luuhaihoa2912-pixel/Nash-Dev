package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.DndController
import com.example.engine.NashAppContainer
import com.example.engine.NashNativeEngine
import com.example.engine.SoundFxEngine
import com.example.engine.TelemetryBus
import com.example.engine.TouchScannerEngine
import com.example.model.BoostReport
import com.example.model.CrosshairColorPreset
import com.example.model.CrosshairStyle
import com.example.model.FreeFireEdition
import com.example.model.FreeFireInstallState
import com.example.model.KeyTriggerBinding
import com.example.model.RecordResolution
import com.example.model.RecordedClip
import com.example.model.RecorderState
import com.example.model.RefreshRateMode
import com.example.model.ShizukuState
import com.example.model.TelemetrySnapshot
import com.example.model.TouchCurveType
import com.example.model.TuningProfile
import com.example.service.FloatingHudBus
import com.example.service.FloatingHudService
import com.example.service.ScreenRecordService
import com.example.service.ScreenRecorderBus
import com.example.service.TriggerKeyController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

class GameModeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NashAppContainer.repository(application)
    private val shizukuBridge = NashAppContainer.shizuku(application)
    private val turboBoostEngine = NashAppContainer.turboBoost(application)

    val telemetry: StateFlow<TelemetrySnapshot> = TelemetryBus.snapshot
    val shizukuState: StateFlow<ShizukuState> = shizukuBridge.state
    val floatingHudRunning: StateFlow<Boolean> = FloatingHudBus.isRunning
    val recorderState: StateFlow<RecorderState> = ScreenRecorderBus.state
    val accessibilityConnected: StateFlow<Boolean> = TriggerKeyController.serviceConnected
    val triggerSpamming: StateFlow<Boolean> = TriggerKeyController.isSpamming

    val profile: StateFlow<TuningProfile> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TuningProfile())

    private val _activeTab = MutableStateFlow(0)
    val activeTab: StateFlow<Int> = _activeTab.asStateFlow()

    private val _isBoosting = MutableStateFlow(false)
    val isBoosting: StateFlow<Boolean> = _isBoosting.asStateFlow()

    private val _lastBoostReport = MutableStateFlow<BoostReport?>(null)
    val lastBoostReport: StateFlow<BoostReport?> = _lastBoostReport.asStateFlow()

    private val _freeFireEditions = MutableStateFlow<List<FreeFireInstallState>>(
        FreeFireEdition.entries.map { FreeFireInstallState(it, false) }
    )
    val freeFireEditions: StateFlow<List<FreeFireInstallState>> = _freeFireEditions.asStateFlow()

    private val _recordedClips = MutableStateFlow<List<RecordedClip>>(emptyList())
    val recordedClips: StateFlow<List<RecordedClip>> = _recordedClips.asStateFlow()

    private val _actionBanner = MutableStateFlow<String?>(null)
    val actionBanner: StateFlow<String?> = _actionBanner.asStateFlow()

    private val _showLaunchIntro = MutableStateFlow(false)
    val showLaunchIntro: StateFlow<Boolean> = _showLaunchIntro.asStateFlow()

    private var pendingLaunchMissingOverlayCallback: (() -> Unit)? = null

    init {
        TelemetryBus.start(application)
        shizukuBridge.register()
        refreshDeviceState()

        // Keep TriggerKeyController synced with latest DataStore profile
        viewModelScope.launch {
            profile.collect { prof ->
                TriggerKeyController.keyModeEnabled = prof.keyModeEnabled
                TriggerKeyController.activeBinding = prof.keyBinding
                TriggerKeyController.targetCps = prof.triggerCps
            }
        }
        viewModelScope.launch {
            _recordedClips.value = repository.loadNashRecordings()
        }
        viewModelScope.launch {
            var wasRecording = false
            recorderState.collect { st ->
                if (wasRecording && !st.isRecording) {
                    delay(400L)
                    _recordedClips.value = repository.loadNashRecordings()
                }
                wasRecording = st.isRecording
            }
        }
    }

    fun onResumeRefresh() {
        shizukuBridge.refreshStatus()
        refreshDeviceState()
    }

    private fun refreshDeviceState() {
        viewModelScope.launch {
            val detected = repository.detectFreeFireEditions()
            _freeFireEditions.value = detected
            val currentSelected = profile.value.selectedEdition
            val selectedInstalled = detected.firstOrNull { it.edition == currentSelected }?.isInstalled == true
            if (!selectedInstalled) {
                detected.firstOrNull { it.isInstalled }?.let { installed ->
                    repository.updateProfile { it.copy(selectedEdition = installed.edition) }
                }
            }
        }
    }

    override fun onCleared() {
        turboBoostEngine.releaseWifiLock()
        super.onCleared()
    }

    fun selectTab(index: Int) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        _activeTab.value = index
    }

    fun clearBanner() {
        _actionBanner.value = null
    }

    fun showInfoBanner(message: String) {
        _actionBanner.value = message
    }

    fun selectEdition(edition: FreeFireEdition) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(selectedEdition = edition) }
        }
    }

    fun refreshShizuku() {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        shizukuBridge.refreshStatus()
    }

    fun handleShizukuAction() {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        shizukuBridge.handlePrimaryAction()
    }

    fun selectRefreshRateMode(mode: RefreshRateMode) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(targetHzMode = mode) }
            val snap = telemetry.value
            val prof = profile.value
            val targetHz = NashNativeEngine.computeAdaptiveTargetHz(
                mode = mode,
                currentTempC = snap.temperatureCelsius,
                thermalCeilingC = prof.thermalCeilingC,
                maxHardwareHz = snap.maxSupportedHz,
                smartAntiLag = prof.smartAntiLagEnabled
            )
            val ok = shizukuBridge.applyFreeFireProfile(
                edition = prof.selectedEdition,
                brand = snap.brandType,
                targetHz = targetHz,
                mode = mode,
                renderScale = prof.renderScale
            )
            _actionBanner.value = "${mode.title} • ${targetHz.toInt()}Hz ${if (ok) "(Shizuku)" else "(HUD)"}"
        }
    }

    fun setSmartAntiLag(enabled: Boolean) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(smartAntiLagEnabled = enabled) }
        }
    }

    fun setThermalCeiling(celsius: Float) {
        viewModelScope.launch {
            repository.updateProfile { it.copy(thermalCeilingC = celsius) }
        }
    }

    fun toggleDnd(onNeedPermission: () -> Unit) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        val ctx = getApplication<Application>()
        if (!DndController.hasPolicyAccess(ctx)) {
            onNeedPermission()
            return
        }
        val next = !profile.value.dndEnabled
        DndController.setGamingDnd(ctx, next)
        viewModelScope.launch {
            repository.updateProfile { it.copy(dndEnabled = next) }
        }
        _actionBanner.value = if (next) "Đã bật Chặn Thông Báo" else "Đã tắt Chặn Thông Báo"
    }

    fun triggerTurboBoost() {
        if (_isBoosting.value) return
        SoundFxEngine.playBoostEngage(profile.value.soundFxEnabled)
        viewModelScope.launch {
            _isBoosting.value = true
            val report = turboBoostEngine.runSmartTurboBoost(telemetry.value, profile.value)
            _lastBoostReport.value = report
            _actionBanner.value = "+${report.freedRamMb}MB RAM • ${report.targetHz}Hz"
            delay(360L)
            _isBoosting.value = false
        }
    }

    fun requestLaunchFreeFire(onNeedOverlayPermission: () -> Unit) {
        SoundFxEngine.playBoostEngage(profile.value.soundFxEnabled)
        pendingLaunchMissingOverlayCallback = onNeedOverlayPermission
        _showLaunchIntro.value = true

        val ctx = getApplication<Application>()
        val prof = profile.value
        val snap = telemetry.value
        viewModelScope.launch {
            val targetHz = NashNativeEngine.computeAdaptiveTargetHz(
                mode = prof.targetHzMode,
                currentTempC = snap.temperatureCelsius,
                thermalCeilingC = prof.thermalCeilingC,
                maxHardwareHz = snap.maxSupportedHz,
                smartAntiLag = prof.smartAntiLagEnabled
            )
            shizukuBridge.applyFreeFireProfile(
                edition = prof.selectedEdition,
                brand = snap.brandType,
                targetHz = targetHz,
                mode = prof.targetHzMode,
                renderScale = prof.renderScale
            )
            shizukuBridge.applyGfxDownscale(
                edition = prof.selectedEdition,
                blurLevel = prof.gfxBlurLevel,
                renderScale = prof.renderScale
            )
            TouchScannerEngine.applySystemTouchSensitivity(
                context = ctx,
                edition = prof.selectedEdition,
                sensX = prof.sensitivityX,
                sensY = prof.sensitivityY,
                touchSamplingBoost = prof.touchSamplingBoost
            )
            if (prof.dndEnabled && DndController.hasPolicyAccess(ctx)) {
                DndController.setGamingDnd(ctx, true)
            }
            if (Settings.canDrawOverlays(ctx)) {
                FloatingHudService.start(ctx, startExpanded = false)
                repository.updateProfile { it.copy(floatingHudEnabled = true) }
            }
        }
    }

    fun completeLaunchFreeFire() {
        if (!_showLaunchIntro.value) return
        _showLaunchIntro.value = false
        val ctx = getApplication<Application>()
        val edition = profile.value.selectedEdition
        val launchIntent = ctx.packageManager.getLaunchIntentForPackage(edition.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(launchIntent)
        } else if (!Settings.canDrawOverlays(ctx)) {
            pendingLaunchMissingOverlayCallback?.invoke()
        } else {
            _actionBanner.value = "Chưa cài ${edition.displayName} trên máy"
        }
        pendingLaunchMissingOverlayCallback = null
    }

    fun cancelLaunchIntro() {
        _showLaunchIntro.value = false
        pendingLaunchMissingOverlayCallback = null
    }

    // ---- Nebula X/Y Hardware Scan & 5.00x Tuning ----

    fun scanXyHardware() {
        SoundFxEngine.playBoostEngage(profile.value.soundFxEnabled)
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val scan = TouchScannerEngine.scanDeviceXyGeometry(ctx)
            val touchHz = telemetry.value.maxSupportedHz.roundToInt().coerceAtLeast(60)
            repository.updateProfile {
                it.copy(
                    xyScanDone = true,
                    scannedXdpi = scan.xdpi,
                    scannedYdpi = scan.ydpi,
                    scannedTouchHz = touchHz,
                    sensitivityX = scan.recommendedX.coerceIn(0.50f, 5.00f),
                    sensitivityY = scan.recommendedY.coerceIn(0.50f, 5.00f),
                    touchCurveType = TouchCurveType.EXPONENTIAL
                )
            }
            _actionBanner.value = String.format(
                Locale.US,
                "Scan XY: %.0f×%.0f DPI • Đề xuất X %.2f / Y %.2f",
                scan.xdpi,
                scan.ydpi,
                scan.recommendedX,
                scan.recommendedY
            )
        }
    }

    fun applyXyToSystem() {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        val ctx = getApplication<Application>()
        val prof = profile.value
        viewModelScope.launch {
            val (ok, ptrSpeed) = TouchScannerEngine.applySystemTouchSensitivity(
                context = ctx,
                edition = prof.selectedEdition,
                sensX = prof.sensitivityX,
                sensY = prof.sensitivityY,
                touchSamplingBoost = prof.touchSamplingBoost
            )
            _actionBanner.value = if (ok) {
                "Đã áp dụng XY (${String.format(Locale.US, "%.2f", prof.sensitivityX)} / ${
                    String.format(Locale.US, "%.2f", prof.sensitivityY)
                }) • Ptr $ptrSpeed (Shizuku)"
            } else {
                "Đã lưu XY (Bật Shizuku để ghi Pointer Speed=$ptrSpeed)"
            }
        }
    }

    fun setSensitivityX(x: Float) {
        val clamped = x.coerceIn(0.50f, 5.00f)
        viewModelScope.launch { repository.updateProfile { it.copy(sensitivityX = clamped) } }
    }

    fun setSensitivityY(y: Float) {
        val clamped = y.coerceIn(0.50f, 5.00f)
        viewModelScope.launch { repository.updateProfile { it.copy(sensitivityY = clamped) } }
    }

    fun setTouchCurve(curve: TouchCurveType) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch { repository.updateProfile { it.copy(touchCurveType = curve) } }
    }

    fun setTouchSamplingBoost(enabled: Boolean) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch { repository.updateProfile { it.copy(touchSamplingBoost = enabled) } }
    }

    fun applyTouchPreset(x: Float, y: Float, curve: TouchCurveType, label: String) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        val cx = x.coerceIn(0.50f, 5.00f)
        val cy = y.coerceIn(0.50f, 5.00f)
        viewModelScope.launch {
            repository.updateProfile { it.copy(sensitivityX = cx, sensitivityY = cy, touchCurveType = curve) }
            _actionBanner.value = "$label (X:${String.format(Locale.US, "%.2f", cx)} / Y:${String.format(Locale.US, "%.2f", cy)})"
        }
    }

    // ---- Trigger Target & Key Mode ----

    fun setTriggerEnabled(enabled: Boolean) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        if (!enabled) TriggerKeyController.stopSpam()
        viewModelScope.launch {
            repository.updateProfile { it.copy(triggerEnabled = enabled) }
        }
        _actionBanner.value = if (enabled) "Đã bật Trigger Target (Kéo nút T1 trên Overlay)" else "Đã tắt Trigger Target"
    }

    fun setTriggerCps(cps: Int) {
        val clamped = cps.coerceIn(1, 25)
        TriggerKeyController.targetCps = clamped
        viewModelScope.launch {
            repository.updateProfile { it.copy(triggerCps = clamped) }
        }
    }

    fun toggleTriggerSpam() {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        val ctx = getApplication<Application>()
        if (!TriggerKeyController.serviceConnected.value && !shizukuState.value.isUserServiceBound) {
            _actionBanner.value = "Hãy bật Dịch vụ Trợ năng NASH DEV để spam mượt"
            return
        }
        val active = TriggerKeyController.toggleSpam(ctx)
        _actionBanner.value = if (active) "Đang spam T1 (${profile.value.triggerCps}/s)" else "Đã dừng spam T1"
    }

    fun setKeyModeEnabled(enabled: Boolean) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        TriggerKeyController.keyModeEnabled = enabled
        viewModelScope.launch {
            repository.updateProfile { it.copy(keyModeEnabled = enabled) }
        }
        _actionBanner.value = if (enabled) "Đã bật Key Phím (${profile.value.keyBinding.label})" else "Đã tắt Key Phím"
    }

    fun setKeyBinding(binding: KeyTriggerBinding) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        TriggerKeyController.activeBinding = binding
        viewModelScope.launch {
            repository.updateProfile { it.copy(keyBinding = binding) }
        }
    }

    fun buildAccessibilityIntent(): Intent {
        return TriggerKeyController.buildAccessibilitySettingsIntent()
    }

    // ---- GFX Blur & Scale ----

    fun setGfxBlurLevel(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        viewModelScope.launch {
            repository.updateProfile { it.copy(gfxBlurLevel = clamped) }
        }
    }

    fun applyGfxToGame() {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        val prof = profile.value
        viewModelScope.launch {
            val ok = shizukuBridge.applyGfxDownscale(
                edition = prof.selectedEdition,
                blurLevel = prof.gfxBlurLevel,
                renderScale = prof.renderScale
            )
            val blurPct = (prof.gfxBlurLevel * 100).roundToInt()
            val scalePct = (prof.renderScale * 100).roundToInt()
            _actionBanner.value = if (ok) {
                "Đã áp dụng GFX Blur $blurPct% • Scale $scalePct% (${prof.selectedEdition.shortCode})"
            } else {
                "Đã lưu GFX Blur $blurPct% (Cần Shizuku để ép xuống game)"
            }
        }
    }

    fun setRenderScale(scale: Float) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(renderScale = scale) }
            val snap = telemetry.value
            val prof = profile.value
            val targetHz = NashNativeEngine.computeAdaptiveTargetHz(
                mode = prof.targetHzMode,
                currentTempC = snap.temperatureCelsius,
                thermalCeilingC = prof.thermalCeilingC,
                maxHardwareHz = snap.maxSupportedHz,
                smartAntiLag = prof.smartAntiLagEnabled
            )
            shizukuBridge.applyFreeFireProfile(prof.selectedEdition, snap.brandType, targetHz, prof.targetHzMode, scale)
            shizukuBridge.applyGfxDownscale(prof.selectedEdition, prof.gfxBlurLevel, scale)
            _actionBanner.value = "Render Scale ${(scale * 100).toInt()}%"
        }
    }

    // ---- Crosshair ----

    fun setCrosshairEnabled(enabled: Boolean) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch { repository.updateProfile { it.copy(crosshairEnabled = enabled) } }
    }

    fun setCrosshairStyle(style: CrosshairStyle) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch { repository.updateProfile { it.copy(crosshairStyle = style) } }
    }

    fun setCrosshairColor(color: CrosshairColorPreset) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch { repository.updateProfile { it.copy(crosshairColor = color) } }
    }

    fun setCrosshairSize(sizeDp: Int) {
        viewModelScope.launch { repository.updateProfile { it.copy(crosshairSizeDp = sizeDp) } }
    }

    // ---- Screen Recorder ----

    fun setRecordTargetFps(fps: Int) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch { repository.updateProfile { it.copy(recordTargetFps = fps) } }
    }

    fun setRecordBitrate(mbps: Int) {
        viewModelScope.launch { repository.updateProfile { it.copy(recordBitrateMbps = mbps) } }
    }

    fun setRecordResolution(res: RecordResolution) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch { repository.updateProfile { it.copy(recordResolution = res) } }
    }

    fun setRecordMicAudio(enabled: Boolean) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch { repository.updateProfile { it.copy(recordMicAudio = enabled) } }
    }

    fun toggleSoundFx() {
        val next = !profile.value.soundFxEnabled
        if (next) SoundFxEngine.playTacticalClick(true)
        viewModelScope.launch { repository.updateProfile { it.copy(soundFxEnabled = next) } }
    }

    fun toggleFloatingHud(onNeedOverlayPermission: () -> Unit) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        val ctx = getApplication<Application>()
        if (floatingHudRunning.value) {
            FloatingHudService.stop(ctx)
            viewModelScope.launch { repository.updateProfile { it.copy(floatingHudEnabled = false) } }
            return
        }
        if (!Settings.canDrawOverlays(ctx)) {
            onNeedOverlayPermission()
            return
        }
        FloatingHudService.start(ctx, startExpanded = true)
        viewModelScope.launch { repository.updateProfile { it.copy(floatingHudEnabled = true) } }
    }

    fun buildOverlayPermissionIntent(): Intent {
        val ctx = getApplication<Application>()
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${ctx.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun startMediaProjectionRecording(resultCode: Int, data: Intent) {
        val ctx = getApplication<Application>()
        val prof = profile.value
        val maxDeviceHz = telemetry.value.maxSupportedHz.toInt().coerceIn(60, 90)
        ScreenRecordService.startRecording(
            context = ctx,
            resultCode = resultCode,
            data = data,
            fps = prof.recordTargetFps.coerceAtMost(maxDeviceHz),
            bitrateMbps = prof.recordBitrateMbps,
            resolution = prof.recordResolution,
            micAudio = prof.recordMicAudio
        )
    }

    fun stopMediaProjectionRecording() {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        ScreenRecordService.stopRecording(getApplication())
    }
}
