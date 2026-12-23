package io.github.glacier_jellyfin.androidtv.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LowBufferTrackerTest {

    private val tracker = LowBufferTracker()

    private fun sample(aheadMs: Long, watched: Boolean = true) = tracker.record(aheadMs, watched, elapsedMs = 500)

    /** [count] samples that are nearly empty, none of which calls for action. */
    private fun drain(count: Int) = repeat(count) { assertFalse(sample(1_000)) }

    @Test
    fun `nearly empty for five seconds calls for action`() {
        drain(9)
        assertTrue(sample(1_000))
    }

    @Test
    fun `the count starts again after it called for action`() {
        drain(9)
        assertTrue(sample(1_000))
        drain(9)
        assertTrue(sample(1_000))
    }

    @Test
    fun `under four seconds ahead is nearly empty`() {
        drain(9)
        assertFalse(sample(4_000))
        assertTrue(sample(3_999))
    }

    @Test
    fun `between low and recovered the count holds`() {
        drain(9)
        repeat(20) { assertFalse(sample(9_999)) }
        assertTrue(sample(1_000))
    }

    @Test
    fun `a recovered buffer starts the count again`() {
        drain(9)
        assertFalse(sample(10_000))
        drain(9)
    }

    @Test
    fun `a sample that is not watched starts the count again`() {
        drain(9)
        assertFalse(sample(1_000, watched = false))
        drain(9)
    }

    @Test
    fun `clearing starts the count again`() {
        drain(9)
        tracker.clear()
        drain(9)
    }
}
