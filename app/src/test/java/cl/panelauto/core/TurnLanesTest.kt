package cl.panelauto.core

import org.junit.Assert.assertEquals
import org.junit.Test
import cl.panelauto.core.Arrow.*

class TurnLanesTest {
    @Test
    fun parsesFourLanes() {
        assertEquals(listOf(setOf(LEFT), setOf(THROUGH), setOf(THROUGH, RIGHT)),
            TurnLanes.parse("left|through|through;right", 3))
    }

    @Test
    fun emptySegmentsAreNone() {
        assertEquals(listOf(setOf(NONE), setOf(NONE), setOf(NONE)), TurnLanes.parse("none||", 0))
    }

    @Test
    fun emptyStringUsesLaneCount() {
        assertEquals(List(3) { setOf(NONE) }, TurnLanes.parse("", 3))
    }

    @Test
    fun unknownEverythingGivesTwoLanes() {
        assertEquals(List(2) { setOf(NONE) }, TurnLanes.parse("", 0))
    }

    @Test
    fun slightAndTrailingBar() {
        assertEquals(listOf(setOf(SLIGHT_LEFT, THROUGH), setOf(NONE)), TurnLanes.parse("slight_left;through|", 0))
    }

    @Test
    fun oddValuesDoNotThrow() {
        assertEquals(listOf(setOf(LEFT), setOf(UTURN), setOf(NONE), setOf(RIGHT)),
            TurnLanes.parse("sharp_left|reverse|merge_to_left|sharp_right", 4))
    }
}
