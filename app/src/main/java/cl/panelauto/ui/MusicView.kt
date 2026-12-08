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
import android.graphics.Typeface
import android.os.SystemClock
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import cl.panelauto.media.NowPlaying
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/** Tarjeta izquierda: reloj, canción con ecualizador animado, progreso y botones. */
class MusicView(context: Context) : View(context) {
    var palette: Palette = Palette.NIGHT
        set(v) { field = v; invalidate() }
    var onPrev: () -> Unit = {}
    var onPlayPause: () -> Unit = {}
    var onNext: () -> Unit = {}
    var onAskPermission: () -> Unit = {}
    var hasPermission = true
        set(v) { field = v; invalidate() }
    private var np = NowPlaying.EMPTY

    private val dp = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val path = Path()
    private val clock = SimpleDateFormat("HH:mm", Locale("es", "CL"))
    private val date = SimpleDateFormat("EEEE d 'de' MMMM", Locale("es", "CL"))
    private val btn = Array(3) { RectF() }
    private val permRect = RectF()
    private var pressed = -1
    private val t0 = SystemClock.uptimeMillis()

    fun setNowPlaying(n: NowPlaying) { np = n; invalidate() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val p = palette
        Draw.panel(c, w, h, 18 * dp, p)
        val pad = 20 * dp
        val now = Date()
        text.textAlign = Paint.Align.LEFT
        text.color = p.text; text.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL); text.textSize = 40 * dp
        c.drawText(clock.format(now), pad, pad + 36 * dp, text)
        text.typeface = Typeface.DEFAULT; text.color = p.dim; text.textSize = 14 * dp
        c.drawText(date.format(now), pad + 2 * dp, pad + 60 * dp, text)

        // Carátula con ecualizador
        val ax = pad; val ay = pad + 78 * dp; val aw = w - 2 * pad; val ah = min(aw * 0.62f, h * 0.26f)
        fill.shader = LinearGradient(ax, ay, ax + aw, ay + ah, intArrayOf(Color.rgb(43, 29, 92), p.accent2, p.accent), null, Shader.TileMode.CLAMP)
        rect.set(ax, ay, ax + aw, ay + ah); c.drawRoundRect(rect, 14 * dp, 14 * dp, fill); fill.shader = null
        val t = (SystemClock.uptimeMillis() - t0) / 1000.0
        fill.color = Color.argb(217, 255, 255, 255)
        val bars = 18; val bw = (aw - 32 * dp) / bars
        for (i in 0 until bars) {
            val bh = if (np.playing) (0.25 + 0.75 * abs(sin(t * 3.1 + i * 0.7) * sin(t * 1.7 + i * 0.3))).toFloat() * ah * 0.5f else ah * 0.06f
            rect.set(ax + 16 * dp + i * bw, ay + ah * 0.80f - bh, ax + 16 * dp + (i + 1) * bw - 4 * dp, ay + ah * 0.80f)
            c.drawRoundRect(rect, 3 * dp, 3 * dp, fill)
        }
        text.color = Color.argb(230, 255, 255, 255); text.textSize = 12 * dp; text.isFakeBoldText = true
        c.drawText(if (np.playing) "SONANDO" else "MÚSICA", ax + 14 * dp, ay + 22 * dp, text)
        text.isFakeBoldText = false

        // Título y artista
        var y = ay + ah + 34 * dp
        text.color = p.text; text.textSize = 21 * dp; text.isFakeBoldText = true
        c.drawText(ellipsize(np.title.ifEmpty { "Bluetooth" }, aw), pad, y, text)
        text.isFakeBoldText = false
        y += 24 * dp
        text.color = p.dim; text.textSize = 15 * dp
        c.drawText(ellipsize(np.artist, aw), pad, y, text)

