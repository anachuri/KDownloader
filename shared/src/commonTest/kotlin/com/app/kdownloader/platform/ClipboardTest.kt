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

    @Test
    fun offersClipboardLinkWhenFieldIsEmpty() {
        assertEquals(
            "https://example.com/video",
            clipboardLinkToOffer(
                readClipboard = { "https://example.com/video" },
                currentUrl = "",
                lastOfferedUrl = null,
                fieldFocused = false,
                hasAnalysis = false,
            ),
        )
    }

    @Test
    fun doesNotReadClipboardWhenFieldHasText() {
        var reads = 0
        val offer = clipboardLinkToOffer(
            readClipboard = { reads++; "https://example.com/video" },
            currentUrl = "https://example.com/otro",
            lastOfferedUrl = null,
            fieldFocused = false,
            hasAnalysis = false,
        )
        assertNull(offer)
        assertEquals(0, reads)
    }

    @Test
    fun doesNotOfferWhileFieldIsFocused() {
        var reads = 0
        val offer = clipboardLinkToOffer(
            readClipboard = { reads++; "https://example.com/video" },
            currentUrl = "",
            lastOfferedUrl = null,
            fieldFocused = true,
            hasAnalysis = false,
        )
        assertNull(offer)
        assertEquals(0, reads)
    }

    @Test
    fun doesNotOfferWhenAnalysisIsOnScreen() {
        assertNull(
            clipboardLinkToOffer(
                readClipboard = { "https://example.com/video" },
                currentUrl = "",
                lastOfferedUrl = null,
                fieldFocused = false,
                hasAnalysis = true,
            ),
        )
    }

    @Test
    fun doesNotOfferTheSameLinkTwice() {
        assertNull(
            clipboardLinkToOffer(
                readClipboard = { "https://example.com/video" },
                currentUrl = "",
                lastOfferedUrl = "https://example.com/video",
                fieldFocused = false,
                hasAnalysis = false,
            ),
        )
    }

    @Test
    fun doesNotOfferWhenClipboardHasNoLink() {
        assertNull(
            clipboardLinkToOffer(
                readClipboard = { null },
                currentUrl = "",
                lastOfferedUrl = null,
                fieldFocused = false,
                hasAnalysis = false,
            ),
        )
    }
}
