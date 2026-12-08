package cl.panelauto.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.view.View
import cl.panelauto.core.RoadAnim
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Velocímetro de arco con marca del límite y señal de límite que brilla si te pasas. */
class GaugeView(context: Context) : View(context) {
    private var speed: Int? = null
    private var limit = 0
    var palette: Palette = Palette.NIGHT
        set(v) { field = v; invalidate() }
    private val dp = resources.displayMetrics.density
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val oval = RectF()
    private val maxKmh = 140

    fun set(speed: Int?, limit: Int) { this.speed = speed; this.limit = limit; invalidate() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        Draw.panel(c, w, h, 18 * dp, palette)
        val cx = w * 0.42f; val cy = h * 0.56f; val r = min(w * 0.34f, h * 0.40f)
        val start = 135f; val sweep = 270f
        val over = speed != null && limit > 0 && speed!! > limit
        val col = if (over) Palette.RED else palette.accent
        oval.set(cx - r, cy - r, cx + r, cy + r)
        arc.strokeWidth = r * 0.12f
        arc.shader = null; arc.color = Color.argb(20, 255, 255, 255)
        c.drawArc(oval, start, sweep, false, arc)
        // Marcas cada 10 km/h
        for (v in 0..maxKmh step 10) {
            val a = Math.toRadians((start + sweep * v / maxKmh).toDouble())
            val r1 = r * 0.78f; val r2 = if (v % 20 == 0) r * 0.66f else r * 0.71f
            line.color = if (v % 20 == 0) Color.argb(140, 255, 255, 255) else Color.argb(64, 255, 255, 255)
            line.strokeWidth = (if (v % 20 == 0) 2.5f else 1.5f) * dp
            c.drawLine(cx + cos(a).toFloat() * r1, cy + sin(a).toFloat() * r1, cx + cos(a).toFloat() * r2, cy + sin(a).toFloat() * r2, line)
        }
        if (limit in 1..maxKmh) {
            val a = Math.toRadians((start + sweep * limit / maxKmh).toDouble())
            line.color = Palette.AMBER; line.strokeWidth = 4 * dp
            c.drawLine(cx + cos(a).toFloat() * r * 0.86f, cy + sin(a).toFloat() * r * 0.86f, cx + cos(a).toFloat() * r * 1.14f, cy + sin(a).toFloat() * r * 1.14f, line)
        }
        val f = RoadAnim.gaugeFraction(speed, maxKmh).toFloat()
        if (f > 0f) {
            val c0 = if (over) Color.rgb(255, 138, 61) else palette.accent2
            arc.shader = SweepGradient(cx, cy, intArrayOf(col, c0, col), floatArrayOf(0f, 0.375f, 1f))
            arc.setShadowLayer(12 * dp, 0f, 0f, col)
            c.drawArc(oval, start, sweep * f, false, arc)
            arc.clearShadowLayer(); arc.shader = null
        }
        text.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        text.color = if (over) Palette.RED else palette.text
        text.textSize = r * 0.72f
        c.drawText(speed?.toString() ?: "--", cx, cy + r * 0.22f, text)
        text.typeface = Typeface.DEFAULT
        text.color = palette.dim; text.textSize = r * 0.17f
        c.drawText("km/h", cx, cy + r * 0.50f, text)
        if (limit > 0) {
            val lr = min(w * 0.11f, h * 0.15f); val lx = w * 0.84f; val ly = h * 0.30f
            fill.color = Color.WHITE
            if (over) fill.setShadowLayer(18 * dp, 0f, 0f, Palette.RED)
            c.drawCircle(lx, ly, lr, fill); fill.clearShadowLayer()
            arc.color = Color.rgb(215, 25, 32); arc.strokeWidth = lr * 0.2f
            c.drawCircle(lx, ly, lr * 0.9f, arc)
            text.color = Color.rgb(17, 17, 17); text.textSize = lr * (if (limit >= 100) 0.78f else 0.92f)
            text.typeface = Typeface.DEFAULT_BOLD
            c.drawText(limit.toString(), lx, ly + text.textSize * 0.36f, text)
            text.typeface = Typeface.DEFAULT
            text.color = palette.dim; text.textSize = lr * 0.34f
            c.drawText("LÍMITE", lx, ly + lr * 1.6f, text)
        }
    }
}
