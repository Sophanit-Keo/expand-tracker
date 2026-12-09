package com.expensetracker.ui.share

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.core.content.ContextCompat
import com.expensetracker.R
import com.expensetracker.data.AppCurrency
import com.expensetracker.data.Category
import com.expensetracker.ui.components.color
import com.expensetracker.ui.components.icon
import com.expensetracker.util.formatMoney
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Card designs to share. Sizes are the exported PNG's pixels; GIFs are half that. */
enum class ShareStyle(val width: Int, val height: Int, val transparent: Boolean = false) {
    CLASSIC(1080, 1350),
    OCEAN(1080, 1350),
    NIGHT(1080, 1350),
    RECEIPT(1080, 1350),
    STICKER(1080, 1080, transparent = true),
}

/** One category on a card; [category] is null for the folded "Other" slice. */
data class ShareCategory(val category: Category?, val label: String, val amount: Double, val share: Float)

/** One period's spending, as a card shows it. */
data class ShareCard(
    val currency: AppCurrency,
    val total: Double,
    val changePercent: Double?,
    val count: Int,
    val dailyAverage: Double,
    /** Largest first. */
    val categories: List<ShareCategory>,
    /** Per day for a week or month, per month for a year. */
    val series: List<Double>,
    /** Off: amounts become "•••" and categories show percentages, for sharing in public. */
    val showAmounts: Boolean = true,
) {
    /** The first [max] categories, folding the rest into one "Other" entry. */
    fun top(max: Int, otherLabel: String): List<ShareCategory> {
        if (categories.size <= max) return categories
        val rest = categories.drop(max - 1)
        return categories.take(max - 1) + ShareCategory(null, otherLabel, rest.sumOf { it.amount }, rest.sumOf { it.share.toDouble() }.toFloat())
    }
}

/** Every word on a card, already in the app's language. */
data class ShareTexts(
    val appName: String,
    val period: String,
    val spent: String,
    val change: String?,
    val chartTitle: String,
    val topCategories: String,
    val transactions: String,
    val dailyAverage: String,
    val topCategory: String,
    val total: String,
    val thanks: String,
    val other: String,
)

/**
 * Draws share cards with android.graphics, so the same code paints the on-screen preview, the PNG
 * and every GIF frame. Coordinates are in the card's own units (1080 wide), scaled to the target.
 */
