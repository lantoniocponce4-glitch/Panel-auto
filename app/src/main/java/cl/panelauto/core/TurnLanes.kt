package cl.panelauto.core

enum class Arrow { LEFT, SLIGHT_LEFT, THROUGH, SLIGHT_RIGHT, RIGHT, UTURN, NONE }

object TurnLanes {
    /** Pistas de izquierda a derecha según `turn:lanes` de OSM. Sin datos: `lanes` (o 2) pistas sin flecha. */
    fun parse(s: String, lanes: Int): List<Set<Arrow>> {
        if (s.isBlank()) return List(if (lanes > 0) lanes else 2) { setOf(Arrow.NONE) }
        return s.split('|').map { lane ->
            val arrows = lane.split(';').map { arrow(it.trim()) }.toSet()
            if (arrows.size > 1) arrows - Arrow.NONE else arrows
        }
    }

    private fun arrow(v: String): Arrow = when (v) {
        "left", "sharp_left" -> Arrow.LEFT
        "slight_left" -> Arrow.SLIGHT_LEFT
        "through" -> Arrow.THROUGH
        "slight_right" -> Arrow.SLIGHT_RIGHT
        "right", "sharp_right" -> Arrow.RIGHT
        "reverse" -> Arrow.UTURN
        else -> Arrow.NONE
    }
}
