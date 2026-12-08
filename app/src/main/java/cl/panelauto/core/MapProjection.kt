package cl.panelauto.core

import kotlin.math.cos
import kotlin.math.sin

/** Proyecta lat/lon a pantalla con el auto en (0,0) y el rumbo hacia arriba (y negativa). */
class MapProjection(
    private val lat: Double,
    private val lon: Double,
    bearingDeg: Float,
    private val pxPerMeter: Double,
) {
    private val kx = 111_320.0 * cos(Math.toRadians(lat))
    private val c = cos(Math.toRadians(bearingDeg.toDouble()))
    private val s = sin(Math.toRadians(bearingDeg.toDouble()))

    fun toScreen(pLat: Double, pLon: Double): Pair<Double, Double> {
        val east = (pLon - lon) * kx
        val north = (pLat - lat) * 111_320.0
        // Rotar para que el rumbo quede hacia arriba.
        val right = east * c - north * s
        val ahead = east * s + north * c
        return Pair(right * pxPerMeter, -ahead * pxPerMeter)
    }

    /** Versión sin asignaciones para dibujar: escribe x,y en out[0], out[1]. */
    fun toScreenE6(latE6: Int, lonE6: Int, out: FloatArray) {
        val east = (lonE6 / 1e6 - lon) * kx
        val north = (latE6 / 1e6 - lat) * 111_320.0
        out[0] = ((east * c - north * s) * pxPerMeter).toFloat()
        out[1] = (-(east * s + north * c) * pxPerMeter).toFloat()
    }
}
