package com.rotatsulabs.specty.ui.spectrogram

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.rotatsulabs.specty.BuildConfig
import com.rotatsulabs.specty.audio.AnalysisResult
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

/** The spectrogram picture and its caption, drawn once so changing the options re-lays the report out quickly. */
class ReportInput internal constructor(
    internal val shot: Bitmap,
    internal val crop: android.graphics.Rect,
    internal val caption: String,
    internal val cover: Bitmap? = null,
)

/**
 * Draws the analysis result as one image that reads like the result screen: a centred cover and title, the verdict and
 * its notes as one joined group, tonal stat tiles and measurement rows. The canvas has a fixed shape ([ReportAspect]); the content is
 * scaled until the chosen sections fit it, so nothing is clipped, and each shape has its own arrangement: a single
 * column for 9:16 and 1:1, two columns for 16:9.
 */
object ReportExporter {
    /** How much of its natural size the spectrogram keeps before the rest of the report shrinks instead. */
    private const val MIN_SPECTROGRAM = 0.7f

    // Corners in dp, clockwise from top-left. Groups are large outside and tight where their parts meet.
    private val card = floatArrayOf(32f, 32f, 32f, 32f)
    private val groupTop = floatArrayOf(32f, 32f, 8f, 8f)
    private val groupMiddle = floatArrayOf(8f, 8f, 8f, 8f)
    private val groupBottom = floatArrayOf(8f, 8f, 32f, 32f)
    private val tileStart = floatArrayOf(32f, 8f, 8f, 32f)
    private val tileEnd = floatArrayOf(8f, 32f, 32f, 8f)

    /** The measurable blocks, in reading order. */
    private enum class Slot { Title, Note, Details, Verdict, Metrics, Loudness, Spectrogram }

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

