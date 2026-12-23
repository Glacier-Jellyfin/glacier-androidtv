package io.github.glacier_jellyfin.androidtv.player

import io.github.glacier_jellyfin.androidtv.core.data.settings.StillWatchingLimit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StillWatchingCounterTest {

    private val counter = StillWatchingCounter(nowMs = 0)

    private fun ended(atMinute: Long, limit: StillWatchingLimit = StillWatchingLimit.E3) =
        counter.onEpisodeEnded(atMinute * 60_000, limit)

    @Test
    fun `asks after the third episode`() {
        assertFalse(ended(20))
        assertFalse(ended(40))
        assertTrue(ended(60))
    }

    @Test
    fun `a key press starts the count and the time over`() {
        assertFalse(ended(20))
        assertFalse(ended(40))
        counter.onKey(85 * 60_000)
        assertFalse(ended(100))
        assertFalse(ended(120))
        assertTrue(ended(140))
    }

    @Test
    fun `asks after 90 minutes with two episodes`() {
        assertFalse(ended(45))
        assertTrue(ended(90))
    }

    @Test
    fun `one long episode does not ask`() {
        assertFalse(ended(120))
    }

    @Test
    fun `off never asks`() {
        repeat(20) { assertFalse(ended(100L * (it + 1), StillWatchingLimit.Off)) }
    }

    @Test
    fun `after asking and a key it starts over`() {
        assertFalse(ended(20))
        assertFalse(ended(40))
        assertTrue(ended(60))
        counter.onKey(200 * 60_000)
        assertFalse(ended(220))
        assertFalse(ended(240))
        assertTrue(ended(260))
    }
}
