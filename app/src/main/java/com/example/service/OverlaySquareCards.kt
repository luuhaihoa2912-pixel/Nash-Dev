package com.example.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * Helper view builders for the Square-Card VIP In-Game Overlay Menu.
 */
internal class OverlayUiKit(private val context: Context) {

    private val density = context.resources.displayMetrics.density

    fun dp(v: Int): Int = (v * density).roundToInt()
    fun dp(v: Float): Int = (v * density).roundToInt()
    fun dpF(v: Float): Float = v * density

    fun boxDrawable(bgHex: String, strokeHex: String, radiusDp: Float, strokeDp: Float = 1.1f): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(bgHex))
            setStroke(dp(strokeDp), Color.parseColor(strokeHex))
            cornerRadius = dpF(radiusDp)
        }
    }

    fun monoText(text: String, sizeSp: Float, hex: String, bold: Boolean = false): TextView {
        return TextView(context).apply {
            this.text = text
            textSize = sizeSp
            setTextColor(Color.parseColor(hex))
            typeface = Typeface.MONOSPACE
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
    }

    data class SquareCardRefs(
        val container: LinearLayout,
        val badgeView: TextView,
        val titleView: TextView,
        val stateView: TextView
    )

    fun makeSquareCard(
        badge: String,
        title: String,
        initialState: String,
        onClick: () -> Unit
    ): SquareCardRefs {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = boxDrawable("#131A27", "#263348", 10f)
            setPadding(dp(4), dp(8), dp(4), dp(8))
            setOnClickListener { onClick() }
        }
        val badgeTv = monoText(badge, 9f, "#94A3B8", bold = true).apply {
            gravity = Gravity.CENTER
        }
        val titleTv = monoText(title, 10.5f, "#F1F5F9", bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, dp(2))
        }
        val stateTv = monoText(initialState, 9f, "#64748B", bold = true).apply {
            gravity = Gravity.CENTER
        }
        box.addView(badgeTv)
        box.addView(titleTv)
        box.addView(stateTv)
        return SquareCardRefs(box, badgeTv, titleTv, stateTv)
    }

    fun styleSquareCard(refs: SquareCardRefs?, active: Boolean, accentHex: String, stateText: String) {
        refs ?: return
        refs.stateView.text = stateText
        if (active) {
            refs.container.background = boxDrawable("#22" + accentHex.removePrefix("#"), accentHex, 10f, 1.4f)
            refs.badgeView.setTextColor(Color.parseColor(accentHex))
            refs.titleView.setTextColor(Color.WHITE)
            refs.stateView.setTextColor(Color.parseColor(accentHex))
        } else {
            refs.container.background = boxDrawable("#131A27", "#263348", 10f, 1.0f)
            refs.badgeView.setTextColor(Color.parseColor("#94A3B8"))
            refs.titleView.setTextColor(Color.parseColor("#E2E8F0"))
            refs.stateView.setTextColor(Color.parseColor("#64748B"))
        }
    }

    fun makeMiniPill(label: String, hex: String, onClick: () -> Unit): TextView {
        return monoText(label, 10f, hex, bold = true).apply {
            gravity = Gravity.CENTER
            background = boxDrawable("#141C2B", "#2B3A52", 7f)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setOnClickListener { onClick() }
        }
    }
}
