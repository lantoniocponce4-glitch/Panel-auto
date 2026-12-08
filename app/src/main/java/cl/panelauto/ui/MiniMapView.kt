package cl.panelauto.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import cl.panelauto.core.MapProjection
import cl.panelauto.core.Way
import kotlin.math.min

/** Mapa dibujado desde chile-roads.bin: rumbo hacia arriba, calle actual resaltada, cono de dirección y brújula. */
class MiniMapView(context: Context, private val radiusM: Double, private val big: Boolean) : View(context) {
    private var ways: List<Way> = emptyList()
    private var lat = Double.NaN
    private var lon = 0.0
    private var bearing = 0f
    private var street = ""
    var message: String? = null
        set(v) { field = v; invalidate() }
    var palette: Palette = Palette.NIGHT
        set(v) { field = v; invalidate() }

    private val dp = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val clip = Path()
    private val rect = RectF()
    private val pt = FloatArray(2)

    fun setData(ways: List<Way>, lat: Double, lon: Double, bearing: Float, street: String) {
        this.ways = ways; this.lat = lat; this.lon = lon; this.bearing = bearing; this.street = street
        invalidate()
    }

    private fun widthFor(cls: Int, pxPerM: Double, w: Float): Float =
        (when (cls) { 1, 2 -> 16.0; 3 -> 13.0; 4 -> 10.0; 5 -> 8.0; 6 -> 7.0; else -> 4.0 } * pxPerM * 1.6).toFloat().coerceIn(2f * dp, w * 0.06f)

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val p = palette
        val radius = if (big) 0f else 18 * dp
        clip.reset(); rect.set(0f, 0f, w, h); clip.addRoundRect(rect, radius, radius, Path.Direction.CW)
        c.save(); c.clipPath(clip)
        c.drawColor(p.mapBg)
        val cx = w / 2f; val cy = h * 0.66f
        if (lat.isNaN()) {
            text.color = p.dim; text.textSize = min(h * 0.07f, 22 * dp)
            c.drawText(message ?: "Buscando GPS…", cx, h / 2f, text)
            c.restore(); return
        }
        val pxPerM = min(w, h) / 2.0 / radiusM
        val proj = MapProjection(lat, lon, bearing, pxPerM)
        // 0: menores, 1: principales, 2: calle actual
        for (pass in 0..2) for (way in ways) {
            if (!way.draw) continue
            val cur = street.isNotEmpty() && way.name == street
            val major = way.cls <= 3
            when (pass) {
                0 -> if (major || cur) continue
                1 -> if (!major || cur) continue
                2 -> if (!cur) continue
            }
            path.reset()
            for (i in way.lon.indices) {
                proj.toScreenE6(way.lat[i], way.lon[i], pt)
                if (i == 0) path.moveTo(cx + pt[0], cy + pt[1]) else path.lineTo(cx + pt[0], cy + pt[1])
            }
            val lw = widthFor(way.cls, pxPerM, w)
            line.color = Color.rgb(5, 8, 14); line.strokeWidth = lw + 3 * dp
            c.drawPath(path, line)
            line.color = if (cur) p.accent else if (major) p.mapMajor else p.mapRoad
            line.strokeWidth = lw
            if (cur) line.setShadowLayer(10 * dp, 0f, 0f, p.accent)
            c.drawPath(path, line)
            line.clearShadowLayer()
        }
        // Cono de dirección y auto
        val s = min(w, h) * (if (big) 0.035f else 0.065f)
        fill.shader = RadialGradient(cx, cy, s * 5, Color.argb(90, 61, 169, 252), Color.argb(0, 61, 169, 252), Shader.TileMode.CLAMP)
        rect.set(cx - s * 5, cy - s * 5, cx + s * 5, cy + s * 5)
        c.drawArc(rect, -90f - 28f, 56f, true, fill); fill.shader = null
        fill.color = Color.WHITE; c.drawCircle(cx, cy, s * 0.95f, fill)
        fill.color = p.accent
        path.reset(); path.moveTo(cx, cy - s * 0.75f); path.lineTo(cx + s * 0.55f, cy + s * 0.5f); path.lineTo(cx, cy + s * 0.25f); path.lineTo(cx - s * 0.55f, cy + s * 0.5f); path.close()
        c.drawPath(path, fill)
        // Nombre de la calle en una pastilla
        if (street.isNotEmpty()) {
            text.textSize = (if (big) 26f else 15f) * dp
            text.isFakeBoldText = true
            val tw = text.measureText(street) + 28 * dp
            val ph = text.textSize * 1.7f
            fill.color = Color.argb(200, 5, 8, 14)
            rect.set(cx - tw / 2, h - ph - 10 * dp, cx + tw / 2, h - 10 * dp)
            c.drawRoundRect(rect, ph / 2, ph / 2, fill)
            text.color = p.text
            c.drawText(street, cx, rect.bottom - ph / 2 + text.textSize * 0.35f, text)
            text.isFakeBoldText = false
        }
        // Brújula
        val br = (if (big) 24f else 14f) * dp
        val bx = w - br - 12 * dp; val by = br + 12 * dp
        fill.color = Color.argb(180, 5, 8, 14); c.drawCircle(bx, by, br, fill)
        c.save(); c.translate(bx, by); c.rotate(-bearing)
        fill.color = Palette.RED
        path.reset(); path.moveTo(0f, -br * 0.75f); path.lineTo(br * 0.25f, 0f); path.lineTo(-br * 0.25f, 0f); path.close(); c.drawPath(path, fill)
        fill.color = Color.rgb(221, 221, 221)
        path.reset(); path.moveTo(0f, br * 0.75f); path.lineTo(br * 0.25f, 0f); path.lineTo(-br * 0.25f, 0f); path.close(); c.drawPath(path, fill)
        c.restore()
        message?.let {
            text.color = p.dim; text.textSize = 14 * dp
            c.drawText(it, cx, 26 * dp, text)
        }
        if (big) {
            text.textAlign = Paint.Align.LEFT; text.color = p.dim; text.textSize = 16 * dp
            c.drawText("Toca para volver", 20 * dp, 34 * dp, text)
            text.textAlign = Paint.Align.CENTER
        }
        c.restore()
    }
}
