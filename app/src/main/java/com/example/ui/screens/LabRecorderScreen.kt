package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.NashNativeEngine
import com.example.model.RecordResolution
import com.example.model.RecordedClip
import com.example.model.RecorderState
import com.example.model.TelemetrySnapshot
import com.example.model.TuningProfile
import com.example.ui.components.ChamferedTacticalCard
import com.example.ui.components.ChipCutShape
import com.example.ui.components.CrosshairXYIcon
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.TacticalActionButton
import com.example.ui.components.TacticalBadge
import com.example.ui.components.ZeroLagCamIcon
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
fun LabRecorderScreen(
    telemetry: TelemetrySnapshot,
    profile: TuningProfile,
    recorderState: RecorderState,
    recordedClips: List<RecordedClip>,
    onSelectRecordFps: (Int) -> Unit,
    onChangeBitrate: (Int) -> Unit,
    onSelectResolution: (RecordResolution) -> Unit,
    onToggleMicAudio: (Boolean) -> Unit,
    onStartRecordingClick: () -> Unit,
    onStopRecordingClick: () -> Unit
) {
    val context = LocalContext.current
    val recAccent = if (recorderState.isRecording) CrimsonOverdrive else CyberCyan
    val maxSupportedInt = telemetry.maxSupportedHz.roundToInt().coerceIn(60, 90)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Zayon-Style Touch Lab Tester
        item(key = "game_lab") {
            TouchLabCard(profile = profile)
        }

        // 2. Zero-Lag Screen Recorder Card
        item(key = "recorder") {
            ChamferedTacticalCard(accentColor = recAccent) {
                Column {
                    SectionHeaderRow(
                        title = "Quay Highlight MP4",
                        accentColor = recAccent,
                        icon = {
                            ZeroLagCamIcon(
                                tint = recAccent,
                                recDotColor = if (recorderState.isRecording) CrimsonOverdrive else ThermalAmber,
                                size = 18.dp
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

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(60, 90).forEach { fpsOption ->
                            val selected = profile.recordTargetFps == fpsOption
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 46.dp)
                                    .clip(ChipCutShape)
                                    .background(if (selected) CyberCyan.copy(alpha = 0.18f) else ElevatedCarbon)
                                    .border(1.dp, if (selected) CyberCyan else TacticalGridLine, ChipCutShape)
                                    .clickable { onSelectRecordFps(fpsOption) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (fpsOption <= maxSupportedInt) "$fpsOption FPS" else "$fpsOption FPS (Auto ${maxSupportedInt})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) CyberCyan else SlateText
                                )
                            }
                        }
                        RecordResolution.entries.forEach { res ->
                            val selected = profile.recordResolution == res
                            Box(
                                modifier = Modifier
                                    .weight(0.8f)
                                    .defaultMinSize(minHeight = 46.dp)
                                    .clip(ChipCutShape)
                                    .background(if (selected) ThermalAmber.copy(alpha = 0.18f) else ElevatedCarbon)
                                    .border(1.dp, if (selected) ThermalAmber else TacticalGridLine, ChipCutShape)
                                    .clickable { onSelectResolution(res) },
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
                        Text("Bitrate", style = MaterialTheme.typography.bodyMedium, color = SlateText)
                        Text("${profile.recordBitrateMbps} Mbps", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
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
                            .clip(ChipCutShape)
                            .background(DeepArmor.copy(alpha = 0.6f))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Thu âm Mic", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        Switch(
                            checked = profile.recordMicAudio,
                            onCheckedChange = onToggleMicAudio,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = ThermalAmber
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TacticalActionButton(
                        label = if (recorderState.isRecording) "DỪNG QUAY & LƯU" else "BẮT ĐẦU QUAY",
                        accentColor = recAccent,
                        testTagName = "record_toggle_button",
                        filled = true,
                        onClick = {
                            if (recorderState.isRecording) onStopRecordingClick() else onStartRecordingClick()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (recordedClips.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        recordedClips.take(5).forEach { clip ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .defaultMinSize(minHeight = 46.dp)
                                    .clip(ChipCutShape)
                                    .background(ObsidianVoid.copy(alpha = 0.8f))
                                    .border(1.dp, TacticalGridLine, ChipCutShape)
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
    }
}

@Composable
private fun TouchLabCard(profile: TuningProfile) {
    var touchPos by remember { mutableStateOf<Offset?>(null) }
    var touchHz by remember { mutableIntStateOf(0) }
    var touchLatencyMs by remember { mutableFloatStateOf(0f) }
    var pointerCount by remember { mutableIntStateOf(0) }
    var lastSampleNs by remember { mutableLongStateOf(0L) }
    var scaledDelta by remember { mutableStateOf(Offset.Zero) }
    var lastPoint by remember { mutableStateOf<Offset?>(null) }

    ChamferedTacticalCard(accentColor = EmeraldSync) {
        Column {
            SectionHeaderRow(
                title = "Game Lab • Test Cảm Ứng",
                accentColor = EmeraldSync,
                icon = { CrosshairXYIcon(tint = EmeraldSync, size = 18.dp) },
                trailing = {
                    TacticalBadge(
                        text = if (touchHz > 0) "$touchHz Hz" else "CHẠM TEST",
                        color = EmeraldSync
                    )
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(ChipCutShape)
                    .background(ObsidianVoid)
                    .border(1.dp, EmeraldSync.copy(alpha = 0.45f), ChipCutShape)
                    .pointerInput(profile.sensitivityX, profile.sensitivityY, profile.touchCurveType) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val active = event.changes.filter { it.pressed }
                                pointerCount = active.size
                                val first = active.firstOrNull()
                                if (first != null) {
                                    val nowNs = System.nanoTime()
                                    if (lastSampleNs != 0L) {
                                        val dtMs = (nowNs - lastSampleNs) / 1_000_000f
                                        if (dtMs in 1f..200f) {
                                            touchLatencyMs = dtMs
                                            touchHz = (1000f / dtMs).roundToInt().coerceIn(30, 1000)
                                        }
                                    }
                                    lastSampleNs = nowNs
                                    val prev = lastPoint
                                    if (prev != null) {
                                        val dx = first.position.x - prev.x
                                        val dy = first.position.y - prev.y
                                        scaledDelta = Offset(
                                            NashNativeEngine.scaleTouchDelta(dx, profile.sensitivityX, profile.touchCurveType),
                                            NashNativeEngine.scaleTouchDelta(dy, profile.sensitivityY, profile.touchCurveType)
                                        )
                                    }
                                    lastPoint = first.position
                                    touchPos = first.position
                                } else {
                                    lastSampleNs = 0L
                                    lastPoint = null
                                    touchPos = null
                                }
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val p = touchPos
                    if (p != null) {
                        drawLine(EmeraldSync.copy(alpha = 0.35f), Offset(p.x, 0f), Offset(p.x, size.height), 1.dp.toPx())
                        drawLine(ThermalAmber.copy(alpha = 0.35f), Offset(0f, p.y), Offset(size.width, p.y), 1.dp.toPx())
                        drawCircle(EmeraldSync, radius = 14.dp.toPx(), center = p, style = Stroke(1.8.dp.toPx()))
                        drawCircle(ThermalAmber, radius = 4.dp.toPx(), center = p)
                    }
                }
                Text(
                    text = if (pointerCount > 0) {
                        "$pointerCount ngón • ${String.format(Locale.US, "%.1f", touchLatencyMs)}ms • Δ(${scaledDelta.x.toInt()}, ${scaledDelta.y.toInt()})"
                    } else {
                        "Vuốt vào đây để đo Touch Hz & Kéo tâm"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateText,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                )
            }
        }
    }
}
