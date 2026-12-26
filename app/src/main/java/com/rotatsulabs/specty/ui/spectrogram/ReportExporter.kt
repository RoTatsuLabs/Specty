package com.rotatsulabs.specty.ui.spectrogram

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.rotatsulabs.specty.BuildConfig
import com.rotatsulabs.specty.audio.AnalysisResult
import com.rotatsulabs.specty.audio.FreqScale
import com.rotatsulabs.specty.audio.Verdict
import com.rotatsulabs.specty.ui.components.Fmt
import java.text.DateFormat
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** The colours of the app's current theme, so the exported image looks like the screen it came from. */
class ReportTheme(
    val surface: Int, val card: Int, val onSurface: Int, val onMuted: Int, val outline: Int,
    val primary: Int, val primaryContainer: Int, val onPrimaryContainer: Int,
    val secondaryContainer: Int, val onSecondaryContainer: Int,
    val tertiaryContainer: Int, val onTertiaryContainer: Int,
    val verdict: Int, val onVerdict: Int,
) {
    companion object {
        fun of(s: ColorScheme, verdict: Pair<Color, Color>) = ReportTheme(
            s.surface.toArgb(), s.surfaceContainer.toArgb(), s.onSurface.toArgb(), s.onSurfaceVariant.toArgb(), s.outlineVariant.toArgb(),
            s.primary.toArgb(), s.primaryContainer.toArgb(), s.onPrimaryContainer.toArgb(),
            s.secondaryContainer.toArgb(), s.onSecondaryContainer.toArgb(),
            s.tertiaryContainer.toArgb(), s.onTertiaryContainer.toArgb(),
            verdict.first.toArgb(), verdict.second.toArgb(),
        )
    }
}

/** The spectrogram's heat map and what its axes need, made once so changing the options re-lays the report out quickly. */
class ReportInput internal constructor(
    internal val heat: Bitmap,
    internal val legend: IntArray,
    internal val spec: SpecOptions,
    internal val caption: String,
    internal val cover: Bitmap? = null,
)

/**
 * Draws the analysis result as one compact image: the cover beside the title, the verdict with its notes on one card,
 * the measurements as a tight grid and the spectrogram filling whatever height is left. The canvas has a fixed shape
 * ([ReportAspect]): 9:16 is a single column, the other two put the graphs beside the facts. Nothing is stretched to
 * fill or cut off; when the chosen sections would not fit, everything is drawn a little smaller.
 */
object ReportExporter {
    /** The smallest the spectrogram card may get, in dp, before the rest of the report shrinks instead. */
    private const val MIN_SPECTROGRAM = 210f
    /** A single column is never wider than this, so a wide canvas does not pull it apart. */
    private const val MAX_COLUMN = 460f

    /** The measurable blocks, in reading order. */
    private enum class Slot { Title, Note, Verdict, Metrics, Loudness, Spectrogram }

    /** A block that has been measured: how tall it is, and how to draw it at a given left and top. */
    private class Laid(val height: Float, val draw: (Canvas, Float, Float) -> Unit)

    /** Everything that depends on the scale: dp to pixels, and the paints in the theme's colours. */
    private class Ink(val u: Float, val theme: ReportTheme) {
        fun dp(v: Float) = v * u

        fun weight(w: Int): Typeface = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> Typeface.create(Typeface.DEFAULT, w, false)
            w >= 700 -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            w >= 500 -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            else -> Typeface.DEFAULT
        }

