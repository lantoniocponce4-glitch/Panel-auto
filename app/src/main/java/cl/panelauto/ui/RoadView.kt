package cl.panelauto.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.Choreographer
import android.view.View
import cl.panelauto.core.Arrow
import cl.panelauto.core.RoadAnim
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Carretera vista desde detrás del auto: cielo, ciudad, postes y reflectores que pasan,
 * rayas que avanzan a la velocidad real, flechas pintadas por pista y un SUV compacto plateado.
 */
class RoadView(context: Context) : View(context), Choreographer.FrameCallback {
    private var lanes: List<Set<Arrow>> = List(2) { setOf(Arrow.NONE) }
    private var speedKmh = 0
    private var meters = 0.0
    private var lastFrameNs = 0L
    private var running = false
    var palette: Palette = Palette.NIGHT
        set(v) { field = v; bg = null; invalidate() }
    private var bg: Bitmap? = null
    private var frameCount = 0L

    private val dp = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val path = Path()
    private val rect = RectF()
    private val clip = Path()

    private val zNear = 6.0
    private val zFar = 140.0
    private val laneM = 3.5

    fun setState(lanes: List<Set<Arrow>>, speedKmh: Int) {
        this.lanes = lanes.ifEmpty { List(2) { setOf(Arrow.NONE) } }.take(8)
        this.speedKmh = speedKmh
        invalidate()
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); running = true; lastFrameNs = 0; Choreographer.getInstance().postFrameCallback(this) }
    override fun onDetachedFromWindow() { running = false; Choreographer.getInstance().removeFrameCallback(this); super.onDetachedFromWindow() }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        frameCount++
        // ~30 cuadros por segundo: suficiente y liviano para la radio.
        if (frameCount % 2L == 0L) {
            if (lastFrameNs != 0L && speedKmh > 0) {
                val dt = ((frameTimeNanos - lastFrameNs) / 1_000_000L).coerceIn(0, 100)
                meters = RoadAnim.distance(meters, speedKmh, dt) % 100_000.0
                invalidate()
            }
            lastFrameNs = frameTimeNanos
        }
        Choreographer.getInstance().postFrameCallback(this)
    }

    // ---- geometría ----
    private var w = 0f; private var h = 0f; private var hor = 0f
    private var roadHalf = 3.5
    private fun sc(z: Double) = (zNear / (zNear + z)).toFloat()
    private fun yAt(z: Double) = hor + (h - hor) * sc(z)
    private fun xAt(m: Double, z: Double): Float {
        val k = w * 0.62f / roadHalf.toFloat() / 2f * min(1f, (roadHalf / 5.5).toFloat()) * 2.2f
        return w / 2f + (m * k).toFloat() * sc(z)
    }

    override fun onDraw(c: Canvas) {
        w = width.toFloat(); h = height.toFloat(); hor = h * 0.34f
        if (w <= 0f || h <= 0f) return
        val p = palette
        val n = lanes.size
        roadHalf = n * laneM / 2
        val d = meters

        val radius = 18 * dp
        clip.reset(); rect.set(0f, 0f, w, h); clip.addRoundRect(rect, radius, radius, Path.Direction.CW)
        c.save(); c.clipPath(clip)

        val cached = bg?.takeIf { it.width == width && it.height == height } ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            drawBackground(Canvas(it)); bg = it
        }
        c.drawBitmap(cached, 0f, 0f, null)
        // Suelo
        fill.color = p.ground; c.drawRect(0f, hor, w, h, fill)
        // Calzada
        val l0 = -roadHalf; val l1 = roadHalf
        fill.shader = LinearGradient(0f, hor, 0f, h, p.asphaltFar, p.asphaltNear, Shader.TileMode.CLAMP)
        path.reset()
        path.moveTo(xAt(l0 - 0.6, zFar), yAt(zFar)); path.lineTo(xAt(l1 + 0.6, zFar), yAt(zFar))
        path.lineTo(xAt(l1 + 0.6, 0.0), yAt(0.0)); path.lineTo(xAt(l0 - 0.6, 0.0), yAt(0.0)); path.close()
        c.drawPath(path, fill); fill.shader = null
        // Textura que avanza
        for (k in 0 until 60) {
            val z = ((k * 2.7 - d) % 162 + 162) % 162 - 2
            if (z < 0 || z > zFar) continue
            val m = l0 + Draw.rand(k) * (l1 - l0)
            fill.color = Color.argb((10 * sc(z) * 6 * 25).toInt().coerceIn(0, 60), 255, 255, 255)
            val px = xAt(m, z); val py = yAt(z)
            c.drawRect(px, py, px + 2 + 6 * sc(z) * dp, py + 1 + 2 * sc(z) * dp, fill)
        }
        // Luz de los focos
        if (p.night) {
            val hx = w / 2; val hy = yAt(10.0)
            fill.shader = RadialGradient(hx, hy, w * 0.45f, Color.argb(52, 255, 240, 200), Color.argb(0, 255, 240, 200), Shader.TileMode.CLAMP)
            c.drawRect(0f, hor, w, h, fill); fill.shader = null
        }
        // Bordes
        stroke.color = Color.argb(230, 235, 238, 245)
        for (m in doubleArrayOf(l0, l1)) {
            var z = zFar
            while (z > 0) {
                val z2 = max(0.0, z - 4)
                stroke.strokeWidth = max(1f, 9 * sc(z2) * dp)
                c.drawLine(xAt(m, z), yAt(z), xAt(m, z2), yAt(z2), stroke)
                z = z2
            }
        }
        // Rayas discontinuas (ciclo 6 m, raya 3 m) con brillo
        stroke.color = Color.rgb(242, 244, 248)
        stroke.setShadowLayer(6 * dp, 0f, 0f, Color.argb(150, 255, 255, 255))
        val ph = (d / RoadAnim.DASH_PERIOD_M) % 1.0
        var k = 0
        while (true) {
            val zs = (k - ph) * RoadAnim.DASH_PERIOD_M
            if (zs > zFar) break
            val z0 = max(0.0, zs); val z1 = min(zFar, zs + RoadAnim.DASH_PERIOD_M / 2)
            if (z1 > z0) for (li in 1 until n) {
                val m = l0 + li * laneM
                stroke.strokeWidth = max(1.2f, 10 * sc(z0) * dp)
                c.drawLine(xAt(m, z0), yAt(z0), xAt(m, z1), yAt(z1), stroke)
            }
            k++
        }
        stroke.clearShadowLayer()
        // Postes de luz
        for (pk in 0 until 12) {
            val z = ((pk * 24 - d) % 288 + 288) % 288 - 6
            if (z < 0.5 || z > zFar) continue
            for (side in intArrayOf(-1, 1)) {
                val m = side * (roadHalf + 2.2); val px = xAt(m, z); val py = yAt(z); val s = sc(z); val ph2 = h * 1.05f * s
                stroke.color = Color.rgb(44, 52, 70); stroke.strokeWidth = max(1f, 10 * s * dp)
                c.drawLine(px, py, px, py - ph2, stroke)
                c.drawLine(px, py - ph2, px - side * ph2 * 0.18f, py - ph2, stroke)
                if (p.night) {
                    val lx = px - side * ph2 * 0.18f; val ly = py - ph2; val lr = 60 * s * dp + 6
                    fill.shader = RadialGradient(lx, ly, lr, Color.argb(230, 255, 214, 150), Color.argb(0, 255, 214, 150), Shader.TileMode.CLAMP)
                    c.drawCircle(lx, ly, lr, fill); fill.shader = null
                }
            }
        }
        // Reflectores
        for (rk in 0 until 40) {
            val z = ((rk * 8 - d) % 320 + 320) % 320
            if (z > zFar) continue
            for (side in intArrayOf(-1, 1)) {
                fill.color = if (side < 0) Color.argb(230, 255, 170, 60) else Color.argb(204, 255, 255, 255)
                c.drawCircle(xAt(side * (roadHalf + 0.9), z), yAt(z) - 4 * sc(z) * dp, max(0.8f, 7 * sc(z) * dp), fill)
            }
        }
        // Flechas pintadas
        val za = 16.0
        for (li in 0 until n) {
            val mC = l0 + (li + 0.5) * laneM
            for (a in lanes[li]) if (a != Arrow.NONE) paintedArrow(c, a, xAt(mC, za), yAt(za), sc(za) * w * 0.75f)
        }
        // Auto
        suv(c, w / 2, h - h * 0.06f, w * 0.30f)
        // Viñeta
        fill.shader = RadialGradient(w / 2, h * 0.6f, w * 0.75f, intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(115, 0, 0, 0)), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, fill); fill.shader = null
        c.restore()
    }


    /** Cielo, cordillera y ciudad: no cambian, se dibujan una vez y se reutilizan. */
    private fun drawBackground(c: Canvas) {
        val p = palette
        // Cielo
        fill.shader = LinearGradient(0f, 0f, 0f, hor, intArrayOf(p.skyTop, p.skyMid, p.skyHorizon), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, hor + 1, fill); fill.shader = null
        if (p.night) for (i in 0 until 40) {
            fill.color = Color.argb((60 + 130 * Draw.rand(i + 3)).toInt(), 255, 255, 255)
            c.drawRect(Draw.rand(i) * w, Draw.rand(i + 50) * hor * 0.6f, Draw.rand(i) * w + 1.4f * dp, Draw.rand(i + 50) * hor * 0.6f + 1.4f * dp, fill)
        }
        // Cordillera
        fill.color = if (p.night) Color.argb(90, 60, 72, 104) else Color.argb(120, 150, 165, 190)
        path.reset(); path.moveTo(0f, hor)
        var x = 0f
        while (x <= w) { path.lineTo(x, hor - (28 + 18 * sin(x * 0.013) + 10 * sin(x * 0.041)).toFloat() * dp); x += 20 }
        path.lineTo(w, hor); path.close(); c.drawPath(path, fill)
        // Ciudad
        var bx = 0f; var i = 0
        while (bx < w) {
            val bw = (14 + Draw.rand(i) * 34) * dp
            val bh = (10 + Draw.rand(i + 9) * (if (i % 7 == 3) 70 else 38)) * dp
            fill.color = p.city; c.drawRect(bx, hor - bh, bx + bw, hor + 2, fill)
            if (p.night) {
                fill.color = Color.argb(140, 255, 200, 120)
                for (k in 0 until 4) if (Draw.rand(i * 7 + k) > 0.6f) {
                    val wx = bx + 3 * dp + Draw.rand(i + k) * (bw - 6 * dp); val wy = hor - bh + 4 * dp + Draw.rand(k + i * 3) * (bh - 8 * dp)
                    c.drawRect(wx, wy, wx + 2 * dp, wy + 2 * dp, fill)
                }
            }
            bx += bw + 2 * dp; i++
        }
    }

    private fun angleOf(a: Arrow) = when (a) {
        Arrow.LEFT -> -90f; Arrow.SLIGHT_LEFT -> -45f; Arrow.RIGHT -> 90f; Arrow.SLIGHT_RIGHT -> 45f; else -> 0f
    }

    private fun paintedArrow(c: Canvas, a: Arrow, cx: Float, cy: Float, size: Float) {
        c.save(); c.translate(cx, cy); c.scale(1f, 0.45f)
        val col = Color.argb(217, 240, 243, 250)
        fill.color = col; stroke.color = col
        val u = size * 0.09f
        stroke.strokeWidth = u * 0.9f; stroke.strokeCap = Paint.Cap.BUTT
        if (a == Arrow.UTURN) {
            path.reset(); path.moveTo(u, u * 4); path.lineTo(u, -u)
            rect.set(-u, -u * 2, u, 0f); path.arcTo(rect, 0f, -180f); path.lineTo(-u, u * 1.5f)
            c.drawPath(path, stroke); tip(c, -u, u * 1.5f, 180f, u)
        } else {
            val ang = angleOf(a)
            if (ang == 0f) {
                c.drawLine(0f, u * 4, 0f, -u * 1.5f, stroke); tip(c, 0f, -u * 1.5f, 0f, u)
            } else {
                val r = Math.toRadians(ang.toDouble())
                val ex = (sin(r) * u * 2.6).toFloat(); val ey = (-cos(r) * u * 2.6 - u * 0.5).toFloat()
                path.reset(); path.moveTo(0f, u * 4); path.lineTo(0f, 0f); path.quadTo(0f, ey, ex, ey)
                stroke.style = Paint.Style.STROKE
                c.drawPath(path, stroke); tip(c, ex, ey, ang, u)
            }
        }
        stroke.strokeCap = Paint.Cap.ROUND
        c.restore()
    }

    private fun tip(c: Canvas, x: Float, y: Float, ang: Float, u: Float) {
        c.save(); c.translate(x, y); c.rotate(ang)
        path.reset(); path.moveTo(0f, -u * 1.8f); path.lineTo(u * 1.3f, u * 0.2f); path.lineTo(-u * 1.3f, u * 0.2f); path.close()
        c.drawPath(path, fill); c.restore()
    }

    /** SUV compacto plateado visto desde atrás (rueda de repuesto en el portón, focos verticales). Sin logos. */
    private fun suv(c: Canvas, cx: Float, by: Float, cw: Float) {
        val ch = cw * 0.92f; val x0 = cx - cw / 2; val top = by - ch
        val bt = top + ch * 0.36f; val bb = by - ch * 0.12f
        // Sombra
        fill.shader = RadialGradient(cx, by, cw * 0.62f, Color.argb(180, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        rect.set(cx - cw * 0.62f, by - 2 - ch * 0.09f, cx + cw * 0.62f, by - 2 + ch * 0.09f); c.drawOval(rect, fill); fill.shader = null
        // Neumáticos
        fill.color = Color.rgb(8, 9, 11)
        rect.set(x0 + cw * 0.04f, by - ch * 0.20f, x0 + cw * 0.21f, by); c.drawRoundRect(rect, cw * 0.03f, cw * 0.03f, fill)
        rect.set(x0 + cw * 0.79f, by - ch * 0.20f, x0 + cw * 0.96f, by); c.drawRoundRect(rect, cw * 0.03f, cw * 0.03f, fill)
        // Carrocería
        path.reset()
        path.moveTo(x0 + cw * 0.02f, bb); path.lineTo(x0, bt + ch * 0.10f); path.quadTo(x0 + cw * 0.01f, bt, x0 + cw * 0.07f, bt - ch * 0.01f)
        path.lineTo(x0 + cw * 0.93f, bt - ch * 0.01f); path.quadTo(x0 + cw * 0.99f, bt, x0 + cw, bt + ch * 0.10f); path.lineTo(x0 + cw * 0.98f, bb); path.close()
        fill.shader = LinearGradient(x0, 0f, x0 + cw, 0f,
            intArrayOf(Color.rgb(125, 133, 146), Color.rgb(201, 206, 214), Color.rgb(230, 233, 238), Color.rgb(195, 200, 208), Color.rgb(111, 119, 132)),
            floatArrayOf(0f, 0.18f, 0.5f, 0.82f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(path, fill)
        // Cabina
        path.reset()
        path.moveTo(x0 + cw * 0.07f, bt); path.lineTo(x0 + cw * 0.15f, top + ch * 0.04f); path.quadTo(cx, top - ch * 0.02f, x0 + cw * 0.85f, top + ch * 0.04f)
        path.lineTo(x0 + cw * 0.93f, bt); path.close()
        fill.shader = LinearGradient(0f, top, 0f, bt, Color.rgb(174, 180, 190), Color.rgb(213, 217, 224), Shader.TileMode.CLAMP)
        c.drawPath(path, fill)
        // Luneta
        path.reset()
        path.moveTo(x0 + cw * 0.16f, bt - ch * 0.03f); path.lineTo(x0 + cw * 0.21f, top + ch * 0.09f); path.quadTo(cx, top + ch * 0.05f, x0 + cw * 0.79f, top + ch * 0.09f)
        path.lineTo(x0 + cw * 0.84f, bt - ch * 0.03f); path.close()
        fill.shader = LinearGradient(0f, top, 0f, bt, intArrayOf(Color.rgb(11, 18, 32), Color.rgb(26, 39, 64), Color.rgb(14, 22, 38)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(path, fill); fill.shader = null
        c.save(); c.clipPath(path)
        fill.color = Color.argb(26, 255, 255, 255)
        val refl = Path().apply { moveTo(x0 + cw * 0.30f, top); lineTo(x0 + cw * 0.42f, top); lineTo(x0 + cw * 0.30f, bt); lineTo(x0 + cw * 0.18f, bt); close() }
        c.drawPath(refl, fill); c.restore()
        // Alerón, rieles y tercera luz de freno
        fill.color = Color.rgb(107, 115, 128)
        rect.set(x0 + cw * 0.17f, top + ch * 0.005f, x0 + cw * 0.83f, top + ch * 0.04f); c.drawRoundRect(rect, ch * 0.015f, ch * 0.015f, fill)
        fill.color = Color.rgb(42, 47, 56)
        rect.set(x0 + cw * 0.12f, top - ch * 0.035f, x0 + cw * 0.18f, top + ch * 0.015f); c.drawRoundRect(rect, 3f, 3f, fill)
        rect.set(x0 + cw * 0.82f, top - ch * 0.035f, x0 + cw * 0.88f, top + ch * 0.015f); c.drawRoundRect(rect, 3f, 3f, fill)
        fill.color = Color.rgb(255, 42, 42)
        rect.set(cx - cw * 0.09f, top + ch * 0.025f, cx + cw * 0.09f, top + ch * 0.037f); c.drawRoundRect(rect, 2f, 2f, fill)
        // Focos traseros verticales
        for (side in intArrayOf(-1, 1)) {
            val outer = if (side < 0) x0 + cw * 0.015f else x0 + cw * 0.985f
            val inner = if (side < 0) x0 + cw * 0.105f else x0 + cw * 0.895f
            path.reset()
            path.moveTo(outer, bt + ch * 0.02f); path.lineTo(inner, bt - ch * 0.005f); path.lineTo(inner, bt + ch * 0.20f); path.lineTo(outer, bt + ch * 0.22f); path.close()
            fill.shader = LinearGradient(0f, bt, 0f, bt + ch * 0.22f,
                intArrayOf(Color.rgb(255, 74, 61), Color.rgb(196, 22, 28), Color.rgb(241, 241, 241), Color.rgb(217, 217, 217), Color.rgb(255, 138, 0), Color.rgb(214, 95, 0)),
                floatArrayOf(0f, 0.55f, 0.56f, 0.7f, 0.71f, 1f), Shader.TileMode.CLAMP)
            fill.setShadowLayer(cw * 0.06f, 0f, 0f, Color.argb(230, 255, 40, 40))
            c.drawPath(path, fill)
            fill.clearShadowLayer(); fill.shader = null
        }
        // Portón
        stroke.color = Color.argb(150, 60, 66, 78); stroke.strokeWidth = 1.5f * dp
        path.reset(); path.moveTo(x0 + cw * 0.12f, bt + ch * 0.005f); path.lineTo(x0 + cw * 0.12f, bb - ch * 0.02f)
        path.lineTo(x0 + cw * 0.88f, bb - ch * 0.02f); path.lineTo(x0 + cw * 0.88f, bt + ch * 0.005f)
        c.drawPath(path, stroke)
        // Rueda de repuesto con tapa
        val sx = cx + cw * 0.02f; val sy = bt + ch * 0.21f; val sr = cw * 0.17f
        fill.color = Color.argb(90, 0, 0, 0); c.drawCircle(sx + 2, sy + 4, sr * 1.02f, fill)
        fill.shader = RadialGradient(sx - sr * 0.3f, sy - sr * 0.3f, sr * 1.2f,
            intArrayOf(Color.rgb(184, 190, 200), Color.rgb(140, 147, 159), Color.rgb(59, 65, 76)), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(sx, sy, sr, fill); fill.shader = null
        stroke.color = Color.rgb(48, 53, 63); stroke.strokeWidth = sr * 0.10f; c.drawCircle(sx, sy, sr * 0.95f, stroke)
        stroke.color = Color.argb(64, 255, 255, 255); stroke.strokeWidth = 2 * dp
        rect.set(sx - sr * 0.62f, sy - sr * 0.62f, sx + sr * 0.62f, sy + sr * 0.62f); c.drawArc(rect, 198f, 108f, false, stroke)
        // Parachoques
        fill.shader = LinearGradient(0f, bb - ch * 0.08f, 0f, by, Color.rgb(58, 63, 72), Color.rgb(28, 31, 37), Shader.TileMode.CLAMP)
        rect.set(x0 + cw * 0.01f, bb - ch * 0.05f, x0 + cw * 0.99f, bb + ch * 0.05f); c.drawRoundRect(rect, cw * 0.04f, cw * 0.04f, fill); fill.shader = null
        // Patente en blanco (sin texto) y escape
        fill.color = Color.rgb(244, 244, 240)
        rect.set(cx - cw * 0.13f, bb - ch * 0.13f, cx + cw * 0.13f, bb - ch * 0.055f); c.drawRoundRect(rect, 3f, 3f, fill)
        fill.color = Color.rgb(10, 10, 10)
        rect.set(x0 + cw * 0.75f, by - ch * 0.079f, x0 + cw * 0.81f, by - ch * 0.051f); c.drawOval(rect, fill)
    }
}
