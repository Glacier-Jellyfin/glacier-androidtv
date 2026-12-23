package io.github.glacier_jellyfin.androidtv.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
