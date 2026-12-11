package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ShizukuAuthStatus
import com.example.model.ShizukuState
import com.example.model.TuningProfile
import com.example.ui.components.ButtonCutShape
import com.example.ui.components.ChipCutShape
import com.example.ui.components.NashCrestIcon
import com.example.ui.components.TacticalBadge
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateText
import com.example.ui.theme.TacticalGunmetal
import com.example.ui.theme.ThermalAmber
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun GameLaunchIntroOverlay(
    profile: TuningProfile,
    shizukuState: ShizukuState,
    onIntroComplete: () -> Unit,
    onCancel: () -> Unit
) {
    val progress = remember { Animatable(0f) }
    val crestScale = remember { Animatable(0.84f) }

    LaunchedEffect(Unit) {
        crestScale.animateTo(
            targetValue = 1.0f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )
    }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1550, easing = FastOutSlowInEasing)
        )
        onIntroComplete()
    }

    val stageLabel = when {
        progress.value < 0.35f -> "ĐANG NẠP NEBULA XY ${String.format(Locale.US, "%.2f", profile.sensitivityY)}x..."
        progress.value < 0.72f -> "KÍCH HOẠT GFX BLUR ${(profile.gfxBlurLevel * 100).roundToInt()}% & VIP OVERLAY..."
        else -> "SẴN SÀNG VÀO ${profile.selectedEdition.displayName.uppercase()}!"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid.copy(alpha = 0.96f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_nash_hero_banner_1796975827606),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.18f)
        )

        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .padding(horizontal = 24.dp)
                .clip(ButtonCutShape)
                .background(TacticalGunmetal.copy(alpha = 0.92f))
                .border(1.5.dp, CyberCyan, ButtonCutShape)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .scale(crestScale.value)
                    .size(72.dp)
                    .clip(ChipCutShape)
                    .background(ObsidianVoid)
                    .border(1.5.dp, CyberCyan, ChipCutShape),
                contentAlignment = Alignment.Center
            ) {
                NashCrestIcon(tint = CyberCyan, accent = ThermalAmber, size = 44.dp)
            }

            Spacer(modifier = Modifier.height(14.dp))

            TacticalBadge(
                text = "NASH DEV • ${profile.selectedEdition.shortCode} TURBO",
                color = EmeraldSync
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = profile.selectedEdition.displayName.uppercase(),
                style = MaterialTheme.typography.headlineSmall,
                color = CyberCyan
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IntroSpecPill(
                    label = "XY SENS",
                    value = "${String.format(Locale.US, "%.1f", profile.sensitivityX)}/${
                        String.format(Locale.US, "%.1f", profile.sensitivityY)
                    }",
                    modifier = Modifier.weight(1f)
                )
                IntroSpecPill(
                    label = "GFX BLUR",
                    value = "${(profile.gfxBlurLevel * 100).roundToInt()}%",
                    modifier = Modifier.weight(1f)
                )
                IntroSpecPill(
                    label = "SHIZUKU",
                    value = if (shizukuState.status == ShizukuAuthStatus.AUTHORIZED) "ON" else "HUD",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp),
                color = CyberCyan,
                trackColor = ObsidianVoid
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stageLabel,
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldSync
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ChipCutShape)
                        .background(ObsidianVoid)
                        .border(1.dp, SlateText.copy(alpha = 0.45f), ChipCutShape)
                        .clickable(onClick = onCancel)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("HUỶ", style = MaterialTheme.typography.labelMedium, color = SlateText)
                }
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .clip(ChipCutShape)
                        .background(CyberCyan.copy(alpha = 0.22f))
                        .border(1.2.dp, CyberCyan, ChipCutShape)
                        .clickable(onClick = onIntroComplete)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("VÀO NGAY", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                }
            }
        }
    }
}

@Composable
private fun IntroSpecPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(ChipCutShape)
            .background(ObsidianVoid.copy(alpha = 0.85f))
            .border(1.dp, CyberCyan.copy(alpha = 0.3f), ChipCutShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SlateText)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = CyberCyan)
    }
}
