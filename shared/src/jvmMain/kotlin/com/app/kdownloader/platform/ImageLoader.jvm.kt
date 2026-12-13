package com.app.kdownloader.platform

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URI

actual suspend fun fetchImageBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
    runCatching {
        val uri = URI(url)
        if (uri.scheme?.lowercase() !in setOf("http", "https")) return@runCatching null
        val connection = uri.toURL().openConnection()
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.getInputStream().use { it.readBytesCapped(MAX_THUMBNAIL_BYTES) }
    }.getOrNull()
}

/**
 * Reads at most [limit] bytes. A bigger body returns the truncated prefix, which fails image
 * decoding and falls back to the placeholder — a hostile response can never exhaust memory.
 */
private fun InputStream.readBytesCapped(limit: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var remaining = limit
    while (remaining > 0) {
        val read = read(buffer, 0, minOf(buffer.size, remaining))
        if (read < 0) break
        output.write(buffer, 0, read)
        remaining -= read
    }
    return output.toByteArray()
}
