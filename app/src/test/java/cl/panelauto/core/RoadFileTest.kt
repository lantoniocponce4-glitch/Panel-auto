package cl.panelauto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

fun sampleFile(): File {
    val url = RoadFileTest::class.java.classLoader!!.getResource("sample.bin")
    return File(url.toURI())
}

class RoadFileTest {
    @Test
    fun readsWaysAroundPoint() {
        val rf = RoadFile(sampleFile())
        val ways = rf.waysNear(-33445000, -70655000)
        val names = ways.map { it.name }.toSet()
        assertEquals(setOf("Alameda", "Norte"), names)
        val a = ways.first { it.name == "Alameda" }
        assertEquals(3, a.cls); assertEquals(4, a.lanes); assertEquals(50, a.maxspeed)
        assertEquals("left|through|through|right", a.turnLanes)
        assertTrue(ways.first { it.name == "Norte" }.oneway)
    }

    @Test
    fun farPointHasNoWays() {
        assertEquals(0, RoadFile(sampleFile()).waysNear(-30000000, -70000000).size)
    }

    @Test
    fun reverseCopyIsNotDrawn() {
        val v = RoadFile(sampleFile()).waysNear(-33431000, -70631500).first { it.name == "Vuelta" }
        assertTrue(v.oneway)
        assertEquals(false, v.draw)
        assertEquals(true, RoadFile(sampleFile()).waysNear(-33445000, -70655000).first().draw)
    }
}
