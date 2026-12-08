package cl.panelauto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedFilterTest {
    @Test
    fun noFixGivesNull() = assertNull(SpeedFilter().update(null))

    @Test
    fun crawlNoiseIsZero() = assertEquals(0, SpeedFilter().update(0.5f))

    @Test
    fun smoothsWithHalfWeight() {
        val f = SpeedFilter()
        assertEquals(36, f.update(10f))
        assertEquals(54, f.update(20f))
        assertNull(f.update(null))
        assertEquals(63, f.update(20f))
        assertEquals(0, f.update(0.5f))
        assertEquals(36, f.update(10f))
    }
}
