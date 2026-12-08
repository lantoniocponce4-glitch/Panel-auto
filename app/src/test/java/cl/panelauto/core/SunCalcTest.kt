package cl.panelauto.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SunCalcTest {
    // 2026-12-08 13:00 en Santiago (UTC-3) = 16:00Z
    private val noonish = 1796745600000L
    @Test
    fun santiagoMiddayIsDay() = assertFalse(SunCalc.isNight(-33.45, -70.66, noonish))

    @Test
    fun santiagoLateNightIsNight() = assertTrue(SunCalc.isNight(-33.45, -70.66, noonish + (10.5 * 3600_000).toLong()))

    @Test
    fun santiagoEarlyMorningIsNight() = assertTrue(SunCalc.isNight(-33.45, -70.66, noonish - 9 * 3600_000L))
}
