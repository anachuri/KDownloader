package com.app.kdownloader.platform

/**
 * Returns the first `http(s)` URL found in the system clipboard, or `null` when the clipboard
 * is empty, unavailable or does not contain a link.
 *
 * Automatic paste is currently an Android-only feature; the other targets return `null`.
 */
expect fun readClipboardUrl(): String?

private val URL_PATTERN = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
private const val TRAILING_PUNCTUATION = ".,;:!?)]}\"'"

/** Extracts the first URL from arbitrary clipboard text, trimming trailing punctuation. */
internal fun urlFromClipboardText(text: String?): String? {
    if (text.isNullOrBlank()) return null
    return URL_PATTERN.find(text)?.value?.trimEnd(*TRAILING_PUNCTUATION.toCharArray())
}
