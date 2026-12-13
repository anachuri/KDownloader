package com.app.kdownloader.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.kdownloader.model.AudioQuality
import com.app.kdownloader.model.VideoAnalysis
import com.app.kdownloader.model.VideoQuality
import com.app.kdownloader.model.analyzeLink
import com.app.kdownloader.platform.DownloadEvent
import com.app.kdownloader.platform.DownloadRequest
import com.app.kdownloader.platform.YT_DLP_UNSUPPORTED_MESSAGE
import com.app.kdownloader.platform.YtDlpInfo
import com.app.kdownloader.platform.defaultDownloadDirectory
import com.app.kdownloader.platform.fetchVideoMetadata
import com.app.kdownloader.platform.probeYtDlp
import com.app.kdownloader.platform.supportsYtDlpDownloads
import com.app.kdownloader.platform.ytDlpDownload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** What the user is currently choosing to download. Only one can be active at a time. */
enum class DownloadType(val label: String, val glyph: String) {
    Video("Video", "▶"),
    Audio("Audio", "♪"),
}

enum class DownloadStatus { Queued, Running, Completed, Failed, Cancelled }

/** UI state for one queued/running/recent yt-dlp download. */
data class DownloadUiState(
    val label: String,
    val status: DownloadStatus,
    val fraction: Float?,
    val detail: String,
    val log: List<String>,
    val success: Boolean? = null,
    val outputPath: String? = null,
)

/**
 * One entry of the download queue. Each field is its own Compose snapshot state so a progress
 * tick only recomposes the readers of [fraction]/[detail]/[log] (the queue card), never the
 * badge counter or the download tab that only reads [status].
 */
class QueuedDownload internal constructor(
    val id: Long,
    val request: DownloadRequest,
    val label: String,
) {
    var status by mutableStateOf(DownloadStatus.Queued)
        private set
    var fraction by mutableStateOf<Float?>(null)
        private set
    var detail by mutableStateOf("En cola")
        private set
    var log by mutableStateOf<List<String>>(emptyList())
        private set
    var success by mutableStateOf<Boolean?>(null)
        private set
    var outputPath by mutableStateOf<String?>(null)
        private set

    internal fun updateState(transform: (DownloadUiState) -> DownloadUiState) {
        val next = transform(currentUiState())
        status = next.status
        fraction = next.fraction
        detail = next.detail
        log = next.log
        success = next.success
        outputPath = next.outputPath
    }

    private fun currentUiState(): DownloadUiState = DownloadUiState(
        label = label,
        status = status,
        fraction = fraction,
        detail = detail,
        log = log,
        success = success,
        outputPath = outputPath,
    )
}

/**
 * Owns the analysis and download state so it survives configuration changes and Activity
 * recreation on Android (and window recreation on desktop).
 *
 * State lives in Compose `mutableStateOf` properties: the ViewModel is recreated together with
 * the composition, but its jobs keep running while the screen is rebuilt.
 */
class KDownloaderViewModel : ViewModel() {

    var url by mutableStateOf("")
    var isLoading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var analysis by mutableStateOf<VideoAnalysis?>(null)
    var loadingFormats by mutableStateOf(false)
    var selectedType by mutableStateOf(DownloadType.Video)
    var selectedVideo by mutableStateOf(0)
    var selectedAudio by mutableStateOf(0)

    var ytDlpInfo by mutableStateOf<YtDlpInfo?>(null)
    var downloadDirectory by mutableStateOf("")

    /** Download queue, oldest first. Only the head item runs at a time (the Android
     *  foreground service and the desktop flow are both single-download). */
    val downloads = mutableStateListOf<QueuedDownload>()

    private var nextDownloadId = 0L
    private var queueActive = false

    var analysisJob by mutableStateOf<Job?>(null)

    /** One-shot snackbar text; the screen consumes and clears it. */
    var snackbarMessage by mutableStateOf<String?>(null)

    init {
        viewModelScope.launch {
            ytDlpInfo = runCatching { probeYtDlp() }.getOrNull()
            downloadDirectory = defaultDownloadDirectory()
        }
    }

    fun updateUrl(value: String) {
        url = value
        error = null
    }

    fun clearResult() {
        analysisJob?.cancel()
        analysisJob = null
        url = ""
        analysis = null
        error = null
        isLoading = false
        loadingFormats = false
    }

