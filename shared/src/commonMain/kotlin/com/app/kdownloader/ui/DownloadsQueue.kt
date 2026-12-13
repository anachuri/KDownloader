package com.app.kdownloader.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Second tab: the download queue. Items run strictly in order — the Android foreground service
 * and the desktop flow both handle a single download at a time.
 */
@Composable
fun DownloadsQueueTab(
    downloads: List<QueuedDownload>,
    onCancel: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    onClearFinished: () -> Unit,
    onReveal: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    // Active work first: running, then queued FIFO, then finished entries.
    val ordered = downloads.sortedBy { download ->
        when (download.status) {
            DownloadStatus.Running -> 0
            DownloadStatus.Queued -> 1
            else -> 2
        }
    }
    val finished = downloads.count {
        it.status != DownloadStatus.Queued && it.status != DownloadStatus.Running
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 16.dp,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Cola de descargas",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        when {
                            downloads.isEmpty() -> "Las descargas que encoles aparecerán aquí."
                            finished == downloads.size -> "$finished finalizadas"
                            else -> "${downloads.size - finished} en curso o en cola · $finished finalizadas"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (finished > 0) {
                    TextButton(onClick = onClearFinished) { Text("Limpiar") }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (downloads.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceVariant.copy(alpha = 0.4f),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "≡",
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Nada en cola",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Analiza un enlace y pulsa “Descargar” para encolarlo. Pueden ir varias seguidas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        items(ordered, key = { it.id }) { download ->
            DownloadQueueCard(
                download = download,
                onCancel = { onCancel(download.id) },
                onRemove = { onRemove(download.id) },
                onReveal = onReveal,
            )
        }
    }
}

@Composable
private fun DownloadQueueCard(
    download: QueuedDownload,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
    onReveal: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val accent = when (download.status) {
        DownloadStatus.Completed -> colors.primary
        DownloadStatus.Failed -> colors.error
        DownloadStatus.Cancelled -> colors.onSurfaceVariant
        DownloadStatus.Running -> colors.secondary
        DownloadStatus.Queued -> colors.onSurfaceVariant
    }
    val glyph = when (download.status) {
        DownloadStatus.Queued -> "≡"
        DownloadStatus.Running -> "↓"
        DownloadStatus.Completed -> "✓"
        DownloadStatus.Failed -> "✕"
        DownloadStatus.Cancelled -> "⊘"
    }
    val logScroll = rememberScrollState()
    LaunchedEffect(download.log.size) {
        logScroll.scrollTo(logScroll.maxValue)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = glyph,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        download.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        download.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                when (download.status) {
                    DownloadStatus.Queued, DownloadStatus.Running ->
                        TextButton(onClick = onCancel) { Text("Cancelar") }

                    else -> TextButton(onClick = onRemove) { Text("Eliminar") }
                }
            }

            if (download.status == DownloadStatus.Running) {
                Spacer(Modifier.height(12.dp))
                val fraction = download.fraction
                if (fraction != null) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50)),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50)),
                    )
                }
            }

            download.outputPath?.let { path ->
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = colors.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        path,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (download.status == DownloadStatus.Completed) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onReveal(path) },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Mostrar en carpeta", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (download.log.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surfaceVariant.copy(alpha = 0.35f),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp)
                            .verticalScroll(logScroll)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = download.log.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
