package cl.panelauto.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import cl.panelauto.core.Backoff
import java.io.File

/** Descarga chile-roads.bin una vez desde el release "datos" de GitHub. */
class DataDownloader(private val ctx: Context) {
    companion object {
        const val URL = "https://github.com/lantoniocponce4-glitch/Panel-auto/releases/download/datos/chile-roads.bin"
        private const val PREFS = "datos"
        private const val KEY_ID = "download_id"
    }

    sealed class State {
        object Ready : State()
        data class Downloading(val percent: Int) : State()
        object Failed : State()
    }

    private val dir: File get() = ctx.getExternalFilesDir(null) ?: ctx.filesDir
    val file: File get() = File(dir, "chile-roads.bin")
    private val part: File get() = File(dir, "chile-roads.bin.part")
    private val dm get() = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private val prefs get() = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val backoff = Backoff(60_000)

    /** Revisa el estado y avanza: termina la descarga, la inicia o reintenta. */
    fun poll(): State {
        if (file.exists() && file.length() > 0) return State.Ready
        val id = prefs.getLong(KEY_ID, -1L)
        if (id != -1L) {
            dm.query(DownloadManager.Query().setFilterById(id)).use { c ->
                if (c != null && c.moveToFirst()) {
                    val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    when (status) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            prefs.edit().remove(KEY_ID).apply()
                            if (part.exists() && part.length() > 0 && part.renameTo(file)) return State.Ready
                            backoff.failed(System.currentTimeMillis())
                            return State.Failed
                        }
                        DownloadManager.STATUS_FAILED -> {
                            dm.remove(id); prefs.edit().remove(KEY_ID).apply()
                            backoff.failed(System.currentTimeMillis())
                            return State.Failed
                        }
                        else -> return State.Downloading(if (total > 0) (done * 100 / total).toInt() else 0)
                    }
                }
            }
            prefs.edit().remove(KEY_ID).apply()
        }
        if (!backoff.canTry(System.currentTimeMillis())) return State.Failed
        start()
        return State.Downloading(0)
    }

    private fun start() {
        part.delete()
        val req = DownloadManager.Request(Uri.parse(URL))
            .setTitle("Mapa de Chile (Panel Auto)")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationUri(Uri.fromFile(part))
        prefs.edit().putLong(KEY_ID, dm.enqueue(req)).apply()
    }
}
