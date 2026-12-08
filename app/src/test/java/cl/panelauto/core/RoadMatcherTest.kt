package cl.panelauto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadMatcherTest {
    private val ways = RoadFile(sampleFile()).waysNear(-33445000, -70655000)
    private val fiveMetersNorth = 5.0 / 111_320.0

    @Test
    fun matchesRoadFiveMetersAway() {
        val m = RoadMatcher.match(ways, -33.445 + fiveMetersNorth, -70.658, 90f)!!
        assertEquals("Alameda", m.way.name)
        assertTrue(m.distanceM in 4.0..6.0)
    }

    @Test
    fun twoWayRoadMatchesOppositeBearing() {
        assertEquals("Alameda", RoadMatcher.match(ways, -33.445, -70.658, 270f)!!.way.name)
    }

    @Test
    fun noMatchFiftyMetersAway() {
        assertNull(RoadMatcher.match(ways, -33.445 + 10 * fiveMetersNorth, -70.658, 90f))
    }

    @Test
    fun onewayAgainstBearingIsRejected() {
        assertNull(RoadMatcher.match(ways, -33.447, -70.655, 180f))
        assertEquals("Norte", RoadMatcher.match(ways, -33.447, -70.655, 0f)!!.way.name)
    }

    @Test
    fun bearingPicksRoadAtIntersection() {
        assertEquals("Norte", RoadMatcher.match(ways, -33.44502, -70.65502, 2f)!!.way.name)
        assertEquals("Alameda", RoadMatcher.match(ways, -33.44502, -70.65502, 92f)!!.way.name)
    }

    @Test
    fun withoutBearingPicksNearest() {
        assertEquals("Norte", RoadMatcher.match(ways, -33.447, -70.65501, null)!!.way.name)
    }
}
