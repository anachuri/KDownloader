package com.app.kdownloader.platform

import android.content.ClipboardManager
import android.content.Context

/**
 * Reads the primary clip and extracts the first URL it contains. Android 10+ only allows this
 * while the app is in the foreground, which is exactly when the UI asks for it.
 */
actual fun readClipboardUrl(): String? {
    val context = AndroidAppContext.current ?: return null
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return null
    val text = runCatching {
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        clip.getItemAt(0).coerceToText(context)?.toString()
    }.getOrNull() ?: return null

    return urlFromClipboardText(text)
}
