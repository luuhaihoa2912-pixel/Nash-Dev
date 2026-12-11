package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CrosshairColorPreset
import com.example.model.CrosshairStyle
import com.example.model.TouchCurveType
import com.example.model.TuningProfile
import com.example.ui.components.ChamferedTacticalCard
import com.example.ui.components.ChipCutShape
import com.example.ui.components.CrosshairXYIcon
import com.example.ui.components.GfxBlurLensIcon
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.TacticalActionButton
import com.example.ui.components.TacticalBadge
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DeepArmor
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateText
import com.example.ui.theme.TacticalGridLine
import com.example.ui.theme.ThermalAmber
import java.util.Locale

@Composable
fun AimControlScreen(
    profile: TuningProfile,
    onToggleCrosshair: (Boolean) -> Unit,
    onSelectCrosshairStyle: (CrosshairStyle) -> Unit,
    onSelectCrosshairColor: (CrosshairColorPreset) -> Unit,
    onChangeCrosshairSize: (Int) -> Unit,
    onChangeSensX: (Float) -> Unit,
    onChangeSensY: (Float) -> Unit,
    onSelectCurve: (TouchCurveType) -> Unit,
    onToggleTouchSampling: (Boolean) -> Unit,
    onApplyTouchPreset: (Float, Float, TouchCurveType, String) -> Unit,
    onSelectRenderScale: (Float) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. VIP Crosshair Overlay Card
        item(key = "crosshair") {
            val chColor = Color(profile.crosshairColor.argb)
            ChamferedTacticalCard(accentColor = chColor) {
                Column {
                    SectionHeaderRow(
                        title = "Tâm Ảo VIP",
                        accentColor = chColor,
                        icon = { CrosshairXYIcon(tint = chColor, size = 18.dp) },
                        trailing = {
                            Switch(
                                checked = profile.crosshairEnabled,
                                onCheckedChange = onToggleCrosshair,
                                modifier = Modifier.testTag("crosshair_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = chColor
                                )
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Compact Live Preview Box
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(ChipCutShape)
                                .background(ObsidianVoid)
                                .border(1.dp, chColor.copy(alpha = 0.45f), ChipCutShape),
                            contentAlignment = Alignment.Center
                        ) {
                            CrosshairPreviewCanvas(
                                style = profile.crosshairStyle,
                                color = chColor,
                                sizeDp = profile.crosshairSizeDp
                            )
                        }

                        // Color & Size Controls
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CrosshairColorPreset.entries.forEach { preset ->
                                    val c = Color(preset.argb)
                                    val selected = profile.crosshairColor == preset
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) Color.White else TacticalGridLine,
                                                shape = CircleShape
                                            )
                                            .clickable { onSelectCrosshairColor(preset) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(14, 18, 24, 30).forEach { sz ->
                                    val selected = profile.crosshairSizeDp == sz
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 36.dp)
                                            .clip(ChipCutShape)
                                            .background(if (selected) chColor.copy(alpha = 0.2f) else ElevatedCarbon)
                                            .border(
                                                1.dp,
                                                if (selected) chColor else TacticalGridLine,
                                                ChipCutShape
                                            )
                                            .clickable { onChangeCrosshairSize(sz) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${sz}dp",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) chColor else SlateText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Style Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CrosshairStyle.entries.forEach { st ->
                            val selected = profile.crosshairStyle == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(ChipCutShape)
                                    .background(if (selected) chColor.copy(alpha = 0.18f) else ElevatedCarbon)
                                    .border(1.dp, if (selected) chColor else TacticalGridLine, ChipCutShape)
                                    .clickable { onSelectCrosshairStyle(st) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = st.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) chColor else SlateText
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Free Fire X/Y Sensitivity Card
        item(key = "sensitivity") {
            ChamferedTacticalCard(accentColor = CyberCyan) {
                Column {
                    SectionHeaderRow(
                        title = "Độ Nhạy Free Fire",
                        accentColor = CyberCyan,
                        icon = { CrosshairXYIcon(tint = CyberCyan, size = 18.dp) },
                        trailing = {
                            TacticalBadge(
                                text = "X ${String.format(Locale.US, "%.2f", profile.sensitivityX)} | Y ${
                                    String.format(Locale.US, "%.2f", profile.sensitivityY)
                                }",
                                color = CyberCyan
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TacticalActionButton(
                            label = "KÉO TÂM FF",
                            accentColor = ThermalAmber,
                            testTagName = "preset_ff_headshot",
                            onClick = { onApplyTouchPreset(1.45f, 1.85f, TouchCurveType.EXPONENTIAL, "Kéo Tâm FF") },
                            modifier = Modifier.weight(1f)
                        )
                        TacticalActionButton(
                            label = "CÂN BẰNG",
                            accentColor = CyberCyan,
                            testTagName = "preset_balanced",
                            onClick = { onApplyTouchPreset(1.25f, 1.25f, TouchCurveType.LINEAR, "Cân Bằng") },
                            modifier = Modifier.weight(1f)
                        )
                        TacticalActionButton(
                            label = "AWM",
                            accentColor = EmeraldSync,
                            testTagName = "preset_awm",
                            onClick = { onApplyTouchPreset(0.95f, 0.90f, TouchCurveType.SNIPER, "AWM Sniper") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Nhạy X (Ngắm ngang)", style = MaterialTheme.typography.bodyMedium, color = SlateText)
                        Text(
                            "${String.format(Locale.US, "%.2f", profile.sensitivityX)}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberCyan
                        )
                    }
                    Slider(
                        value = profile.sensitivityX,
                        onValueChange = onChangeSensX,
                        valueRange = 0.50f..2.50f,
                        modifier = Modifier.testTag("slider_sens_x"),
                        colors = SliderDefaults.colors(
                            thumbColor = CyberCyan,
                            activeTrackColor = CyberCyan,
                            inactiveTrackColor = TacticalGridLine
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Nhạy Y (Kéo đầu dọc)", style = MaterialTheme.typography.bodyMedium, color = SlateText)
                        Text(
                            "${String.format(Locale.US, "%.2f", profile.sensitivityY)}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = ThermalAmber
                        )
                    }
                    Slider(
                        value = profile.sensitivityY,
                        onValueChange = onChangeSensY,
                        valueRange = 0.50f..2.50f,
                        modifier = Modifier.testTag("slider_sens_y"),
                        colors = SliderDefaults.colors(
                            thumbColor = ThermalAmber,
                            activeTrackColor = ThermalAmber,
                            inactiveTrackColor = TacticalGridLine
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TouchCurveType.entries.forEach { curve ->
                            val selected = profile.touchCurveType == curve
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(ChipCutShape)
                                    .background(if (selected) CyberCyan.copy(alpha = 0.16f) else ElevatedCarbon)
                                    .border(1.dp, if (selected) CyberCyan else TacticalGridLine, ChipCutShape)
                                    .clickable { onSelectCurve(curve) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = curve.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) CyberCyan else SlateText
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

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
                            text = "Tăng tốc độ quét cảm ứng",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = profile.touchSamplingBoost,
                            onCheckedChange = onToggleTouchSampling,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = CyberCyan
                            )
                        )
                    }
                }
            }
        }

        // 3. Free Fire Resolution Scale (Shizuku cmd game set)
        item(key = "render_scale") {
            ChamferedTacticalCard(accentColor = ElectricViolet) {
                Column {
                    SectionHeaderRow(
                        title = "Độ Phân Giải Game (Scale)",
                        accentColor = ElectricViolet,
                        icon = { GfxBlurLensIcon(tint = ElectricViolet, size = 18.dp) },
                        trailing = {
                            TacticalBadge(
                                text = "${(profile.renderScale * 100).toInt()}%",
                                color = ElectricViolet
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val scales = listOf(0.75f to "75% MAX FPS", 0.85f to "85% MƯỢT", 1.0f to "100% NÉT")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        scales.forEach { (scaleVal, label) ->
                            val selected = kotlin.math.abs(profile.renderScale - scaleVal) < 0.02f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 46.dp)
                                    .clip(ChipCutShape)
                                    .background(if (selected) ElectricViolet.copy(alpha = 0.22f) else ElevatedCarbon)
                                    .border(1.dp, if (selected) ElectricViolet else TacticalGridLine, ChipCutShape)
                                    .clickable { onSelectRenderScale(scaleVal) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else SlateText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CrosshairPreviewCanvas(
    style: CrosshairStyle,
    color: Color,
    sizeDp: Int
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = (sizeDp * 0.65f).dp.toPx().coerceAtMost(size.minDimension * 0.42f)
        val stroke = 2.dp.toPx()

        when (style) {
            CrosshairStyle.DOT -> {
                drawCircle(color, radius = (r * 0.28f).coerceIn(3.dp.toPx(), 8.dp.toPx()), center = Offset(cx, cy))
            }
            CrosshairStyle.CROSS -> {
                val gap = r * 0.28f
                drawLine(color, Offset(cx - r, cy), Offset(cx - gap, cy), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx + gap, cy), Offset(cx + r, cy), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx, cy - r), Offset(cx, cy - gap), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx, cy + gap), Offset(cx, cy + r), stroke, StrokeCap.Round)
                drawCircle(color, radius = 1.8.dp.toPx(), center = Offset(cx, cy))
            }
            CrosshairStyle.CIRCLE -> {
                drawCircle(color, radius = r * 0.72f, center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                drawCircle(color, radius = 2.dp.toPx(), center = Offset(cx, cy))
            }
            CrosshairStyle.T_AIM -> {
                val gap = r * 0.25f
                drawLine(color, Offset(cx - r, cy), Offset(cx - gap, cy), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx + gap, cy), Offset(cx + r, cy), stroke, StrokeCap.Round)
                drawLine(color, Offset(cx, cy + gap), Offset(cx, cy + r), stroke, StrokeCap.Round)
                drawCircle(color, radius = 2.dp.toPx(), center = Offset(cx, cy))
            }
        }
    }
}
