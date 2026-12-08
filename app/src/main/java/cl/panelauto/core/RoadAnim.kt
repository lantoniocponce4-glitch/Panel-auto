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
}
