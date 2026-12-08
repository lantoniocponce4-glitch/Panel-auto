package cl.panelauto.ui

import android.graphics.Color

class Palette(
    val bg: Int, val panel: Int, val text: Int, val dim: Int, val accent: Int,
    val road: Int, val roadEdge: Int, val lane: Int, val sky: Int,
    val mapBg: Int, val mapRoad: Int, val mapMajor: Int,
) {
    companion object {
        val NIGHT = Palette(
            bg = Color.rgb(8, 11, 18), panel = Color.rgb(18, 24, 36), text = Color.WHITE,
            dim = Color.rgb(140, 150, 170), accent = Color.rgb(61, 169, 252),
            road = Color.rgb(34, 38, 48), roadEdge = Color.rgb(200, 205, 215), lane = Color.rgb(230, 232, 240),
            sky = Color.rgb(14, 20, 34), mapBg = Color.rgb(16, 22, 32), mapRoad = Color.rgb(70, 80, 100),
            mapMajor = Color.rgb(200, 170, 90),
        )
        val DAY = Palette(
            bg = Color.rgb(226, 231, 238), panel = Color.rgb(245, 247, 250), text = Color.rgb(20, 24, 32),
            dim = Color.rgb(95, 105, 120), accent = Color.rgb(0, 110, 210),
            road = Color.rgb(90, 96, 108), roadEdge = Color.WHITE, lane = Color.WHITE,
            sky = Color.rgb(170, 200, 230), mapBg = Color.rgb(236, 238, 232), mapRoad = Color.rgb(255, 255, 255),
            mapMajor = Color.rgb(250, 200, 80),
        )
    }
}