        // Progreso (solo si la fuente lo informa) o botón de permiso
        y += 22 * dp
        if (!hasPermission) {
            text.textSize = 14 * dp
            permRect.set(pad, y, w - pad, y + 36 * dp)
            fill.color = p.accent; c.drawRoundRect(permRect, 18 * dp, 18 * dp, fill)
            text.color = Color.WHITE; text.textAlign = Paint.Align.CENTER
            c.drawText("Permitir ver canción", w / 2, permRect.centerY() + 5 * dp, text)
            text.textAlign = Paint.Align.LEFT
        } else {
            permRect.setEmpty()
            val now2 = SystemClock.elapsedRealtime()
            np.progress(now2)?.let { f ->
                fill.color = Color.argb(30, 255, 255, 255)
                rect.set(pad, y, w - pad, y + 5 * dp); c.drawRoundRect(rect, 3 * dp, 3 * dp, fill)
                fill.color = p.accent
                rect.set(pad, y, pad + aw * f.toFloat(), y + 5 * dp); c.drawRoundRect(rect, 3 * dp, 3 * dp, fill)
                fill.color = Color.WHITE; c.drawCircle(pad + aw * f.toFloat(), y + 2.5f * dp, 6 * dp, fill)
                text.color = p.dim; text.textSize = 12 * dp
                c.drawText(mmss(np.positionAt(now2)), pad, y + 22 * dp, text)
                text.textAlign = Paint.Align.RIGHT; c.drawText(mmss(np.durationMs), w - pad, y + 22 * dp, text); text.textAlign = Paint.Align.LEFT
            }
        }

        // Botones
        val by = min(h - 48 * dp, y + 76 * dp)
        val xs = floatArrayOf(w * 0.22f, w * 0.5f, w * 0.78f)
        for (i in 0..2) {
            val r = (if (i == 1) 32f else 28f) * dp
            btn[i].set(xs[i] - r - 6 * dp, by - r - 6 * dp, xs[i] + r + 6 * dp, by + r + 6 * dp)
            if (i == 1) {
                fill.color = if (pressed == 1) Color.WHITE else p.accent
                fill.setShadowLayer(16 * dp, 0f, 0f, p.accent)
                c.drawCircle(xs[i], by, r, fill); fill.clearShadowLayer()
            } else {
                fill.color = if (pressed == i) Color.argb(70, 255, 255, 255) else Color.argb(18, 255, 255, 255)
                c.drawCircle(xs[i], by, r, fill)
                fill.style = Paint.Style.STROKE; fill.strokeWidth = 1.5f * dp; fill.color = Color.argb(36, 255, 255, 255)
                c.drawCircle(xs[i], by, r, fill); fill.style = Paint.Style.FILL
            }
            icon(c, i, xs[i], by, (if (i == 1) 10.5f else 8.5f) * dp, if (i == 1 && pressed == 1) p.accent else Color.WHITE)
        }
        if (np.playing) postInvalidateDelayed(40) else postInvalidateDelayed(15_000)
    }

    private fun icon(c: Canvas, k: Int, cx: Float, cy: Float, u: Float, color: Int) {
        fill.color = color
        fun tri(x0: Float, d: Int) { path.reset(); path.moveTo(x0, cy - u); path.lineTo(x0 + d * u * 1.4f, cy); path.lineTo(x0, cy + u); path.close(); c.drawPath(path, fill) }
        when (k) {
            0 -> { c.drawRect(cx - u * 1.6f, cy - u, cx - u * 1.2f, cy + u, fill); tri(cx + u * 0.2f, -1); tri(cx + u * 1.6f, -1) }
            2 -> { c.drawRect(cx + u * 1.2f, cy - u, cx + u * 1.6f, cy + u, fill); tri(cx - u * 0.2f, 1); tri(cx - u * 1.6f, 1) }
            1 -> if (np.playing) {
                c.drawRect(cx - u * 0.9f, cy - u, cx - u * 0.3f, cy + u, fill); c.drawRect(cx + u * 0.3f, cy - u, cx + u * 0.9f, cy + u, fill)
            } else tri(cx - u * 0.5f, 1)
        }
    }

    private fun ellipsize(s: String, max: Float) = TextUtils.ellipsize(s, android.text.TextPaint(text), max, TextUtils.TruncateAt.END).toString()

    private fun mmss(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val hit = (0..2).firstOrNull { btn[it].contains(e.x, e.y) } ?: if (permRect.contains(e.x, e.y)) 3 else -1
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { pressed = hit; invalidate(); return hit >= 0 }
            MotionEvent.ACTION_UP -> {
                if (hit >= 0 && hit == pressed) when (hit) { 0 -> onPrev(); 1 -> onPlayPause(); 2 -> onNext(); 3 -> onAskPermission() }
                pressed = -1; invalidate(); return true
            }
            MotionEvent.ACTION_CANCEL -> { pressed = -1; invalidate() }
        }
        return true
    }
}
