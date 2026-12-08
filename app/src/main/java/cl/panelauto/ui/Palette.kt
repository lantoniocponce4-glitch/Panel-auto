package cl.panelauto.ui

import android.graphics.Color

class Palette(
    val night: Boolean,
    val bgTop: Int, val bgBottom: Int,
    val panelTop: Int, val panelBottom: Int, val panelStroke: Int,
    val text: Int, val dim: Int, val accent: Int, val accent2: Int,
    val skyTop: Int, val skyMid: Int, val skyHorizon: Int, val city: Int, val ground: Int,
    val asphaltFar: Int, val asphaltNear: Int,
    val mapBg: Int, val mapRoad: Int, val mapMajor: Int,
) {
    companion object {
        val RED = Color.rgb(255, 59, 48)
        val AMBER = Color.rgb(255, 176, 32)
        val NIGHT = Palette(
            night = true,
            bgTop = Color.rgb(10, 15, 26), bgBottom = Color.rgb(3, 5, 10),
            panelTop = Color.argb(235, 28, 36, 52), panelBottom = Color.argb(235, 14, 19, 30), panelStroke = Color.argb(18, 255, 255, 255),
            text = Color.rgb(244, 246, 251), dim = Color.rgb(139, 149, 168), accent = Color.rgb(61, 169, 252), accent2 = Color.rgb(123, 92, 255),
            skyTop = Color.rgb(7, 11, 22), skyMid = Color.rgb(22, 33, 58), skyHorizon = Color.rgb(42, 53, 84),
            city = Color.rgb(13, 19, 34), ground = Color.rgb(15, 20, 29),
            asphaltFar = Color.rgb(26, 31, 41), asphaltNear = Color.rgb(43, 49, 61),
            mapBg = Color.rgb(11, 17, 28), mapRoad = Color.rgb(46, 58, 82), mapMajor = Color.rgb(201, 162, 83),
        )
        val DAY = Palette(
            night = false,
            bgTop = Color.rgb(32, 40, 56), bgBottom = Color.rgb(18, 24, 36),
            panelTop = Color.argb(240, 44, 54, 74), panelBottom = Color.argb(240, 28, 36, 52), panelStroke = Color.argb(26, 255, 255, 255),
            text = Color.rgb(248, 250, 253), dim = Color.rgb(170, 180, 198), accent = Color.rgb(61, 169, 252), accent2 = Color.rgb(123, 92, 255),
            skyTop = Color.rgb(76, 140, 214), skyMid = Color.rgb(140, 190, 235), skyHorizon = Color.rgb(205, 226, 245),
            city = Color.rgb(120, 140, 170), ground = Color.rgb(96, 110, 96),
            asphaltFar = Color.rgb(88, 94, 104), asphaltNear = Color.rgb(66, 72, 82),
            mapBg = Color.rgb(30, 40, 56), mapRoad = Color.rgb(78, 94, 124), mapMajor = Color.rgb(222, 182, 98),
        )
    }
}
