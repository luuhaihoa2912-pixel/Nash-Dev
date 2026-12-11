package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.GameAppEntry
import com.example.model.RecordResolution
import com.example.model.RecordedClip
import com.example.model.RecorderState
import com.example.model.TelemetrySnapshot
import com.example.model.TuningProfile
import com.example.ui.components.ChamferedTacticalCard
import com.example.ui.components.GameVaultIcon
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.TacticalActionButton
import com.example.ui.components.TacticalBadge
import com.example.ui.components.ZeroLagCamIcon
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
fun RecorderVaultScreen(
    telemetry: TelemetrySnapshot,
    profile: TuningProfile,
    recorderState: RecorderState,
    installedGames: List<GameAppEntry>,
    recordedClips: List<RecordedClip>,
    onSelectRecordFps: (Int) -> Unit,
    onChangeBitrate: (Int) -> Unit,
    onSelectResolution: (RecordResolution) -> Unit,
    onToggleMicAudio: (Boolean) -> Unit,
    onStartRecordingClick: () -> Unit,
    onStopRecordingClick: () -> Unit,
    onTogglePinGame: (String) -> Unit,
    onLaunchGame: (String, String) -> Unit
) {
    val context = LocalContext.current
    val recAccent = if (recorderState.isRecording) CrimsonOverdrive else CyberCyan
    val maxSupportedInt = telemetry.maxSupportedHz.roundToInt().coerceIn(60, 90)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Zero-Lag Hardware Screen Recorder Card
        item {
            ChamferedTacticalCard(accentColor = recAccent) {
                Column {
                    SectionHeaderRow(
                        title = "Quay Video Không Lag (Zero-Lag Rec)",
                        subtitle = recorderState.statusMessage,
                        accentColor = recAccent,
                        icon = {
                            ZeroLagCamIcon(
                                tint = recAccent,
                                recDotColor = if (recorderState.isRecording) CrimsonOverdrive else ThermalAmber
                            )
                        },
                        trailing = {
                            val mins = recorderState.elapsedSeconds / 60
                            val secs = recorderState.elapsedSeconds % 60
                            TacticalBadge(
                                text = if (recorderState.isRecording) {
                                    String.format(Locale.US, "REC %02d:%02d", mins, secs)
                                } else {
                                    "${profile.recordTargetFps} FPS"
                                },
                                color = recAccent
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Target FPS 60 / 90 selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(60, 90).forEach { fpsOption ->
                            val selected = profile.recordTargetFps == fpsOption
                            val supported = fpsOption <= maxSupportedInt
                            val shape = chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(shape)
                                    .background(if (selected) CyberCyan.copy(alpha = 0.18f) else ElevatedCarbon)
                                    .border(
                                        1.dp,
                                        if (selected) CyberCyan else TacticalGridLine,
                                        shape
                                    )
                                    .clickable { onSelectRecordFps(fpsOption) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "$fpsOption FPS HW",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) CyberCyan else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (supported) "Hardware Surface" else "Auto cap ${maxSupportedInt}fps",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateText
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Resolution selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RecordResolution.entries.forEach { res ->
                            val selected = profile.recordResolution == res
                            val shape = chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(shape)
                                    .background(if (selected) ThermalAmber.copy(alpha = 0.18f) else ElevatedCarbon)
                                    .border(
                                        1.dp,
                                        if (selected) ThermalAmber else TacticalGridLine,
                                        shape
                                    )
                                    .clickable { onSelectResolution(res) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = res.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) ThermalAmber else SlateText
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Bitrate H.264 phần cứng",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateText
                        )
                        Text(
                            text = "${profile.recordBitrateMbps} Mbps",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberCyan
                        )
                    }
                    Slider(
                        value = profile.recordBitrateMbps.toFloat(),
                        onValueChange = { onChangeBitrate(it.roundToInt()) },
                        valueRange = 8f..24f,
                        colors = SliderDefaults.colors(
                            thumbColor = CyberCyan,
                            activeTrackColor = CyberCyan,
                            inactiveTrackColor = TacticalGridLine
                        )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(chamferedShape(topLeftCut = 8.dp, bottomRightCut = 8.dp))
                            .background(DeepArmor.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Thu âm Microphone (AAC)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tắt để giảm tải tối đa khi quay highlight",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateText
                            )
                        }
                        Switch(
                            checked = profile.recordMicAudio,
                            onCheckedChange = onToggleMicAudio,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = ThermalAmber
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    TacticalActionButton(
                        label = if (recorderState.isRecording) "DỪNG QUAY & LƯU MP4" else "BẮT ĐẦU QUAY KHÔNG LAG",
                        accentColor = recAccent,
                        testTagName = "record_toggle_button",
                        filled = true,
                        icon = {
                            ZeroLagCamIcon(
                                tint = recAccent,
                                recDotColor = if (recorderState.isRecording) CrimsonOverdrive else EmeraldSync,
                                size = 18.dp
                            )
                        },
                        onClick = {
                            if (recorderState.isRecording) onStopRecordingClick() else onStartRecordingClick()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (recordedClips.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "VIDEO ĐÃ LƯU (Movies/NASH_DEV)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        recordedClips.take(4).forEach { clip ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(chamferedShape(topLeftCut = 6.dp, bottomRightCut = 6.dp))
                                    .background(ObsidianVoid.copy(alpha = 0.8f))
                                    .border(
                                        1.dp,
                                        TacticalGridLine,
                                        chamferedShape(topLeftCut = 6.dp, bottomRightCut = 6.dp)
                                    )
                                    .clickable {
                                        runCatching {
                                            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(Uri.parse(clip.uriString), "video/mp4")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(viewIntent)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = clip.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = String.format(Locale.US, "%.1f MB", clip.sizeMb),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSync
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Game Vault Header
        item {
            ChamferedTacticalCard(accentColor = EmeraldSync) {
                SectionHeaderRow(
                    title = "Game Vault & Profile Launcher",
                    subtitle = "Ghim game để tự áp dụng ${profile.targetHzMode.title} & Floating HUD khi mở",
                    accentColor = EmeraldSync,
                    icon = { GameVaultIcon(tint = EmeraldSync) },
                    trailing = {
                        TacticalBadge(text = "${installedGames.size} APPS", color = EmeraldSync)
                    }
                )
            }
        }

        if (installedGames.isEmpty()) {
            item {
                ChamferedTacticalCard(accentColor = SlateText) {
                    Text(
                        text = "Không phát hiện game cài thêm trên thiết bị. Bạn vẫn có thể bật Floating HUD và Turbo Boost cho mọi ứng dụng.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateText
                    )
                }
            }
        } else {
            items(installedGames.take(18), key = { it.packageName }) { app ->
                val accent = if (app.isPinned) ThermalAmber else if (app.isGameCategory) EmeraldSync else CyberCyan
                val shape = chamferedShape(topLeftCut = 10.dp, bottomRightCut = 10.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(ElevatedCarbon)
                        .border(1.dp, accent.copy(alpha = 0.35f), shape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (app.isGameCategory) {
                                Spacer(modifier = Modifier.width(8.dp))
                                TacticalBadge(text = "GAME", color = EmeraldSync)
                            }
                        }
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TacticalActionButton(
                        label = if (app.isPinned) "ĐÃ GHIM" else "GHIM",
                        accentColor = if (app.isPinned) ThermalAmber else SlateText,
                        testTagName = "pin_${app.packageName}",
                        onClick = { onTogglePinGame(app.packageName) }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    TacticalActionButton(
                        label = "CHƠI",
                        accentColor = CyberCyan,
                        testTagName = "launch_${app.packageName}",
                        filled = true,
                        onClick = { onLaunchGame(app.packageName, app.appName) }
                    )
                }
            }
        }
    }
}
