package com.amarmasraf.internet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import androidx.cardview.widget.CardView
import kotlin.math.min

/** Professional 3D/glass design helpers shared by every screen. */
object Design3D {
    fun dp(context: Context, value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    /** Persian-friendly bold typeface (system font renders Persian cleanly). */
    val bold: Typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    val regular: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)

    fun screenBackground(context: Context): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(
            ThemeManager.color(context, "dark"),
            ThemeManager.color(context, "background"),
            ThemeManager.color(context, "primary")
        )
    )

    fun glass(context: Context, radiusDp: Int = 24): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(
            Color.argb(235, Color.red(ThemeManager.color(context, "card")), Color.green(ThemeManager.color(context, "card")), Color.blue(ThemeManager.color(context, "card"))),
            Color.argb(215, Color.red(ThemeManager.color(context, "dark")), Color.green(ThemeManager.color(context, "dark")), Color.blue(ThemeManager.color(context, "dark")))
        )
    ).apply {
        cornerRadius = dp(context, radiusDp).toFloat()
        setStroke(dp(context, 1), Color.argb(90, 255, 255, 255))
    }

    fun accentGradient(context: Context, radiusDp: Int = 24): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(
            blend(ThemeManager.color(context, "primary"), Color.WHITE, 0.35f),
            ThemeManager.color(context, "primary"),
            ThemeManager.color(context, "accent"),
            blend(ThemeManager.color(context, "download"), Color.BLACK, 0.30f)
        )
    ).apply {
        cornerRadius = dp(context, radiusDp).toFloat()
        setStroke(dp(context, 2), Color.argb(170, 255, 255, 255))
    }

    fun softBox(context: Context, radiusDp: Int = 18): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(
            blend(ThemeManager.color(context, "background"), Color.WHITE, 0.30f),
            ThemeManager.color(context, "background"),
            blend(ThemeManager.color(context, "dark"), Color.BLACK, 0.30f)
        )
    ).apply {
        cornerRadius = dp(context, radiusDp).toFloat()
        setStroke(dp(context, 2), Color.argb(120, 255, 255, 255))
    }

    /** Glossy pill/badge face for ranks, percentages and usage values. */
    fun pill(context: Context, radiusDp: Int = 999): GradientDrawable = accentGradient(context, radiusDp)

    /** Give any card real depth: big radius, strong shadow, glass fill. */
    fun elevate(card: CardView, radiusDp: Int = 26, elevationDp: Int = 16): CardView {
        card.radius = dp(card.context, radiusDp).toFloat()
        card.cardElevation = dp(card.context, elevationDp).toFloat()
        card.maxCardElevation = dp(card.context, elevationDp + 8).toFloat()
        card.translationZ = dp(card.context, 2).toFloat()
        card.setCardBackgroundColor(Color.TRANSPARENT)
        card.background = glass(card.context, radiusDp)
        card.clipToOutline = true
        return card
    }

    fun elevateAccent(card: CardView, radiusDp: Int = 24): CardView {
        card.radius = dp(card.context, radiusDp).toFloat()
        card.cardElevation = dp(card.context, 18).toFloat()
        card.maxCardElevation = dp(card.context, 26).toFloat()
        card.translationZ = dp(card.context, 2).toFloat()
        card.setCardBackgroundColor(Color.TRANSPARENT)
        card.background = accentGradient(card.context, radiusDp)
        card.clipToOutline = true
        return card
    }
}

/** Big 3D usage ring with gradient arc, inner shadow and centre label. */
class UsageRingView(context: Context) : View(context) {
    var fraction: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }
    var centreText: String = ""
        set(value) { field = value; invalidate() }
    var subText: String = ""
        set(value) { field = value; invalidate() }

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val shadowArc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = Color.argb(110, 0, 0, 0) }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Design3D.bold }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Design3D.regular }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = Design3D.dp(context, 190)
        setMeasuredDimension(size, size)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val stroke = Design3D.dp(context, 20).toFloat()
        val inset = stroke / 2f + Design3D.dp(context, 8)
        val rect = RectF(inset, inset, width - inset, height - inset)
        track.strokeWidth = stroke
        track.color = Color.argb(70, 255, 255, 255)
        canvas.drawArc(rect, 0f, 360f, false, track)
        val sweep = 360f * fraction
        if (sweep > 0f) {
            shadowArc.strokeWidth = stroke
            val shadowRect = RectF(rect.left, rect.top + Design3D.dp(context, 4), rect.right, rect.bottom + Design3D.dp(context, 4))
            canvas.drawArc(shadowRect, -90f, sweep, false, shadowArc)
            arc.strokeWidth = stroke
            arc.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(ThemeManager.color(context, "download"), ThemeManager.color(context, "accent"), ThemeManager.color(context, "primary")),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawArc(rect, -90f, sweep, false, arc)
        }
        textPaint.color = ThemeManager.color(context, "text")
        textPaint.textSize = Design3D.dp(context, 24).toFloat()
        canvas.drawText(centreText, width / 2f, height / 2f, textPaint)
        subPaint.color = ThemeManager.color(context, "muted")
        subPaint.textSize = Design3D.dp(context, 12).toFloat()
        canvas.drawText(subText, width / 2f, height / 2f + Design3D.dp(context, 24), subPaint)
        val pct = "${(fraction * 100).toInt()}٪"
        subPaint.color = ThemeManager.color(context, "accent")
        subPaint.textSize = Design3D.dp(context, 15).toFloat()
        canvas.drawText(pct, width / 2f, height / 2f - Design3D.dp(context, 34), subPaint)
    }
}
