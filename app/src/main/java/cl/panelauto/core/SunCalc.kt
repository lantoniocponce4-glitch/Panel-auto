package cl.panelauto.core

import kotlin.math.cos
import kotlin.math.sin

object SunCalc {
    /** True si el sol está bajo el horizonte (con margen civil -6°) en ese lugar e instante. */
    fun isNight(lat: Double, lon: Double, epochMs: Long): Boolean = elevationDeg(lat, lon, epochMs) < -6.0

    fun elevationDeg(lat: Double, lon: Double, epochMs: Long): Double {
        val d = epochMs / 86_400_000.0 + 2440587.5 - 2451545.0 // días desde J2000
        val g = Math.toRadians((357.529 + 0.98560028 * d) % 360)
        val q = (280.459 + 0.98564736 * d) % 360
        val l = Math.toRadians((q + 1.915 * sin(g) + 0.020 * sin(2 * g)) % 360)
        val e = Math.toRadians(23.439 - 0.00000036 * d)
        val decl = Math.asin(sin(e) * sin(l))
        val ra = Math.atan2(cos(e) * sin(l), cos(l))
        val gmst = (18.697374558 + 24.06570982441908 * d) % 24
        val lst = Math.toRadians(((gmst * 15 + lon) % 360 + 360) % 360)
        val ha = lst - ra
        val phi = Math.toRadians(lat)
        val elev = Math.asin(sin(phi) * sin(decl) + cos(phi) * cos(decl) * cos(ha))
        return Math.toDegrees(elev)
    }
}
