package io.github.glacier_jellyfin.androidtv.core.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveRetryTest {

    private val start = 1_000_000L

    @Test
    fun `the first failure tunes again`() {
        assertTrue(LiveRetry().mayRetry(start))
    }

    @Test
    fun `a second failure within a minute does not`() {
        val retry = LiveRetry()
        retry.mayRetry(start)
        assertFalse(retry.mayRetry(start))
        assertFalse(retry.mayRetry(start + 60_000))
        assertTrue(retry.mayRetry(start + 60_001))
    }

    @Test
    fun `a refused failure does not restart the minute`() {
        val retry = LiveRetry()
        retry.mayRetry(start)
        assertFalse(retry.mayRetry(start + 59_000))
        assertTrue(retry.mayRetry(start + 61_000))
        assertFalse(retry.mayRetry(start + 62_000))
    }
}
