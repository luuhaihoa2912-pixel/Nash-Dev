package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.SlateText
import com.example.ui.theme.TacticalGridLine
import com.example.ui.theme.TacticalGunmetal

/**
 * Angular chamfered block shape ("khối vuông vát gạch các góc")
 * cutting diagonal 45-degree corners for modern gaming hardware HUD aesthetic.
 */
fun chamferedShape(
    topLeftCut: Dp = 14.dp,
    topRightCut: Dp = 4.dp,
    bottomRightCut: Dp = 14.dp,
    bottomLeftCut: Dp = 4.dp
): Shape = GenericShape { size, _ ->
    val density = size.width.coerceAtLeast(1f)
    val tl = (topLeftCut.value * 2.6f).coerceAtMost(density * 0.25f)
    val tr = (topRightCut.value * 2.6f).coerceAtMost(density * 0.25f)
    val br = (bottomRightCut.value * 2.6f).coerceAtMost(density * 0.25f)
    val bl = (bottomLeftCut.value * 2.6f).coerceAtMost(density * 0.25f)

    moveTo(tl, 0f)
    lineTo(size.width - tr, 0f)
    lineTo(size.width, tr)
    lineTo(size.width, size.height - br)
    lineTo(size.width - br, size.height)
    lineTo(bl, size.height)
    lineTo(0f, size.height - bl)
    lineTo(0f, tl)
    close()
}

@Composable
fun ChamferedTacticalCard(
    modifier: Modifier = Modifier,
    accentColor: Color = CyberCyan,
    surfaceColor: Color = TacticalGunmetal,
    topLeftCut: Dp = 14.dp,
    bottomRightCut: Dp = 14.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = chamferedShape(
        topLeftCut = topLeftCut,
        topRightCut = 4.dp,
        bottomRightCut = bottomRightCut,
        bottomLeftCut = 4.dp
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(surfaceColor, ElevatedCarbon.copy(alpha = 0.92f))
                )
            )
            .border(width = 1.dp, color = accentColor.copy(alpha = 0.35f), shape = shape)
            .drawWithContent {
                drawContent()
                val notchLen = 14.dp.toPx()
                val stroke = 2.dp.toPx()
                // Glowing corner tactical accent brackets
                drawLine(
                    color = accentColor,
                    start = Offset(0f, notchLen + 8f),
                    end = Offset(0f, notchLen * 1.9f),
                    strokeWidth = stroke
                )
                drawLine(
                    color = accentColor,
                    start = Offset(size.width - notchLen * 1.9f, size.height - 1f),
                    end = Offset(size.width - notchLen * 0.7f, size.height - 1f),
                    strokeWidth = stroke
                )
            }
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun SectionHeaderRow(
    title: String,
    subtitle: String,
    accentColor: Color = CyberCyan,
    icon: @Composable () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .clip(chamferedShape(topLeftCut = 6.dp, bottomRightCut = 6.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(
                        1.dp,
                        accentColor.copy(alpha = 0.45f),
                        chamferedShape(topLeftCut = 6.dp, bottomRightCut = 6.dp)
                    )
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateText
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun TacticalActionButton(
    label: String,
    accentColor: Color,
    testTagName: String,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val shape = chamferedShape(topLeftCut = 10.dp, topRightCut = 3.dp, bottomRightCut = 10.dp, bottomLeftCut = 3.dp)
    val bgColor = when {
        !enabled -> TacticalGridLine.copy(alpha = 0.4f)
        filled -> accentColor.copy(alpha = 0.22f)
        else -> ElevatedCarbon
    }
    val borderColor = if (enabled) accentColor else TacticalGridLine
    val textColor = if (enabled) accentColor else SlateText

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(bgColor)
            .border(1.2.dp, borderColor, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTagName)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            icon()
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor
        )
    }
}

@Composable
fun TacticalBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val shape = chamferedShape(topLeftCut = 6.dp, topRightCut = 2.dp, bottomRightCut = 6.dp, bottomLeftCut = 2.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.65f), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
fun TacticalMetricTile(
    label: String,
    value: String,
    unit: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val shape = chamferedShape(topLeftCut = 10.dp, topRightCut = 2.dp, bottomRightCut = 10.dp, bottomLeftCut = 2.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(ElevatedCarbon)
            .border(1.dp, accentColor.copy(alpha = 0.35f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SlateText
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accentColor
            )
            if (unit.isNotEmpty()) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateText,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
    }
}
