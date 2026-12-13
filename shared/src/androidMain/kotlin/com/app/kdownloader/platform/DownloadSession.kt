package com.app.kdownloader.platform

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Process-wide event bus between [KDownloaderDownloadService] (which owns the yt-dlp process)
 * and the UI flow returned by [ytDlpDownload].
 *
 * The service outlives the screen: it keeps the download running while the app is backgrounded,
 * and every collector simply forwards whatever the service emits. One download runs at a time,
 * matching the UI guard in `KDownloaderViewModel`.
 */
internal object DownloadSession {
    private val _events = MutableSharedFlow<DownloadEvent>(extraBufferCapacity = 128)
    val events: SharedFlow<DownloadEvent> = _events.asSharedFlow()

    suspend fun emit(event: DownloadEvent) {
        _events.emit(event)
    }
}
