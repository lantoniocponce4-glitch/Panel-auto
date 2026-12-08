package cl.panelauto.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import cl.panelauto.core.MapProjection
import cl.panelauto.core.Way

/** Mapa dibujado desde chile-roads.bin, con el rumbo hacia arriba. */
class MiniMapView(context: Context, private val radiusM: Double) : View(context) {
    private var ways: List<Way> = emptyList()
    private var lat = Double.NaN
    private var lon = 0.0
    private var bearing = 0f
    private var street = ""
    var message: String? = null
        set(v) { field = v; invalidate() }
    var palette: Palette = Palette.NIGHT
        set(v) { field = v; invalidate() }

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val pt = FloatArray(2)

    fun setData(ways: List<Way>, lat: Double, lon: Double, bearing: Float, street: String) {
        this.ways = ways; this.lat = lat; this.lon = lon; this.bearing = bearing; this.street = street
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val p = palette
        c.drawColor(p.mapBg)
        val cx = w / 2f; val cy = h * 0.68f
        text.color = p.dim
        text.textSize = h * 0.07f
        if (lat.isNaN()) {
            c.drawText(message ?: "Buscando GPS…", cx, h / 2f, text)
            return
        }
        val pxPerM = minOf(w, h) / 2.0 / radiusM
        val proj = MapProjection(lat, lon, bearing, pxPerM)
        // Primero calles menores, después mayores encima.
        for (pass in 0..1) {
            for (way in ways) {
                if (!way.draw) continue
                val major = way.cls <= 3
                if ((pass == 1) != major) continue
                line.color = if (major) p.mapMajor else p.mapRoad
                line.strokeWidth = (when (way.cls) { 1, 2 -> 9.0; 3, 4 -> 7.0; 5 -> 5.5; 6 -> 4.0; else -> 2.5 } * pxPerM * 2.2)
                    .toFloat().coerceIn(1.5f, w * 0.05f)
                path.reset()
                for (i in way.lon.indices) {
                    proj.toScreenE6(way.lat[i], way.lon[i], pt)
                    if (i == 0) path.moveTo(cx + pt[0], cy + pt[1]) else path.lineTo(cx + pt[0], cy + pt[1])
                }
                c.drawPath(path, line)
            }
        }
        // Auto (flecha) en el centro
        val s = minOf(w, h) * 0.06f
        fill.color = p.accent
        path.reset()
        path.moveTo(cx, cy - s); path.lineTo(cx + s * 0.75f, cy + s * 0.8f)
        path.lineTo(cx, cy + s * 0.4f); path.lineTo(cx - s * 0.75f, cy + s * 0.8f); path.close()
        c.drawPath(path, fill)
        if (street.isNotEmpty()) {
            text.color = p.text
            text.textSize = minOf(h * 0.08f, w * 0.06f)
            c.drawText(street, cx, h - text.textSize * 0.6f, text)
        }
        message?.let { text.color = p.dim; text.textSize = h * 0.05f; c.drawText(it, cx, text.textSize * 1.4f, text) }
    }
}
