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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.GameModeViewModel
import com.example.ui.components.CrosshairXYIcon
import com.example.ui.components.FpsGaugeIcon
import com.example.ui.components.NashCrestIcon
import com.example.ui.components.SoundWaveIcon
import com.example.ui.components.TacticalBadge
import com.example.ui.components.ZeroLagCamIcon
import com.example.ui.components.chamferedShape
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.IntroBannerScreen
import com.example.ui.screens.PrecisionGfxScreen
import com.example.ui.screens.RecorderVaultScreen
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
import java.util.Locale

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
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val shizukuState by viewModel.shizukuState.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val showIntro by viewModel.showIntro.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val isBoosting by viewModel.isBoosting.collectAsStateWithLifecycle()
    val lastBoostReport by viewModel.lastBoostReport.collectAsStateWithLifecycle()
    val floatingHudRunning by viewModel.floatingHudRunning.collectAsStateWithLifecycle()
    val recorderState by viewModel.recorderState.collectAsStateWithLifecycle()
    val installedGames by viewModel.installedGames.collectAsStateWithLifecycle()
    val recordedClips by viewModel.recordedClips.collectAsStateWithLifecycle()
    val actionBanner by viewModel.actionBanner.collectAsStateWithLifecycle()

    // Auto-dismiss transient action banner
    LaunchedEffect(actionBanner) {
        if (actionBanner != null) {
            delay(3600L)
            viewModel.clearBanner()
        }
    }

    // Permission & system intent launchers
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

    fun launchScreenRecordingFlow() {
        ensureNotificationPermissionIfNeeded()
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
    }

    // Predictive back handling for secondary tabs
    BackHandler(enabled = !showIntro && activeTab != 0) {
        viewModel.selectTab(0)
    }

    AnimatedContent(
        targetState = showIntro,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "introToMain"
    ) { isIntro ->
        if (isIntro) {
            IntroBannerScreen(
                telemetry = telemetry,
                soundEnabled = profile.soundFxEnabled,
                onContinue = { viewModel.dismissIntro() }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianVoid)
            ) {
                // Tactical grid + GFX Blur backdrop responding live to user's GFX Blur slider
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (profile.gfxBlurEnabled) {
                                Modifier.blur(profile.gfxBlurIntensity.dp)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nash_hero_banner_1796975827606),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.14f)
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 42.dp.toPx()
                        var x = 0f
                        while (x < size.width) {
                            drawLine(
                                TacticalGridLine.copy(alpha = 0.25f),
                                Offset(x, 0f),
                                Offset(x, size.height),
                                1f
                            )
                            x += step
                        }
                        var y = 0f
                        while (y < size.height) {
                            drawLine(
                                TacticalGridLine.copy(alpha = 0.25f),
                                Offset(0f, y),
                                Offset(size.width, y),
                                1f
                            )
                            y += step
                        }
                    }
                }

                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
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
                                0 -> DashboardScreen(
                                    telemetry = telemetry,
                                    shizukuState = shizukuState,
                                    profile = profile,
                                    isBoosting = isBoosting,
                                    lastBoostReport = lastBoostReport,
                                    floatingHudRunning = floatingHudRunning,
                                    onRequestShizukuAuth = { viewModel.requestShizukuAuth() },
                                    onRefreshShizuku = { viewModel.refreshShizuku() },
                                    onSelectRefreshMode = { viewModel.selectRefreshRateMode(it) },
                                    onToggleSmartAntiLag = { viewModel.setSmartAntiLag(it) },
                                    onChangeThermalCeiling = { viewModel.setThermalCeiling(it) },
                                    onTriggerTurboBoost = { viewModel.triggerTurboBoost() },
                                    onToggleFloatingHud = {
                                        ensureNotificationPermissionIfNeeded()
                                        viewModel.toggleFloatingHud {
                                            overlayPermLauncher.launch(viewModel.buildOverlayPermissionIntent())
                                        }
                                    }
                                )

                                1 -> PrecisionGfxScreen(
                                    profile = profile,
                                    onChangeSensX = { viewModel.setSensitivityX(it) },
                                    onChangeSensY = { viewModel.setSensitivityY(it) },
                                    onSelectCurve = { viewModel.setTouchCurve(it) },
                                    onToggleTouchSampling = { viewModel.setTouchSamplingBoost(it) },
                                    onApplyTouchPreset = { x, y, curve, label ->
                                        viewModel.applyTouchPreset(x, y, curve, label)
                                    },
                                    onToggleGfxBlur = { viewModel.setGfxBlurEnabled(it) },
                                    onChangeBlurIntensity = { viewModel.setGfxBlurIntensity(it) },
                                    onSelectRenderScale = { viewModel.setRenderScale(it) },
                                    onToggleTextureLod = { viewModel.setTextureLodBalanced(it) }
                                )

                                else -> RecorderVaultScreen(
                                    telemetry = telemetry,
                                    profile = profile,
                                    recorderState = recorderState,
                                    installedGames = installedGames,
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
                                    onStartRecordingClick = { launchScreenRecordingFlow() },
                                    onStopRecordingClick = { viewModel.stopMediaProjectionRecording() },
                                    onTogglePinGame = { viewModel.toggleGamePin(it) },
                                    onLaunchGame = { pkg, name ->
                                        ensureNotificationPermissionIfNeeded()
                                        viewModel.launchGameWithOptimization(pkg, name)
                                    }
                                )
                            }

                            // Floating Action Status Banner
                            androidx.compose.animation.AnimatedVisibility(
                                visible = actionBanner != null,
                                enter = slideInVertically { -it } + fadeIn(),
                                exit = slideOutVertically { -it } + fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                val shape = chamferedShape(topLeftCut = 10.dp, bottomRightCut = 10.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shape)
                                        .background(TacticalGunmetal.copy(alpha = 0.96f))
                                        .border(1.dp, CyberCyan, shape)
                                        .clickable { viewModel.clearBanner() }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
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
            }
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
            .background(TacticalGunmetal.copy(alpha = 0.94f))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NashCrestIcon(tint = CyberCyan, accent = ThermalAmber, size = 28.dp)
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
            if (isRecording) {
                TacticalBadge(text = "REC", color = CrimsonOverdrive)
            } else {
                TacticalBadge(
                    text = "$fps FPS | ${String.format(Locale.US, "%.1f", tempC)}°C",
                    color = if (tempC >= 41f) ThermalAmber else EmeraldSync
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp))
                    .background(ElevatedCarbon)
                    .border(
                        1.dp,
                        if (soundEnabled) CyberCyan.copy(alpha = 0.5f) else TacticalGridLine,
                        chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp)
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
        Triple(0, stringResource(id = R.string.tab_dashboard), "tab_dashboard"),
        Triple(1, stringResource(id = R.string.tab_precision), "tab_precision"),
        Triple(2, stringResource(id = R.string.tab_recorder), "tab_recorder")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TacticalGunmetal.copy(alpha = 0.96f))
            .border(width = 1.dp, color = TacticalGridLine)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { (index, label, tag) ->
            val selected = activeTab == index
            val accent = when {
                index == 2 && isRecording -> CrimsonOverdrive
                selected -> CyberCyan
                else -> SlateText
            }
            val shape = chamferedShape(topLeftCut = 10.dp, bottomRightCut = 10.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(shape)
                    .background(if (selected) accent.copy(alpha = 0.16f) else ElevatedCarbon.copy(alpha = 0.65f))
                    .border(
                        1.dp,
                        if (selected) accent else TacticalGridLine,
                        shape
                    )
                    .clickable { onSelectTab(index) }
                    .testTag(tag)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                when (index) {
                    0 -> FpsGaugeIcon(tint = accent, size = 18.dp)
                    1 -> CrosshairXYIcon(tint = accent, size = 18.dp)
                    else -> ZeroLagCamIcon(
                        tint = accent,
                        recDotColor = if (isRecording) CrimsonOverdrive else ThermalAmber,
                        size = 18.dp
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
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
