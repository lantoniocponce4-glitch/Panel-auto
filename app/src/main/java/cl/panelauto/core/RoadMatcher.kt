package cl.panelauto.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot

data class Match(val way: Way, val distanceM: Double)

object RoadMatcher {
    private const val MAX_DIST_M = 30.0
    private const val MAX_ANGLE = 60.0
    private const val M_PER_DEG = 111_320.0
    private const val M_PER_DEGREE_OF_ANGLE = 0.3

    /** Calle más probable para la posición y el rumbo (grados, 0 = norte). Null si nada a ≤ 30 m. */
    fun match(ways: List<Way>, lat: Double, lon: Double, bearingDeg: Float?): Match? {
        val kx = M_PER_DEG * cos(Math.toRadians(lat))
        var best: Match? = null
        var bestScore = Double.MAX_VALUE
        for (w in ways) {
            for (i in 0 until w.lon.size - 1) {
                // Proyección local en metros relativa al punto.
                val ax = (w.lon[i] / 1e6 - lon) * kx; val ay = (w.lat[i] / 1e6 - lat) * M_PER_DEG
                val bx = (w.lon[i + 1] / 1e6 - lon) * kx; val by = (w.lat[i + 1] / 1e6 - lat) * M_PER_DEG
                val dx = bx - ax; val dy = by - ay
                val len2 = dx * dx + dy * dy
                if (len2 == 0.0) continue
                val t = (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
                val dist = hypot(ax + t * dx, ay + t * dy)
                if (dist > MAX_DIST_M) continue
                var score = dist
                if (bearingDeg != null) {
                    val segBearing = (Math.toDegrees(atan2(dx, dy)) + 360) % 360
                    var diff = angleDiff(segBearing, bearingDeg.toDouble())
                    if (!w.oneway) diff = minOf(diff, 180 - diff)
                    if (diff > MAX_ANGLE) continue
                    score += diff * M_PER_DEGREE_OF_ANGLE
                }
                if (score < bestScore) { bestScore = score; best = Match(w, dist) }
            }
        }
        return best
    }

    private fun angleDiff(a: Double, b: Double): Double {
        val d = abs(a - b) % 360
        return if (d > 180) 360 - d else d
    }
}
