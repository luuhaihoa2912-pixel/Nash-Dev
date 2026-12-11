package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ProfileRepository
import com.example.engine.NashNativeEngine
import com.example.engine.ShizukuBridge
import com.example.engine.SoundFxEngine
import com.example.engine.TelemetryBus
import com.example.engine.TurboBoostEngine
import com.example.model.BoostReport
import com.example.model.GameAppEntry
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GameModeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProfileRepository(application)
    private val shizukuBridge = ShizukuBridge(application)
    private val turboBoostEngine = TurboBoostEngine(application, shizukuBridge)

    val telemetry: StateFlow<TelemetrySnapshot> = TelemetryBus.snapshot
    val shizukuState: StateFlow<ShizukuState> = shizukuBridge.state
    val floatingHudRunning: StateFlow<Boolean> = FloatingHudBus.isRunning
    val recorderState: StateFlow<RecorderState> = ScreenRecorderBus.state

    val profile: StateFlow<TuningProfile> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TuningProfile())

    private val _showIntro = MutableStateFlow(true)
    val showIntro: StateFlow<Boolean> = _showIntro.asStateFlow()

    private val _activeTab = MutableStateFlow(0)
    val activeTab: StateFlow<Int> = _activeTab.asStateFlow()

    private val _isBoosting = MutableStateFlow(false)
    val isBoosting: StateFlow<Boolean> = _isBoosting.asStateFlow()

    private val _lastBoostReport = MutableStateFlow<BoostReport?>(null)
    val lastBoostReport: StateFlow<BoostReport?> = _lastBoostReport.asStateFlow()

    private val _installedGames = MutableStateFlow<List<GameAppEntry>>(emptyList())
    val installedGames: StateFlow<List<GameAppEntry>> = _installedGames.asStateFlow()

    private val _recordedClips = MutableStateFlow<List<RecordedClip>>(emptyList())
    val recordedClips: StateFlow<List<RecordedClip>> = _recordedClips.asStateFlow()

    private val _actionBanner = MutableStateFlow<String?>(null)
    val actionBanner: StateFlow<String?> = _actionBanner.asStateFlow()

    init {
        TelemetryBus.start(application)
        shizukuBridge.register()

        viewModelScope.launch {
            profile.collect { currentProfile ->
                _installedGames.value = repository.loadInstalledLaunchableApps(
                    currentProfile.pinnedGamePackages
                )
            }
        }

        viewModelScope.launch {
            _recordedClips.value = repository.loadNashRecordings()
        }

        // Listen for Quick Boost taps coming from Floating HUD overlay
        viewModelScope.launch {
            FloatingHudBus.quickBoostTrigger
                .drop(1)
                .collect {
                    if (it > 0L) {
                        triggerTurboBoost()
                    }
                }
        }

        // Refresh recordings when recorder finishes
        viewModelScope.launch {
            var wasRecording = false
            recorderState.collect { st ->
                if (wasRecording && !st.isRecording) {
                    delay(450L)
                    _recordedClips.value = repository.loadNashRecordings()
                }
                wasRecording = st.isRecording
            }
        }
    }

    override fun onCleared() {
        shizukuBridge.unregister()
        turboBoostEngine.releaseWifiLock()
        super.onCleared()
    }

    fun dismissIntro() {
        _showIntro.value = false
    }

    fun selectTab(index: Int) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        _activeTab.value = index
    }

    fun clearBanner() {
        _actionBanner.value = null
    }

    fun refreshShizuku() {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        shizukuBridge.refreshStatus()
    }

    fun requestShizukuAuth() {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        shizukuBridge.requestAuthorization()
    }

    fun selectRefreshRateMode(mode: RefreshRateMode) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(targetHzMode = mode) }
            val snap = telemetry.value
            val currentProf = profile.value
            val targetHz = NashNativeEngine.computeAdaptiveTargetHz(
                mode = mode,
                currentTempC = snap.temperatureCelsius,
                thermalCeilingC = currentProf.thermalCeilingC,
                maxHardwareHz = snap.maxSupportedHz,
                smartAntiLag = currentProf.smartAntiLagEnabled
            )
            val result = shizukuBridge.applyRefreshRateTuning(snap.brandType, targetHz, mode)
            _actionBanner.value = result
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

    fun triggerTurboBoost() {
        if (_isBoosting.value) return
        SoundFxEngine.playBoostEngage(profile.value.soundFxEnabled)
        viewModelScope.launch {
            _isBoosting.value = true
            val report = turboBoostEngine.runSmartTurboBoost(telemetry.value, profile.value)
            _lastBoostReport.value = report
            _actionBanner.value =
                "Turbo Boost xong: giải phóng ${report.freedRamMb}MB RAM • ${report.thermalGuardNote}"
            delay(500L)
            _isBoosting.value = false
        }
    }

    fun setSensitivityX(x: Float) {
        viewModelScope.launch {
            repository.updateProfile { it.copy(sensitivityX = x) }
        }
    }

    fun setSensitivityY(y: Float) {
        viewModelScope.launch {
            repository.updateProfile { it.copy(sensitivityY = y) }
        }
    }

    fun setTouchCurve(curve: TouchCurveType) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(touchCurveType = curve) }
        }
    }

    fun setTouchSamplingBoost(enabled: Boolean) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(touchSamplingBoost = enabled) }
        }
    }

    fun applyTouchPreset(x: Float, y: Float, curve: TouchCurveType, label: String) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile {
                it.copy(sensitivityX = x, sensitivityY = y, touchCurveType = curve)
            }
            _actionBanner.value = "Đã áp dụng Preset $label (X:${String.format("%.2f", x)} / Y:${String.format("%.2f", y)})"
        }
    }

    fun setGfxBlurEnabled(enabled: Boolean) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(gfxBlurEnabled = enabled) }
        }
    }

    fun setGfxBlurIntensity(intensity: Float) {
        viewModelScope.launch {
            repository.updateProfile { it.copy(gfxBlurIntensity = intensity) }
        }
    }

    fun setRenderScale(scale: Float) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(renderScale = scale) }
            val pinned = profile.value.pinnedGamePackages.firstOrNull()
            val msg = shizukuBridge.applyGameRenderScale(pinned, scale)
            _actionBanner.value = msg
        }
    }

    fun setTextureLodBalanced(enabled: Boolean) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(textureLodBalanced = enabled) }
        }
    }

    fun setRecordTargetFps(fps: Int) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(recordTargetFps = fps) }
        }
    }

    fun setRecordBitrate(mbps: Int) {
        viewModelScope.launch {
            repository.updateProfile { it.copy(recordBitrateMbps = mbps) }
        }
    }

    fun setRecordResolution(res: RecordResolution) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(recordResolution = res) }
        }
    }

    fun setRecordMicAudio(enabled: Boolean) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { it.copy(recordMicAudio = enabled) }
        }
    }

    fun toggleSoundFx() {
        val next = !profile.value.soundFxEnabled
        if (next) SoundFxEngine.playTacticalClick(true)
        viewModelScope.launch {
            repository.updateProfile { it.copy(soundFxEnabled = next) }
        }
    }

    fun toggleGamePin(packageName: String) {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        viewModelScope.launch {
            repository.updateProfile { prof ->
                val nextSet = prof.pinnedGamePackages.toMutableSet()
                if (!nextSet.add(packageName)) {
                    nextSet.remove(packageName)
                }
                prof.copy(pinnedGamePackages = nextSet)
            }
        }
    }

    fun launchGameWithOptimization(packageName: String, appName: String) {
        SoundFxEngine.playBoostEngage(profile.value.soundFxEnabled)
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val snap = telemetry.value
            val prof = profile.value
            val targetHz = NashNativeEngine.computeAdaptiveTargetHz(
                mode = prof.targetHzMode,
                currentTempC = snap.temperatureCelsius,
                thermalCeilingC = prof.thermalCeilingC,
                maxHardwareHz = snap.maxSupportedHz,
                smartAntiLag = prof.smartAntiLagEnabled
            )
            shizukuBridge.applyRefreshRateTuning(snap.brandType, targetHz, prof.targetHzMode)
            shizukuBridge.applyGameRenderScale(packageName, prof.renderScale)

            if (Settings.canDrawOverlays(ctx) && !floatingHudRunning.value) {
                FloatingHudService.start(ctx)
            }

            val launchIntent = ctx.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(launchIntent)
                _actionBanner.value = "Đang khởi chạy $appName ở chế độ ${targetHz.toInt()}Hz"
            } else {
                _actionBanner.value = "Không thể mở trực tiếp $appName"
            }
        }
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
        FloatingHudService.start(ctx)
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
        val safeFps = prof.recordTargetFps.coerceAtMost(maxDeviceHz)
        ScreenRecordService.startRecording(
            context = ctx,
            resultCode = resultCode,
            data = data,
            fps = safeFps,
            bitrateMbps = prof.recordBitrateMbps,
            resolution = prof.recordResolution,
            micAudio = prof.recordMicAudio
        )
    }

    fun stopMediaProjectionRecording() {
        SoundFxEngine.playTacticalClick(profile.value.soundFxEnabled)
        ScreenRecordService.stopRecording(getApplication())
    }

    fun refreshRecordedClips() {
        viewModelScope.launch {
            _recordedClips.value = repository.loadNashRecordings()
        }
    }
}
