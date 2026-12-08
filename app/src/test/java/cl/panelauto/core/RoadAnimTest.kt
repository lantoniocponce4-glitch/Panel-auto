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