class ShareCardRenderer(context: Context) {
    private val logoBack: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)?.mutate()
    private val logoFront: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)?.mutate()
    private val icons = HashMap<Category, Path>()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val path = Path()
    private val radii = FloatArray(8)
    private val bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val regular = Typeface.SANS_SERIF
    private val mono = Typeface.MONOSPACE
    private val monoBold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)

    /** Paints [style] filling [width]×[height] pixels of [canvas]; [progress] runs 0 → 1 through the animation. */
    fun draw(canvas: Canvas, style: ShareStyle, card: ShareCard, texts: ShareTexts, width: Int, height: Int, progress: Float) {
        val scale = width / style.width.toFloat()
        canvas.save()
        canvas.scale(scale, height / style.height.toFloat())
        val p = progress.coerceIn(0f, 1f)
        when (style) {
            ShareStyle.CLASSIC -> classic(canvas, card, texts, p)
            ShareStyle.OCEAN -> ocean(canvas, card, texts, p)
            ShareStyle.NIGHT -> night(canvas, card, texts, p)
            ShareStyle.RECEIPT -> receipt(canvas, card, texts, p)
            ShareStyle.STICKER -> sticker(canvas, card, texts, p)
        }
        canvas.restore()
    }

    // --- Styles --------------------------------------------------------------------------------

    private fun classic(c: Canvas, card: ShareCard, t: ShareTexts, p: Float) {
        c.drawColor(Color.WHITE)
        paint(LinearGradient(48f, 48f, 1032f, 540f, BLUE, NAVY, Shader.TileMode.CLAMP))
        c.drawRoundRect(48f, 48f, 1032f, 520f, 56f, 56f, fill)
        drawLogo(c, 924f, 88f, 68f)
        text(c, t.period, 104f, 148f, 42f, white(0.85f), medium, maxWidth = 780f)
        text(c, t.spent, 104f, 262f, 46f, white(0.8f), regular, maxWidth = 860f)
        val total = countUp(card, p)
        text(c, total, 100f, 390f, fit(total, 124f, 872f, bold), Color.WHITE, bold)
        t.change?.let { chip(c, it, 104f, 424f, white(0.18f * appear(p, 0.35f)), white(appear(p, 0.35f))) }

        text(c, t.chartTitle, 72f, 604f, 38f, INK, medium, maxWidth = 936f)
        bars(c, card.series, 72f, 636f, 1008f, 846f, p, BLUE, NAVY, TRACK)

        text(c, t.topCategories, 72f, 930f, 38f, INK, medium, maxWidth = 936f)
        card.top(3, t.other).forEachIndexed { i, item ->
            categoryRow(c, card, item, 72f, 962f + i * 92f, 1008f, stagger(p, i, 3), INK, TRACK)
        }
        footer(c, t.appName, 1294f, MUTED)
    }

    private fun ocean(c: Canvas, card: ShareCard, t: ShareTexts, p: Float) {
        paint(LinearGradient(0f, 0f, 1080f, 1350f, intArrayOf(BLUE, 0xFF1D4ED8.toInt(), NAVY), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP))
        c.drawRect(0f, 0f, 1080f, 1350f, fill)
        paint(color = white(0.07f))
        c.drawCircle(1000f, 110f, 260f, fill)
        c.drawCircle(70f, 1250f, 210f, fill)
        text(c, t.period, 72f, 140f, 42f, white(0.85f), medium, maxWidth = 820f)
        drawLogo(c, 940f, 84f, 68f)

        val cx = 540f
        val cy = 560f
        val r = 286f
        val slices = card.top(6, t.other)
        rect.set(cx - r, cy - r, cx + r, cy + r)
        paint(color = white(0.12f), stroke = 92f)
        c.drawArc(rect, 0f, 360f, false, fill)
        val drawnTo = 360f * ease(p / 0.8f)
        var start = 0f
        slices.forEach { slice ->
            val sweep = 360f * slice.share
            val visible = min(sweep, drawnTo - start)
            if (visible > 0.5f) {
                paint(color = sliceColor(slice), stroke = 92f)
                c.drawArc(rect, start - 90f + 0.8f, max(0.1f, visible - 1.6f), false, fill)
            }
            start += sweep
        }
        text(c, t.spent, cx, 512f, 36f, white(0.75f), regular, Paint.Align.CENTER, maxWidth = 380f)
        val total = countUp(card, p)
        text(c, total, cx, 600f, fit(total, 92f, 400f, bold), Color.WHITE, bold, Paint.Align.CENTER)
        t.change?.let { text(c, it, cx, 660f, fit(it, 30f, 420f, regular, min = 22f), white(0.8f * appear(p, 0.5f)), regular, Paint.Align.CENTER, maxWidth = 420f) }

        slices.forEachIndexed { i, slice ->
            val a = stagger(p, i, slices.size)
            val x = 72f + (i % 2) * 492f
            val y = 972f + (i / 2) * 84f
            paint(color = withAlpha(sliceColor(slice), a))
            c.drawCircle(x + 14f, y - 12f, 14f, fill)
            text(c, slice.label, x + 44f, y, 34f, white(0.92f * a), regular, maxWidth = 300f)
            text(c, percent(slice.share), x + 456f, y, 34f, white(a), bold, Paint.Align.RIGHT)
        }
        footer(c, t.appName, 1294f, white(0.8f))
    }

    private fun night(c: Canvas, card: ShareCard, t: ShareTexts, p: Float) {
        c.drawColor(NIGHT)
        paint(RadialGradient(170f, 1160f, 760f, withAlpha(BLUE, 0.35f), Color.TRANSPARENT, Shader.TileMode.CLAMP))
        c.drawRect(0f, 0f, 1080f, 1350f, fill)
        text(c, t.period, 72f, 140f, 42f, SKY, medium, maxWidth = 820f)
        drawLogo(c, 940f, 84f, 68f)
        text(c, t.spent, 72f, 246f, 44f, white(0.7f), regular, maxWidth = 936f)
        val total = countUp(card, p)
        text(c, total, 68f, 394f, fit(total, 148f, 940f, bold), Color.WHITE, bold)
        t.change?.let {
            val color = when {
                (card.changePercent ?: 0.0) < -0.5 -> 0xFF5EE0A6.toInt()
                (card.changePercent ?: 0.0) > 0.5 -> 0xFFFF9B9B.toInt()
                else -> white(0.7f)
            }
            text(c, it, 72f, 462f, 36f, withAlpha(color, appear(p, 0.4f)), medium, maxWidth = 936f)
        }
        val shader = LinearGradient(0f, 540f, 0f, 980f, SKY, BLUE, Shader.TileMode.CLAMP)
        bars(c, card.series, 72f, 540f, 1008f, 980f, p, Color.WHITE, null, white(0.15f), shader = shader)

        val stats = listOf(
            (card.count * ease(p / 0.8f)).roundToInt().toString() to t.transactions,
            money(card, card.dailyAverage * ease(p / 0.8f)) to t.dailyAverage,
            (card.categories.firstOrNull()?.label ?: "—") to t.topCategory,
        )
        stats.forEachIndexed { i, (value, label) ->
            val x = 72f + i * 320f
            text(c, value, x, 1094f, fit(value, 52f, 290f, bold), Color.WHITE, bold, maxWidth = 290f)
            text(c, label, x, 1142f, 30f, white(0.6f), regular, maxWidth = 290f)
        }
        footer(c, t.appName, 1294f, white(0.6f))
    }

    private fun receipt(c: Canvas, card: ShareCard, t: ShareTexts, p: Float) {
        c.drawColor(0xFFE3E9F5.toInt())
        val rows = card.top(6, t.other)
        // The paper is as long as its lines (like a real receipt), centred on the card.
        val paperBottom = 394f + rows.size * 58f + 460f
        c.save()
        c.translate(0f, (1350f - (paperBottom - 70f)) / 2f - 70f)
        val paper = zigzag(150f, 70f, 930f, paperBottom)
        c.save()
        c.translate(0f, 12f)
        paint(color = 0x1A0A1F5C)
        c.drawPath(paper, fill)
        c.restore()
        paint(color = Color.WHITE)
        c.drawPath(paper, fill)

        drawLogo(c, 504f, 112f, 72f)
        text(c, t.appName, 540f, 244f, 40f, PAPER_INK, monoBold, Paint.Align.CENTER, maxWidth = 700f)
        text(c, t.period, 540f, 294f, 30f, PAPER_MUTED, mono, Paint.Align.CENTER, maxWidth = 700f)
        dashed(c, 196f, 884f, 334f)

        val steps = rows.size + 3
        rows.forEachIndexed { i, row ->
            val a = stagger(p, i, steps, 0.3f)
            val y = 394f + i * 58f
            val value = if (card.showAmounts) formatMoney(row.amount, card.currency) else percent(row.share)
            text(c, value, 884f, y, 32f, withAlpha(PAPER_INK, a), mono, Paint.Align.RIGHT)
            val valueWidth = measure(value, 32f, mono)
            text(c, row.label, 196f, y, 32f, withAlpha(PAPER_INK, a), mono, maxWidth = max(160f, 640f - valueWidth))
        }
        var y = 394f + rows.size * 58f - 20f
        dashed(c, 196f, 884f, y)
        val totalAlpha = stagger(p, rows.size, steps, 0.3f)
        y += 64f
        text(c, t.total, 196f, y, 42f, withAlpha(PAPER_INK, totalAlpha), monoBold, maxWidth = 330f)
        text(c, countUp(card, p), 884f, y, fit(countUp(card, 1f), 42f, 420f, monoBold), withAlpha(PAPER_INK, totalAlpha), monoBold, Paint.Align.RIGHT)
        val detailAlpha = stagger(p, rows.size + 1, steps, 0.3f)
        y += 56f
        text(c, t.transactions, 196f, y, 30f, withAlpha(PAPER_MUTED, detailAlpha), mono, maxWidth = 460f)
        text(c, card.count.toString(), 884f, y, 30f, withAlpha(PAPER_MUTED, detailAlpha), mono, Paint.Align.RIGHT)
        y += 46f
        text(c, t.dailyAverage, 196f, y, 30f, withAlpha(PAPER_MUTED, detailAlpha), mono, maxWidth = 460f)
        text(c, money(card, card.dailyAverage), 884f, y, 30f, withAlpha(PAPER_MUTED, detailAlpha), mono, Paint.Align.RIGHT)
        y += 40f
        dashed(c, 196f, 884f, y)

        val barcodeAlpha = stagger(p, rows.size + 2, steps, 0.3f)
        barcode(c, card, 300f, y + 44f, 780f, y + 140f, withAlpha(PAPER_INK, barcodeAlpha))
        text(c, t.thanks, 540f, y + 204f, 30f, withAlpha(PAPER_MUTED, barcodeAlpha), mono, Paint.Align.CENTER, maxWidth = 700f)
        c.restore()
    }

    /** No background: white text and bars with a soft shadow, to place on any photo. */
    private fun sticker(c: Canvas, card: ShareCard, t: ShareTexts, p: Float) {
        drawLogo(c, 72f, 64f, 92f)
        text(c, t.appName, 188f, 126f, 40f, Color.WHITE, bold, maxWidth = 820f, shadow = true)
        text(c, t.spent, 72f, 300f, 46f, white(0.95f), medium, maxWidth = 936f, shadow = true)
        val total = countUp(card, p)
        text(c, total, 68f, 470f, fit(total, 172f, 940f, bold), Color.WHITE, bold, shadow = true)
        t.change?.let { text(c, it, 72f, 540f, 38f, white(0.95f * appear(p, 0.4f)), medium, maxWidth = 936f, shadow = true) }
        bars(c, card.series, 72f, 600f, 1008f, 900f, p, white(0.96f), null, white(0.5f), shadow = true)
        text(c, t.period, 72f, 990f, 40f, white(0.9f), medium, maxWidth = 936f, shadow = true)
    }

    // --- Pieces --------------------------------------------------------------------------------

    /** Columns growing one after another, with rounded tops; the tallest can take [highlight]. */
    private fun bars(
        c: Canvas,
        values: List<Double>,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        p: Float,
        color: Int,
        highlight: Int?,
        baseline: Int,
        shader: Shader? = null,
        shadow: Boolean = false,
    ) {
        paint(color = baseline)
        c.drawRect(left, bottom, right, bottom + 3f, fill)
        val max = values.maxOrNull()?.takeIf { it > 0 } ?: return
        val slot = (right - left) / values.size
        val width = (slot * 0.62f).coerceIn(4f, 56f)
        val radius = min(12f, width / 2)
        val tallest = values.indexOf(max)
        values.forEachIndexed { i, value ->
            if (value <= 0) return@forEachIndexed
            val h = (value / max).toFloat() * (bottom - top) * stagger(p, i, values.size, 0.45f)
            if (h < 1f) return@forEachIndexed
            val cx = left + slot * i + slot / 2
            paint(color = if (i == tallest && highlight != null) highlight else color, shader = shader, shadow = shadow)
            roundTop(c, cx - width / 2, bottom - h, cx + width / 2, bottom, radius)
        }
    }

    private fun categoryRow(c: Canvas, card: ShareCard, item: ShareCategory, x: Float, y: Float, right: Float, a: Float, ink: Int, track: Int) {
        val color = sliceColor(item)
        paint(color = withAlpha(color, 0.15f))
        c.drawCircle(x + 32f, y + 32f, 32f, fill)
        drawIcon(c, item.category ?: Category.OTHER, x + 32f, y + 32f, 34f, color)
        val value = if (card.showAmounts) formatMoney(item.amount, card.currency) else percent(item.share)
        text(c, value, right, y + 28f, 34f, ink, bold, Paint.Align.RIGHT)
        text(c, item.label, x + 84f, y + 28f, 34f, ink, medium, maxWidth = max(160f, right - x - 120f - measure(value, 34f, bold)))
        paint(color = track)
        c.drawRoundRect(x + 84f, y + 46f, right, y + 58f, 6f, 6f, fill)
        val w = (right - x - 84f) * item.share * a
        if (w > 1f) {
            paint(color = color)
            c.drawRoundRect(x + 84f, y + 46f, x + 84f + w, y + 58f, 6f, 6f, fill)
        }
    }

    private fun chip(c: Canvas, label: String, x: Float, y: Float, background: Int, foreground: Int) {
        val width = min(measure(label, 32f, medium), 820f) + 48f
        paint(color = background)
        c.drawRoundRect(x, y, x + width, y + 60f, 30f, 30f, fill)
        text(c, label, x + 24f, y + 41f, 32f, foreground, medium, maxWidth = 820f)
    }

    private fun footer(c: Canvas, appName: String, baseline: Float, color: Int) {
        drawLogo(c, 72f, baseline - 40f, 52f)
        text(c, appName, 140f, baseline, 32f, color, medium, maxWidth = 860f)
    }

    private fun dashed(c: Canvas, left: Float, right: Float, y: Float) {
        paint(color = 0xFFB4BCCB.toInt(), stroke = 3f)
        fill.pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
        c.drawLine(left, y, right, y, fill)
        fill.pathEffect = null
    }

    /** Bars of a barcode that depend on the card, so each receipt looks its own. */
    private fun barcode(c: Canvas, card: ShareCard, left: Float, top: Float, right: Float, bottom: Float, color: Int) {
        var seed = (card.total * 100).toLong() xor (card.count.toLong() shl 20) or 1L
        fun next(n: Int): Int {
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            return ((seed ushr 33) % n).toInt()
        }
        paint(color = color)
        var x = left
        while (x < right) {
            val w = 3f + next(8)
            c.drawRect(x, top, min(x + w, right), bottom, fill)
            x += w + 4f + next(6)
        }
    }

    private fun zigzag(left: Float, top: Float, right: Float, bottom: Float, tooth: Float = 30f, depth: Float = 16f): Path {
        val n = ((right - left) / tooth).roundToInt()
        val step = (right - left) / n
        return Path().apply {
            moveTo(left, top + depth)
            for (i in 0 until n) {
                lineTo(left + step * i + step / 2, top)
                lineTo(left + step * (i + 1), top + depth)
            }
            lineTo(right, bottom - depth)
            for (i in 0 until n) {
                lineTo(right - step * i - step / 2, bottom)
                lineTo(right - step * (i + 1), bottom - depth)
            }
            close()
        }
    }

    private fun roundTop(c: Canvas, left: Float, top: Float, right: Float, bottom: Float, radius: Float) {
        val r = min(radius, bottom - top)
        radii.fill(0f)
        for (i in 0..3) radii[i] = r
        path.reset()
        rect.set(left, top, right, bottom)
        path.addRoundRect(rect, radii, Path.Direction.CW)
        c.drawPath(path, fill)
    }

    /** The app icon: its two adaptive-icon layers, cropped to a rounded square like a launcher. */
    private fun drawLogo(c: Canvas, x: Float, y: Float, size: Float) {
        val back = logoBack ?: return
        val front = logoFront ?: return
        c.save()
        path.reset()
        path.addRoundRect(x, y, x + size, y + size, size * 0.24f, size * 0.24f, Path.Direction.CW)
        c.clipPath(path)
        val full = size * 108f / 72f
        val left = (x + size / 2 - full / 2).roundToInt()
        val top = (y + size / 2 - full / 2).roundToInt()
        val end = full.roundToInt()
        back.setBounds(left, top, left + end, top + end)
        back.draw(c)
        front.setBounds(left, top, left + end, top + end)
        front.draw(c)
        c.restore()
    }

    private fun drawIcon(c: Canvas, category: Category, cx: Float, cy: Float, size: Float, color: Int) {
        val icon = icons.getOrPut(category) {
            Path().also { combined ->
                fun walk(group: VectorGroup) {
                    for (node in group) {
                        when (node) {
                            is VectorPath -> combined.addPath(PathParser().addPathNodes(node.pathData).toPath().asAndroidPath())
                            is VectorGroup -> walk(node)
                        }
                    }
                }
                walk(category.icon.root)
            }
        }
        c.save()
        c.translate(cx - size / 2, cy - size / 2)
        c.scale(size / 24f, size / 24f)
        paint(color = color)
        c.drawPath(icon, fill)
        c.restore()
    }

    private fun text(
        c: Canvas,
        value: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        face: Typeface,
        align: Paint.Align = Paint.Align.LEFT,
        maxWidth: Float = Float.MAX_VALUE,
        shadow: Boolean = false,
    ) {
        if (Color.alpha(color) == 0 || value.isEmpty()) return
        text.reset()
        text.isAntiAlias = true
        text.textSize = size
        text.typeface = face
        text.color = color
        text.textAlign = align
        if (shadow) text.setShadowLayer(14f, 0f, 4f, withAlpha(Color.BLACK, 0.45f * Color.alpha(color) / 255f))
        val shown = if (text.measureText(value) > maxWidth) TextUtils.ellipsize(value, text, maxWidth, TextUtils.TruncateAt.END).toString() else value
        c.drawText(shown, x, y, text)
    }

    private fun measure(value: String, size: Float, face: Typeface): Float {
        text.reset()
        text.textSize = size
        text.typeface = face
        return text.measureText(value)
    }

    /** The largest size from [start] down to [min] at which [value] fits in [maxWidth]. */
    private fun fit(value: String, start: Float, maxWidth: Float, face: Typeface, min: Float = 24f): Float {
        var size = start
        while (size > min && measure(value, size, face) > maxWidth) size -= 2f
        return size
    }

    private fun paint(shader: Shader? = null, color: Int = Color.BLACK, stroke: Float = 0f, shadow: Boolean = false) {
        fill.reset()
        fill.isAntiAlias = true
        fill.color = color
        fill.shader = shader
        if (stroke > 0f) {
            fill.style = Paint.Style.STROKE
            fill.strokeWidth = stroke
        }
        if (shadow) fill.setShadowLayer(14f, 0f, 4f, withAlpha(Color.BLACK, 0.4f))
    }

    private fun sliceColor(slice: ShareCategory): Int = slice.category?.color(false)?.toArgb() ?: 0xFF9AA6BF.toInt()

    private fun countUp(card: ShareCard, p: Float) = money(card, card.total * ease(p / 0.7f))

    private fun money(card: ShareCard, value: Double) = if (card.showAmounts) formatMoney(value, card.currency) else "•••"

    private fun percent(share: Float) = "${(share * 100).roundToInt()}%"

    private companion object {
        const val BLUE = 0xFF2F7BFF.toInt()
        const val NAVY = 0xFF0A1F5C.toInt()
        const val SKY = 0xFF38BDF8.toInt()
        const val NIGHT = 0xFF0B1226.toInt()
        const val INK = 0xFF0F1A33.toInt()
        const val MUTED = 0xFF4A5672.toInt()
        const val TRACK = 0xFFE6ECF7.toInt()
        const val PAPER_INK = 0xFF16181D.toInt()
        const val PAPER_MUTED = 0xFF5B6270.toInt()

        fun ease(t: Float): Float = 1f - (1f - t.coerceIn(0f, 1f)).pow(3)

        /** Element [i] of [n] animates during its own part of the timeline, the next starting a little later. */
        fun stagger(p: Float, i: Int, n: Int, span: Float = 0.5f): Float {
            val start = if (n <= 1) 0f else i * (1f - span) / (n - 1)
            return ease((p - start) / span)
        }

        fun appear(p: Float, at: Float) = ease((p - at) / 0.3f)

        fun white(alpha: Float) = withAlpha(Color.WHITE, alpha)

        fun withAlpha(color: Int, alpha: Float): Int =
            (color and 0x00FFFFFF) or ((Color.alpha(color) * alpha.coerceIn(0f, 1f)).roundToInt() shl 24)
    }
}
