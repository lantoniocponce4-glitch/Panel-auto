package cl.panelauto.media

/** Lo que suena ahora. positionMs < 0 o durationMs <= 0 = desconocido. */
data class NowPlaying(
    val title: String,
    val artist: String,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long,
) {
    /** Avance 0..1 al instante nowMs (reloj de uptime), o null si la fuente no lo informa. */
    fun progress(nowMs: Long): Double? {
        if (durationMs <= 0 || positionMs < 0) return null
        val pos = if (playing) positionMs + (nowMs - updatedAtMs) else positionMs
        return (pos.toDouble() / durationMs).coerceIn(0.0, 1.0)
    }

    fun positionAt(nowMs: Long): Long = if (playing) positionMs + (nowMs - updatedAtMs) else positionMs

    companion object {
        val EMPTY = NowPlaying("", "", false, -1, 0, 0)
    }
}
