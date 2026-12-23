package io.github.glacier_jellyfin.androidtv.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpNextGateTest {

    private val open = UpNextGate(hasNext = true, dismissed = false, loading = false, promptAllowed = true)

    private fun countdown(
        positionMs: Long,
        gate: UpNextGate = open,
        atMs: Long? = 90_000,
    ) = upNextCountdown(gate, positionMs, durationMs = 100_000) { atMs }

    @Test
    fun `the card counts down from where it appears`() {
        assertEquals(UpNextCountdown(remainingMs = 10_000, leadMs = 10_000), countdown(90_000))
        assertEquals(UpNextCountdown(remainingMs = 4_000, leadMs = 10_000), countdown(96_000))
    }

    @Test
    fun `there is no card before its time`() {
        assertNull(countdown(89_999))
    }

    @Test
    fun `past the end nothing remains, and the lead is never zero`() {
        assertEquals(UpNextCountdown(remainingMs = 0, leadMs = 1), countdown(100_500, atMs = 100_000))
    }

    @Test
    fun `no card when it is switched off or the length is unknown`() {
        assertNull(countdown(95_000, atMs = null))
    }

    @Test
    fun `no card without a next title, once dismissed, while loading or for a queue without prompt`() {
        listOf(
            open.copy(hasNext = false),
            open.copy(dismissed = true),
            open.copy(loading = true),
            open.copy(promptAllowed = false),
        ).forEach { gate ->
            assertNull(upNextCountdown(gate, 95_000, 100_000) { error("not asked behind a closed gate") })
        }
    }
}
