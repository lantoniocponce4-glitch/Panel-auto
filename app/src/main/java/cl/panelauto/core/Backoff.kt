package cl.panelauto.core

/** Espera un tiempo fijo después de un fallo antes de permitir otro intento. */
class Backoff(private val waitMs: Long) {
    private var lastFailMs: Long? = null

    fun canTry(nowMs: Long): Boolean = lastFailMs?.let { nowMs - it >= waitMs } ?: true

    fun failed(nowMs: Long) { lastFailMs = nowMs }
}
