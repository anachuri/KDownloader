package com.app.kdownloader.ui

import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** What the user is currently choosing to download. Only one can be active at a time. */
enum class DownloadType(val label: String, val glyph: String) {
    Video("Video", "▶"),
    Audio("Audio", "♪"),
}

/** UI state for the running/recent yt-dlp download. */
data class DownloadUiState(
    val label: String,
    val inProgress: Boolean,
    val fraction: Float?,
    val detail: String,
    val log: List<String>,
    val success: Boolean? = null,
    val outputPath: String? = null,
)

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
    var downloadState by mutableStateOf<DownloadUiState?>(null)
    var downloadJob by mutableStateOf<Job?>(null)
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
            delay(850)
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

    fun startDownload(request: DownloadRequest, label: String) {
        if (!supportsYtDlpDownloads) {
            snackbarMessage = YT_DLP_UNSUPPORTED_MESSAGE
            return
        }
        if (downloadJob?.isActive == true) return

        downloadState = DownloadUiState(
            label = label,
            inProgress = true,
            fraction = null,
            detail = "Iniciando yt-dlp…",
            log = emptyList(),
        )
        downloadJob = viewModelScope.launch {
            try {
                ytDlpDownload(request).collect { event ->
                    when (event) {
                        is DownloadEvent.Progress -> downloadState = downloadState?.copy(
                            fraction = event.fraction,
                            detail = describeProgress(event),
                        )

                        is DownloadEvent.Log -> downloadState = downloadState?.let { state ->
                            state.copy(log = (state.log + event.line).takeLast(60))
                        }

                        is DownloadEvent.Finished -> downloadState = downloadState?.let { state ->
                            state.copy(
                                inProgress = false,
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
                downloadState = downloadState?.copy(
                    inProgress = false,
                    success = false,
                    detail = "Error inesperado al descargar: ${error.message ?: error::class.simpleName}",
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        downloadState = downloadState?.copy(
            inProgress = false,
            success = false,
            detail = "Descarga cancelada por el usuario.",
        )
    }

    fun dismissDownloadState() {
        downloadState = null
    }

    fun consumeSnackbar() {
        snackbarMessage = null
    }
}
