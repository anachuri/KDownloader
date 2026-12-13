package com.app.kdownloader.platform

/**
 * Downloads raw image bytes for the video preview.
 *
 * Implementations must swallow network errors and return `null` so the UI can fall back to a
 * placeholder thumbnail.
 */
expect suspend fun fetchImageBytes(url: String): ByteArray?

/** Thumbnails are a preview: 8 MiB is far above what any real thumbnail needs. */
internal const val MAX_THUMBNAIL_BYTES = 8 * 1024 * 1024