        fun shape(c: Canvas, r: RectF, radii: FloatArray, paint: Paint) {
            val px = FloatArray(8) { dp(radii[it / 2]) }
            c.drawPath(Path().apply { addRoundRect(r, px, Path.Direction.CW) }, paint)
        }
    }

    /** Renders the spectrogram once. The result is reused for every [render] of the same analysis. */
    suspend fun prepare(context: Context, result: AnalysisResult): ReportInput {
        val cover = com.rotatsulabs.specty.data.CoverArt.load(context, result.uri, 512)
        val prefs = context.getSharedPreferences("specty", Context.MODE_PRIVATE)
        val palette = SpectrogramPalette.entries[prefs.getInt("spectrogram_palette", 0).coerceIn(0, SpectrogramPalette.entries.lastIndex)]
        val options = SpecOptions.load(prefs)
        val spec = result.spectrogram
        val shot = SpectrogramExporter.render(spec, 0, palette, result.info.title, options, result.authenticity.cutoffHz)
        val caption = "${spec.displayLabels[0]}  ·  ${Fmt.kHz(spec.sampleRate.toDouble())}  ·  FFT ${spec.fftSize}  ·  ${Fmt.duration(spec.durationSec)}  ·  ${palette.label}" +
            if (options.log) "  ·  log scale" else ""
        return ReportInput(shot, SpectrogramExporter.plotCrop(), caption, cover)
    }

    fun render(input: ReportInput, result: AnalysisResult, theme: ReportTheme, options: ReportOptions, note: String = ""): Bitmap {
        val aspect = options.aspect
        val width = aspect.width
        val height = aspect.height
        val base = width / 411f
        val wide = aspect == ReportAspect.Landscape

        fun slots(pane: Int): List<Slot> {
            val column = buildList {
                add(Slot.Title)
                if (note.isNotBlank()) add(Slot.Note)
                if (options.has(ReportSection.Details)) add(Slot.Details)
                if (options.has(ReportSection.Verdict)) add(Slot.Verdict)
                if (options.has(ReportSection.KeyLevels) || options.has(ReportSection.Measurements)) add(Slot.Metrics)
                if (options.has(ReportSection.Loudness)) add(Slot.Loudness)
                if (options.has(ReportSection.Spectrogram)) add(Slot.Spectrogram)
            }
            if (!wide) return column
            val right = column.filter { it == Slot.Loudness || it == Slot.Spectrogram }
            return if (pane == 0) column - right.toSet() else right
        }

        class Pane(val x: Float, val width: Float, val slots: List<Slot>)

        fun panes(k: Ink): List<Pane> {
            val pad = k.dp(20f)
            if (!wide) return listOf(Pane(pad, width - 2 * pad, slots(0)))
            val right = slots(1)
            if (right.isEmpty()) return listOf(Pane(pad, width - 2 * pad, slots(0)))
            val leftWidth = (width - 3 * pad) * 0.4f
            return listOf(Pane(pad, leftWidth, slots(0)), Pane(pad * 2 + leftWidth, width - 3 * pad - leftWidth, right))
        }

        val footerOn = options.has(ReportSection.Footer)
        fun gap(k: Ink) = k.dp(14f)
        fun top(k: Ink) = k.dp(28f)
        fun bottom(k: Ink) = k.dp(20f) + if (footerOn) k.dp(34f) else 0f
        // The spectrogram is the one block whose height follows its width, so it takes what the rest leave and
        // shrinks (down to most of its natural size) rather than running off the canvas.
        fun laid(k: Ink, pane: Pane): List<Laid> {
            val others = pane.slots.filter { it != Slot.Spectrogram }.mapNotNull { build(it, k, pane.width, input, result, options, note.trim(), null) }
            if (Slot.Spectrogram !in pane.slots) return others
            val used = others.sumOf { it.height.toDouble() }.toFloat() + gap(k) * others.size
            val room = height - top(k) - bottom(k) - used
            return others + listOfNotNull(build(Slot.Spectrogram, k, pane.width, input, result, options, "", room))
        }
        fun stackHeight(blocks: List<Laid>, k: Ink) = blocks.sumOf { it.height.toDouble() }.toFloat() + gap(k) * (blocks.size - 1).coerceAtLeast(0)

        val scale = ReportFit.scale(height.toFloat()) { s ->
            val k = Ink(base * s, theme)
            top(k) + bottom(k) + panes(k).maxOf { stackHeight(laid(k, it), k) }
        }
        val k = Ink(base * scale, theme)

        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(theme.surface)
        val room = height - top(k) - bottom(k)
        for (pane in panes(k)) {
            val blocks = laid(k, pane)
            val extra = ReportFit.extraGap(room - stackHeight(blocks, k), blocks.size, k.dp(26f))
            var y = top(k)
            for (b in blocks) {
                b.draw(c, pane.x, y)
                y += b.height + gap(k) + extra
            }
        }
        if (footerOn) {
            val foot = k.text(12f, theme.onMuted, 600, 0.02f)
            val label = "Specty ${BuildConfig.VERSION_NAME}  ·  analysed on this device"
            val barW = k.dp(3f)
            val markW = barW * 5
            val left = (width - markW - k.dp(8f) - foot.measureText(label)) / 2f
            val base = height - k.dp(20f)
            // The app's three sound bars, small, in the theme's accent.
            val accent = k.fill(theme.primary)
            listOf(7f, 12f, 9f).forEachIndexed { i, h ->
                val bx = left + i * barW * 2
                c.drawRoundRect(RectF(bx, base - k.dp(h), bx + barW, base), barW / 2, barW / 2, accent)
            }
            c.drawText(label, left + markW + k.dp(8f), base, foot)
        }
        return out
    }

    private fun build(slot: Slot, k: Ink, w: Float, input: ReportInput, result: AnalysisResult, options: ReportOptions, note: String, room: Float?): Laid? = when (slot) {
        Slot.Title -> title(k, w, result, input.cover.takeIf { options.has(ReportSection.Cover) })
        Slot.Note -> note(k, w, note)
        Slot.Details -> details(k, w, result)
        Slot.Verdict -> verdict(k, w, result)
        Slot.Metrics -> metrics(k, w, result, options.has(ReportSection.KeyLevels), options.has(ReportSection.Measurements))
        Slot.Loudness -> loudness(k, w, result)
        Slot.Spectrogram -> spectrogram(k, w, input, room)
    }

    private fun title(k: Ink, w: Float, result: AnalysisResult, cover: Bitmap?): Laid {
        val info = result.info
        fun tag(key: String) = info.tags.firstOrNull { it.first.equals(key, ignoreCase = true) }?.second?.trim()?.takeIf { it.isNotEmpty() }
        fun centred(text: String, paint: TextPaint, lines: Int) = StaticLayout.Builder.obtain(text, 0, text.length, paint, w.toInt())
            .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.05f).build()
        val art = if (cover != null) minOf(w * 0.46f, k.dp(176f)) else 0f
        val artGap = if (cover != null) k.dp(18f) else 0f
        val title = centred(info.title, k.text(28f, k.theme.onSurface, 800, -0.015f), 2)
        val by = listOfNotNull(tag("artist"), tag("album")).joinToString("  ·  ")
        val byline = by.takeIf { it.isNotEmpty() }?.let { centred(it, k.text(15f, k.theme.onMuted, 600), 1) }
        val bylineH = byline?.let { it.height + k.dp(6f) } ?: 0f
        return Laid(art + artGap + title.height + bylineH) { c, x, y ->
            if (cover != null) {
                val r = RectF(x + (w - art) / 2f, y, x + (w + art) / 2f, y + art)
                c.save()
                c.clipPath(Path().apply { addRoundRect(r, k.dp(32f), k.dp(32f), Path.Direction.CW) })
                c.drawBitmap(cover, null, r, Paint(Paint.FILTER_BITMAP_FLAG))
                c.restore()
            }
            var ty = y + art + artGap
            c.save(); c.translate(x, ty); title.draw(c); c.restore()
            ty += title.height + k.dp(6f)
            byline?.let { c.save(); c.translate(x, ty); it.draw(c); c.restore() }
        }
    }

    /** The caption the person typed, in a quiet card of its own. */
    private fun note(k: Ink, w: Float, text: String): Laid {
        val paint = k.text(16f, k.theme.onSurface, 500)
        val pad = k.dp(20f)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, (w - 2 * pad).toInt())
            .setMaxLines(4).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0f, 1.25f)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        val h = layout.height + 2 * pad
        return Laid(h) { c, x, y ->
            k.shape(c, RectF(x, y, x + w, y + h), card, k.fill(k.theme.card))
            c.save(); c.translate(x + pad, y + pad); layout.draw(c); c.restore()
        }
    }

    /** File facts as centred pills, ending with the day of the analysis. */
    private fun details(k: Ink, w: Float, result: AnalysisResult): Laid {
        val paint = k.text(13f, k.theme.onSurface, 600, 0.004f)
        val chipH = k.dp(32f)
        val chipGap = k.dp(6f)
        class Chip(val label: String, val w: Float)
        val labels = ReportFacts.chips(result.info) + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date())
        val rows = mutableListOf(mutableListOf<Chip>())
        var used = 0f
        for (label in labels) {
            val cw = paint.measureText(label) + k.dp(26f)
            if (used + cw > w && rows.last().isNotEmpty()) { rows.add(mutableListOf()); used = 0f }
            rows.last() += Chip(label, cw)
            used += cw + chipGap
        }
        return Laid(rows.size * (chipH + chipGap) - chipGap) { c, left, top ->
            rows.forEachIndexed { row, chips ->
                var x = left + (w - chips.sumOf { it.w.toDouble() }.toFloat() - chipGap * (chips.size - 1)) / 2f
                val y = top + row * (chipH + chipGap)
                for (chip in chips) {
                    val r = RectF(x, y, x + chip.w, y + chipH)
                    c.drawRoundRect(r, chipH / 2, chipH / 2, k.fill(k.theme.card))
                    c.drawText(chip.label, r.left + k.dp(13f), r.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
                    x += chip.w + chipGap
                }
            }
        }
    }

    /** The verdict with its badge, and the explanation joined under it. */
    private fun verdict(k: Ink, w: Float, result: AnalysisResult): Laid {
        val report = result.authenticity
        val pad = k.dp(20f)
        val badge = k.dp(48f)
        val headW = w - 2 * pad - badge - k.dp(16f)
        val head = ReportFacts.headline(report.verdict)
        val headLayout = StaticLayout.Builder.obtain(head, 0, head.length, k.text(21f, k.theme.onVerdict, 700), headW.toInt())
            .setMaxLines(3).setEllipsize(TextUtils.TruncateAt.END).build()
        val confidence = report.evidence?.english
        val confPaint = k.text(13f, k.theme.onVerdict, 600, 0.004f).apply { alpha = 200 }
        val confH = if (confidence != null) k.dp(22f) else 0f
        val headH = maxOf(badge, headLayout.height + confH) + 2 * pad
        val note = StaticLayout.Builder.obtain(report.note, 0, report.note.length, k.text(14f, k.theme.onSurface, 400), (w - 2 * pad).toInt())
            .setLineSpacing(0f, 1.3f).build()
        val noteH = note.height + k.dp(32f)
        val join = k.dp(3f)
        return Laid(headH + join + noteH) { c, x, y ->
            k.shape(c, RectF(x, y, x + w, y + headH), groupTop, k.fill(k.theme.verdict))
            drawBadge(k, c, x + pad + badge / 2f, y + headH / 2f, badge / 2f, report.verdict)
            val tx = x + pad + badge + k.dp(16f)
            val ty = y + (headH - headLayout.height - confH) / 2f
            c.save(); c.translate(tx, ty); headLayout.draw(c); c.restore()
            confidence?.let { c.drawText(it, tx, ty + headLayout.height + k.dp(18f), confPaint) }
            val top = y + headH + join
            k.shape(c, RectF(x, top, x + w, top + noteH), groupBottom, k.fill(k.theme.card))
            c.save(); c.translate(x + pad, top + k.dp(16f)); note.draw(c); c.restore()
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

    /** Three tonal tiles for the headline numbers, then the rest as a group of label and value rows, two across. */
    private fun metrics(k: Ink, w: Float, result: AnalysisResult, keyLevels: Boolean, more: Boolean): Laid? {
        val tiles = if (keyLevels) ReportFacts.keyLevels(result.levels) else emptyList()
        val rows = (if (more) ReportFacts.moreMeasurements(result.levels) else emptyList()).chunked(2)
        if (tiles.isEmpty() && rows.isEmpty()) return null
        val theme = k.theme
        val gap = k.dp(3f)
        val section = if (tiles.isNotEmpty() && rows.isNotEmpty()) k.dp(12f) else 0f
        val tileW = (w - 2 * gap) / 3f
        val tileH = if (tiles.isEmpty()) 0f else k.dp(100f)
        val rowH = k.dp(62f)
        val tonal = listOf(
            theme.primaryContainer to theme.onPrimaryContainer,
            theme.secondaryContainer to theme.onSecondaryContainer,
            theme.tertiaryContainer to theme.onTertiaryContainer,
        )
        val tileLabel = k.text(12f, 0, 600, 0.02f).apply { textAlign = Paint.Align.CENTER }
        val tileValue = k.text(28f, 0, 800, -0.01f).apply { textAlign = Paint.Align.CENTER }
        val label = k.text(12f, theme.onMuted, 600, 0.02f)
        val value = k.text(18f, theme.onSurface, 700)
        val rowsH = if (rows.isEmpty()) 0f else rows.size * (rowH + gap) - gap
        return Laid(tileH + section + rowsH) { c, x, y ->
            tiles.forEachIndexed { i, m ->
                val (bg, fg) = tonal[i % tonal.size]
                val tx = x + i * (tileW + gap)
                val radii = when (i) { 0 -> tileStart; tiles.lastIndex -> tileEnd; else -> groupMiddle }
                k.shape(c, RectF(tx, y, tx + tileW, y + tileH), radii, k.fill(bg))
                tileLabel.color = fg; tileLabel.alpha = 190
                tileValue.color = fg
                val mid = tx + tileW / 2f
                c.drawText(TextUtils.ellipsize(m.label, tileLabel, tileW - k.dp(12f), TextUtils.TruncateAt.END).toString(), mid, y + k.dp(28f), tileLabel)
                c.drawText(m.value, mid, y + k.dp(62f), tileValue)
                if (m.unit.isNotEmpty()) c.drawText(m.unit, mid, y + k.dp(83f), tileLabel)
            }
            rows.forEachIndexed { row, pair ->
                val ty = y + tileH + section + row * (rowH + gap)
                val cellW = (w - gap * (pair.size - 1)) / pair.size
                pair.forEachIndexed { col, m ->
                    val tx = x + col * (cellW + gap)
                    val outerTop = if (row == 0) 28f else 8f
                    val outerBottom = if (row == rows.lastIndex) 28f else 8f
                    val radii = floatArrayOf(
                        if (col == 0) outerTop else 8f, if (col == pair.lastIndex) outerTop else 8f,
                        if (col == pair.lastIndex) outerBottom else 8f, if (col == 0) outerBottom else 8f,
                    )
                    k.shape(c, RectF(tx, ty, tx + cellW, ty + rowH), radii, k.fill(theme.card))
                    val left = tx + k.dp(18f)
                    c.drawText(TextUtils.ellipsize(m.label, label, cellW - k.dp(30f), TextUtils.TruncateAt.END).toString(), left, ty + k.dp(25f), label)
                    c.drawText(if (m.unit.isEmpty()) m.value else "${m.value} ${m.unit}", left, ty + k.dp(48f), value)
                }
            }
        }
    }

    private fun loudness(k: Ink, w: Float, result: AnalysisResult): Laid? {
        val timeline = result.levels.timeline?.takeIf { it.points >= 2 } ?: return null
        val theme = k.theme
        val pad = k.dp(24f)
        val h = k.dp(190f)
        val heading = k.text(16f, theme.onSurface, 600, 0.002f)
        val small = k.text(11f, theme.onMuted, 600, 0.03f)
        val lo = timeline.loudness.min().coerceAtMost(-40f)
        val hi = max(timeline.loudness.max(), lo + 6f)
        return Laid(h) { c, x, y ->
            k.shape(c, RectF(x, y, x + w, y + h), card, k.fill(theme.card))
            c.drawText("Loudness over time", x + pad, y + k.dp(36f), heading)
            val box = RectF(x + pad + k.dp(34f), y + k.dp(52f), x + w - pad, y + h - k.dp(34f))
            val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.outline; strokeWidth = k.dp(0.8f); style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(k.dp(4f), k.dp(4f)), 0f)
            }
            small.textAlign = Paint.Align.RIGHT
            for (v in listOf(hi, (hi + lo) / 2f, lo)) {
                val gy = box.bottom - box.height() * ((v - lo) / (hi - lo))
                c.drawLine(box.left, gy, box.right, gy, grid)
                c.drawText("%.0f".format(v), box.left - k.dp(8f), gy + k.dp(4f), small)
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
                color = theme.primary; style = Paint.Style.STROKE; strokeWidth = k.dp(2.4f); strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
            })
            small.textAlign = Paint.Align.LEFT
            c.drawText("0:00", box.left, y + h - k.dp(12f), small)
            small.textAlign = Paint.Align.RIGHT
            c.drawText(Fmt.duration(timeline.durationSec), box.right, y + h - k.dp(12f), small)
            small.textAlign = Paint.Align.RIGHT
            c.drawText("LUFS", x + w - pad, y + k.dp(36f), small)
        }
    }

    /** The spectrogram on its own dark panel, so it reads the same in a light theme. */
    private fun spectrogram(k: Ink, w: Float, input: ReportInput, room: Float?): Laid {
        val theme = k.theme
        val pad = k.dp(16f)
        val panelW = w - 2 * pad
        val ratio = input.crop.height().toFloat() / input.crop.width()
        val naturalH = ratio * panelW
        val headH = k.dp(72f)
        // Never smaller than most of its natural size; the whole report scales down instead.
        val panelH = if (room == null) naturalH else (room - headH - pad).coerceIn(naturalH * MIN_SPECTROGRAM, naturalH)
        val shownW = panelH / ratio
        val captionPaint = k.text(12.5f, theme.onMuted, 500, 0.004f)
        val heading = k.text(16f, theme.onSurface, 600, 0.002f)
        val caption = TextUtils.ellipsize(input.caption, captionPaint, panelW - k.dp(8f), TextUtils.TruncateAt.END).toString()
        val h = headH + panelH + pad
        return Laid(h) { c, x, y ->
            k.shape(c, RectF(x, y, x + w, y + h), card, k.fill(theme.card))
            c.drawText("Spectrogram", x + pad + k.dp(8f), y + k.dp(38f), heading)
            c.drawText(caption, x + pad + k.dp(8f), y + k.dp(60f), captionPaint)
            val left = x + pad + (panelW - shownW) / 2f
            val panel = RectF(left, y + headH, left + shownW, y + headH + panelH)
            c.save()
            c.clipPath(Path().apply { addRoundRect(panel, k.dp(22f), k.dp(22f), Path.Direction.CW) })
            c.drawColor(0xFF101014.toInt())
            c.drawBitmap(input.shot, input.crop, panel, Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
        }
    }
}
