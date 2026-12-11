package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BoostReport
import com.example.model.FreeFireEdition
import com.example.model.FreeFireInstallState
import com.example.model.RefreshRateMode
import com.example.model.ShizukuAuthStatus
import com.example.model.ShizukuState
import com.example.model.TelemetrySnapshot
import com.example.model.ThermalStatusLevel
import com.example.model.TuningProfile
import com.example.ui.components.ChamferedTacticalCard
import com.example.ui.components.ChipCutShape
import com.example.ui.components.FloatingOverlayIcon
import com.example.ui.components.FpsGaugeIcon
import com.example.ui.components.GameVaultIcon
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.ShizukuNodeIcon
import com.example.ui.components.TacticalActionButton
import com.example.ui.components.TacticalBadge
import com.example.ui.components.TacticalMetricTile
import com.example.ui.components.TurboTurbineIcon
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
fun GameSpaceScreen(
    telemetry: TelemetrySnapshot,
    shizukuState: ShizukuState,
    profile: TuningProfile,
    editions: List<FreeFireInstallState>,
    isBoosting: Boolean,
    lastBoostReport: BoostReport?,
    floatingHudRunning: Boolean,
    onSelectEdition: (FreeFireEdition) -> Unit,
    onLaunchFreeFire: () -> Unit,
    onToggleFloatingHud: () -> Unit,
    onSelectRefreshMode: (RefreshRateMode) -> Unit,
    onToggleSmartAntiLag: (Boolean) -> Unit,
    onChangeThermalCeiling: (Float) -> Unit,
    onToggleDnd: () -> Unit,
    onShizukuPrimaryAction: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onTriggerTurboBoost: () -> Unit
) {
    val thermalAccent = when (telemetry.thermalStatus) {
        ThermalStatusLevel.NOMINAL -> CyberCyan
        ThermalStatusLevel.WARM -> ThermalAmber
        ThermalStatusLevel.THROTTLED -> CrimsonOverdrive
    }
    val shizukuAccent = when (shizukuState.status) {
        ShizukuAuthStatus.AUTHORIZED -> EmeraldSync
        ShizukuAuthStatus.PERMISSION_REQUIRED, ShizukuAuthStatus.BINDING -> ThermalAmber
        else -> CrimsonOverdrive
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Free Fire Game Space Hero Card
        item(key = "hero") {
            ChamferedTacticalCard(accentColor = thermalAccent, contentPadding = 0.dp) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nash_hero_banner_1796975827606),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.14f)
                    )
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = telemetry.deviceModel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TacticalBadge(
                                text = "${telemetry.brandType.label.uppercase()} • ${telemetry.batteryPercent}%",
                                color = thermalAccent
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Free Fire / Free Fire MAX Edition Switcher
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            editions.forEach { state ->
                                val selected = profile.selectedEdition == state.edition
                                val accent = if (selected) CyberCyan else SlateText
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(ChipCutShape)
                                        .background(if (selected) CyberCyan.copy(alpha = 0.16f) else ElevatedCarbon)
                                        .border(
                                            1.dp,
                                            if (selected) CyberCyan else TacticalGridLine,
                                            ChipCutShape
                                        )
                                        .clickable { onSelectEdition(state.edition) }
                                        .testTag("edition_${state.edition.name.lowercase()}")
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = state.edition.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) CyberCyan else MaterialTheme.colorScheme.onSurface
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (state.isInstalled) EmeraldSync else TacticalGridLine)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Live 4-Metric Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TacticalMetricTile(
                                label = "FPS",
                                value = "${telemetry.currentFps}",
                                unit = "",
                                accentColor = if (telemetry.currentFps >= 55) EmeraldSync else ThermalAmber,
                                modifier = Modifier.weight(1f)
                            )
                            TacticalMetricTile(
                                label = "NHIỆT",
                                value = String.format(Locale.US, "%.0f°", telemetry.temperatureCelsius),
                                unit = telemetry.thermalStatus.label,
                                accentColor = thermalAccent,
                                modifier = Modifier.weight(1f)
                            )
                            TacticalMetricTile(
                                label = "MÀN",
                                value = "${telemetry.activeRefreshRateHz.roundToInt()}",
                                unit = "Hz",
                                accentColor = CyberCyan,
                                modifier = Modifier.weight(1f)
                            )
                            TacticalMetricTile(
                                label = "PING",
                                value = if (telemetry.pingMs >= 0) "${telemetry.pingMs}" else "--",
                                unit = "ms",
                                accentColor = if (telemetry.pingMs in 1..60) EmeraldSync else ThermalAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Primary Launch + VIP Overlay Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TacticalActionButton(
                                label = "VÀO ${profile.selectedEdition.shortCode}",
                                accentColor = EmeraldSync,
                                testTagName = "launch_freefire_button",
                                filled = true,
                                icon = { GameVaultIcon(tint = EmeraldSync, size = 18.dp) },
                                onClick = onLaunchFreeFire,
                                modifier = Modifier.weight(1.25f)
                            )
                            TacticalActionButton(
                                label = if (floatingHudRunning) "TẮT OVERLAY" else "OVERLAY VIP",
                                accentColor = if (floatingHudRunning) CrimsonOverdrive else CyberCyan,
                                testTagName = "floating_hud_toggle_button",
                                filled = floatingHudRunning,
                                icon = {
                                    FloatingOverlayIcon(
                                        tint = if (floatingHudRunning) CrimsonOverdrive else CyberCyan,
                                        size = 18.dp
                                    )
                                },
                                onClick = onToggleFloatingHud,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 2. Performance Mode & Quick Gaming Toggles
        item(key = "perf_mode") {
            ChamferedTacticalCard(accentColor = CyberCyan) {
                Column {
                    SectionHeaderRow(
                        title = "Chế Độ Hiệu Năng",
                        accentColor = CyberCyan,
                        icon = { FpsGaugeIcon(tint = CyberCyan, size = 18.dp) },
                        trailing = {
                            TacticalBadge(
                                text = "MAX ${telemetry.maxSupportedHz.roundToInt()}Hz",
                                color = CyberCyan
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RefreshRateMode.entries.forEach { mode ->
                            val selected = profile.targetHzMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(ChipCutShape)
                                    .background(if (selected) CyberCyan.copy(alpha = 0.18f) else ElevatedCarbon)
                                    .border(
                                        1.dp,
                                        if (selected) CyberCyan else TacticalGridLine,
                                        ChipCutShape
                                    )
                                    .clickable { onSelectRefreshMode(mode) }
                                    .testTag("hz_mode_${mode.name.lowercase()}")
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) CyberCyan else SlateText,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // DND Toggle
                    CompactSwitchRow(
                        label = "Chặn Thông Báo (DND)",
                        checked = profile.dndEnabled,
                        accent = ThermalAmber,
                        testTagName = "dnd_switch",
                        onCheckedChange = { onToggleDnd() }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Thermal Anti-Lag Guard
                    CompactSwitchRow(
                        label = "Chống Lag Nhiệt (${String.format(Locale.US, "%.1f", profile.thermalCeilingC)}°C)",
                        checked = profile.smartAntiLagEnabled,
                        accent = EmeraldSync,
                        testTagName = "smart_antilag_switch",
                        onCheckedChange = onToggleSmartAntiLag
                    )

                    AnimatedVisibility(visible = profile.smartAntiLagEnabled) {
                        Slider(
                            value = profile.thermalCeilingC,
                            onValueChange = onChangeThermalCeiling,
                            valueRange = 38.5f..45.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = EmeraldSync,
                                activeTrackColor = EmeraldSync,
                                inactiveTrackColor = TacticalGridLine
                            )
                        )
                    }
                }
            }
        }

        // 3. Shizuku IPC Card
        item(key = "shizuku") {
            ChamferedTacticalCard(accentColor = shizukuAccent) {
                Column {
                    SectionHeaderRow(
                        title = "Shizuku IPC",
                        accentColor = shizukuAccent,
                        icon = { ShizukuNodeIcon(tint = shizukuAccent, size = 18.dp) },
                        trailing = {
                            TacticalBadge(
                                text = shizukuState.status.badge,
                                color = shizukuAccent
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = shizukuState.lastCommandLog,
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateText,
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ChipCutShape)
                            .background(ObsidianVoid.copy(alpha = 0.75f))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val primaryLabel = when (shizukuState.status) {
                        ShizukuAuthStatus.NOT_INSTALLED -> "TẢI SHIZUKU"
                        ShizukuAuthStatus.SERVICE_STOPPED -> "MỞ SHIZUKU"
                        ShizukuAuthStatus.PERMISSION_REQUIRED -> "CẤP QUYỀN"
                        ShizukuAuthStatus.BINDING -> "ĐANG NỐI..."
                        ShizukuAuthStatus.AUTHORIZED -> "TEST IPC (v${shizukuState.versionCode})"
                        ShizukuAuthStatus.UNSUPPORTED_PRE_V11 -> "CẬP NHẬT"
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TacticalActionButton(
                            label = primaryLabel,
                            accentColor = shizukuAccent,
                            testTagName = "shizuku_auth_button",
                            filled = shizukuState.status != ShizukuAuthStatus.AUTHORIZED,
                            onClick = onShizukuPrimaryAction,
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

        // 4. Quick RAM & Wi-Fi Boost
        item(key = "boost") {
            val ramUsedRatio = (
                (telemetry.totalRamMb - telemetry.availableRamMb).toFloat() /
                    telemetry.totalRamMb.coerceAtLeast(1L).toFloat()
                ).coerceIn(0.05f, 0.98f)

            ChamferedTacticalCard(accentColor = ThermalAmber) {
                Column {
                    SectionHeaderRow(
                        title = "Turbo Boost",
                        accentColor = ThermalAmber,
                        icon = { TurboTurbineIcon(tint = ThermalAmber, size = 18.dp) },
                        trailing = {
                            TacticalBadge(
                                text = "${telemetry.availableRamMb}MB TRỐNG",
                                color = EmeraldSync
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { ramUsedRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = if (ramUsedRatio > 0.84f) CrimsonOverdrive else ThermalAmber,
                        trackColor = ObsidianVoid
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    TacticalActionButton(
                        label = if (isBoosting) "ĐANG TỐI ƯU..." else "BOOST RAM & WI-FI",
                        accentColor = ThermalAmber,
                        testTagName = "turbo_boost_button",
                        filled = true,
                        enabled = !isBoosting,
                        onClick = onTriggerTurboBoost,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AnimatedVisibility(visible = lastBoostReport != null) {
                        lastBoostReport?.let { r ->
                            Text(
                                text = "+${r.freedRamMb}MB RAM • ${r.targetHz}Hz • Wi-Fi ${
                                    if (r.wifiLowLatencyLocked) "Low-Latency" else "OK"
                                } • ${if (r.shizukuApplied) "Shizuku" else "Standard"} (${r.timestampText})",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSync,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSwitchRow(
    label: String,
    checked: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    testTagName: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ChipCutShape)
            .background(DeepArmor.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTagName),
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = accent
            )
        )
    }
}
