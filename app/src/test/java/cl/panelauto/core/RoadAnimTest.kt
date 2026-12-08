package cl.panelauto.core

import org.junit.Assert.assertEquals
import org.junit.Test

class RoadAnimTest {
    @Test
    fun stoppedDoesNotMove() = assertEquals(0.25, RoadAnim.advance(0.25, 0, 16).toDouble(), 1e-9)

    @Test
    fun movesSixMeterDashesAtRealSpeedAndWraps() =
        // 36 km/h = 10 m/s; 1 s → 10/6 ciclos; 0.9 + 1.6667 = 2.5667 → 0.5667
        assertEquals(0.5667, RoadAnim.advance(0.9, 36, 1000), 1e-3)
}

class RoadDistanceTest {
    @Test
    fun accumulatesMetersAtRealSpeed() =
        // 36 km/h durante 500 ms = 5 m
        org.junit.Assert.assertEquals(105.0, RoadAnim.distance(100.0, 36, 500), 1e-9)

    @Test
    fun stoppedKeepsDistance() = org.junit.Assert.assertEquals(7.5, RoadAnim.distance(7.5, 0, 16), 1e-9)
}

class GaugeTest {
    @Test
    fun sweepIsClampedFraction() {
        org.junit.Assert.assertEquals(0.5, RoadAnim.gaugeFraction(70, 140), 1e-9)
        org.junit.Assert.assertEquals(1.0, RoadAnim.gaugeFraction(200, 140), 1e-9)
        org.junit.Assert.assertEquals(0.0, RoadAnim.gaugeFraction(null, 140), 1e-9)
    }
}
