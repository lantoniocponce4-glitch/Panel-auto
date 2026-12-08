package cl.panelauto.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** Botón redondo con ícono dibujado (sin depender de fuentes con símbolos). */
class IconButton(context: Context, private val icon: Icon) : View(context) {
    enum class Icon { PREV, PLAY_PAUSE, NEXT }
    var palette: Palette = Palette.NIGHT
        set(v) { field = v; invalidate() }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val r = RectF()

    init { isClickable = true; isFocusable = true }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val s = minOf(w, h)
        fill.color = palette.bg
        c.drawCircle(w / 2, h / 2, s * 0.46f, fill)
        fill.color = if (isPressed) palette.accent else palette.text
        val u = s * 0.14f
        val cx = w / 2; val cy = h / 2
        fun tri(x0: Float, dir: Int) {
            path.reset(); path.moveTo(x0, cy - u); path.lineTo(x0 + dir * u * 1.4f, cy); path.lineTo(x0, cy + u); path.close(); c.drawPath(path, fill)
        }
        when (icon) {
            Icon.PREV -> { r.set(cx - u * 1.6f, cy - u, cx - u * 1.2f, cy + u); c.drawRect(r, fill); tri(cx + u * 0.2f, -1); tri(cx + u * 1.6f, -1) }
            Icon.NEXT -> { r.set(cx + u * 1.2f, cy - u, cx + u * 1.6f, cy + u); c.drawRect(r, fill); tri(cx - u * 0.2f, 1); tri(cx - u * 1.6f, 1) }
            Icon.PLAY_PAUSE -> {
                tri(cx - u * 1.3f, 1)
                r.set(cx + u * 0.4f, cy - u, cx + u * 0.75f, cy + u); c.drawRect(r, fill)
                r.set(cx + u * 1.05f, cy - u, cx + u * 1.4f, cy + u); c.drawRect(r, fill)
            }
        }
    }

    override fun drawableStateChanged() { super.drawableStateChanged(); invalidate() }
}
