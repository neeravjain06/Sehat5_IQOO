package com.team1032.sehat5.alerts

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.Status
import com.team1032.sehat5.steps.questions.Vision
import com.team1032.sehat5.ui.meds.slotName
import com.team1032.sehat5.ui.results.capName
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Draws a [SheetModel] as an A4 PDF in the chosen language. StaticLayout does the text shaping,
 * so Devanagari renders correctly; long content flows onto a second page. The file goes to the
 * private share folder that delete-all clears (COMPLIANCE §1), and only leaves the phone if the
 * user sends it.
 */
class DoctorSheetPdf(context: Context, locale: Locale) {
    private val ctx: Context = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(locale) })
    private val dates = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
    private val num = { v: Double, digits: Int -> String.format(locale, "%.${digits}f", v) }

    private val navy = Color.rgb(0x0F, 0x23, 0x40)
    private val steel = Color.rgb(0x2E, 0x62, 0x90)
    private val slate = Color.rgb(0x34, 0x46, 0x5F)
    private val red = Color.rgb(0xB3, 0x26, 0x1E)
    private val amber = Color.rgb(0x9A, 0x5B, 0x00)
    private val green = Color.rgb(0x1E, 0x6B, 0x3A)
    private val body: Typeface = runCatching { ResourcesCompat.getFont(ctx, R.font.atkinson_next) }.getOrNull() ?: Typeface.SANS_SERIF
    private val head: Typeface = runCatching { ResourcesCompat.getFont(ctx, R.font.domine) }.getOrNull() ?: Typeface.SERIF

    private fun s(id: Int, vararg args: Any) = ctx.getString(id, *args)
    private fun date(t: Long) = dates.format(Date(t))

    fun write(model: SheetModel, dir: File): File {
        dir.mkdirs()
        dir.listFiles { f -> f.name.startsWith(PREFIX) }?.forEach { it.delete() }  // keep only the newest sheet
        val file = File(dir, "$PREFIX${java.text.SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(Date(model.madeAt))}.pdf")
        val doc = PdfDocument()
        Pager(doc, model).use { p -> draw(p, model) }
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun draw(p: Pager, m: SheetModel) {
        p.text(s(R.string.sheet_title), 20f, head, navy)
        p.text(s(R.string.sheet_subtitle), 11f, body, slate)
        p.gap(6f)
        if (m.isDemo) p.text(s(R.string.demo_banner), 13f, body, red, bold = true)
        p.text(s(R.string.sheet_person, m.name, m.age, sexLabel(m.sex)), 15f, body, navy, bold = true)
        if (m.firstCheck != null && m.lastCheck != null) {
            p.text(s(R.string.sheet_period, m.checks, date(m.firstCheck), date(m.lastCheck)), 11.5f, body, slate)
        }
        p.rule()

        m.rows.forEach { r -> row(p, r) }

        p.gap(4f)
        p.text(s(R.string.sheet_meds_title), 14f, head, navy)
        if (m.medicines.isEmpty()) p.text(s(R.string.sheet_meds_none), 11.5f, body, slate)
        m.medicines.forEach { med ->
            val times = Slots.ALL.filter { med.slots and it != 0 }.joinToString(", ") { s(slotName(it)) }
            p.text("• ${med.name}: $times", 11.5f, body, navy)
        }
        if (m.medsReview) p.text(s(R.string.meds_review), 11.5f, body, amber, bold = true)
        p.text(s(R.string.sheet_meds_note), 10f, body, slate)

        if (m.forStep2.isNotEmpty()) {
            p.gap(4f)
            p.text(s(R.string.sheet_step2_title), 14f, head, navy)
            p.text(s(R.string.sheet_step2, m.forStep2.joinToString(", ") { s(capName(it)) }), 11.5f, body, navy)
        }
    }

    private fun row(p: Pager, r: SheetRow) {
        val (label, color) = when (r.status) {
            Status.OK -> R.string.status_ok to green
            Status.WATCH -> R.string.status_watch to amber
            Status.NEEDS_ATTENTION -> R.string.status_attention to red
            Status.NOT_DONE -> R.string.status_not_done to slate
            null -> R.string.status_none to slate
        }
        val flag = if (r.whoFlag) "  ·  ${s(R.string.sheet_who_flag)}" else ""
        p.keepTogether(90f)
        p.text("${s(capName(r.capacity))}: ${s(label)}$flag", 13f, body, color, bold = true)
        r.reasonKey?.let { sheetReason(it) }?.let { p.text(s(it), 11f, body, slate) }
        if (r.recent.isNotEmpty()) {
            val pts = r.recent.joinToString("   ") { "${date(it.takenAt)}: ${value(it.metric, it.value)}" }
            val usual = r.baseline?.let { "   (${s(R.string.sheet_usual, value(r.recent.first().metric, it))})" }.orEmpty()
            p.text("${s(R.string.sheet_recent)} $pts$usual", 11f, body, navy)
        }
        if (r.capacity == Capacity.HEARING && r.status != null && r.status != Status.NOT_DONE) p.text(s(R.string.sheet_hearing_note), 10f, body, slate)
        if (r.extras.isNotEmpty()) p.text(r.extras.joinToString("   ·   ") { value(it.metric, it.value) }, 11f, body, navy)
        p.gap(6f)
    }

    /** Same scoring keys as the results tiles, but worded for a clinician (third person, no advice to the elder). */
    private fun sheetReason(reasonKey: String): Int? = when (reasonKey.substringAfter('_')) {
        "ok" -> R.string.sheet_reason_ok
        "watch_change" -> R.string.sheet_reason_watch_change
        "watch_who" -> R.string.sheet_reason_watch_who
        "sustained_change" -> R.string.sheet_reason_sustained_change
        "sustained_who" -> R.string.sheet_reason_sustained_who
        "not_done" -> R.string.sheet_reason_not_done
        "not_done_twice" -> R.string.sheet_reason_not_done_twice
        else -> null
    }

    /** Each number with its own words and unit, in the sheet's language. */
    private fun value(metric: String, v: Double): String = when (metric) {
        Metrics.STS_TIME_S -> s(R.string.sheet_v_sts, num(v, 1))
        Metrics.STS_POWER_WKG -> s(R.string.sheet_v_power, num(v, 1))
        Metrics.STS_RISES -> s(R.string.sheet_v_rises, v.toInt())
        Metrics.RECALL_WORDS -> s(R.string.sheet_v_recall, v.toInt())
        Metrics.ORIENTATION_CORRECT -> s(R.string.sheet_v_orientation, v.toInt())
        Metrics.WEIGHT_KG -> s(R.string.sheet_v_weight, num(v, 1))
        Metrics.MOOD_YES -> s(R.string.sheet_v_mood, v.toInt())
        Metrics.VITALITY_YES -> s(R.string.sheet_v_vitality, v.toInt())
        Vision.VISION_YES -> s(if (v > 0) R.string.sheet_v_vision_yes else R.string.sheet_v_vision_no)
        else -> num(v, 1)
    }

    private fun sexLabel(sex: String) = when (sex) {
        "F" -> s(R.string.ob_sex_f)
        "M" -> s(R.string.ob_sex_m)
        "O" -> s(R.string.ob_sex_o)
        else -> sex
    }

    /** A4 pages with a header margin, a footer on every page and an optional demo watermark. */
    private inner class Pager(private val doc: PdfDocument, private val model: SheetModel) : AutoCloseable {
        private var page: PdfDocument.Page? = null
        private var n = 0
        private var y = 0f
        private val canvas: Canvas get() = page!!.canvas

        init { newPage() }

        private fun newPage() {
            page?.let { footer(it.canvas); doc.finishPage(it) }
            n++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, n).create())
            y = TOP
            if (model.isDemo) watermark(canvas)
        }

        fun text(t: String, size: Float, face: Typeface, color: Int, bold: Boolean = false) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size; this.color = color
                typeface = face
                isFakeBoldText = bold  // the bundled fonts ship one weight
            }
            val layout = StaticLayout.Builder.obtain(t, 0, t.length, paint, W - 2 * MARGIN)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1f).build()
            if (y + layout.height > H - BOTTOM) newPage()
            canvas.save(); canvas.translate(MARGIN.toFloat(), y); layout.draw(canvas); canvas.restore()
            y += layout.height + 3f
        }

        fun gap(px: Float) { y += px }
        fun keepTogether(px: Float) { if (y + px > H - BOTTOM) newPage() }

        fun rule() {
            val paint = Paint().apply { color = steel; strokeWidth = 1.2f }
            canvas.drawLine(MARGIN.toFloat(), y + 2, (W - MARGIN).toFloat(), y + 2, paint)
            y += 10f
        }

        private fun footer(c: Canvas) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = slate; typeface = body }
            val t = s(R.string.sheet_footer, date(model.madeAt), n)
            val layout = StaticLayout.Builder.obtain(t, 0, t.length, paint, W - 2 * MARGIN).build()
            c.save(); c.translate(MARGIN.toFloat(), (H - BOTTOM + 14).toFloat()); layout.draw(c); c.restore()
        }

        private fun watermark(c: Canvas) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(40, 0xB3, 0x26, 0x1E); textSize = 64f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
            }
            c.save(); c.rotate(-35f, W / 2f, H / 2f); c.drawText(s(R.string.sheet_demo_mark), W / 2f, H / 2f, paint); c.restore()
        }

        override fun close() { page?.let { footer(it.canvas); doc.finishPage(it) }; page = null }
    }

    companion object {
        const val PREFIX = "sehat5-summary-"
        private const val W = 595   // A4 in PostScript points
        private const val H = 842
        private const val MARGIN = 40
        private const val TOP = 44f
        private const val BOTTOM = 56
    }
}
