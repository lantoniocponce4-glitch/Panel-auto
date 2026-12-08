package cl.panelauto.core

import kotlin.math.roundToInt

/** Suaviza la velocidad del GPS. Entrada en m/s, salida en km/h (null = sin señal). */
class SpeedFilter {
    private var ema: Double? = null

    fun update(mps: Float?): Int? {
        if (mps == null) return null
        val kmh = mps * 3.6
        if (kmh < 3.0) { ema = null; return 0 }
        val prev = ema
        val v = if (prev == null) kmh else 0.5 * kmh + 0.5 * prev
        ema = v
        return v.roundToInt()
    }
}
