package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NashCrestIcon(
    tint: Color,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Square, join = StrokeJoin.Miter)

        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.9f, h * 0.22f)
            lineTo(w * 0.84f, h * 0.68f)
            lineTo(w * 0.5f, h * 0.94f)
            lineTo(w * 0.16f, h * 0.68f)
            lineTo(w * 0.1f, h * 0.22f)
            close()
        }
        drawPath(shield, color = tint, style = stroke)

        val nGlyph = Path().apply {
            moveTo(w * 0.34f, h * 0.68f)
            lineTo(w * 0.34f, h * 0.30f)
            lineTo(w * 0.66f, h * 0.68f)
            lineTo(w * 0.66f, h * 0.30f)
        }
        drawPath(nGlyph, color = accent, style = Stroke(width = w * 0.10f, cap = StrokeCap.Square))
    }
}

@Composable
fun ShizukuNodeIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        val top = Offset(w * 0.5f, h * 0.18f)
        val left = Offset(w * 0.20f, h * 0.72f)
        val right = Offset(w * 0.80f, h * 0.72f)
        val center = Offset(w * 0.5f, h * 0.52f)

        drawLine(tint, top, center, strokeWidth = stroke)
        drawLine(tint, left, center, strokeWidth = stroke)
        drawLine(tint, right, center, strokeWidth = stroke)
        drawLine(tint.copy(alpha = 0.4f), top, left, strokeWidth = stroke * 0.65f)
        drawLine(tint.copy(alpha = 0.4f), top, right, strokeWidth = stroke * 0.65f)

        drawCircle(tint, radius = w * 0.11f, center = top)
        drawCircle(tint, radius = w * 0.11f, center = left)
        drawCircle(tint, radius = w * 0.11f, center = right)
        drawRect(
            color = tint,
            topLeft = Offset(center.x - w * 0.11f, center.y - w * 0.11f),
            size = Size(w * 0.22f, w * 0.22f)
        )
    }
}

@Composable
fun FpsGaugeIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Square)
        drawArc(
            color = tint,
            startAngle = 145f,
            sweepAngle = 250f,
            useCenter = false,
            topLeft = Offset(w * 0.12f, h * 0.14f),
            size = Size(w * 0.76f, h * 0.76f),
            style = stroke
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.5f, h * 0.54f),
            end = Offset(w * 0.76f, h * 0.30f),
            strokeWidth = w * 0.11f,
            cap = StrokeCap.Square
        )
        drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.54f))
    }
}

@Composable
fun ThermalCoreIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        drawRect(
            color = tint,
            topLeft = Offset(w * 0.26f, h * 0.26f),
            size = Size(w * 0.48f, h * 0.48f),
            style = Stroke(width = sw)
        )
        drawRect(
            color = tint,
            topLeft = Offset(w * 0.40f, h * 0.40f),
            size = Size(w * 0.20f, h * 0.20f)
        )
        val pins = listOf(0.36f, 0.50f, 0.64f)
        for (p in pins) {
            drawLine(tint, Offset(w * p, h * 0.08f), Offset(w * p, h * 0.24f), strokeWidth = sw)
            drawLine(tint, Offset(w * p, h * 0.76f), Offset(w * p, h * 0.92f), strokeWidth = sw)
            drawLine(tint, Offset(w * 0.08f, h * p), Offset(w * 0.24f, h * p), strokeWidth = sw)
            drawLine(tint, Offset(w * 0.76f, h * p), Offset(w * 0.92f, h * p), strokeWidth = sw)
        }
    }
}

@Composable
fun TurboTurbineIcon(
    tint: Color,
    rotationDeg: Float = 0f,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        drawCircle(
            color = tint.copy(alpha = 0.45f),
            radius = w * 0.44f,
            style = Stroke(width = w * 0.07f)
        )
        rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
            for (i in 0 until 6) {
                val angle = i * 60.0 * PI / 180.0
                val x1 = cx + (w * 0.14f * cos(angle)).toFloat()
                val y1 = cy + (w * 0.14f * sin(angle)).toFloat()
                val x2 = cx + (w * 0.36f * cos(angle + 0.35)).toFloat()
                val y2 = cy + (w * 0.36f * sin(angle + 0.35)).toFloat()
                drawLine(
                    color = tint,
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = w * 0.095f,
                    cap = StrokeCap.Round
                )
            }
        }
        drawCircle(tint, radius = w * 0.11f, center = Offset(cx, cy))
    }
}

