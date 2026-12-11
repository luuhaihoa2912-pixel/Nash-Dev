package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import com.example.model.CrosshairStyle

/**
 * Lightweight hardware-accelerated non-touchable crosshair view for the centered overlay window.
 */
class CrosshairOverlayView(context: Context) : View(context) {

    private var style: CrosshairStyle = CrosshairStyle.CROSS
    private var colorArgb: Int = Color.CYAN
    private var radiusPx: Float = 24f

    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(210, 0, 0, 0)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.CYAN
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.CYAN
        style = Paint.Style.FILL
    }

    fun updateConfig(newStyle: CrosshairStyle, argb: Int, sizeDp: Int) {
        style = newStyle
        colorArgb = argb
        radiusPx = sizeDp * resources.displayMetrics.density * 0.55f
        mainPaint.color = argb
        fillPaint.color = argb
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val density = resources.displayMetrics.density
        val stroke = 2.0f * density
        val r = radiusPx.coerceAtLeast(6f * density)

        mainPaint.strokeWidth = stroke
        outlinePaint.strokeWidth = stroke + 2f * density

        when (style) {
            CrosshairStyle.DOT -> {
                val dotR = (r * 0.24f).coerceIn(2.5f * density, 7f * density)
                outlinePaint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, dotR + 1.2f * density, outlinePaint)
                outlinePaint.style = Paint.Style.STROKE
                canvas.drawCircle(cx, cy, dotR, fillPaint)
            }
            CrosshairStyle.CROSS -> {
                val gap = r * 0.28f
                drawCrossLine(canvas, cx - r, cy, cx - gap, cy)
                drawCrossLine(canvas, cx + gap, cy, cx + r, cy)
                drawCrossLine(canvas, cx, cy - r, cx, cy - gap)
                drawCrossLine(canvas, cx, cy + gap, cx, cy + r)
                canvas.drawCircle(cx, cy, 1.8f * density, fillPaint)
            }
            CrosshairStyle.CIRCLE -> {
                canvas.drawCircle(cx, cy, r * 0.72f, outlinePaint)
                canvas.drawCircle(cx, cy, r * 0.72f, mainPaint)
                canvas.drawCircle(cx, cy, 2.2f * density, fillPaint)
            }
            CrosshairStyle.T_AIM -> {
                val gap = r * 0.25f
                drawCrossLine(canvas, cx - r, cy, cx - gap, cy)
                drawCrossLine(canvas, cx + gap, cy, cx + r, cy)
                drawCrossLine(canvas, cx, cy + gap, cx, cy + r)
                canvas.drawCircle(cx, cy, 2.0f * density, fillPaint)
            }
        }
    }

    private fun drawCrossLine(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float) {
        canvas.drawLine(x1, y1, x2, y2, outlinePaint)
        canvas.drawLine(x1, y1, x2, y2, mainPaint)
    }
}
