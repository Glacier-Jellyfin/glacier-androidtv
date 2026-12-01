package io.github.glacier_jellyfin.androidtv.core.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeTitleTest {

    private val walking = "The Walking Dead"

    @Test
    fun `series name and code are stripped`() {
        assertEquals("Mercy", episodeTitle("The Walking Dead - S08E01 - Mercy -", walking))
    }

    @Test
    fun `code alone is stripped`() {
        assertEquals("Cat's in the Bag", episodeTitle("S01E02 - Cat's in the Bag", "Breaking Bad"))
    }

    @Test
    fun `dots count as separators`() {
        assertEquals(
            "Cats.in.the.Bag",
            episodeTitle("Breaking.Bad.S01E02.Cats.in.the.Bag", "Breaking Bad"),
        )
    }

    @Test
    fun `series match ignores case`() {
        assertEquals("Mercy", episodeTitle("the walking dead s08e01 Mercy", walking))
    }

    @Test
    fun `code variants are stripped`() {
        assertEquals("X", episodeTitle("s8e1 - X", null))
        assertEquals("X", episodeTitle("S08E01E02 - X", null))
        assertEquals("X", episodeTitle("S08E01-E02 - X", null))
        assertEquals("X", episodeTitle("8x01 - X", null))
        assertEquals("X", episodeTitle("$walking 8x01 X", walking))
    }

    @Test
    fun `year after the series name is tolerated`() {
        assertEquals("Mercy", episodeTitle("The Walking Dead (2010) - S08E01 - Mercy", walking))
        assertEquals("Mercy", episodeTitle("The Walking Dead - S08E01 - Mercy", "The Walking Dead (2010)"))
    }

    @Test
    fun `plain titles stay unchanged`() {
        assertEquals("Mercy", episodeTitle("Mercy", walking))
        assertEquals("Pilot", episodeTitle("Pilot", walking))
        assertEquals("Return of The Walking Dead", episodeTitle("Return of The Walking Dead", walking))
        assertEquals("The Walking Dead Returns", episodeTitle("The Walking Dead Returns", walking))
        assertEquals("1080p Special", episodeTitle("1080p Special", walking))
    }

    @Test
    fun `title equal to the series name stays unchanged`() {
        assertEquals(walking, episodeTitle(walking, walking))
    }

    @Test
    fun `name with nothing left is not blank`() {
        val title = episodeTitle("The Walking Dead - S08E01", walking)
        assertEquals("The Walking Dead - S08E01", title)
        assertTrue(episodeTitle("S08E01 -", null).isNotBlank())
    }

    @Test
    fun `blank name stays as it is`() {
        assertEquals("", episodeTitle("", walking))
    }
}
