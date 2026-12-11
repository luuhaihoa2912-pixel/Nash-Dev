package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ShizukuAuthStatus
import com.example.model.ShizukuState
import com.example.model.TuningProfile
import com.example.ui.components.ChamferedTacticalCard
import com.example.ui.components.ChipCutShape
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.ShizukuNodeIcon
import com.example.ui.components.TacticalActionButton
import com.example.ui.components.TacticalBadge
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DeepArmor
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateText
import com.example.ui.theme.TacticalGridLine
import com.example.ui.theme.ThermalAmber

private const val DEVELOPER_FACEBOOK_URL = "https://www.facebook.com/share/1K6qGNJTvu/"

@Composable
fun AdminScreen(
    profile: TuningProfile,
    shizukuState: ShizukuState,
    accessibilityConnected: Boolean,
    onCopySuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Developer Identity Card
        item(key = "dev_card") {
            ChamferedTacticalCard(accentColor = CyberCyan) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(ObsidianVoid)
                                .border(2.dp, CyberCyan, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_nash_crest_1796975826127),
                                contentDescription = "Developer Avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Lưu Hải Hoà",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Verified Developer",
                                    tint = CyberCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TacticalBadge(text = "DEVELOPER", color = CyberCyan)
                                TacticalBadge(text = "NASH DEV", color = ThermalAmber)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Facebook Contact Box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ChipCutShape)
                            .background(DeepArmor.copy(alpha = 0.75f))
                            .border(1.dp, CyberCyan.copy(alpha = 0.35f), ChipCutShape)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "FACEBOOK CHÍNH CHỦ",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = DEVELOPER_FACEBOOK_URL,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateText,
                            maxLines = 2
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TacticalActionButton(
                                label = "MỞ FACEBOOK",
                                accentColor = CyberCyan,
                                testTagName = "admin_open_facebook_button",
                                filled = true,
                                icon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = null,
                                        tint = CyberCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse(DEVELOPER_FACEBOOK_URL)
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(intent) }
                                },
                                modifier = Modifier.weight(1.3f)
                            )
                            TacticalActionButton(
                                label = "SAO CHÉP",
                                accentColor = EmeraldSync,
                                testTagName = "admin_copy_facebook_button",
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = EmeraldSync,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    clipboard.setText(AnnotatedString(DEVELOPER_FACEBOOK_URL))
                                    onCopySuccess("Đã sao chép link Facebook Developer")
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 2. System & Engine Diagnostics Summary
        item(key = "system_diag") {
            ChamferedTacticalCard(accentColor = ElectricViolet) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeaderRow(
                        title = "Thông Tin Engine",
                        accentColor = ElectricViolet,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = ElectricViolet,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailing = {
                            TacticalBadge(text = "v1.0 VIP", color = ElectricViolet)
                        }
                    )

                    AdminInfoRow("Game Hỗ Trợ", "${profile.selectedEdition.displayName} (Độc quyền)")
                    AdminInfoRow(
                        "Shizuku IPC",
                        if (shizukuState.status == ShizukuAuthStatus.AUTHORIZED) {
                            "Đã kết nối (${shizukuState.shellIdentity})"
                        } else {
                            shizukuState.status.label
                        }
                    )
                    AdminInfoRow(
                        "Trigger & Key Phím",
                        if (accessibilityConnected) "Dịch vụ Trợ năng: BẬT" else "Chưa bật Dịch vụ Trợ năng"
                    )
                    AdminInfoRow(
                        "Nebula X/Y",
                        "X ${String.format(java.util.Locale.US, "%.2f", profile.sensitivityX)}x • Y ${
                            String.format(java.util.Locale.US, "%.2f", profile.sensitivityY)
                        }x (Max 5.00)"
                    )
                }
            }
        }

        // 3. Support Note
        item(key = "support_note") {
            ChamferedTacticalCard(accentColor = ThermalAmber) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShizukuNodeIcon(tint = ThermalAmber, size = 20.dp)
                    Text(
                        text = "Liên hệ trực tiếp Facebook Admin Lưu Hải Hoà để nhận cấu hình Free Fire mới nhất.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateText
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ChipCutShape)
            .background(ObsidianVoid.copy(alpha = 0.72f))
            .border(1.dp, TacticalGridLine, ChipCutShape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = SlateText)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
