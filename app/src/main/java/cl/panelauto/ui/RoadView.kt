package cl.panelauto.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.Choreographer
import android.view.View
import cl.panelauto.core.Arrow
import cl.panelauto.core.RoadAnim

/** Carretera en perspectiva con rayas que avanzan a la velocidad real y flechas por pista. */
class RoadView(context: Context) : View(context), Choreographer.FrameCallback {
    private var lanes: List<Set<Arrow>> = List(2) { setOf(Arrow.NONE) }
    private var speedKmh = 0
    private var phase = 0.0
    private var lastFrameNs = 0L
    private var running = false
    var palette: Palette = Palette.NIGHT
        set(v) { field = v; invalidate() }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val path = Path()
    private val rect = RectF()

    private val zNear = 5.0   // metros: distancia "de cámara" al borde inferior
    private val zFar = 80.0

    fun setState(lanes: List<Set<Arrow>>, speedKmh: Int) {
        this.lanes = lanes.ifEmpty { List(2) { setOf(Arrow.NONE) } }.take(8)
        this.speedKmh = speedKmh
        invalidate()
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); running = true; lastFrameNs = 0; Choreographer.getInstance().postFrameCallback(this) }
    override fun onDetachedFromWindow() { running = false; Choreographer.getInstance().removeFrameCallback(this); super.onDetachedFromWindow() }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        if (lastFrameNs != 0L && speedKmh > 0) {
            val dt = ((frameTimeNanos - lastFrameNs) / 1_000_000L).coerceIn(0, 100)
            phase = RoadAnim.advance(phase, speedKmh, dt)
            invalidate()
        }
        lastFrameNs = frameTimeNanos
        Choreographer.getInstance().postFrameCallback(this)
    }

    // Geometría: y en pantalla y semiancho del camino para una distancia z (m).
    private fun horizonY() = height * 0.16f
    private fun bottomY() = height.toFloat()
    private fun yAt(z: Double): Float = (horizonY() + (bottomY() - horizonY()) * (zNear / (zNear + z))).toFloat()
    private fun scaleAt(z: Double): Float = (zNear / (zNear + z)).toFloat()
    private fun boundaryX(i: Int, n: Int, z: Double): Float {
        val halfBottom = width * 0.47f
        val t = i.toFloat() / n - 0.5f
        return width / 2f + t * 2f * halfBottom * scaleAt(z)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val p = palette
        // Cielo / fondo
        fill.shader = LinearGradient(0f, 0f, 0f, h, p.sky, p.bg, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, fill)
        fill.shader = null

        val n = lanes.size
        // Calzada
        path.reset()
        path.moveTo(boundaryX(0, n, zFar), yAt(zFar))
        path.lineTo(boundaryX(n, n, zFar), yAt(zFar))
        path.lineTo(boundaryX(n, n, 0.0), yAt(0.0))
        path.lineTo(boundaryX(0, n, 0.0), yAt(0.0))
        path.close()
        fill.color = p.road
        c.drawPath(path, fill)

        // Bordes continuos
        stroke.color = p.roadEdge
        for (i in intArrayOf(0, n)) {
            stroke.strokeWidth = w * 0.008f
            c.drawLine(boundaryX(i, n, zFar), yAt(zFar), boundaryX(i, n, 0.0), yAt(0.0), stroke)
        }
        // Rayas discontinuas que avanzan
        stroke.color = p.lane
        val period = RoadAnim.DASH_PERIOD_M
        var k = 0
        while (true) {
            val zStart = (k - phase) * period
            if (zStart > zFar) break
            val z0 = maxOf(0.0, zStart); val z1 = minOf(zFar, zStart + period / 2)
            if (z1 > z0) {
                for (i in 1 until n) {
                    stroke.strokeWidth = maxOf(1.5f, w * 0.01f * scaleAt(z0))
                    c.drawLine(boundaryX(i, n, z0), yAt(z0), boundaryX(i, n, z1), yAt(z1), stroke)
                }
            }
            k++
        }
        // Flechas por pista
        val zArrow = 14.0
        val laneW = (boundaryX(1, n, zArrow) - boundaryX(0, n, zArrow))
        val size = minOf(laneW * 0.55f, h * 0.16f)
        for (i in 0 until n) {
            val cx = (boundaryX(i, n, zArrow) + boundaryX(i + 1, n, zArrow)) / 2f
            for (a in lanes[i]) drawArrow(c, a, cx, yAt(zArrow), size)
        }
        drawCar(c, w / 2f, h * 0.80f, minOf(w * 0.22f, (boundaryX(1, n, 3.0) - boundaryX(0, n, 3.0)) * 0.8f).coerceAtLeast(w * 0.12f))
    }

    private fun drawArrow(c: Canvas, a: Arrow, cx: Float, cy: Float, size: Float) {
        if (a == Arrow.NONE) return
        stroke.color = palette.lane
        stroke.strokeWidth = size * 0.12f
        fill.color = palette.lane
        val half = size / 2f
        c.save()
        c.translate(cx, cy)
        // Tallo vertical
        path.reset()
        if (a == Arrow.UTURN) {
            path.moveTo(half * 0.4f, half)
            path.lineTo(half * 0.4f, -half * 0.2f)
            rect.set(-half * 0.4f, -half * 0.6f, half * 0.4f, half * 0.2f)
            path.arcTo(rect, 0f, -180f)
            path.lineTo(-half * 0.4f, half * 0.3f)
            c.drawPath(path, stroke)
            head(c, -half * 0.4f, half * 0.55f, 180f, size)
            c.restore(); return
        }
        val angle = when (a) {
            Arrow.LEFT -> -90f; Arrow.SLIGHT_LEFT -> -45f
            Arrow.RIGHT -> 90f; Arrow.SLIGHT_RIGHT -> 45f
            else -> 0f
        }
        if (angle == 0f) {
            c.drawLine(0f, half, 0f, -half * 0.4f, stroke)
            head(c, 0f, -half * 0.6f, 0f, size)
        } else {
            c.drawLine(0f, half, 0f, 0f, stroke)
            val rad = Math.toRadians(angle.toDouble())
            val ex = (Math.sin(rad) * half * 0.6).toFloat()
            val ey = (-Math.cos(rad) * half * 0.6).toFloat()
            c.drawLine(0f, 0f, ex, ey, stroke)
            head(c, ex * 1.25f, ey * 1.25f, angle, size)
        }
        c.restore()
    }

    private fun head(c: Canvas, x: Float, y: Float, angleDeg: Float, size: Float) {
        c.save(); c.translate(x, y); c.rotate(angleDeg)
        path.reset()
        path.moveTo(0f, -size * 0.22f)
        path.lineTo(size * 0.2f, size * 0.08f)
        path.lineTo(-size * 0.2f, size * 0.08f)
        path.close()
        c.drawPath(path, fill)
        c.restore()
    }

    /** Auto visto desde atrás: dibujo propio y simple. */
    private fun drawCar(c: Canvas, cx: Float, cy: Float, carW: Float) {
        val carH = carW * 0.62f
        // Sombra
        fill.color = 0x66000000
        rect.set(cx - carW * 0.55f, cy + carH * 0.38f, cx + carW * 0.55f, cy + carH * 0.58f)
        c.drawOval(rect, fill)
        // Ruedas
        fill.color = 0xFF0C0C0E.toInt()
        rect.set(cx - carW * 0.48f, cy + carH * 0.15f, cx - carW * 0.30f, cy + carH * 0.5f); c.drawRoundRect(rect, 6f, 6f, fill)
        rect.set(cx + carW * 0.30f, cy + carH * 0.15f, cx + carW * 0.48f, cy + carH * 0.5f); c.drawRoundRect(rect, 6f, 6f, fill)
        // Carrocería
        fill.color = palette.accent
        rect.set(cx - carW / 2f, cy - carH * 0.05f, cx + carW / 2f, cy + carH * 0.4f)
        c.drawRoundRect(rect, carW * 0.12f, carW * 0.12f, fill)
        // Techo
        path.reset()
        path.moveTo(cx - carW * 0.36f, cy)
        path.lineTo(cx - carW * 0.26f, cy - carH * 0.42f)
        path.lineTo(cx + carW * 0.26f, cy - carH * 0.42f)
        path.lineTo(cx + carW * 0.36f, cy)
        path.close()
        c.drawPath(path, fill)
        // Luneta
        fill.color = 0xCC0A1020.toInt()
        path.reset()
        path.moveTo(cx - carW * 0.30f, cy - carH * 0.03f)
        path.lineTo(cx - carW * 0.23f, cy - carH * 0.36f)
        path.lineTo(cx + carW * 0.23f, cy - carH * 0.36f)
        path.lineTo(cx + carW * 0.30f, cy - carH * 0.03f)
        path.close()
        c.drawPath(path, fill)
        // Luces traseras
        fill.color = 0xFFFF3B30.toInt()
        rect.set(cx - carW * 0.46f, cy + carH * 0.06f, cx - carW * 0.26f, cy + carH * 0.16f); c.drawRoundRect(rect, 4f, 4f, fill)
        rect.set(cx + carW * 0.26f, cy + carH * 0.06f, cx + carW * 0.46f, cy + carH * 0.16f); c.drawRoundRect(rect, 4f, 4f, fill)
    }
}
