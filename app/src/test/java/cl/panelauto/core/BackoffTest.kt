package cl.panelauto.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackoffTest {
    @Test
    fun allowsFirstAttempt() = assertTrue(Backoff(60_000).canTry(0))

    @Test
    fun waitsAfterFailure() {
        val b = Backoff(60_000)
        b.failed(1_000)
        assertFalse(b.canTry(30_000))
        assertTrue(b.canTry(61_000))
    }
}
