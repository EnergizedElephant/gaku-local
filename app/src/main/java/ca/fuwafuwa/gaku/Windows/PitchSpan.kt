package ca.fuwafuwa.gaku.Windows

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.text.style.ReplacementSpan
import ca.fuwafuwa.gaku.Search.Pitch
import kotlin.math.ceil
import kotlin.math.max

/**
 * Draws a word with its pitch accent: a line over its high morae, with a tick down where the pitch falls
 * after [downstep]. [morae] are the word's morae, which make up the text the span covers.
 */
class PitchSpan(private val morae: List<String>, private val downstep: Int) : ReplacementSpan()
{
    private val bounds = Rect()

    override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int
    {
        if (fm != null)
        {
            // Room above the line for the pitch line, if the font leaves too little
            paint.getFontMetricsInt(fm)
            val lineTop = ceil(-lineY(paint, text, start, end) + strokeWidth(paint)).toInt()
            fm.ascent = minOf(fm.ascent, -lineTop)
            fm.top = minOf(fm.top, -lineTop)
        }
        return ceil(paint.measureText(text, start, end)).toInt()
    }

    override fun draw(canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint)
    {
        canvas.drawText(text, start, end, x, y.toFloat(), paint)

        val line = Paint(paint)
        line.style = Paint.Style.STROKE
        line.strokeWidth = strokeWidth(paint)
        line.strokeCap = Paint.Cap.SQUARE

        val lineY = y + lineY(paint, text, start, end)
        val tick = paint.textSize * 0.25f
        var moraX = x
        for ((i, mora) in morae.withIndex())
        {
            val width = paint.measureText(mora)
            if (Pitch.isHigh(i, downstep))
            {
                canvas.drawLine(moraX, lineY, moraX + width, lineY, line)
            }
            if (i == downstep - 1)
            {
                canvas.drawLine(moraX + width, lineY, moraX + width, lineY + tick, line)
            }
            moraX += width
        }
    }

    private fun strokeWidth(paint: Paint) = max(1f, paint.textSize / 14f)

    /** Where the line goes, relative to the baseline: a little above the top of the word's ink. */
    private fun lineY(paint: Paint, text: CharSequence, start: Int, end: Int): Float
    {
        paint.getTextBounds(text.toString(), start, end, bounds)
        return bounds.top - strokeWidth(paint) * 2.5f
    }
}
