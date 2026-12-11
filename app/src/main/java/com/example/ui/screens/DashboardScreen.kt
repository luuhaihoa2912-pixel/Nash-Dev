package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BoostReport
import com.example.model.RefreshRateMode
import com.example.model.ShizukuAuthStatus
import com.example.model.ShizukuState
import com.example.model.TelemetrySnapshot
import com.example.model.ThermalStatusLevel
import com.example.model.TuningProfile
import com.example.ui.components.ChamferedTacticalCard
import com.example.ui.components.FloatingOverlayIcon
import com.example.ui.components.FpsGaugeIcon
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.ShizukuNodeIcon
import com.example.ui.components.TacticalActionButton
import com.example.ui.components.TacticalBadge
import com.example.ui.components.TacticalMetricTile
import com.example.ui.components.ThermalCoreIcon
import com.example.ui.components.TurboTurbineIcon
import com.example.ui.components.chamferedShape
import com.example.ui.theme.CrimsonOverdrive
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DeepArmor
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateText
import com.example.ui.theme.TacticalGridLine
import com.example.ui.theme.ThermalAmber
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    telemetry: TelemetrySnapshot,
    shizukuState: ShizukuState,
    profile: TuningProfile,
    isBoosting: Boolean,
    lastBoostReport: BoostReport?,
    floatingHudRunning: Boolean,
    onRequestShizukuAuth: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onSelectRefreshMode: (RefreshRateMode) -> Unit,
    onToggleSmartAntiLag: (Boolean) -> Unit,
    onChangeThermalCeiling: (Float) -> Unit,
    onTriggerTurboBoost: () -> Unit,
    onToggleFloatingHud: () -> Unit
) {
    val thermalAccent = when (telemetry.thermalStatus) {
        ThermalStatusLevel.NOMINAL -> CyberCyan
        ThermalStatusLevel.WARM -> ThermalAmber
        ThermalStatusLevel.THROTTLED -> CrimsonOverdrive
    }

    val shizukuAccent = when (shizukuState.status) {
        ShizukuAuthStatus.AUTHORIZED -> EmeraldSync
        ShizukuAuthStatus.PERMISSION_REQUIRED -> ThermalAmber
        else -> CrimsonOverdrive
    }

    val infiniteTransition = rememberInfiniteTransition(label = "turbineSpin")
    val turbineRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isBoosting) 420 else 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "turbineAngle"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Device Telemetry & Real-time FPS Card
        item {
            ChamferedTacticalCard(accentColor = thermalAccent, contentPadding = 0.dp) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nash_hero_banner_1796975827606),
                        contentDescription = "NASH DEV Tactical Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.22f)
                    )
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = telemetry.deviceModel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${telemetry.brandType.engineName} • ${
                                        if (telemetry.nativeCppLoaded) "C++ JNI Active" else "Kotlin HW Engine"
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberCyan
                                )
                            }
                            TacticalBadge(
                                text = telemetry.brandType.labelVi.uppercase(),
                                color = thermalAccent
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TacticalMetricTile(
                                label = "REALTIME FPS",
                                value = "${telemetry.currentFps}",
                                unit = "1%L:${telemetry.onePercentLowFps}",
                                accentColor = if (telemetry.currentFps >= 55) EmeraldSync else ThermalAmber,
                                modifier = Modifier.weight(1f)
                            )
                            TacticalMetricTile(
                                label = "THERMAL",
                                value = String.format(Locale.US, "%.1f", telemetry.temperatureCelsius),
                                unit = "°C",
                                accentColor = thermalAccent,
                                modifier = Modifier.weight(1f)
                            )
                            TacticalMetricTile(
                                label = "DISPLAY",
                                value = "${telemetry.activeRefreshRateHz.roundToInt()}",
                                unit = "Hz",
                                accentColor = CyberCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Real-time FPS Waveform Graph
                        FpsWaveformCanvas(
                            fpsHistory = telemetry.fpsHistory,
                            maxHz = telemetry.maxSupportedHz.roundToInt().coerceIn(60, 120),
                            accentColor = CyberCyan,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Frame Time: ${String.format(Locale.US, "%.1f", telemetry.frameTimeMs)} ms • Jitter: ${telemetry.jitterMs} ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateText
                            )
                            Text(
                                text = telemetry.thermalStatus.labelVi,
                                style = MaterialTheme.typography.labelSmall,
                                color = thermalAccent
                            )
                        }
                    }
                }
            }
        }

        // 2. Shizuku Provider & Authorization Card
        item {
            ChamferedTacticalCard(accentColor = shizukuAccent) {
                Column {
                    SectionHeaderRow(
                        title = "Shizuku Provider & IPC",
                        subtitle = shizukuState.status.titleVi,
                        accentColor = shizukuAccent,
                        icon = { ShizukuNodeIcon(tint = shizukuAccent) },
                        trailing = {
                            TacticalBadge(
                                text = shizukuState.status.badgeText,
                                color = shizukuAccent
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = shizukuState.lastCommandLog,
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(chamferedShape(topLeftCut = 6.dp, bottomRightCut = 6.dp))
                            .background(ObsidianVoid.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TacticalActionButton(
                            label = if (shizukuState.status == ShizukuAuthStatus.AUTHORIZED) {
                                "ĐÃ ỦY QUYỀN (v${shizukuState.versionCode})"
                            } else {
                                "XIN QUYỀN SHIZUKU"
                            },
                            accentColor = shizukuAccent,
                            testTagName = "shizuku_auth_button",
                            filled = shizukuState.status != ShizukuAuthStatus.AUTHORIZED,
                            onClick = onRequestShizukuAuth,
                            modifier = Modifier.weight(1f)
                        )
                        TacticalActionButton(
                            label = "KIỂM TRA",
                            accentColor = CyberCyan,
                            testTagName = "shizuku_refresh_button",
                            onClick = onRefreshShizuku
                        )
                    }
                }
            }
        }

        // 3. Vivo & Samsung 60-90Hz Smart Optimizer + Thermal Guard Card
        item {
            ChamferedTacticalCard(accentColor = CyberCyan) {
                Column {
                    SectionHeaderRow(
                        title = "Vivo & Samsung 60-90Hz Sync",
                        subtitle = "Tối ưu tần số quét thông minh, chống lag ngược",
                        accentColor = CyberCyan,
                        icon = { FpsGaugeIcon(tint = CyberCyan) },
                        trailing = {
                            TacticalBadge(
                                text = "MAX ${telemetry.maxSupportedHz.roundToInt()}Hz",
                                color = CyberCyan
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RefreshRateMode.entries.forEach { mode ->
                            val selected = profile.targetHzMode == mode
                            val shape = chamferedShape(topLeftCut = 10.dp, bottomRightCut = 10.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clip(shape)
                                    .background(if (selected) CyberCyan.copy(alpha = 0.16f) else ElevatedCarbon)
                                    .border(
                                        1.dp,
                                        if (selected) CyberCyan else TacticalGridLine,
                                        shape
                                    )
                                    .clickable { onSelectRefreshMode(mode) }
                                    .testTag("hz_mode_${mode.name.lowercase()}")
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) CyberCyan else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = mode.subtitleVi,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SlateText
                                    )
                                }
                                if (selected) {
                                    TacticalBadge(text = "ACTIVE", color = CyberCyan)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Smart Anti-Lag Thermal Guard
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp))
                            .background(DeepArmor.copy(alpha = 0.7f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            ThermalCoreIcon(tint = ThermalAmber, size = 20.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Smart Anti-Lag Guard",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tự hạ tải nhẹ trước khi quá nhiệt gây tụt FPS",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SlateText
                                )
                            }
                        }
                        Switch(
                            checked = profile.smartAntiLagEnabled,
                            onCheckedChange = onToggleSmartAntiLag,
                            modifier = Modifier.testTag("smart_antilag_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = ThermalAmber
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Ngưỡng trần nhiệt bảo vệ (Thermal Ceiling)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateText
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.1f", profile.thermalCeilingC)}°C",
                            style = MaterialTheme.typography.labelMedium,
                            color = ThermalAmber
                        )
                    }
                    Slider(
                        value = profile.thermalCeilingC,
                        onValueChange = onChangeThermalCeiling,
                        valueRange = 38.5f..45.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = ThermalAmber,
                            activeTrackColor = ThermalAmber,
                            inactiveTrackColor = TacticalGridLine
                        )
                    )
                }
            }
        }

        // 4. Advanced Turbo Boost Turbine Card
        item {
            val ramUsedRatio = (
                (telemetry.totalRamMb - telemetry.availableRamMb).toFloat() /
                    telemetry.totalRamMb.coerceAtLeast(1L).toFloat()
                ).coerceIn(0.05f, 0.98f)

            ChamferedTacticalCard(accentColor = ThermalAmber) {
                Column {
                    SectionHeaderRow(
                        title = "Turbo Boost Nâng Cao",
                        subtitle = "Giải phóng RAM nền, khóa Wi-Fi độ trễ thấp, cân bằng SoC",
                        accentColor = ThermalAmber,
                        icon = {
                            TurboTurbineIcon(
                                tint = ThermalAmber,
                                rotationDeg = turbineRotation
                            )
                        },
                        trailing = {
                            TacticalBadge(
                                text = "${telemetry.availableRamMb}MB FREE",
                                color = EmeraldSync
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Áp lực bộ nhớ RAM",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateText
                        )
                        Text(
                            text = "${telemetry.totalRamMb - telemetry.availableRamMb} / ${telemetry.totalRamMb} MB",
                            style = MaterialTheme.typography.labelSmall,
                            color = ThermalAmber
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { ramUsedRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp),
                        color = if (ramUsedRatio > 0.82f) CrimsonOverdrive else ThermalAmber,
                        trackColor = ObsidianVoid
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    TacticalActionButton(
                        label = if (isBoosting) "ĐANG TỐI ƯU TURBO ENGINE..." else "KÍCH HOẠT TURBO BOOST",
                        accentColor = ThermalAmber,
                        testTagName = "turbo_boost_button",
                        filled = true,
                        enabled = !isBoosting,
                        icon = {
                            TurboTurbineIcon(
                                tint = ThermalAmber,
                                rotationDeg = turbineRotation,
                                size = 20.dp
                            )
                        },
                        onClick = onTriggerTurboBoost,
                        modifier = Modifier.fillMaxWidth()
                    )

                    AnimatedVisibility(visible = lastBoostReport != null) {
                        lastBoostReport?.let { report ->
                            Column(
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .fillMaxWidth()
                                    .clip(chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp))
                                    .background(ObsidianVoid.copy(alpha = 0.78f))
                                    .border(
                                        1.dp,
                                        EmeraldSync.copy(alpha = 0.45f),
                                        chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp)
                                    )
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "BOOST REPORT • ${report.timestampText}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldSync
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "+${report.freedRamMb}MB RAM giải phóng • Wi-Fi Low Latency: ${
                                        if (report.wifiLowLatencyLocked) "ON" else "STD"
                                    } • Shizuku: ${if (report.shizukuApplied) "APPLIED" else "USER-SPACE"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = report.thermalGuardNote,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SlateText
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Floating HUD Overlay Card
        item {
            val hudColor = if (floatingHudRunning) EmeraldSync else CyberCyan
            ChamferedTacticalCard(accentColor = hudColor) {
                Column {
                    SectionHeaderRow(
                        title = "Floating HUD Trong Game",
                        subtitle = "Hiển thị FPS, Nhiệt độ, Hz và nút Boost nổi trên game",
                        accentColor = hudColor,
                        icon = { FloatingOverlayIcon(tint = hudColor) },
                        trailing = {
                            TacticalBadge(
                                text = if (floatingHudRunning) "RUNNING" else "STANDBY",
                                color = hudColor
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TacticalActionButton(
                        label = if (floatingHudRunning) "TẮT FLOATING HUD" else "BẬT FLOATING HUD OVERLAY",
                        accentColor = hudColor,
                        testTagName = "floating_hud_toggle_button",
                        filled = floatingHudRunning,
                        icon = { FloatingOverlayIcon(tint = hudColor, size = 18.dp) },
                        onClick = onToggleFloatingHud,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun FpsWaveformCanvas(
    fpsHistory: List<Int>,
    maxHz: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val shape = chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(ObsidianVoid.copy(alpha = 0.85f))
            .border(1.dp, TacticalGridLine, shape)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (fpsHistory.size < 2) return@Canvas
            val w = size.width
            val h = size.height
            val stepX = w / (fpsHistory.size - 1).coerceAtLeast(1)
            val ceiling = maxHz.toFloat().coerceAtLeast(60f)

            // Reference 60 FPS dashed baseline
            val baselineY = h - ((60f / ceiling).coerceIn(0f, 1f) * h)
            drawLine(
                color = ThermalAmber.copy(alpha = 0.38f),
                start = Offset(0f, baselineY),
                end = Offset(w, baselineY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )

            val linePath = Path()
            val fillPath = Path()
            fpsHistory.forEachIndexed { idx, fps ->
                val x = idx * stepX
                val ratio = (fps.toFloat() / ceiling).coerceIn(0.05f, 1f)
                val y = h - ratio * (h * 0.88f) - h * 0.06f
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (idx == fpsHistory.lastIndex) {
                    fillPath.lineTo(x, h)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.32f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}
