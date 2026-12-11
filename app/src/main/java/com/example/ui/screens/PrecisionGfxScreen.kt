package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.NashNativeEngine
import com.example.model.TouchCurveType
import com.example.model.TuningProfile
import com.example.ui.components.ChamferedTacticalCard
import com.example.ui.components.CrosshairXYIcon
import com.example.ui.components.GfxBlurLensIcon
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.TacticalActionButton
import com.example.ui.components.TacticalBadge
import com.example.ui.components.chamferedShape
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
fun PrecisionGfxScreen(
    profile: TuningProfile,
    onChangeSensX: (Float) -> Unit,
    onChangeSensY: (Float) -> Unit,
    onSelectCurve: (TouchCurveType) -> Unit,
    onToggleTouchSampling: (Boolean) -> Unit,
    onApplyTouchPreset: (Float, Float, TouchCurveType, String) -> Unit,
    onToggleGfxBlur: (Boolean) -> Unit,
    onChangeBlurIntensity: (Float) -> Unit,
    onSelectRenderScale: (Float) -> Unit,
    onToggleTextureLod: (Boolean) -> Unit
) {
    var padCrosshairNorm by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
    var lastScaledDelta by remember { mutableStateOf(Offset.Zero) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. X/Y Sensitivity & Touch Curve Card
        item {
            ChamferedTacticalCard(accentColor = CyberCyan) {
                Column {
                    SectionHeaderRow(
                        title = "Nhạy XY & Phản Hồi Cảm Ứng",
                        subtitle = "Tinh chỉnh độc lập trục ngang X và trục dọc Y",
                        accentColor = CyberCyan,
                        icon = { CrosshairXYIcon(tint = CyberCyan) },
                        trailing = {
                            TacticalBadge(
                                text = "${String.format(Locale.US, "%.2f", profile.sensitivityX)} / ${
                                    String.format(Locale.US, "%.2f", profile.sensitivityY)
                                }",
                                color = CyberCyan
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Presets Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TacticalActionButton(
                            label = "FPS SNAP",
                            accentColor = ThermalAmber,
                            testTagName = "preset_fps_snap",
                            onClick = {
                                onApplyTouchPreset(1.65f, 1.35f, TouchCurveType.EXPONENTIAL, "FPS SNAP")
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TacticalActionButton(
                            label = "BALANCED",
                            accentColor = CyberCyan,
                            testTagName = "preset_balanced",
                            onClick = {
                                onApplyTouchPreset(1.20f, 1.15f, TouchCurveType.LINEAR, "BALANCED")
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TacticalActionButton(
                            label = "MICRO AIM",
                            accentColor = EmeraldSync,
                            testTagName = "preset_micro_aim",
                            onClick = {
                                onApplyTouchPreset(0.95f, 0.90f, TouchCurveType.SNIPER, "MICRO AIM")
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // X-Axis Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Độ nhạy X-Axis (Vuốt ngang / Xoay góc)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateText
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.2f", profile.sensitivityX)}x",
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

                    // Y-Axis Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Độ nhạy Y-Axis (Kéo tâm dọc / Ghìm súng)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateText
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.2f", profile.sensitivityY)}x",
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

                    Spacer(modifier = Modifier.height(6.dp))

                    // Curve Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TouchCurveType.entries.forEach { curve ->
                            val selected = profile.touchCurveType == curve
                            val shape = chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(shape)
                                    .background(if (selected) CyberCyan.copy(alpha = 0.16f) else ElevatedCarbon)
                                    .border(
                                        1.dp,
                                        if (selected) CyberCyan else TacticalGridLine,
                                        shape
                                    )
                                    .clickable { onSelectCurve(curve) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = curve.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) CyberCyan else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Curve Graph + Live Touch Test Pad
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Response Curve Graph
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(132.dp)
                                .clip(chamferedShape(topLeftCut = 10.dp, bottomRightCut = 10.dp))
                                .background(ObsidianVoid)
                                .border(
                                    1.dp,
                                    TacticalGridLine,
                                    chamferedShape(topLeftCut = 10.dp, bottomRightCut = 10.dp)
                                )
                                .padding(10.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                drawLine(TacticalGridLine, Offset(0f, h / 2f), Offset(w, h / 2f), 1f)
                                drawLine(TacticalGridLine, Offset(w / 2f, 0f), Offset(w / 2f, h), 1f)

                                val pathX = Path()
                                val pathY = Path()
                                val steps = 24
                                for (i in 0..steps) {
                                    val t = i / steps.toFloat()
                                    val vx = NashNativeEngine.evaluateCurveResponse(
                                        t,
                                        profile.sensitivityX,
                                        profile.touchCurveType
                                    )
                                    val vy = NashNativeEngine.evaluateCurveResponse(
                                        t,
                                        profile.sensitivityY,
                                        profile.touchCurveType
                                    )
                                    val px = t * w
                                    val pyX = h - vx * h
                                    val pyY = h - vy * h
                                    if (i == 0) {
                                        pathX.moveTo(px, pyX)
                                        pathY.moveTo(px, pyY)
                                    } else {
                                        pathX.lineTo(px, pyX)
                                        pathY.lineTo(px, pyY)
                                    }
                                }
                                drawPath(pathX, CyberCyan, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                                drawPath(pathY, ThermalAmber, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                            }
                            Text(
                                text = "CURVE X / Y",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateText,
                                modifier = Modifier.align(Alignment.TopStart)
                            )
                        }

                        // Interactive Touch Test Pad
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(132.dp)
                                .clip(chamferedShape(topLeftCut = 10.dp, bottomRightCut = 10.dp))
                                .background(ObsidianVoid)
                                .border(
                                    1.dp,
                                    CyberCyan.copy(alpha = 0.45f),
                                    chamferedShape(topLeftCut = 10.dp, bottomRightCut = 10.dp)
                                )
                                .pointerInput(profile.sensitivityX, profile.sensitivityY, profile.touchCurveType) {
                                    detectDragGestures(
                                        onDragEnd = {
                                            padCrosshairNorm = Offset(0.5f, 0.5f)
                                            lastScaledDelta = Offset.Zero
                                        },
                                        onDragCancel = {
                                            padCrosshairNorm = Offset(0.5f, 0.5f)
                                        }
                                    ) { change, dragAmount ->
                                        change.consume()
                                        val sx = NashNativeEngine.scaleTouchDelta(
                                            dragAmount.x,
                                            profile.sensitivityX,
                                            profile.touchCurveType
                                        )
                                        val sy = NashNativeEngine.scaleTouchDelta(
                                            dragAmount.y,
                                            profile.sensitivityY,
                                            profile.touchCurveType
                                        )
                                        lastScaledDelta = Offset(sx, sy)
                                        val nx = (padCrosshairNorm.x + sx / size.width).coerceIn(0.08f, 0.92f)
                                        val ny = (padCrosshairNorm.y + sy / size.height).coerceIn(0.08f, 0.92f)
                                        padCrosshairNorm = Offset(nx, ny)
                                    }
                                }
                                .padding(10.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = padCrosshairNorm.x * size.width
                                val cy = padCrosshairNorm.y * size.height
                                drawLine(
                                    CyberCyan.copy(alpha = 0.35f),
                                    Offset(cx, 0f),
                                    Offset(cx, size.height),
                                    1.dp.toPx()
                                )
                                drawLine(
                                    ThermalAmber.copy(alpha = 0.35f),
                                    Offset(0f, cy),
                                    Offset(size.width, cy),
                                    1.dp.toPx()
                                )
                                drawCircle(CyberCyan, radius = 10.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.5.dp.toPx()))
                                drawCircle(ThermalAmber, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
                            }
                            Text(
                                text = "VUỐT THỬ TÂM",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberCyan,
                                modifier = Modifier.align(Alignment.TopStart)
                            )
                            Text(
                                text = "ΔX:${lastScaledDelta.x.toInt()} ΔY:${lastScaledDelta.y.toInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateText,
                                modifier = Modifier.align(Alignment.BottomEnd)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp))
                            .background(DeepArmor.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Touch Sampling Response Boost",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Giảm độ trễ quét điểm chạm liên tục",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateText
                            )
                        }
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

        // 2. Graphics Blur & Render Downscale Card
        item {
            ChamferedTacticalCard(accentColor = ElectricViolet) {
                Column {
                    SectionHeaderRow(
                        title = "Làm Mờ Đồ Họa & Render Scale",
                        subtitle = "GFX Blur hậu cảnh và giảm tải độ phân giải GPU",
                        accentColor = ElectricViolet,
                        icon = { GfxBlurLensIcon(tint = ElectricViolet) },
                        trailing = {
                            TacticalBadge(
                                text = "${(profile.renderScale * 100).toInt()}% RES",
                                color = ElectricViolet
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp))
                            .background(DeepArmor.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GFX Background Blur (GPU RenderEffect)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Làm mờ lớp nền tăng độ nổi khối HUD",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateText
                            )
                        }
                        Switch(
                            checked = profile.gfxBlurEnabled,
                            onCheckedChange = onToggleGfxBlur,
                            modifier = Modifier.testTag("gfx_blur_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = ElectricViolet
                            )
                        )
                    }

                    if (profile.gfxBlurEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Cường độ làm mờ đồ họa (Blur Radius)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateText
                            )
                            Text(
                                text = "${profile.gfxBlurIntensity.toInt()} dp",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricViolet
                            )
                        }
                        Slider(
                            value = profile.gfxBlurIntensity,
                            onValueChange = onChangeBlurIntensity,
                            valueRange = 4f..26f,
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricViolet,
                                activeTrackColor = ElectricViolet,
                                inactiveTrackColor = TacticalGridLine
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tỷ lệ Render Scale Game (Shizuku Game Mode Downscale)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateText
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val scales = listOf(0.75f to "75% MAX FPS", 0.85f to "85% SMART", 1.0f to "100% NATIVE")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        scales.forEach { (scaleVal, label) ->
                            val selected = kotlin.math.abs(profile.renderScale - scaleVal) < 0.02f
                            val shape = chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(shape)
                                    .background(if (selected) ElectricViolet.copy(alpha = 0.20f) else ElevatedCarbon)
                                    .border(
                                        1.dp,
                                        if (selected) ElectricViolet else TacticalGridLine,
                                        shape
                                    )
                                    .clickable { onSelectRenderScale(scaleVal) }
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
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

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp))
                            .background(DeepArmor.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Balanced Texture LOD & Memory Trim",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Giữ băng thông GPU mát trên chip Snapdragon/Exynos/Dimensity",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateText
                            )
                        }
                        Switch(
                            checked = profile.textureLodBalanced,
                            onCheckedChange = onToggleTextureLod,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = CyberCyan
                            )
                        )
                    }
                }
            }
        }
    }
}
