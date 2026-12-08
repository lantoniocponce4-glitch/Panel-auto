package cl.panelauto.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View

/** Barra inferior de accesos directos. Con ícono real de la app si está instalada; si no, un ícono simple. */
class DockView(context: Context) : View(context) {
    enum class Glyph { VIDEO, RADIO, MAP, PHONE, MUSIC, HOME }
    class Item(val label: String, val sub: String, val icon: Drawable?, val glyph: Glyph, val c1: Int, val c2: Int, val action: () -> Unit)

    var items: List<Item> = emptyList()
        set(v) { field = v; invalidate() }
    var palette: Palette = Palette.NIGHT
        set(v) { field = v; invalidate() }

    private val dp = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val path = Path()
    private var pressed = -1

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        Draw.panel(c, w, h, 18 * dp, palette)
        if (items.isEmpty()) return
        val cw = w / items.size
        val tile = minOf(h - 22 * dp, 50 * dp)
        items.forEachIndexed { i, it ->
            val x = cw * i
            if (i > 0) { fill.color = Color.argb(15, 255, 255, 255); c.drawRect(x, 16 * dp, x + 1, h - 16 * dp, fill) }
            if (pressed == i) { fill.color = Color.argb(25, 255, 255, 255); rect.set(x + 4 * dp, 6 * dp, x + cw - 4 * dp, h - 6 * dp); c.drawRoundRect(rect, 14 * dp, 14 * dp, fill) }
            val tx = x + 16 * dp; val ty = (h - tile) / 2
            rect.set(tx, ty, tx + tile, ty + tile)
            if (it.icon != null) {
                fill.color = Color.argb(20, 255, 255, 255); c.drawRoundRect(rect, 14 * dp, 14 * dp, fill)
                val inset = (tile * 0.08f).toInt()
                it.icon.setBounds(tx.toInt() + inset, ty.toInt() + inset, (tx + tile).toInt() - inset, (ty + tile).toInt() - inset)
                it.icon.draw(c)
            } else {
                fill.shader = LinearGradient(tx, ty, tx + tile, ty + tile, it.c1, it.c2, Shader.TileMode.CLAMP)
                fill.setShadowLayer(10 * dp, 0f, 0f, it.c2)
                c.drawRoundRect(rect, 14 * dp, 14 * dp, fill); fill.clearShadowLayer()
                fill.shader = LinearGradient(0f, ty, 0f, ty + tile * 0.55f, Color.argb(90, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                rect.set(tx + 1, ty + 1, tx + tile - 1, ty + tile * 0.55f); c.drawRoundRect(rect, 13 * dp, 13 * dp, fill); fill.shader = null
                glyph(c, it.glyph, tx + tile / 2, ty + tile / 2, tile * 0.62f)
            }
            val textX = tx + tile + 12 * dp; val maxW = x + cw - textX - 8 * dp
            text.color = palette.text; text.textSize = 17 * dp; text.isFakeBoldText = true
            c.drawText(TextUtils.ellipsize(it.label, android.text.TextPaint(text), maxW, TextUtils.TruncateAt.END).toString(), textX, h / 2 + 2 * dp, text)
            text.isFakeBoldText = false; text.color = palette.dim; text.textSize = 12 * dp
            c.drawText(it.sub, textX, h / 2 + 19 * dp, text)
        }
    }

    private fun glyph(c: Canvas, g: Glyph, x: Float, y: Float, s: Float) {
        c.save(); c.translate(x, y)
        stroke.color = Color.WHITE; stroke.strokeWidth = s * 0.09f; fill.color = Color.WHITE
        when (g) {
            Glyph.VIDEO -> { rect.set(-s * 0.42f, -s * 0.30f, s * 0.42f, s * 0.30f); c.drawRoundRect(rect, s * 0.12f, s * 0.12f, stroke)
                path.reset(); path.moveTo(-s * 0.10f, -s * 0.15f); path.lineTo(s * 0.18f, 0f); path.lineTo(-s * 0.10f, s * 0.15f); path.close(); c.drawPath(path, fill) }
            Glyph.RADIO -> { c.drawCircle(0f, s * 0.05f, s * 0.08f, fill)
                for (r in floatArrayOf(0.22f, 0.38f)) { rect.set(-s * r, s * 0.05f - s * r, s * r, s * 0.05f + s * r)
                    c.drawArc(rect, 216f, 108f, false, stroke); c.drawArc(rect, 36f, 108f, false, stroke) } }
            Glyph.MAP -> { path.reset(); rect.set(-s * 0.24f, -s * 0.34f, s * 0.24f, s * 0.14f); path.arcTo(rect, 153f, 234f); path.lineTo(0f, s * 0.38f); path.close(); c.drawPath(path, fill)
                fill.color = Color.argb(90, 0, 0, 0); c.drawCircle(0f, -s * 0.10f, s * 0.09f, fill) }
            Glyph.PHONE -> { rect.set(-s * 0.20f, -s * 0.38f, s * 0.20f, s * 0.38f); c.drawRoundRect(rect, s * 0.08f, s * 0.08f, stroke)
                c.drawLine(-s * 0.06f, s * 0.26f, s * 0.06f, s * 0.26f, stroke) }
            Glyph.MUSIC -> { path.reset(); path.moveTo(-s * 0.10f, s * 0.22f); path.lineTo(-s * 0.10f, -s * 0.30f); path.lineTo(s * 0.26f, -s * 0.38f); path.lineTo(s * 0.26f, s * 0.14f); c.drawPath(path, stroke)
                rect.set(-s * 0.32f, s * 0.15f, -s * 0.08f, s * 0.33f); c.drawOval(rect, fill); rect.set(s * 0.04f, s * 0.07f, s * 0.28f, s * 0.25f); c.drawOval(rect, fill) }
            Glyph.HOME -> { path.reset(); path.moveTo(-s * 0.34f, -s * 0.02f); path.lineTo(0f, -s * 0.34f); path.lineTo(s * 0.34f, -s * 0.02f); c.drawPath(path, stroke)
                path.reset(); path.moveTo(-s * 0.24f, -s * 0.10f); path.lineTo(-s * 0.24f, s * 0.32f); path.lineTo(s * 0.24f, s * 0.32f); path.lineTo(s * 0.24f, -s * 0.10f); c.drawPath(path, stroke) }
        }
        c.restore()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (items.isEmpty()) return false
        val i = (e.x / (width.toFloat() / items.size)).toInt().coerceIn(0, items.size - 1)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { pressed = i; invalidate() }
            MotionEvent.ACTION_UP -> { if (i == pressed) items[i].action(); pressed = -1; invalidate() }
            MotionEvent.ACTION_CANCEL -> { pressed = -1; invalidate() }
        }
        return true
    }
}