@Composable
fun CrosshairXYIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        drawCircle(tint, radius = w * 0.30f, style = Stroke(width = sw))
        drawLine(tint, Offset(w * 0.5f, h * 0.06f), Offset(w * 0.5f, h * 0.30f), strokeWidth = sw)
        drawLine(tint, Offset(w * 0.5f, h * 0.70f), Offset(w * 0.5f, h * 0.94f), strokeWidth = sw)
        drawLine(tint, Offset(w * 0.06f, h * 0.5f), Offset(w * 0.30f, h * 0.5f), strokeWidth = sw)
        drawLine(tint, Offset(w * 0.70f, h * 0.5f), Offset(w * 0.94f, h * 0.5f), strokeWidth = sw)
        drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.5f, h * 0.5f))
    }
}

@Composable
fun GfxBlurLensIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.08f
        drawCircle(tint, radius = w * 0.38f, style = Stroke(width = sw))
        drawCircle(tint.copy(alpha = 0.55f), radius = w * 0.24f, style = Stroke(width = sw))
        drawCircle(tint, radius = w * 0.09f)
        drawLine(tint, Offset(w * 0.22f, h * 0.22f), Offset(w * 0.42f, h * 0.42f), strokeWidth = sw * 0.8f)
        drawLine(tint, Offset(w * 0.58f, h * 0.58f), Offset(w * 0.78f, h * 0.78f), strokeWidth = sw * 0.8f)
    }
}

@Composable
fun ZeroLagCamIcon(
    tint: Color,
    recDotColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.10f, h * 0.24f),
            size = Size(w * 0.58f, h * 0.52f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = Stroke(width = sw)
        )
        val lensPath = Path().apply {
            moveTo(w * 0.72f, h * 0.38f)
            lineTo(w * 0.92f, h * 0.26f)
            lineTo(w * 0.92f, h * 0.74f)
            lineTo(w * 0.72f, h * 0.62f)
            close()
        }
        drawPath(lensPath, color = tint, style = Stroke(width = sw, join = StrokeJoin.Miter))
        drawCircle(recDotColor, radius = w * 0.10f, center = Offset(w * 0.38f, h * 0.50f))
    }
}

@Composable
fun FloatingOverlayIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        drawRect(
            color = tint.copy(alpha = 0.5f),
            topLeft = Offset(w * 0.10f, h * 0.16f),
            size = Size(w * 0.80f, h * 0.68f),
            style = Stroke(width = sw)
        )
        drawRect(
            color = tint,
            topLeft = Offset(w * 0.44f, h * 0.42f),
            size = Size(w * 0.38f, h * 0.30f)
        )
    }
}

@Composable
fun SoundWaveIcon(
    tint: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.10f
        val heights = listOf(0.32f, 0.64f, 0.48f, 0.78f)
        heights.forEachIndexed { idx, ratio ->
            val x = w * (0.20f + idx * 0.20f)
            val halfH = (h * ratio) / 2f
            drawLine(
                color = if (enabled) tint else tint.copy(alpha = 0.35f),
                start = Offset(x, h * 0.5f - halfH),
                end = Offset(x, h * 0.5f + halfH),
                strokeWidth = sw,
                cap = StrokeCap.Square
            )
        }
        if (!enabled) {
            drawLine(
                color = Color(0xFFFF2A5F),
                start = Offset(w * 0.12f, h * 0.86f),
                end = Offset(w * 0.88f, h * 0.14f),
                strokeWidth = sw,
                cap = StrokeCap.Square
            )
        }
    }
}

@Composable
fun GameVaultIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        val body = Path().apply {
            moveTo(w * 0.22f, h * 0.26f)
            lineTo(w * 0.78f, h * 0.26f)
            lineTo(w * 0.92f, h * 0.68f)
            lineTo(w * 0.76f, h * 0.78f)
            lineTo(w * 0.64f, h * 0.62f)
            lineTo(w * 0.36f, h * 0.62f)
            lineTo(w * 0.24f, h * 0.78f)
            lineTo(w * 0.08f, h * 0.68f)
            close()
        }
        drawPath(body, color = tint, style = Stroke(width = sw, join = StrokeJoin.Miter))
        // D-pad
        drawLine(tint, Offset(w * 0.26f, h * 0.44f), Offset(w * 0.42f, h * 0.44f), strokeWidth = sw)
        drawLine(tint, Offset(w * 0.34f, h * 0.36f), Offset(w * 0.34f, h * 0.52f), strokeWidth = sw)
        // Action buttons
        drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.64f, h * 0.40f))
        drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.72f, h * 0.48f))
    }
}