    fun analyze(value: String) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            error = "Pega un enlace para analizarlo."
            return
        }
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            error = "El enlace debe comenzar con http:// o https://"
            return
        }

        // Only one analysis at a time: an abandoned job would still spawn yt-dlp processes and
        // could resurrect its result after the user cleared the field.
        analysisJob?.cancel()
        error = null
        isLoading = true
        analysis = null
        loadingFormats = false
        analysisJob = viewModelScope.launch {
            val result = analyzeLink(trimmed)
            isLoading = false
            if (result == null) {
                error = "No pudimos reconocer ese enlace. Revisa que sea una URL válida."
                return@launch
            }

            analysis = result
            selectedType = DownloadType.Video
            selectedVideo = result.videoOptions.indexOfFirst { it.recommended }.coerceAtLeast(0)
            selectedAudio = 0

            // Desktop and Android can ask yt-dlp for the real title, duration and streams. The
            // placeholder values are shown immediately, but the options stay hidden behind a
            // loader until the real resolutions are known.
            loadingFormats = true
            val metadata = try {
                fetchVideoMetadata(result.url)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            }
            if (analysis?.url == result.url) {
                val updated = analyzeLink(result.url, metadata)
                if (updated != null) {
                    analysis = updated
                    selectedVideo =
                        updated.videoOptions.indexOfFirst { it.recommended }.coerceAtLeast(0)
                }
                loadingFormats = false
            }
        }
    }

    /** Adds a download to the queue; it starts as soon as the previous one finishes. */
    fun enqueueDownload(request: DownloadRequest, label: String) {
        if (!supportsYtDlpDownloads) {
            snackbarMessage = YT_DLP_UNSUPPORTED_MESSAGE
            return
        }
        downloads += QueuedDownload(id = nextDownloadId++, request = request, label = label)
        pumpDownloadQueue()
    }

    private fun pumpDownloadQueue() {
        if (queueActive) return
        val next = downloads.firstOrNull { it.status == DownloadStatus.Queued } ?: return
        queueActive = true
        next.updateState {
            it.copy(
                status = DownloadStatus.Running,
                detail = "Iniciando yt-dlp…",
            )
        }
        runningJobs[next.id] = viewModelScope.launch {
            try {
                ytDlpDownload(next.request).collect { event ->
                    when (event) {
                        is DownloadEvent.Progress -> next.updateState { state ->
                            state.copy(
                                fraction = event.fraction,
                                detail = describeProgress(event),
                            )
                        }

                        is DownloadEvent.Log -> next.updateState { state ->
                            state.copy(log = (state.log + event.line).takeLast(60))
                        }

                        is DownloadEvent.Finished -> next.updateState { state ->
                            state.copy(
                                // A download the user already cancelled must not flip back to
                                // Completed/Failed when the process reports its final event.
                                status = if (state.status == DownloadStatus.Cancelled) {
                                    DownloadStatus.Cancelled
                                } else if (event.success) {
                                    DownloadStatus.Completed
                                } else {
                                    DownloadStatus.Failed
                                },
                                fraction = if (event.success) 1f else state.fraction,
                                detail = event.message,
                                success = event.success,
                                outputPath = event.outputPath,
                            )
                        }
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                next.updateState {
                    it.copy(
                        status = DownloadStatus.Failed,
                        detail = "Error inesperado al descargar: " +
                            (error.message ?: error::class.simpleName),
                        success = false,
                    )
                }
            } finally {
                runningJobs.remove(next.id)
                queueActive = false
                pumpDownloadQueue()
            }
        }
    }

    private val runningJobs = mutableMapOf<Long, Job>()

    fun cancelDownload(id: Long) {
        val item = downloads.firstOrNull { it.id == id } ?: return
        when (item.status) {
            DownloadStatus.Queued -> item.updateState {
                it.copy(
                    status = DownloadStatus.Cancelled,
                    detail = "Descarga cancelada por el usuario.",
                )
            }

            DownloadStatus.Running -> {
                // Cancelling the collector sends ACTION_STOP to the Android service / kills the
                // desktop child process through the flow's own watcher; the finally block then
                // starts the next queued item.
                runningJobs[id]?.cancel()
                item.updateState {
                    it.copy(
                        status = DownloadStatus.Cancelled,
                        detail = "Descarga cancelada por el usuario.",
                        success = false,
                    )
                }
            }

            else -> Unit
        }
    }

    fun removeDownload(id: Long) {
        val item = downloads.firstOrNull { it.id == id } ?: return
        if (item.status == DownloadStatus.Running) cancelDownload(id)
        runningJobs.remove(id)
        downloads.remove(item)
    }

    /** Removes every finished entry (completed, failed or cancelled), keeping the queue tidy. */
    fun clearFinishedDownloads() {
        downloads.removeAll {
            it.status != DownloadStatus.Queued && it.status != DownloadStatus.Running
        }
    }

    fun consumeSnackbar() {
        snackbarMessage = null
    }
}
