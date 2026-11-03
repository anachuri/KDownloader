package com.app.kdownloader.platform

/**
 * Returns the first `http(s)` URL found in the system clipboard, or `null` when the clipboard
 * is empty, unavailable or does not contain a link.
 *
 * Reading the clipboard is Android-only; the other targets return `null`.
 */
expect fun readClipboardUrl(): String?

private val URL_PATTERN = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
private const val TRAILING_PUNCTUATION = ".,;:!?)]}\"'"

/** Extracts the first URL from arbitrary clipboard text, trimming trailing punctuation. */
internal fun urlFromClipboardText(text: String?): String? {
    if (text.isNullOrBlank()) return null
    return URL_PATTERN.find(text)?.value?.trimEnd(*TRAILING_PUNCTUATION.toCharArray())
}

/**
 * Decides whether the clipboard link should be offered in the paste dialog.
 *
 * The clipboard is read lazily, only after the cheap guards pass, because reading it is a real
 * system call (and Android shows a "pasted from clipboard" notice each time). The offer is
 * skipped when the field already has text, when a result/analysis is on screen, while the field
 * is focused (so a long-press paste is never interrupted by the dialog) and when that same link
 * was already offered.
 */
internal fun clipboardLinkToOffer(
    readClipboard: () -> String?,
    currentUrl: String,
    lastOfferedUrl: String?,
    fieldFocused: Boolean,
    hasAnalysis: Boolean,
): String? {
    if (currentUrl.isNotBlank() || hasAnalysis || fieldFocused) return null
    val clipboardUrl = readClipboard() ?: return null
    if (clipboardUrl.isBlank() || clipboardUrl == lastOfferedUrl) return null
    return clipboardUrl
}
