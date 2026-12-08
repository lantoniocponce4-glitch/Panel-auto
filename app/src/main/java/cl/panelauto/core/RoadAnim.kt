package cl.panelauto.core

object RoadAnim {
    /** Largo de un ciclo de línea discontinua (raya + espacio), en metros. */
    const val DASH_PERIOD_M = 6.0

    /** Avanza la fase [0,1) de las rayas según la velocidad real. */
    fun advance(phase: Double, speedKmh: Int, dtMs: Long): Double {
        val cycles = speedKmh / 3.6 * dtMs / 1000.0 / DASH_PERIOD_M
        val p = (phase + cycles) % 1.0
        return if (p < 0) p + 1 else p
    }

    /** Metros recorridos: suma la distancia del cuadro a la velocidad real. */
    fun distance(meters: Double, speedKmh: Int, dtMs: Long): Double = meters + speedKmh / 3.6 * dtMs / 1000.0

    /** Fracción del arco del velocímetro (0..1). */
    fun gaugeFraction(speedKmh: Int?, maxKmh: Int): Double =
        if (speedKmh == null || speedKmh <= 0) 0.0 else minOf(1.0, speedKmh.toDouble() / maxKmh)
}
