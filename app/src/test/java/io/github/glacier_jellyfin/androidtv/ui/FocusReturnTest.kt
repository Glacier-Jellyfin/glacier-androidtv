package io.github.glacier_jellyfin.androidtv.ui

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusReturnTest {
    /** Every frame comes at once, as often as asked. */
    private val clock = object : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(0L)
    }

    private fun <T> inFrames(block: suspend () -> T): T = runBlocking(clock) { block() }

    @Test
    fun asksUntilTheCardHoldsTheFocus() {
        var held = false
        var requests = 0
        val result = inFrames {
            requestFocusUntilHeld(
                holds = { held },
                // The card refuses the first two requests, as before it is placed.
                request = {
                    requests++
                    if (requests == 3) held = true
                },
            )
        }
        assertTrue(result)
        assertEquals(3, requests)
    }

    @Test
    fun doesNotAskWhenTheCardHoldsTheFocusAlready() {
        var requests = 0
        val result = inFrames { requestFocusUntilHeld(holds = { true }, request = { requests++ }) }
        assertTrue(result)
        assertEquals(0, requests)
    }

    @Test
    fun givesUpAfterTheFrames() {
        var requests = 0
        val result = inFrames { requestFocusUntilHeld(holds = { false }, request = { requests++ }, frames = 5) }
        assertFalse(result)
        assertEquals(5, requests)
    }
}
