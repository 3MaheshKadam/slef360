package dev.focusforge.app.report

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import dev.focusforge.app.R
import dev.focusforge.app.ui.FocusTime
import dev.focusforge.app.ui.count
import dev.focusforge.app.ui.dayRange
import dev.focusforge.app.ui.duration
import dev.focusforge.app.ui.label
import dev.focusforge.app.ui.shortDuration
import dev.focusforge.core.TimeKind
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A4 in points. */
private const val WIDTH = 595
private const val HEIGHT = 842
private const val EDGE = 56f
private const val INK = 0xFF17231E.toInt()
private const val GREY = 0xFF50605A.toInt()
private const val FAINT = 0xFFE6EAE7.toInt()
private const val PINE = 0xFF14503E.toInt()

/**
 * One page about a week or a month, made to be shown to others. It holds no app names, topics, wasted time
 * or office time.
 */
class ReportPdf(private val context: Context, private val focus: FocusTime, private val today: Long) {
    private val face = context.resources.getFont(R.font.instrument_sans)

    private fun paint(size: Float, weight: Int = 400, ink: Int = INK) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        fontVariationSettings = "'wght' $weight"
        textSize = size
        color = ink
    }

    fun draw(canvas: Canvas, days: LongRange) {
        val log = focus.log
        val passed = days.first..minOf(days.last, today)
        val counted = maxOf(passed.first, log.firstDay ?: passed.first)..passed.last
        val total = log.productive(days)
        val right = WIDTH - EDGE
        fun atRight(text: String, y: Float, paint: Paint) = canvas.drawText(text, right - paint.measureText(text), y, paint)

        canvas.drawText(title(days), EDGE, 84f, paint(26f, 700))
        canvas.drawText("Time invested outside office work", EDGE, 106f, paint(12f, ink = GREY))

        canvas.drawText(shortDuration(total), EDGE, 176f, paint(48f, 700, PINE))
        canvas.drawText("of productive time", EDGE, 196f, paint(12f, ink = GREY))

        val reached = counted.count { log.productive(it..it) >= focus.dailyTargetMs }
        val figures = listOf(
            "$reached of ${count(counted.count(), "day")}" to "reached the goal of ${duration(focus.dailyTargetMs)}",
            shortDuration(total / counted.count()) to "productive a day",
            "${focus.applications(days)}" to "job applications sent",
        )
        val column = (right - EDGE) / figures.size
        figures.forEachIndexed { index, (value, name) ->
            canvas.drawText(value, EDGE + index * column, 246f, paint(18f, 700))
            canvas.drawText(name, EDGE + index * column, 262f, paint(10f, ink = GREY))
        }

        canvas.drawText("Where it went", EDGE, 312f, paint(15f, 700))
        var y = 338f
        TimeKind.entries.filter { it.isProductive }.forEach { kind ->
            val spent = log.of(kind, days)
            canvas.drawText(kind.label, EDGE, y, paint(12f))
            atRight(shortDuration(spent), y, paint(12f, 600))
            bar(canvas, EDGE, right, y + 8, 1f, FAINT)
            if (spent > 0) bar(canvas, EDGE, right, y + 8, spent / total.toFloat(), PINE)
            y += 36
        }
        canvas.drawText("Quiet time, not in the total", EDGE, y, paint(12f, ink = GREY))
        atRight(shortDuration(log.of(TimeKind.QUIET, days)), y, paint(12f, 600, GREY))

        canvas.drawText("Day by day", EDGE, 540f, paint(15f, 700))
        days(canvas, days, top = 564f, bottom = 716f, right)
        canvas.drawText("Dashed line: goal of ${duration(focus.dailyTargetMs)} a day", EDGE, 752f, paint(10f, ink = GREY))
        canvas.drawText("Made with FocusForge on ${date(today)}. Times are entered by the user after each session.", EDGE, HEIGHT - 40f, paint(9f, ink = GREY))
    }

    private fun bar(canvas: Canvas, left: Float, right: Float, y: Float, share: Float, color: Int) =
        canvas.drawRoundRect(RectF(left, y, left + (right - left) * share, y + 5), 2.5f, 2.5f, paint(1f, ink = color))

    private fun days(canvas: Canvas, days: LongRange, top: Float, bottom: Float, right: Float) {
        val highest = maxOf(days.maxOf { focus.log.productive(it..it) }, focus.dailyTargetMs).toFloat()
        val step = (right - EDGE) / days.count()
        val names = paint(9f, ink = GREY)
        days.forEachIndexed { index, day ->
            val middle = EDGE + step * (index + 0.5f)
            val half = minOf(step * 0.3f, 14f)
            val spent = focus.log.productive(day..day)
            if (spent > 0) {
                canvas.drawRoundRect(
                    RectF(middle - half, bottom - (bottom - top) * spent / highest, middle + half, bottom), 3f, 3f, paint(1f, ink = PINE),
                )
            }
            val date = LocalDate.ofEpochDay(day)
            val name = if (days.count() <= 7) DateTimeFormatter.ofPattern("EEE").format(date) else "${date.dayOfMonth}"
            if (days.count() <= 7 || date.dayOfMonth % 5 == 0 || date.dayOfMonth == 1) {
                canvas.drawText(name, middle - names.measureText(name) / 2, bottom + 14, names)
            }
        }
        canvas.drawLine(EDGE, bottom, right, bottom, paint(1f, ink = FAINT).apply { strokeWidth = 1f })
        val goal = bottom - (bottom - top) * focus.dailyTargetMs / highest
        val line = paint(1f, ink = GREY).apply { strokeWidth = 0.8f }
        var x = EDGE
        while (x < right) {
            canvas.drawLine(x, goal, minOf(x + 4, right), goal, line)
            x += 8
        }
    }

    /** Replaces earlier reports, so that none pile up on the phone. */
    fun write(days: LongRange): File {
        val folder = File(context.cacheDir, "reports")
        folder.deleteRecursively()
        folder.mkdirs()
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, 1).create())
            page.canvas.drawColor(Color.WHITE)
            draw(page.canvas, days)
            document.finishPage(page)
            return File(folder, "Productive time ${title(days)}.pdf").also { file -> file.outputStream().use(document::writeTo) }
        } finally {
            document.close()
        }
    }

    fun shareIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        return Intent.createChooser(send, null)
    }

    companion object {
        private fun date(day: Long) = DateTimeFormatter.ofPattern("d MMMM yyyy").format(LocalDate.ofEpochDay(day))

        fun title(days: LongRange): String {
            val last = LocalDate.ofEpochDay(days.last)
            return if (days.count() == 7) "${dayRange(days)} ${last.year}" else DateTimeFormatter.ofPattern("MMMM yyyy").format(last)
        }
    }
}