        fun text(sp: Float, color: Int, w: Int = 400, tracking: Float = 0f) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = dp(sp); typeface = weight(w); letterSpacing = tracking
        }

        fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

        fun round(c: Canvas, r: RectF, radius: Float, paint: Paint) = c.drawRoundRect(r, dp(radius), dp(radius), paint)

        fun lines(text: String, paint: TextPaint, width: Float, max: Int, spacing: Float = 1.1f): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
                .setMaxLines(max).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0f, spacing).build()

        fun cut(text: String, paint: TextPaint, width: Float) = TextUtils.ellipsize(text, paint, width, TextUtils.TruncateAt.END).toString()
    }

    /** Renders the heat map once. The result is reused for every [render] of the same analysis. */
    suspend fun prepare(context: Context, result: AnalysisResult): ReportInput {
        val cover = com.rotatsulabs.specty.data.CoverArt.load(context, result.uri, 512)
        val prefs = context.getSharedPreferences("specty", Context.MODE_PRIVATE)
        val palette = SpectrogramPalette.entries[prefs.getInt("spectrogram_palette", 0).coerceIn(0, SpectrogramPalette.entries.lastIndex)]
        val options = SpecOptions.load(prefs)
        val spec = result.spectrogram
        val heat = SpectrogramRenderer.render(spec, 0, palette, options)
        val legend = SpectrogramRenderer.gradientColors(palette, 16).map { it.toArgb() }.toIntArray()
        val caption = "${spec.displayLabels[0]}  ·  ${Fmt.kHz(spec.sampleRate.toDouble())}  ·  FFT ${spec.fftSize}  ·  ${palette.label}" +
            if (options.log) "  ·  log scale" else ""
        return ReportInput(heat, legend, options, caption, cover)
    }

    fun render(input: ReportInput, result: AnalysisResult, theme: ReportTheme, options: ReportOptions, note: String = ""): Bitmap {
        val aspect = options.aspect
        val width = aspect.width
        val height = aspect.height
        // How many dp the canvas is across, which sets how large everything reads on it.
        val base = width / when (aspect) {
            ReportAspect.Portrait -> 400f
            ReportAspect.Square -> 540f
            ReportAspect.Landscape -> 800f
        }

        val column = buildList {
            add(Slot.Title)
            if (note.isNotBlank()) add(Slot.Note)
            if (options.has(ReportSection.Verdict)) add(Slot.Verdict)
            if (options.has(ReportSection.KeyLevels) || options.has(ReportSection.Measurements)) add(Slot.Metrics)
            if (options.has(ReportSection.Loudness)) add(Slot.Loudness)
            if (options.has(ReportSection.Spectrogram)) add(Slot.Spectrogram)
        }
        val graphs = column.filter { it == Slot.Loudness || it == Slot.Spectrogram }
        val split = aspect != ReportAspect.Portrait && graphs.isNotEmpty()

        class Pane(val x: Float, val width: Float, val slots: List<Slot>)

        fun panes(k: Ink): List<Pane> {
            val pad = k.dp(16f)
            if (!split) {
                val w = minOf(width - 2 * pad, k.dp(MAX_COLUMN))
                return listOf(Pane((width - w) / 2f, w, column))
            }
            val left = (width - 3 * pad) * 0.44f
            return listOf(Pane(pad, left, column - graphs.toSet()), Pane(pad * 2 + left, width - 3 * pad - left, graphs))
        }

        val footerOn = options.has(ReportSection.Footer)
        fun gap(k: Ink) = k.dp(10f)
        fun top(k: Ink) = k.dp(16f)
        fun bottom(k: Ink) = k.dp(16f) + if (footerOn) k.dp(22f) else 0f
        fun stack(blocks: List<Laid>, between: Float) = blocks.sumOf { it.height.toDouble() }.toFloat() + between * (blocks.size - 1).coerceAtLeast(0)
        // The spectrogram follows the room it is given: at least its minimum, else all the other blocks leave.
        fun laid(k: Ink, pane: Pane): List<Laid> {
            val others = pane.slots.filter { it != Slot.Spectrogram }
                .mapNotNull { build(it, k, pane.width, input, result, options, note.trim()) }
            if (Slot.Spectrogram !in pane.slots) return others
            val room = height - top(k) - bottom(k) - stack(others, gap(k)) - if (others.isEmpty()) 0f else gap(k)
            return others + spectrogram(k, pane.width, input, result, max(room, k.dp(MIN_SPECTROGRAM)))
        }

        val scale = ReportFit.scale(height.toFloat()) { s ->
            val k = Ink(base * s, theme)
            top(k) + bottom(k) + panes(k).maxOf { pane ->
                val rest = stack(laid(k, pane.let { Pane(it.x, it.width, it.slots - Slot.Spectrogram) }), gap(k))
                if (Slot.Spectrogram in pane.slots) rest + gap(k) + k.dp(MIN_SPECTROGRAM) else rest
            }
        }
        // With a spectrogram the spare height is its to use; without one the text may grow to fill it.
        val k = Ink(base * if (options.has(ReportSection.Spectrogram)) scale.coerceAtMost(1f) else scale, theme)

        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(theme.surface)
        val room = height - top(k) - bottom(k)
        for (pane in panes(k)) {
            val blocks = laid(k, pane)
            val spare = room - stack(blocks, gap(k))
            val extra = ReportFit.extraGap(spare, blocks.size, k.dp(12f))
            // A column that does not reach the bottom sits in the middle instead of hanging from the top.
            var y = top(k) + max(0f, spare - extra * (blocks.size - 1).coerceAtLeast(0)) / 2f
            for (b in blocks) {
                b.draw(c, pane.x, y)
                y += b.height + gap(k) + extra
            }
        }
        if (footerOn) {
            val foot = k.text(9.5f, theme.onMuted, 600, 0.02f)
            val label = "Specty ${BuildConfig.VERSION_NAME}  ·  analysed on this device"
            val barW = k.dp(2.4f)
            val markW = barW * 5
            val left = (width - markW - k.dp(6f) - foot.measureText(label)) / 2f
            val line = height - k.dp(13f)
            // The app's three sound bars, small, in the theme's accent.
            val accent = k.fill(theme.primary)
            listOf(5.5f, 9f, 7f).forEachIndexed { i, h ->
                val bx = left + i * barW * 2
                c.drawRoundRect(RectF(bx, line - k.dp(h), bx + barW, line), barW / 2, barW / 2, accent)
            }
            c.drawText(label, left + markW + k.dp(6f), line, foot)
        }
        return out
    }

    private fun build(slot: Slot, k: Ink, w: Float, input: ReportInput, result: AnalysisResult, options: ReportOptions, note: String): Laid? = when (slot) {
        Slot.Title -> title(k, w, result, input.cover.takeIf { options.has(ReportSection.Cover) }, options.has(ReportSection.Details))
        Slot.Note -> note(k, w, note)
        Slot.Verdict -> verdict(k, w, result)
        Slot.Metrics -> metrics(k, w, result, options.has(ReportSection.KeyLevels), options.has(ReportSection.Measurements))
        Slot.Loudness -> loudness(k, w, result)
        // Placed by [render], which knows how much height is left for it.
        Slot.Spectrogram -> null
    }

    /** The cover with the title, who made it and, with [details], the file facts beside it. */
    private fun title(k: Ink, w: Float, result: AnalysisResult, cover: Bitmap?, details: Boolean): Laid {
        val info = result.info
        fun tag(key: String) = info.tags.firstOrNull { it.first.equals(key, ignoreCase = true) }?.second?.trim()?.takeIf { it.isNotEmpty() }
        val art = if (cover != null) minOf(w * 0.28f, k.dp(92f)) else 0f
        val textX = if (cover != null) art + k.dp(14f) else 0f
        val textW = w - textX
        val title = k.lines(info.title, k.text(19f, k.theme.onSurface, 800, -0.015f), textW, 2)
        val by = listOfNotNull(tag("artist"), tag("album")).joinToString("  ·  ")
        val byline = by.takeIf { it.isNotEmpty() }?.let { k.lines(it, k.text(12f, k.theme.onMuted, 600), textW, 1) }
        val facts = if (!details) null else {
            val all = ReportFacts.chips(result.info) + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date())
            k.lines(all.joinToString("  ·  "), k.text(10.5f, k.theme.primary, 700), textW, 2, 1.2f)
        }
        val parts = listOfNotNull(title, byline, facts)
        val textH = parts.sumOf { it.height }.toFloat() + k.dp(4f) * (parts.size - 1)
        val h = max(art, textH)
        return Laid(h) { c, x, y ->
            if (cover != null) {
                val r = RectF(x, y + (h - art) / 2f, x + art, y + (h + art) / 2f)
                c.save()
                c.clipPath(Path().apply { addRoundRect(r, k.dp(18f), k.dp(18f), Path.Direction.CW) })
                c.drawBitmap(cover, null, r, Paint(Paint.FILTER_BITMAP_FLAG))
                c.restore()
            }
            var ty = y + (h - textH) / 2f
            for (part in parts) {
                c.save(); c.translate(x + textX, ty); part.draw(c); c.restore()
                ty += part.height + k.dp(4f)
            }
        }
    }

    /** The caption the person typed, in a quiet card of its own. */
    private fun note(k: Ink, w: Float, text: String): Laid {
        val pad = k.dp(12f)
        val layout = k.lines(text, k.text(11.5f, k.theme.onSurface, 500), w - 2 * pad, 4, 1.25f)
        val h = layout.height + 2 * pad
        return Laid(h) { c, x, y ->
            k.round(c, RectF(x, y, x + w, y + h), 18f, k.fill(k.theme.card))
            c.save(); c.translate(x + pad, y + pad); layout.draw(c); c.restore()
        }
    }

    /** One card in the verdict's colour: the badge and headline, with the explanation under them. */
    private fun verdict(k: Ink, w: Float, result: AnalysisResult): Laid {
        val report = result.authenticity
        val pad = k.dp(14f)
        val badge = k.dp(30f)
        val headW = w - 2 * pad - badge - k.dp(10f)
        val head = k.lines(ReportFacts.headline(report.verdict), k.text(14f, k.theme.onVerdict, 800), headW, 3)
        val confidence = report.evidence?.english?.let { k.lines(it, k.text(10f, k.theme.onVerdict, 700).apply { alpha = 190 }, headW, 1) }
        val headH = max(badge, (head.height + (confidence?.height ?: 0)).toFloat())
        val why = k.lines(report.note, k.text(10.5f, k.theme.onVerdict, 500), w - 2 * pad, 4, 1.25f)
        val h = pad + headH + k.dp(8f) + why.height + pad
        return Laid(h) { c, x, y ->
            k.round(c, RectF(x, y, x + w, y + h), 22f, k.fill(k.theme.verdict))
            drawBadge(k, c, x + pad + badge / 2f, y + pad + headH / 2f, badge / 2f, report.verdict)
            val tx = x + pad + badge + k.dp(10f)
            val ty = y + pad + (headH - head.height - (confidence?.height ?: 0)) / 2f
            c.save(); c.translate(tx, ty); head.draw(c); c.restore()
            confidence?.let { c.save(); c.translate(tx, ty + head.height); it.draw(c); c.restore() }
            c.save(); c.translate(x + pad, y + pad + headH + k.dp(8f)); why.draw(c); c.restore()
        }
    }

    /** A scalloped badge with a tick for a clean file, an exclamation mark for a problem, an "i" otherwise. */
    private fun drawBadge(k: Ink, c: Canvas, cx: Float, cy: Float, radius: Float, verdict: Verdict) {
        val path = Path()
        val steps = 144
        for (i in 0..steps) {
            val a = 2.0 * PI * i / steps
            val r = radius * (0.93f + 0.07f * cos(12 * a).toFloat())
            val px = cx + r * cos(a).toFloat()
            val py = cy + r * sin(a).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        c.drawPath(path, k.fill(k.theme.onVerdict).apply { alpha = 36 })
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = k.theme.onVerdict; style = Paint.Style.STROKE; strokeWidth = k.dp(3.4f)
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val u = radius / 24f
        when (verdict) {
            Verdict.GENUINE, Verdict.HI_RES -> c.drawPath(
                Path().apply { moveTo(cx - 9 * u, cy + u); lineTo(cx - 2 * u, cy + 8 * u); lineTo(cx + 10 * u, cy - 6 * u) }, stroke,
            )
            Verdict.LOSSY_SOURCE, Verdict.POSSIBLE_LOSSY_SOURCE, Verdict.UPSAMPLED, Verdict.DAMAGED -> {
                c.drawLine(cx, cy - 10 * u, cx, cy + 2 * u, stroke)
                c.drawPoint(cx, cy + 9 * u, stroke)
            }
            else -> {
                c.drawPoint(cx, cy - 9 * u, stroke)
                c.drawLine(cx, cy - 2 * u, cx, cy + 10 * u, stroke)
            }
        }
    }

    /** Every measurement as a tight grid of tiles, the three headline ones tonal. */
    private fun metrics(k: Ink, w: Float, result: AnalysisResult, keyLevels: Boolean, more: Boolean): Laid? {
        val theme = k.theme
        val headline = if (keyLevels) ReportFacts.keyLevels(result.levels) else emptyList()
        val all = headline + if (more) ReportFacts.moreMeasurements(result.levels) else emptyList()
        if (all.isEmpty()) return null
        val across = if (w < k.dp(280f)) 2 else 3
        val rows = all.chunked(across)
        val gap = k.dp(4f)
        val tileH = k.dp(42f)
        val tonal = listOf(
            theme.primaryContainer to theme.onPrimaryContainer,
            theme.secondaryContainer to theme.onSecondaryContainer,
            theme.tertiaryContainer to theme.onTertiaryContainer,
        )
        return Laid(rows.size * (tileH + gap) - gap) { c, x, y ->
            all.forEachIndexed { i, m ->
                val row = i / across
                val inRow = rows[row].size
                val tileW = (w - gap * (inRow - 1)) / inRow
                val tx = x + (i % across) * (tileW + gap)
                val ty = y + row * (tileH + gap)
                val (bg, fg) = if (i < headline.size) tonal[i % tonal.size] else theme.card to theme.onSurface
                k.round(c, RectF(tx, ty, tx + tileW, ty + tileH), 12f, k.fill(bg))
                val label = k.text(8.5f, fg, 600, 0.02f).apply { alpha = 180 }
                val value = k.text(14f, fg, 800)
                val inner = tileW - k.dp(16f)
                c.drawText(k.cut(m.label, label, inner), tx + k.dp(9f), ty + k.dp(16f), label)
                c.drawText(k.cut(if (m.unit.isEmpty()) m.value else "${m.value} ${m.unit}", value, inner), tx + k.dp(9f), ty + k.dp(33f), value)
            }
        }
    }

    private fun loudness(k: Ink, w: Float, result: AnalysisResult): Laid? {
        val timeline = result.levels.timeline?.takeIf { it.points >= 2 } ?: return null
        val theme = k.theme
        val pad = k.dp(12f)
        val h = k.dp(92f)
        val heading = k.text(11.5f, theme.onSurface, 700)
        val small = k.text(8.5f, theme.onMuted, 600, 0.02f)
        val lo = timeline.loudness.min().coerceAtMost(-40f)
        val hi = max(timeline.loudness.max(), lo + 6f)
        return Laid(h) { c, x, y ->
            k.round(c, RectF(x, y, x + w, y + h), 18f, k.fill(theme.card))
            c.drawText("Loudness over time", x + pad, y + k.dp(19f), heading)
            val box = RectF(x + pad + k.dp(20f), y + k.dp(28f), x + w - pad, y + h - k.dp(18f))
            val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.outline; strokeWidth = k.dp(0.6f); style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(k.dp(3f), k.dp(3f)), 0f)
            }
            small.textAlign = Paint.Align.RIGHT
            for (v in listOf(hi, lo)) {
                val gy = box.bottom - box.height() * ((v - lo) / (hi - lo))
                c.drawLine(box.left, gy, box.right, gy, grid)
                c.drawText("%.0f".format(v), box.left - k.dp(4f), gy + k.dp(3f), small)
            }
            val line = Path()
            timeline.loudness.forEachIndexed { i, v ->
                val px = box.left + box.width() * i / (timeline.points - 1)
                val py = box.bottom - box.height() * ((v - lo) / (hi - lo))
                if (i == 0) line.moveTo(px, py) else line.lineTo(px, py)
            }
            val area = Path(line).apply { lineTo(box.right, box.bottom); lineTo(box.left, box.bottom); close() }
            c.drawPath(area, k.fill(theme.primary).apply { alpha = 40 })
            c.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.primary; style = Paint.Style.STROKE; strokeWidth = k.dp(1.6f); strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
            })
            small.textAlign = Paint.Align.LEFT
            c.drawText("0:00", box.left, y + h - k.dp(7f), small)
            small.textAlign = Paint.Align.RIGHT
            c.drawText(Fmt.duration(timeline.durationSec), box.right, y + h - k.dp(7f), small)
            c.drawText("LUFS", x + w - pad, y + k.dp(19f), small)
        }
    }

    /** The spectrogram card at exactly [h] tall: the plot takes all of it but the heading, the axes and the legend. */
    private fun spectrogram(k: Ink, w: Float, input: ReportInput, result: AnalysisResult, h: Float): Laid {
        val theme = k.theme
        val spec = result.spectrogram
        val log = input.spec.log
        val pad = k.dp(12f)
        val heading = k.text(11.5f, theme.onSurface, 700)
        val small = k.text(8.5f, theme.onMuted, 600, 0.02f)
        return Laid(h) { c, x, y ->
            k.round(c, RectF(x, y, x + w, y + h), 18f, k.fill(theme.card))
            c.drawText("Spectrogram", x + pad, y + k.dp(19f), heading)
            small.textAlign = Paint.Align.LEFT
            c.drawText(k.cut(input.caption, small, w - 2 * pad), x + pad, y + k.dp(32f), small)
            val plot = RectF(x + pad + k.dp(20f), y + k.dp(40f), x + w - pad, y + h - k.dp(44f))
            c.save()
            c.clipPath(Path().apply { addRoundRect(plot, k.dp(8f), k.dp(8f), Path.Direction.CW) })
            c.drawColor(0xFF000000.toInt())
            c.drawBitmap(input.heat, null, plot, Paint(Paint.FILTER_BITMAP_FLAG))

            val grid = Paint().apply { color = 0x24FFFFFF; strokeWidth = k.dp(0.6f) }
            val nyquist = spec.sampleRate / 2.0
            fun atHz(hz: Double) = plot.bottom - plot.height() * FreqScale.hzToFrac(hz, nyquist, log).toFloat()
            val ticks = FreqScale.ticks(nyquist, log)
            for (hz in ticks) c.drawLine(plot.left, atHz(hz), plot.right, atHz(hz), grid)
            val duration = spec.durationSec
            val step = listOf(5, 10, 15, 30, 60, 120, 300, 600).firstOrNull { duration / it <= 6.0 } ?: 600
            val times = (0..duration.toInt() step step).toList()
            fun atSecond(t: Int) = plot.left + plot.width() * (t / duration).toFloat()
            for (t in times) c.drawLine(atSecond(t), plot.top, atSecond(t), plot.bottom, grid)
            val cutoff = result.authenticity.cutoffHz
            if (input.spec.cutoffLine && cutoff != null && cutoff < nyquist * 0.99) {
                val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xE6FFFFFF.toInt(); strokeWidth = k.dp(1f); style = Paint.Style.STROKE
                    pathEffect = DashPathEffect(floatArrayOf(k.dp(7f), k.dp(5f)), 0f)
                }
                c.drawLine(plot.left, atHz(cutoff), plot.right, atHz(cutoff), dash)
                val tag = k.text(8.5f, 0xFFFFFFFF.toInt(), 700).apply { textAlign = Paint.Align.RIGHT }
                c.drawText("cutoff ${Fmt.kHz(cutoff)}", plot.right - k.dp(4f), atHz(cutoff) - k.dp(3f), tag)
            }
            c.restore()

            small.textAlign = Paint.Align.RIGHT
            for (hz in ticks) c.drawText(FreqScale.label(hz), plot.left - k.dp(4f), atHz(hz) + k.dp(3f), small)
            for (t in times) {
                // A label near the end would run off the card, so the outer ones lean inwards.
                small.textAlign = when {
                    t == 0 -> Paint.Align.LEFT
                    plot.right - atSecond(t) < k.dp(12f) -> Paint.Align.RIGHT
                    else -> Paint.Align.CENTER
                }
                c.drawText(Fmt.duration(t.toDouble()), atSecond(t), plot.bottom + k.dp(12f), small)
            }
            val legend = RectF(plot.left, plot.bottom + k.dp(20f), plot.right, plot.bottom + k.dp(26f))
            c.drawRoundRect(legend, k.dp(3f), k.dp(3f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(legend.left, 0f, legend.right, 0f, input.legend, null, Shader.TileMode.CLAMP)
            })
            small.textAlign = Paint.Align.LEFT
            c.drawText("${input.spec.range.floor} dBFS", legend.left, legend.bottom + k.dp(11f), small)
            small.textAlign = Paint.Align.RIGHT
            c.drawText("${input.spec.range.ceil} dBFS", legend.right, legend.bottom + k.dp(11f), small)
        }
    }
}
