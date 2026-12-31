package io.github.glacier_jellyfin.androidtv.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceSearchTest {

    @Test
    fun `the first result with text becomes the query, trimmed`() {
        assertEquals("Dracula", voiceQuery(listOf("  ", " Dracula ", "Drakula")))
    }

    @Test
    fun `no text means no query`() {
        assertNull(voiceQuery(null))
        assertNull(voiceQuery(emptyList()))
        assertNull(voiceQuery(listOf("", "   ")))
    }

    @Test
    fun `unstable words alone are a transcript`() {
        assertEquals("Der Herr", voiceTranscript(null, listOf("Der Herr")))
        assertEquals("Der Herr", voiceTranscript(listOf(""), listOf(" Der Herr ")))
    }

    @Test
    fun `stable words alone are a transcript`() {
        assertEquals("Der Herr", voiceTranscript(listOf("Der Herr "), null))
        assertEquals("Der Herr", voiceTranscript(listOf("Der Herr"), emptyList()))
    }

    @Test
    fun `stable and unstable words are joined with a space`() {
        assertEquals("Der Herr der Ringe", voiceTranscript(listOf("Der Herr", "Der Heer"), listOf("der Ringe")))
    }

    @Test
    fun `a space that is already there is not doubled`() {
        assertEquals("Der Herr", voiceTranscript(listOf("Der "), listOf("Herr")))
        assertEquals("Der Herr", voiceTranscript(listOf("Der"), listOf(" Herr")))
    }

    @Test
    fun `no space next to an ideograph`() {
        assertEquals("指环王", voiceTranscript(listOf("指环"), listOf("王")))
        assertEquals("看Dune", voiceTranscript(listOf("看"), listOf("Dune")))
        assertEquals("Dune电影", voiceTranscript(listOf("Dune"), listOf("电影")))
        // Outside the Basic Multilingual Plane, so two chars each.
        assertEquals("\uD840\uDC00\uD840\uDC00", voiceTranscript(listOf("\uD840\uDC00"), listOf("\uD840\uDC00")))
    }

    @Test
    fun `no words on either side mean no transcript`() {
        assertNull(voiceTranscript(null, null))
        assertNull(voiceTranscript(emptyList(), emptyList()))
        assertNull(voiceTranscript(listOf(" "), listOf("  ")))
    }

    @Test
    fun `the voice key is blocked for 800 ms after a result`() {
        var now = 5_000L
        val guard = LateOkGuard { now }
        assertFalse(guard.blocks())

        guard.arm()
        assertTrue(guard.blocks())
        now += 799
        assertTrue(guard.blocks())
        now += 1
        assertFalse(guard.blocks())
    }
}
