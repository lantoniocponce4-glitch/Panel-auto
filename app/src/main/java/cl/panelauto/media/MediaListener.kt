package cl.panelauto.media

import android.service.notification.NotificationListenerService

/** Solo existe para que Android permita leer qué canción suena (MediaSession). */
class MediaListener : NotificationListenerService()
