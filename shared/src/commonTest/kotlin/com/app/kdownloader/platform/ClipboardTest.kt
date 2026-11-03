package com.app.kdownloader.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ClipboardTest {

    @Test
    fun extractsPlainUrl() {
        assertEquals(
            "https://example.com/video",
            urlFromClipboardText("https://example.com/video"),
        )
    }

    @Test
    fun extractsUrlFromSharedText() {
        assertEquals(
            "https://example.com/video?id=1",
            urlFromClipboardText("Mira esto: https://example.com/video?id=1 ¡Está bueno!"),
        )
    }

    @Test
    fun trimsTrailingPunctuation() {
        assertEquals(
            "https://example.com/video",
            urlFromClipboardText("(https://example.com/video)."),
        )
    }

    @Test
    fun acceptsUppercaseScheme() {
        assertEquals(
            "HTTPS://example.com/video",
            urlFromClipboardText("HTTPS://example.com/video"),
        )
    }

    @Test
    fun ignoresTextWithoutUrl() {
        assertNull(urlFromClipboardText("solo texto sin enlaces"))
        assertNull(urlFromClipboardText("ftp://example.com/video"))
    }

    @Test
    fun ignoresBlankText() {
        assertNull(urlFromClipboardText(null))
        assertNull(urlFromClipboardText("   "))
    }
}
