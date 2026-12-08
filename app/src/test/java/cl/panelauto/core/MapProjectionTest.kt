package cl.panelauto.core

import org.junit.Assert.assertEquals
import org.junit.Test

class MapProjectionTest {
    private val north100 = 100.0 / 111_320.0

    @Test
    fun headingNorthPointAheadIsUp() {
        val p = MapProjection(-33.45, -70.66, 0f, pxPerMeter = 2.0)
        val (x, y) = p.toScreen(-33.45 + north100, -70.66)
        assertEquals(0.0, x, 0.5); assertEquals(-200.0, y, 0.5)
    }

    @Test
    fun headingEastPointEastIsUp() {
        val east100 = 100.0 / (111_320.0 * Math.cos(Math.toRadians(-33.45)))
        val p = MapProjection(-33.45, -70.66, 90f, pxPerMeter = 1.0)
        val (x, y) = p.toScreen(-33.45, -70.66 + east100)
        assertEquals(0.0, x, 0.5); assertEquals(-100.0, y, 0.5)
    }

    @Test
    fun headingEastPointNorthIsLeft() {
        val p = MapProjection(-33.45, -70.66, 90f, pxPerMeter = 1.0)
        val (x, y) = p.toScreen(-33.45 + north100, -70.66)
        assertEquals(-100.0, x, 0.5); assertEquals(0.0, y, 0.5)
    }
}
