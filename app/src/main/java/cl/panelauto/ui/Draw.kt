package cl.panelauto.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader

/** Fondo de tarjeta: degradado vertical, esquinas redondeadas y borde sutil. */
object Draw {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f }
    private val r = RectF()

    fun panel(c: Canvas, w: Float, h: Float, radius: Float, p: Palette) {
        r.set(0f, 0f, w, h)
        fill.shader = LinearGradient(0f, 0f, 0f, h, p.panelTop, p.panelBottom, Shader.TileMode.CLAMP)
        c.drawRoundRect(r, radius, radius, fill)
        fill.shader = null
        r.inset(0.75f, 0.75f)
        stroke.color = p.panelStroke
        c.drawRoundRect(r, radius, radius, stroke)
    }

    /** Número pseudoaleatorio estable en [0,1). */
    fun rand(i: Int): Float {
        val x = Math.sin(i * 127.1 + 311.7) * 43758.5453
        return (x - Math.floor(x)).toFloat()
    }
}
