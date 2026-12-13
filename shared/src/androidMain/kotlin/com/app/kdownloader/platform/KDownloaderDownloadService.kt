package com.app.kdownloader.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.app.kdownloader.ui.describeProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Foreground service that owns the yt-dlp download process.
 *
 * The shared UI calls [ytDlpDownload], which forwards the request here; this service runs the
 * real process via [runYtDlpDownload] and republishes every event through [DownloadSession].
 * Because it is a foreground service with a persistent notification, Android will not kill the
 * process while a download is in flight, and the user can see progress (and the app keeps its
 * CPU wake lock) even with the app backgrounded.
 */
class KDownloaderDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var downloadJob: Job? = null
    private var lastNotifyAt = 0L
    private var lastNotifiedPercent = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                downloadJob?.cancel()
                stopSelf()
            }

            ACTION_START -> {
                val request = intent.getDownloadRequest()
                if (request == null) {
                    stopSelf()
                } else {
                    startDownload(request)
                }
            }

            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startDownload(request: DownloadRequest) {
        ensureChannel()
        // Must run within a few seconds of startForegroundService or the system kills the app.
        startForegroundWithType(notificationFor(null))

        downloadJob?.cancel()
        lastNotifyAt = 0L
        lastNotifiedPercent = -1
        downloadJob = serviceScope.launch {
            runYtDlpDownload(request).collect { event ->
                DownloadSession.emit(event)
                if (event is DownloadEvent.Finished) {
                    removeForeground(removeNotification = true)
                    stopSelf()
                } else {
                    updateNotification(event)
                }
            }
        }
    }

    private fun updateNotification(event: DownloadEvent) {
        val now = System.currentTimeMillis()
        val percent = (event as? DownloadEvent.Progress)
            ?.fraction
            ?.let { (it * 100).roundToInt().coerceIn(0, 100) } ?: -1
        // HLS/DASH sources print one line per fragment: notifying on each would spam the shade
        // and the binder. Progress percent changes always go through; everything else is
        // throttled to NOTIFY_INTERVAL_MS (the notification only needs the latest state).
        val percentChanged = event is DownloadEvent.Progress && percent != lastNotifiedPercent
        if (!percentChanged && now - lastNotifyAt < NOTIFY_INTERVAL_MS) return
        lastNotifyAt = now
        if (percent >= 0) lastNotifiedPercent = percent

        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, notificationFor(event))
    }

    private fun notificationFor(event: DownloadEvent?): Notification {
        val (title, text) = when (event) {
            is DownloadEvent.Progress -> "Descargando…" to describeProgress(event)
            is DownloadEvent.Log -> "Descargando…" to event.line.takeLast(80)
            is DownloadEvent.Finished -> "KDownloader" to event.message.lineSequence().first()
            null -> "KDownloader" to "Preparando descarga…"
        }
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        val percent = (event as? DownloadEvent.Progress)
            ?.fraction
            ?.let { (it * 100).roundToInt().coerceIn(0, 100) }
        if (percent != null) {
            builder.setProgress(100, percent, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Descargas", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    private fun startForegroundWithType(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            @Suppress("DEPRECATION")
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun removeForeground(removeNotification: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(if (removeNotification) Service.STOP_FOREGROUND_REMOVE else 0)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(removeNotification)
        }
    }

    override fun onDestroy() {
        downloadJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_START = "com.app.kdownloader.action.START_DOWNLOAD"
        private const val ACTION_STOP = "com.app.kdownloader.action.STOP_DOWNLOAD"
        private const val NOTIFICATION_ID = 42
        private const val CHANNEL_ID = "kdownloader-downloads"
        private const val NOTIFY_INTERVAL_MS = 700L

        private const val EXTRA_URL = "url"
        private const val EXTRA_OUTPUT = "output"
        private const val EXTRA_MAX_HEIGHT = "maxHeight"
        private const val EXTRA_AUDIO_FORMAT = "audioFormat"
        private const val EXTRA_AUDIO_BITRATE = "audioBitrate"

        fun startIntent(context: Context, request: DownloadRequest): Intent =
            Intent(context, KDownloaderDownloadService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_URL, request.url)
                .putExtra(EXTRA_OUTPUT, request.outputDirectory)
                .putExtra(EXTRA_MAX_HEIGHT, request.maxHeight ?: -1)
                .putExtra(EXTRA_AUDIO_FORMAT, request.audioFormat)
                .putExtra(EXTRA_AUDIO_BITRATE, request.audioBitrateKbps ?: -1)

        fun stopIntent(context: Context): Intent =
            Intent(context, KDownloaderDownloadService::class.java).setAction(ACTION_STOP)

        private fun Intent.getDownloadRequest(): DownloadRequest? {
            val url = getStringExtra(EXTRA_URL) ?: return null
            return DownloadRequest(
                url = url,
                outputDirectory = getStringExtra(EXTRA_OUTPUT).orEmpty(),
                maxHeight = getIntExtra(EXTRA_MAX_HEIGHT, -1).takeIf { it > 0 },
                audioFormat = getStringExtra(EXTRA_AUDIO_FORMAT),
                audioBitrateKbps = getIntExtra(EXTRA_AUDIO_BITRATE, -1).takeIf { it > 0 },
            )
        }
    }
}
