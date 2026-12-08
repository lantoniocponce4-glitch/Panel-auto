package cl.panelauto.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/** Velocidad grande y señal de límite (círculo rojo). */
class SpeedView(context: Context) : View(context) {
    private var speed: Int? = null
    private var limit = 0
    var palette: Palette = Palette.NIGHT
        set(v) { field = v; invalidate() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.rgb(220, 30, 30) }
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

    fun set(speed: Int?, limit: Int) { this.speed = speed; this.limit = limit; invalidate() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val over = speed != null && limit > 0 && speed!! > limit
        val numX = if (limit > 0) w * 0.36f else w / 2f
        text.color = if (over) Color.rgb(255, 59, 48) else palette.text
        text.textSize = minOf(h * 0.62f, w * 0.34f)
        c.drawText(speed?.toString() ?: "--", numX, h * 0.62f, text)
        text.textSize = h * 0.15f
        text.color = palette.dim
        c.drawText("km/h", numX, h * 0.90f, text)
        if (limit > 0) {
            val r = minOf(w * 0.17f, h * 0.36f)
            val cx = w * 0.80f; val cy = h * 0.48f
            c.drawCircle(cx, cy, r, disc)
            ring.strokeWidth = r * 0.2f
            c.drawCircle(cx, cy, r * 0.9f, ring)
            text.color = Color.BLACK
            text.textSize = r * (if (limit >= 100) 0.8f else 0.95f)
            c.drawText(limit.toString(), cx, cy + text.textSize * 0.36f, text)
        }
    }
}
