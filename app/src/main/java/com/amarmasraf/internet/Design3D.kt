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

    /** Blend [from] toward [to] by [ratio] (0 = from, 1 = to), per ARGB channel. */
    fun blend(from: Int, to: Int, ratio: Float): Int {
        val r = ratio.coerceIn(0f, 1f)
        fun mix(a: Int, b: Int): Int = (a + (b - a) * r).toInt().coerceIn(0, 255)
        return Color.argb(
            mix(Color.alpha(from), Color.alpha(to)),
            mix(Color.red(from), Color.red(to)),
            mix(Color.green(from), Color.green(to)),
            mix(Color.blue(from), Color.blue(to))
        )
    }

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

    /** Varied jewel-tone pairs so list cards are colourful by default, never all one colour. */
    private val colourfulPairs = listOf(
        "#14B8A6" to "#134E4A", "#8B5CF6" to "#4C1D95", "#F97316" to "#7C2D12",
        "#EC4899" to "#831843", "#3B82F6" to "#1E3A8A", "#22C55E" to "#14532D",
        "#F59E0B" to "#78350F", "#6366F1" to "#312E81", "#06B6D4" to "#164E63",
        "#F43F5E" to "#881337"
    )

    fun colourfulAccent(index: Int): Int =
        Color.parseColor(colourfulPairs[((index % colourfulPairs.size) + colourfulPairs.size) % colourfulPairs.size].first)

    /** 3D colourful card face; each row index gets its own colour family. */
    fun colourful(context: Context, index: Int, radiusDp: Int = 24): GradientDrawable {
        val pair = colourfulPairs[((index % colourfulPairs.size) + colourfulPairs.size) % colourfulPairs.size]
        val light = Color.parseColor(pair.first)
        val deep = Color.parseColor(pair.second)
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(blend(light, Color.WHITE, 0.38f), light, deep, blend(deep, Color.BLACK, 0.38f))
        ).apply {
            cornerRadius = dp(context, radiusDp).toFloat()
            setStroke(dp(context, 2), Color.argb(160, 255, 255, 255))
        }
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

/**
 * Beautiful smooth curved line chart (Catmull-Rom spline, never straight segments)
 * with gradient area fill, glow, grid and peak/end dots.
 */
class SmoothChartView(context: Context) : View(context) {
    var values: List<Long> = emptyList()
        set(value) { field = value; invalidate() }
    var lineColor: Int = Color.WHITE
        set(value) { field = value; invalidate() }
    var formatValue: (Long) -> String = { it.toString() }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Design3D.bold }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(Design3D.dp(context, 240))
        setMeasuredDimension(width, Design3D.dp(context, 190))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (values.isEmpty()) return
        val padL = Design3D.dp(context, 10).toFloat()
        val padR = Design3D.dp(context, 10).toFloat()
        val padT = Design3D.dp(context, 26).toFloat()
        val padB = Design3D.dp(context, 18).toFloat()
        val w = width - padL - padR
        val h = height - padT - padB
        val maxValue = (values.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
        // soft grid
        gridPaint.color = Color.argb(55, 255, 255, 255)
        for (i in 0..3) {
            val y = padT + h * i / 3f
            canvas.drawLine(padL, y, padL + w, y, gridPaint)
        }
        val points = values.mapIndexed { i, v ->
            val x = if (values.size == 1) padL + w / 2f else padL + w * i / (values.size - 1)
            val y = padT + h * (1f - (v / maxValue).coerceIn(0f, 1f))
            android.graphics.PointF(x, y)
        }
        fun smoothPath(): android.graphics.Path {
            val path = android.graphics.Path()
            if (points.size == 1) {
                path.moveTo(padL, points[0].y); path.lineTo(padL + w, points[0].y); return path
            }
            path.moveTo(points[0].x, points[0].y)
            for (i in 0 until points.size - 1) {
                val p0 = points[maxOf(0, i - 1)]
                val p1 = points[i]
                val p2 = points[i + 1]
                val p3 = points[minOf(points.size - 1, i + 2)]
                val c1x = p1.x + (p2.x - p0.x) / 6f
                val c1y = p1.y + (p2.y - p0.y) / 6f
                val c2x = p2.x - (p3.x - p1.x) / 6f
                val c2y = p2.y - (p3.y - p1.y) / 6f
                path.cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
            }
            return path
        }
        val line = smoothPath()
        // gradient area under the curve
        val area = android.graphics.Path(line).apply {
            lineTo(padL + w, padT + h); lineTo(padL, padT + h); close()
        }
        fillPaint.shader = LinearGradient(
            0f, padT, 0f, padT + h,
            intArrayOf(Color.argb(150, Color.red(lineColor), Color.green(lineColor), Color.blue(lineColor)), Color.argb(8, Color.red(lineColor), Color.green(lineColor), Color.blue(lineColor))),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(area, fillPaint)
        // glow then crisp line
        glowPaint.color = Color.argb(90, Color.red(lineColor), Color.green(lineColor), Color.blue(lineColor))
        glowPaint.strokeWidth = Design3D.dp(context, 9).toFloat()
        canvas.drawPath(line, glowPaint)
        linePaint.color = lineColor
        linePaint.strokeWidth = Design3D.dp(context, 3).toFloat()
        canvas.drawPath(line, linePaint)
        // peak + last dots with white halo
        val peakIndex = values.indices.maxByOrNull { values[it] } ?: 0
        for (idx in listOf(peakIndex, values.size - 1).distinct()) {
            val pt = points[idx]
            dotPaint.color = Color.WHITE
            canvas.drawCircle(pt.x, pt.y, Design3D.dp(context, 6).toFloat(), dotPaint)
            dotPaint.color = lineColor
            canvas.drawCircle(pt.x, pt.y, Design3D.dp(context, 4).toFloat(), dotPaint)
        }
        // peak label
        labelPaint.color = Color.WHITE
        labelPaint.textSize = Design3D.dp(context, 12).toFloat()
        labelPaint.textAlign = Paint.Align.CENTER
        val peak = points[peakIndex]
        canvas.drawText(
            formatValue(values[peakIndex]),
            peak.x.coerceIn(padL + Design3D.dp(context, 34), padL + w - Design3D.dp(context, 34)),
            (peak.y - Design3D.dp(context, 12)).coerceAtLeast(Design3D.dp(context, 14).toFloat()),
            labelPaint
        )
    }
}
