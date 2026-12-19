package com.example.raat.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.example.raat.WEAVE_ROWS
import com.example.raat.ui.theme.YarnHaldi as Haldi
import com.example.raat.ui.theme.Madder
import com.example.raat.ui.theme.YarnPine as Pine
import com.example.raat.ui.theme.YarnRani as Rani
import com.example.raat.ui.theme.Sky
import com.example.raat.ui.theme.Tangerine
import com.example.raat.ui.theme.YarnWool as Wool
import kotlin.math.abs
import kotlin.random.Random

private class Wools(val ground: Color, val figure: Color, val heart: Color, val repeat: Int)

private val BANDS = listOf(
    Wools(Rani, Madder, Wool, 14),
    Wools(Wool, Tangerine, Pine, 7),
    Wools(Sky, Madder, Haldi, 14),
    Wools(Tangerine, Wool, Madder, 6),
)
private val STRIPES = listOf(Madder, Haldi, Wool, Pine)

/**
 * A blanket is a list of numbers, one per row: how wide that row's motif is, 0 to 1. A voice gives
 * one such list, so every spoken report knits its own pattern.
 */
class Pattern(val widths: List<Float>) {
    /** Colour of one stitch. Bands are [BAND] rows, the last two of each a plain stripe. */
    fun color(row: Int, col: Int): Color {
        val band = row / BAND
        val inBand = row % BAND
        if (inBand >= BAND - 2) return STRIPES[(band + inBand) % STRIPES.size]
        val w = BANDS[band % BANDS.size]
        val middle = (w.repeat - 1) / 2f
        val off = abs(col % w.repeat - middle) / (w.repeat / 2f)
        val width = widths.getOrElse(row) { .5f }
        return when {
            off < width - .55f -> w.heart
            off < width -> w.figure
            else -> w.ground
        }
    }

    /** Rows at the top that are the same in [other]. */
    fun shared(other: Pattern) = widths.zip(other.widths).takeWhile { (a, b) -> a == b }.size

    companion object {
        const val COLS = 42
        private const val BAND = 11

        /** The first band is the same in every blanket, so one can turn into another without starting over. */
        const val HEM = BAND
        const val ROWS = HEM + WEAVE_ROWS

        /** The house blanket: diamonds, then hourglasses. */
        val House = Pattern(List(ROWS) {
            val r = abs(it % BAND - 4f) / 4f
            if (it / BAND % 2 == 0) 1.05f - r * .95f else .15f + r * .8f
        })

        private fun below(rows: List<Float>) = Pattern(House.widths.take(HEM) + rows.take(WEAVE_ROWS))

        /** What was said, then the same again backwards, until the blanket is full. */
        fun of(voice: List<Float>): Pattern {
            if (voice.isEmpty()) return House
            val span = 2 * voice.size
            return below(List(WEAVE_ROWS) { val i = it % span; voice[if (i < voice.size) i else span - 1 - i] })
        }

        /** The same id always gives the same blanket: one motif per band, chosen by chance. */
        fun of(id: String): Pattern {
            val random = Random(id.hashCode())
            return below(List(WEAVE_ROWS / BAND) {
                val size = .55f + .5f * random.nextFloat()
                val shape = random.nextInt(4)
                List(BAND) { r ->
                    val out = abs(r - 4f) / 4f
                    when (shape) {
                        0 -> size * (1.05f - out * .95f)
                        1 -> .12f + size * out
                        2 -> if (out < .3f) size else if (out < .8f) size * .5f else .12f
                        else -> if (r % 4 < 2) size else size * .3f
                    }
                }
            }.flatten())
        }
    }
}

