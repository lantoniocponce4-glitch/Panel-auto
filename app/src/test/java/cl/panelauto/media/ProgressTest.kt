package cl.panelauto.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressTest {
    @Test
    fun playingAdvancesFromLastUpdate() {
        val np = NowPlaying("t", "a", playing = true, positionMs = 10_000, durationMs = 200_000, updatedAtMs = 1_000)
        assertEquals(0.075, np.progress(6_000)!!, 1e-9) // 10 s + 5 s = 15 s de 200 s
    }

    @Test
    fun pausedStaysPut() {
        val np = NowPlaying("t", "a", playing = false, positionMs = 10_000, durationMs = 200_000, updatedAtMs = 1_000)
        assertEquals(0.05, np.progress(60_000)!!, 1e-9)
    }

    @Test
    fun unknownDurationHasNoBar() {
        assertNull(NowPlaying("t", "a", true, 10_000, 0, 0).progress(5_000))
        assertNull(NowPlaying("t", "a", true, -1, 200_000, 0).progress(5_000))
    }
}
