package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engine.DndController
import com.example.ui.GameModeViewModel
import com.example.ui.components.BadgeCutShape
import com.example.ui.components.ButtonCutShape
import com.example.ui.components.CrosshairXYIcon
import com.example.ui.components.FpsGaugeIcon
import com.example.ui.components.NashCrestIcon
import com.example.ui.components.SoundWaveIcon
import com.example.ui.components.TacticalBadge
import com.example.ui.components.ZeroLagCamIcon
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AimControlScreen
import com.example.ui.screens.GameLaunchIntroOverlay
import com.example.ui.screens.GameSpaceScreen
import com.example.ui.screens.LabRecorderScreen
import com.example.ui.theme.CrimsonOverdrive
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.NashDevTheme
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateText
import com.example.ui.theme.TacticalGridLine
import com.example.ui.theme.TacticalGunmetal
import com.example.ui.theme.ThermalAmber
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NashDevTheme {
                NashDevAppRoot()
            }
        }
    }
}

@Composable
fun NashDevAppRoot(
    viewModel: GameModeViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val shizukuState by viewModel.shizukuState.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val editions by viewModel.freeFireEditions.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val isBoosting by viewModel.isBoosting.collectAsStateWithLifecycle()
    val lastBoostReport by viewModel.lastBoostReport.collectAsStateWithLifecycle()
    val floatingHudRunning by viewModel.floatingHudRunning.collectAsStateWithLifecycle()
    val recorderState by viewModel.recorderState.collectAsStateWithLifecycle()
    val recordedClips by viewModel.recordedClips.collectAsStateWithLifecycle()
    val actionBanner by viewModel.actionBanner.collectAsStateWithLifecycle()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val triggerSpamming by viewModel.triggerSpamming.collectAsStateWithLifecycle()
    val showLaunchIntro by viewModel.showLaunchIntro.collectAsStateWithLifecycle()

    // Auto-refresh Shizuku IPC & Free Fire install status whenever returning from Settings / Shizuku app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResumeRefresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(actionBanner) {
        if (actionBanner != null) {
            delay(2600L)
            viewModel.clearBanner()
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setRecordMicAudio(granted)
    }

    val overlayPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.toggleFloatingHud {}
    }

    val dndPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (DndController.hasPolicyAccess(context)) {
            viewModel.toggleDnd {}
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            viewModel.startMediaProjectionRecording(result.resultCode, data)
        }
    }

    fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    BackHandler(enabled = showLaunchIntro) {
        viewModel.cancelLaunchIntro()
    }

    BackHandler(enabled = !showLaunchIntro && activeTab != 0) {
        viewModel.selectTab(0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Scaffold(
            containerColor = ObsidianVoid,
            topBar = {
                NashTopCommandBar(
                    fps = telemetry.currentFps,
                    tempC = telemetry.temperatureCelsius,
                    soundEnabled = profile.soundFxEnabled,
                    isRecording = recorderState.isRecording,
                    onToggleSound = { viewModel.toggleSoundFx() }
                )
            },
            bottomBar = {
                NashTacticalBottomBar(
                    activeTab = activeTab,
                    isRecording = recorderState.isRecording,
                    onSelectTab = { viewModel.selectTab(it) }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                ) {
                    when (activeTab) {
                        0 -> GameSpaceScreen(
                            telemetry = telemetry,
                            shizukuState = shizukuState,
                            profile = profile,
                            editions = editions,
                            isBoosting = isBoosting,
                            lastBoostReport = lastBoostReport,
                            floatingHudRunning = floatingHudRunning,
                            onSelectEdition = { viewModel.selectEdition(it) },
                            onLaunchFreeFire = {
                                ensureNotificationPermissionIfNeeded()
                                viewModel.requestLaunchFreeFire {
                                    overlayPermLauncher.launch(viewModel.buildOverlayPermissionIntent())
                                }
                            },
                            onToggleFloatingHud = {
                                ensureNotificationPermissionIfNeeded()
                                viewModel.toggleFloatingHud {
                                    overlayPermLauncher.launch(viewModel.buildOverlayPermissionIntent())
                                }
                            },
                            onSelectRefreshMode = { viewModel.selectRefreshRateMode(it) },
                            onToggleSmartAntiLag = { viewModel.setSmartAntiLag(it) },
                            onChangeThermalCeiling = { viewModel.setThermalCeiling(it) },
                            onToggleDnd = {
                                viewModel.toggleDnd {
                                    dndPermLauncher.launch(DndController.buildPolicyAccessIntent())
                                }
                            },
                            onShizukuPrimaryAction = { viewModel.handleShizukuAction() },
                            onRefreshShizuku = { viewModel.refreshShizuku() },
                            onTriggerTurboBoost = { viewModel.triggerTurboBoost() }
                        )

                        1 -> AimControlScreen(
                            profile = profile,
                            accessibilityConnected = accessibilityConnected,
                            triggerSpamming = triggerSpamming,
                            onScanXyHardware = { viewModel.scanXyHardware() },
                            onApplyXyToSystem = { viewModel.applyXyToSystem() },
                            onChangeSensX = { viewModel.setSensitivityX(it) },
                            onChangeSensY = { viewModel.setSensitivityY(it) },
                            onSelectCurve = { viewModel.setTouchCurve(it) },
                            onToggleTouchSampling = { viewModel.setTouchSamplingBoost(it) },
                            onApplyTouchPreset = { x, y, curve, label ->
                                viewModel.applyTouchPreset(x, y, curve, label)
                            },
                            onToggleTrigger = { viewModel.setTriggerEnabled(it) },
                            onChangeTriggerCps = { viewModel.setTriggerCps(it) },
                            onToggleTriggerSpam = { viewModel.toggleTriggerSpam() },
                            onToggleKeyMode = { viewModel.setKeyModeEnabled(it) },
                            onSelectKeyBinding = { viewModel.setKeyBinding(it) },
                            onOpenAccessibilitySettings = {
                                runCatching { context.startActivity(viewModel.buildAccessibilityIntent()) }
                            },
                            onChangeGfxBlurLevel = { viewModel.setGfxBlurLevel(it) },
                            onApplyGfxBlur = { viewModel.applyGfxToGame() },
                            onSelectRenderScale = { viewModel.setRenderScale(it) },
                            onToggleCrosshair = { viewModel.setCrosshairEnabled(it) },
                            onSelectCrosshairStyle = { viewModel.setCrosshairStyle(it) },
                            onSelectCrosshairColor = { viewModel.setCrosshairColor(it) },
                            onChangeCrosshairSize = { viewModel.setCrosshairSize(it) }
                        )

                        2 -> LabRecorderScreen(
                            telemetry = telemetry,
                            profile = profile,
                            recorderState = recorderState,
                            recordedClips = recordedClips,
                            onSelectRecordFps = { viewModel.setRecordTargetFps(it) },
                            onChangeBitrate = { viewModel.setRecordBitrate(it) },
                            onSelectResolution = { viewModel.setRecordResolution(it) },
                            onToggleMicAudio = { enable ->
                                if (enable) {
                                    val micGranted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (micGranted) {
                                        viewModel.setRecordMicAudio(true)
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                } else {
                                    viewModel.setRecordMicAudio(false)
                                }
                            },
                            onStartRecordingClick = {
                                ensureNotificationPermissionIfNeeded()
                                val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
                            },
                            onStopRecordingClick = { viewModel.stopMediaProjectionRecording() }
                        )

                        else -> AdminScreen(
                            profile = profile,
                            shizukuState = shizukuState,
                            accessibilityConnected = accessibilityConnected,
                            onCopySuccess = { msg -> viewModel.showInfoBanner(msg) }
                        )
                    }

                    AnimatedVisibility(
                        visible = actionBanner != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ButtonCutShape)
                                .background(TacticalGunmetal.copy(alpha = 0.96f))
                                .border(1.dp, CyberCyan, ButtonCutShape)
                                .clickable { viewModel.clearBanner() }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = actionBanner.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberCyan,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "OK",
                                style = MaterialTheme.typography.labelSmall,
                                color = ThermalAmber
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showLaunchIntro,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            GameLaunchIntroOverlay(
                profile = profile,
                shizukuState = shizukuState,
                onIntroComplete = { viewModel.completeLaunchFreeFire() },
                onCancel = { viewModel.cancelLaunchIntro() }
            )
        }
    }
}

@Composable
private fun NashTopCommandBar(
    fps: Int,
    tempC: Float,
    soundEnabled: Boolean,
    isRecording: Boolean,
    onToggleSound: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TacticalGunmetal)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NashCrestIcon(tint = CyberCyan, accent = ThermalAmber, size = 26.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = stringResource(id = R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberCyan
                )
                Text(
                    text = stringResource(id = R.string.app_tagline),
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateText
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TacticalBadge(
                text = if (isRecording) "REC" else "$fps FPS • ${tempC.toInt()}°C",
                color = if (isRecording) CrimsonOverdrive else if (tempC >= 41f) ThermalAmber else EmeraldSync
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(BadgeCutShape)
                    .background(ElevatedCarbon)
                    .border(
                        1.dp,
                        if (soundEnabled) CyberCyan.copy(alpha = 0.5f) else TacticalGridLine,
                        BadgeCutShape
                    )
                    .clickable(onClick = onToggleSound)
                    .testTag("sound_fx_toggle_button"),
                contentAlignment = Alignment.Center
            ) {
                SoundWaveIcon(tint = CyberCyan, enabled = soundEnabled)
            }
        }
    }
}

@Composable
private fun NashTacticalBottomBar(
    activeTab: Int,
    isRecording: Boolean,
    onSelectTab: (Int) -> Unit
) {
    val tabs = listOf(
        Triple(0, stringResource(id = R.string.tab_space), "tab_space"),
        Triple(1, stringResource(id = R.string.tab_aim), "tab_aim"),
        Triple(2, stringResource(id = R.string.tab_lab), "tab_lab"),
        Triple(3, stringResource(id = R.string.tab_admin), "tab_admin")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TacticalGunmetal)
            .border(width = 1.dp, color = TacticalGridLine)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { (index, label, tag) ->
            val selected = activeTab == index
            val accent = when {
                index == 2 && isRecording -> CrimsonOverdrive
                selected -> CyberCyan
                else -> SlateText
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(ButtonCutShape)
                    .background(if (selected) accent.copy(alpha = 0.16f) else ElevatedCarbon)
                    .border(1.dp, if (selected) accent else TacticalGridLine, ButtonCutShape)
                    .clickable { onSelectTab(index) }
                    .testTag(tag)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                when (index) {
                    0 -> FpsGaugeIcon(tint = accent, size = 16.dp)
                    1 -> CrosshairXYIcon(tint = accent, size = 16.dp)
                    2 -> ZeroLagCamIcon(
                        tint = accent,
                        recDotColor = if (isRecording) CrimsonOverdrive else ThermalAmber,
                        size = 16.dp
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1
                )
            }
        }
    }
}
