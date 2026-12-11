package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.SoundFxEngine
import com.example.model.TelemetrySnapshot
import com.example.ui.components.TacticalActionButton
import com.example.ui.components.TacticalBadge
import com.example.ui.components.chamferedShape
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateText
import com.example.ui.theme.TacticalGunmetal
import com.example.ui.theme.ThermalAmber
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun IntroBannerScreen(
    telemetry: TelemetrySnapshot,
    soundEnabled: Boolean,
    onContinue: () -> Unit
) {
    var progressTarget by remember { mutableFloatStateOf(0.08f) }
    var stageIndex by remember { mutableIntStateOf(0) }

    val progress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "bootProgress"
    )

    val crestScale by animateFloatAsState(
        targetValue = if (stageIndex >= 1) 1f else 0.78f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "crestScale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "radarScan")
    val scanRatio by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanY"
    )

    LaunchedEffect(Unit) {
        SoundFxEngine.playIntroSweep(soundEnabled)
        delay(220L)
        stageIndex = 1
        progressTarget = 0.35f
        delay(420L)
        stageIndex = 2
        progressTarget = 0.72f
        delay(450L)
        stageIndex = 3
        progressTarget = 1.0f
        delay(550L)
        onContinue()
    }

    val bootChecks = listOf(
        "CORE ENGINE: ${if (telemetry.nativeCppLoaded) "C++ JNI + KOTLIN" else "KOTLIN HARDWARE ENGINE"}",
        "DEVICE SYNC: ${telemetry.brandType.labelVi.uppercase()} (${telemetry.maxSupportedHz.roundToInt()}Hz)",
        "SHIZUKU IPC & THERMAL GUARD: READY",
        "NASH DEV COMMAND DECK: ONLINE"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Generated Cyber-Tactical Hero Backdrop
        Image(
            painter = painterResource(id = R.drawable.img_nash_hero_banner_1796975827606),
            contentDescription = "NASH DEV intro banner artwork",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.45f)
        )

        // Dark tactical vignette + animated radar scanline
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        ObsidianVoid.copy(alpha = 0.78f),
                        ObsidianVoid.copy(alpha = 0.55f),
                        ObsidianVoid.copy(alpha = 0.96f)
                    )
                )
            )
            val yPos = size.height * scanRatio
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, CyberCyan.copy(alpha = 0.55f), Color.Transparent)
                ),
                start = Offset(0f, yPos),
                end = Offset(size.width, yPos),
                strokeWidth = 2.5.dp.toPx()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TacticalBadge(text = "NASH DEV // v2.6", color = CyberCyan)
                TacticalBadge(
                    text = if (soundEnabled) "AUDIO ON" else "MUTED",
                    color = ThermalAmber
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .scale(crestScale)
                        .clip(chamferedShape(topLeftCut = 22.dp, bottomRightCut = 22.dp))
                        .background(TacticalGunmetal)
                        .border(
                            1.5.dp,
                            CyberCyan.copy(alpha = 0.7f),
                            chamferedShape(topLeftCut = 22.dp, bottomRightCut = 22.dp)
                        )
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_nash_crest_1796975826127),
                        contentDescription = "NASH DEV crest logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(chamferedShape(topLeftCut = 14.dp, bottomRightCut = 14.dp))
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "NASH DEV",
                    style = MaterialTheme.typography.displayLarge,
                    color = CyberCyan
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SMART GAME MODE • VIVO & SAMSUNG 60-90Hz",
                    style = MaterialTheme.typography.labelMedium,
                    color = ThermalAmber
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(chamferedShape(topLeftCut = 16.dp, bottomRightCut = 16.dp))
                    .background(TacticalGunmetal.copy(alpha = 0.92f))
                    .border(
                        1.dp,
                        CyberCyan.copy(alpha = 0.4f),
                        chamferedShape(topLeftCut = 16.dp, bottomRightCut = 16.dp)
                    )
                    .padding(16.dp)
            ) {
                Text(
                    text = bootChecks[stageIndex.coerceIn(0, bootChecks.lastIndex)],
                    style = MaterialTheme.typography.labelMedium,
                    color = if (stageIndex >= 3) EmeraldSync else CyberCyan
                )
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = CyberCyan,
                    trackColor = ObsidianVoid
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${(progress * 100).roundToInt()}% TELEMETRY SYNC",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateText
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TacticalActionButton(
                        label = "VÀO NGAY",
                        accentColor = CyberCyan,
                        testTagName = "intro_skip_button",
                        filled = true,
                        onClick = onContinue
                    )
                }
            }
        }
    }
}