/** Draws a [Pattern] into a bitmap one stitch at a time, forwards or unravelling. */
class Knit(private val cell: Int) {
    private val tall = (cell * .8f).toInt()
    private val lap = (tall * .6f).toInt()
    private val fringe = cell * 3
    private val body = tall * Pattern.ROWS + lap
    val bitmap: Bitmap = Bitmap.createBitmap(cell * Pattern.COLS, body + fringe, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap)
    private val sprites = HashMap<Color, Bitmap>()
    private val erase = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
    private val strand = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = cell * .42f; strokeCap = Paint.Cap.ROUND }
    private var done = 0
    private var pattern = Pattern.House

    /** Height against width, fringe included. */
    val ratio = bitmap.height / bitmap.width.toFloat()

    /** Shows the first [rows] rows of [p]. The fringe is tied on when the last row is finished. */
    fun show(p: Pattern, rows: Float) {
        if (p !== pattern) {
            // Rows that are already knitted keep their colour, so only a truly new pattern restarts.
            val same = p.shared(pattern) * Pattern.COLS >= done.coerceAtMost(STITCHES)
            pattern = p
            if (!same) { done = 0; bitmap.eraseColor(0) }
        }
        val goal = (rows * Pattern.COLS).toInt().coerceIn(0, STITCHES + TASSELS)
        while (done < goal) add(done++)
        while (done > goal) remove(--done)
    }

    private fun add(n: Int) {
        if (n >= STITCHES) return tassel(n - STITCHES)
        val (r, c) = place(n)
        canvas.drawBitmap(sprites.getOrPut(pattern.color(r, c)) { sprite(pattern.color(r, c)) }, c * cell.toFloat(), r * tall.toFloat(), null)
    }

    private fun remove(n: Int) {
        if (n >= STITCHES) {
            val left = (n - STITCHES) * 2 * cell.toFloat()
            canvas.drawRect(left, body.toFloat(), left + 2 * cell, body + fringe.toFloat(), erase)
            return
        }
        val (r, c) = place(n)
        canvas.drawRect(c * cell.toFloat(), r * tall + lap.toFloat(), (c + 1) * cell.toFloat(), (r + 1) * tall + lap.toFloat(), erase)
    }

    private fun tassel(i: Int) {
        val x = (i * 2 + 1) * cell.toFloat()
        val top = body - lap * .6f
        for (s in -1..1) {
            strand.color = lerp(if (i % 2 == 0) Rani else Wool, Color.Black, .1f * abs(s)).toArgb()
            canvas.drawLine(x, top, x + s * cell * .5f, body + fringe * (.82f - .1f * abs(s)), strand)
        }
    }

    /** One knitted V: two fat leaning threads over a darker gap. */
    private fun sprite(color: Color): Bitmap {
        val b = Bitmap.createBitmap(cell, tall + lap, Bitmap.Config.ARGB_8888)
        val on = Canvas(b)
        val w = cell.toFloat()
        val h = tall.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = lerp(color, Color.Black, .38f).toArgb()
        on.drawRect(0f, h * .25f, w, h * 1.02f, p)
        for (side in 0..1) {
            fun x(f: Float) = if (side == 0) f * w else w - f * w
            val leg = Path().apply {
                moveTo(x(.06f), h * .1f)
                cubicTo(x(.2f), -h * .06f, x(.47f), h * .34f, x(.485f), h * .62f)
                cubicTo(x(.5f), h * 1.1f, x(.5f), h * 1.5f, x(.4f), h * 1.42f)
                cubicTo(x(.24f), h * 1.24f, x(.03f), h * 1.06f, x(.02f), h * .74f)
                close()
            }
            p.color = lerp(color, Color.Black, if (side == 0) 0f else .09f).toArgb()
            on.drawPath(leg, p)
        }
        return b
    }

    /** Back and forth, as a hand knits. */
    private fun place(n: Int): Pair<Int, Int> {
        val r = n / Pattern.COLS
        val c = n % Pattern.COLS
        return r to if (r % 2 == 0) c else Pattern.COLS - 1 - c
    }

    /** Where the yarn leaves the fabric, as fractions of its width and height. */
    fun needle(): Pair<Float, Float> {
        val (r, c) = place(done.coerceIn(0, STITCHES - 1))
        return (c + .5f) / Pattern.COLS to (r + 1f) * tall / bitmap.height
    }

    val complete get() = done >= STITCHES

    private companion object {
        const val TASSELS = Pattern.COLS / 2
        const val STITCHES = Pattern.ROWS * Pattern.COLS
    }
}
