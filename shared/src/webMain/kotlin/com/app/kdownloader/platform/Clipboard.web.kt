package com.app.kdownloader.platform

/** Reading the clipboard is Android-only; other targets never offer a link. */
actual fun readClipboardUrl(): String? = null
