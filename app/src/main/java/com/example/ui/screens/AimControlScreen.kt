package com.example.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CrosshairColorPreset
import com.example.model.CrosshairStyle
import com.example.model.KeyTriggerBinding
import com.example.model.TouchCurveType
import com.example.model.TuningProfile
import com.example.ui.components.ChamferedTacticalCard
import com.example.ui.components.ChipCutShape
import com.example.ui.components.CrosshairXYIcon
import com.example.ui.components.FloatingOverlayIcon
import com.example.ui.components.GfxBlurLensIcon
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.TacticalActionButton
import com.example.ui.components.TacticalBadge
import com.example.ui.theme.CrimsonOverdrive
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
import kotlin.math.roundToInt

@Composable
fun AimControlScreen(
    profile: TuningProfile,
    accessibilityConnected: Boolean,
    triggerSpamming: Boolean,
    onScanXyHardware: () -> Unit,
    onApplyXyToSystem: () -> Unit,
    onChangeSensX: (Float) -> Unit,
    onChangeSensY: (Float) -> Unit,
    onSelectCurve: (TouchCurveType) -> Unit,
    onToggleTouchSampling: (Boolean) -> Unit,
    onApplyTouchPreset: (Float, Float, TouchCurveType, String) -> Unit,
    onToggleTrigger: (Boolean) -> Unit,
    onChangeTriggerCps: (Int) -> Unit,
    onToggleTriggerSpam: () -> Unit,
    onToggleKeyMode: (Boolean) -> Unit,
    onSelectKeyBinding: (KeyTriggerBinding) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onChangeGfxBlurLevel: (Float) -> Unit,
    onApplyGfxBlur: () -> Unit,
    onSelectRenderScale: (Float) -> Unit,
    onToggleCrosshair: (Boolean) -> Unit,
    onSelectCrosshairStyle: (CrosshairStyle) -> Unit,
    onSelectCrosshairColor: (CrosshairColorPreset) -> Unit,
    onChangeCrosshairSize: (Int) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Nebula Touch X/Y Hardware Scan + 5.00x Sensitivity
        item(key = "nebula_xy") {
            ChamferedTacticalCard(accentColor = CyberCyan) {
                Column {
                    SectionHeaderRow(
                        title = "Nebula X/Y (Max 5.00)",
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

                    // Hardware Scan Telemetry Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ChipCutShape)
                            .background(ObsidianVoid.copy(alpha = 0.78f))
                            .border(1.dp, CyberCyan.copy(alpha = 0.35f), ChipCutShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (profile.xyScanDone) {
                                "DPI: ${profile.scannedXdpi.roundToInt()}×${profile.scannedYdpi.roundToInt()} • ${profile.scannedTouchHz}Hz"
                            } else {
                                "Chưa quét X/Y màn hình"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (profile.xyScanDone) EmeraldSync else SlateText
                        )
                        TacticalBadge(
                            text = if (profile.xyScanDone) "ĐÃ QUÉT" else "CHỜ SCAN",
                            color = if (profile.xyScanDone) EmeraldSync else ThermalAmber
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TacticalActionButton(
                            label = "SCAN XY",
                            accentColor = CyberCyan,
                            testTagName = "scan_xy_button",
                            filled = true,
                            onClick = onScanXyHardware,
                            modifier = Modifier.weight(1f)
                        )
                        TacticalActionButton(
                            label = "ÁP DỤNG HỆ THỐNG",
                            accentColor = EmeraldSync,
                            testTagName = "apply_xy_system_button",
                            onClick = onApplyXyToSystem,
                            modifier = Modifier.weight(1.35f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Nebula Quick Presets (up to 5.00x)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TacticalActionButton(
                            label = "CÂN BẰNG 1.5x",
                            accentColor = CyberCyan,
                            testTagName = "preset_balanced",
                            onClick = { onApplyTouchPreset(1.50f, 1.80f, TouchCurveType.LINEAR, "Cân Bằng") },
                            modifier = Modifier.weight(1f)
                        )
                        TacticalActionButton(
                            label = "KÉO TÂM 3.2x",
                            accentColor = ThermalAmber,
                            testTagName = "preset_ff_headshot",
                            onClick = { onApplyTouchPreset(2.85f, 3.25f, TouchCurveType.EXPONENTIAL, "Kéo Tâm FF") },
                            modifier = Modifier.weight(1f)
                        )
                        TacticalActionButton(
                            label = "MAX 5.00x",
                            accentColor = CrimsonOverdrive,
                            testTagName = "preset_max_5x",
                            onClick = { onApplyTouchPreset(4.60f, 5.00f, TouchCurveType.EXPONENTIAL, "Siêu Nhạy 5.00x") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Nhạy X (Ngang)", style = MaterialTheme.typography.bodyMedium, color = SlateText)
                        Text(
                            "${String.format(Locale.US, "%.2f", profile.sensitivityX)}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberCyan
                        )
                    }
                    Slider(
                        value = profile.sensitivityX.coerceIn(0.50f, 5.00f),
                        onValueChange = onChangeSensX,
                        valueRange = 0.50f..5.00f,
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
                        value = profile.sensitivityY.coerceIn(0.50f, 5.00f),
                        onValueChange = onChangeSensY,
                        valueRange = 0.50f..5.00f,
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

                    Spacer(modifier = Modifier.height(8.dp))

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

        // 2. Nebula Trigger Target (Spam 1 Point) & Key Phím Mode
        item(key = "trigger_key_mode") {
            ChamferedTacticalCard(accentColor = CrimsonOverdrive) {
                Column {
                    SectionHeaderRow(
                        title = "Trigger Target & Key Phím",
                        accentColor = CrimsonOverdrive,
                        icon = { FloatingOverlayIcon(tint = CrimsonOverdrive, size = 18.dp) },
                        trailing = {
                            TacticalBadge(
                                text = if (accessibilityConnected) "TRỢ NĂNG: OK" else "CHƯA BẬT",
                                color = if (accessibilityConnected) EmeraldSync else ThermalAmber
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Trigger Target Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ChipCutShape)
                            .background(DeepArmor.copy(alpha = 0.6f))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Trigger Target (T1 Spam 1 điểm)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tốc độ: ${profile.triggerCps} chạm/giây",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonOverdrive
                            )
                        }
                        Switch(
                            checked = profile.triggerEnabled,
                            onCheckedChange = onToggleTrigger,
                            modifier = Modifier.testTag("trigger_mode_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = CrimsonOverdrive
                            )
                        )
                    }

                    if (profile.triggerEnabled) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Slider(
                                value = profile.triggerCps.toFloat(),
                                onValueChange = { onChangeTriggerCps(it.roundToInt()) },
                                valueRange = 1f..25f,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("trigger_cps_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = CrimsonOverdrive,
                                    activeTrackColor = CrimsonOverdrive,
                                    inactiveTrackColor = TacticalGridLine
                                )
                            )
                            TacticalActionButton(
                                label = if (triggerSpamming) "DỪNG" else "SPAM T1",
                                accentColor = if (triggerSpamming) EmeraldSync else CrimsonOverdrive,
                                testTagName = "trigger_test_spam_button",
                                filled = true,
                                onClick = onToggleTriggerSpam
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Key Mode Row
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
                            text = "Chế Độ Key Phím (Bắn / Kéo)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = profile.keyModeEnabled,
                            onCheckedChange = onToggleKeyMode,
                            modifier = Modifier.testTag("key_mode_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = ElectricViolet
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        KeyTriggerBinding.entries.forEach { binding ->
                            val selected = profile.keyBinding == binding
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(ChipCutShape)
                                    .background(if (selected) ElectricViolet.copy(alpha = 0.2f) else ElevatedCarbon)
                                    .border(1.dp, if (selected) ElectricViolet else TacticalGridLine, ChipCutShape)
                                    .clickable { onSelectKeyBinding(binding) }
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = binding.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else SlateText,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (!accessibilityConnected) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TacticalActionButton(
                            label = "BẬT DỊCH VỤ TRỢ NĂNG NASH DEV",
                            accentColor = ThermalAmber,
                            testTagName = "open_accessibility_button",
                            filled = true,
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 3. GFX Blur Before/After 2-Image Comparison + Live Slider + Scale
        item(key = "gfx_blur_comparison") {
            val blurPercent = (profile.gfxBlurLevel * 100).roundToInt()
            ChamferedTacticalCard(accentColor = ElectricViolet) {
                Column {
                    SectionHeaderRow(
                        title = "Độ Mờ GFX Free Fire",
                        accentColor = ElectricViolet,
                        icon = { GfxBlurLensIcon(tint = ElectricViolet, size = 18.dp) },
                        trailing = {
                            TacticalBadge(
                                text = "BLUR $blurPercent% • ${(profile.renderScale * 100).toInt()}%",
                                color = ElectricViolet
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Two Generated Images: Native Sharp vs Smooth GFX Blur (Live Alpha Preview)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(ChipCutShape)
                                    .border(1.dp, CyberCyan.copy(alpha = 0.55f), ChipCutShape)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_gfx_native_sharp_1796980057006),
                                    contentDescription = "GFX Gốc 100%",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "GỐC (100% NÉT)",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberCyan
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(ChipCutShape)
                                    .border(1.2.dp, ElectricViolet, ChipCutShape)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_gfx_native_sharp_1796980057006),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Image(
                                    painter = painterResource(id = R.drawable.img_gfx_smooth_blur_1796980056820),
                                    contentDescription = "GFX Blur Mượt",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(profile.gfxBlurLevel.coerceIn(0f, 1f))
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "MƯỢT (+BLUR $blurPercent%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricViolet
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Chỉnh độ mờ GFX", style = MaterialTheme.typography.bodyMedium, color = SlateText)
                        Text("$blurPercent%", style = MaterialTheme.typography.labelMedium, color = ElectricViolet)
                    }
                    Slider(
                        value = profile.gfxBlurLevel,
                        onValueChange = onChangeGfxBlurLevel,
                        valueRange = 0f..1f,
                        modifier = Modifier.testTag("gfx_blur_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricViolet,
                            activeTrackColor = ElectricViolet,
                            inactiveTrackColor = TacticalGridLine
                        )
                    )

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
                                    .defaultMinSize(minHeight = 44.dp)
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

                    Spacer(modifier = Modifier.height(10.dp))

                    TacticalActionButton(
                        label = "ÁP DỤNG GFX BLUR CHO GAME",
                        accentColor = ElectricViolet,
                        testTagName = "apply_gfx_blur_button",
                        filled = true,
                        onClick = onApplyGfxBlur,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 4. VIP Crosshair Overlay Card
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
