package io.github.glacier_jellyfin.androidtv.core.player

import io.github.glacier_jellyfin.androidtv.core.player.BitstreamGuard.Action
import io.github.glacier_jellyfin.androidtv.core.player.BitstreamGuard.RouteDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BitstreamGuardTest {

    private var now = 0L
    private val guard = BitstreamGuard()

    /** A bitstream track that played up to [positionUs]. */
    private fun playing(positionUs: Long = 1_000_000) {
        guard.onConfigure(bitstream = true, now)
        guard.onPlay(now)
        guard.onPosition(positionUs - 20_000, pendingData = true, now)
        guard.onPosition(positionUs, pendingData = true, now)
    }

    /** Reports [positionUs] every 10 ms for [ms]; what the guard asked for last. */
    private fun standStill(
        ms: Long,
        positionUs: Long = 1_000_000,
        pendingData: Boolean = true,
    ): Action {
        var asked = Action.None
        repeat((ms / 10).toInt()) {
            now += 10
            val action = guard.onPosition(positionUs, pendingData, now)
            if (action != Action.None) asked = action
        }
        return asked
    }

    /** Lets the position run on for [ms], then stand still; where it stopped. */
    private fun run(ms: Long): Long {
        var position = 1_000_000L
        repeat((ms / 10).toInt()) {
            now += 10
            position += 10_000
            assertEquals(Action.None, guard.onPosition(position, pendingData = true, now))
        }
        return position
    }

    /** What the player's seek does to the sink, for a new track or at the user's wish. */
    private fun seek() {
        guard.onPause()
        guard.onFlush(now)
        guard.onPlay(now)
    }

    @Test
    fun `asks for a new track when a playing track stands still with data waiting`() {
        playing()
        assertEquals(Action.None, standStill(900))
        assertEquals(Action.Reopen, standStill(200))
    }

    @Test
    fun `leaves quiet sound alone because its position moves`() {
        // Silence in a bitstream is still frames that play: the position runs on.
        playing()
        var position = 1_000_000L
        repeat(1_000) {
            now += 10
            position += 10_000
            assertEquals(Action.None, guard.onPosition(position, pendingData = true, now))
        }
    }

    @Test
    fun `leaves a stream without sound data alone`() {
        // Before the sound starts or in a gap the sink holds nothing.
        playing()
        assertEquals(Action.None, standStill(10_000, pendingData = false))
    }

    @Test
    fun `leaves a paused track and decoded sound alone`() {
        playing()
        guard.onPause()
        assertEquals(Action.None, standStill(10_000))

        guard.onConfigure(bitstream = false, now)
        guard.onPlay(now)
        assertEquals(Action.None, standStill(10_000))
    }

    @Test
    fun `gives a new track more time to start`() {
        guard.onConfigure(bitstream = true, now)
        guard.onPlay(now)
        assertEquals(Action.None, standStill(3_900, positionUs = 0))
        assertEquals(Action.Reopen, standStill(200, positionUs = 0))
    }

    @Test
    fun `waits before the next track and longer after each that did not play`() {
        playing()
        assertEquals(Action.Reopen, standStill(1_100))
        guard.onFlush(now)
        assertTrue(guard.holdWrites(now + 299))
        assertFalse(guard.holdWrites(now + 300))

        now += 5_000
        assertEquals(Action.Reopen, standStill(4_100, positionUs = 0))
        guard.onFlush(now)
        assertTrue(guard.holdWrites(now + 599))
        assertFalse(guard.holdWrites(now + 600))
    }

    @Test
    fun `asks to decode after two new tracks that never played`() {
        playing()
        val asked = mutableListOf<Action>()
        repeat(6) {
            val action = standStill(6_000, positionUs = 0)
            if (action != Action.None) asked += action
            if (action == Action.Reopen) seek()
        }
        assertEquals(listOf(Action.Reopen, Action.Reopen, Action.Decode), asked)
    }

    @Test
    fun `asks to decode when every new track plays a second and stalls`() {
        playing()
        assertEquals(Action.Reopen, standStill(1_100))
        repeat(2) { attempt ->
            seek()
            val stopped = run(1_000)
            val expected = if (attempt == 0) Action.Reopen else Action.Decode
            assertEquals(expected, standStill(6_000, positionUs = stopped))
        }
        // Once only, whatever the track does after that.
        seek()
        val stopped = run(1_000)
        assertEquals(Action.None, standStill(20_000, positionUs = stopped))
    }

    @Test
    fun `forgets the new tracks once playback lasted`() {
        playing()
        assertEquals(Action.Reopen, standStill(1_100))
        seek()
        assertEquals(Action.Reopen, standStill(6_000, positionUs = 0))
        seek()
        val stopped = run(31_000)
        assertEquals(0, guard.reopenings)
        assertEquals(Action.Reopen, standStill(6_000, positionUs = stopped))
    }

    @Test
    fun `does not count the user's pauses and seeks`() {
        playing()
        // A TV that does not resume a paused bitstream gets a new track every time.
        repeat(5) {
            val stopped = run(1_000)
            guard.onPause()
            assertEquals(Action.None, standStill(10_000, positionUs = stopped))
            guard.onPlay(now)
            assertEquals(Action.Reopen, standStill(6_000, positionUs = stopped))
            seek()
        }
        repeat(5) {
            run(500)
            seek()
        }
        assertEquals(0, guard.reopenings)
    }

    @Test
    fun `waits for the HDMI link after a dead track and writes once it is back`() {
        playing()
        assertTrue(guard.onDeadTrack(now))
        assertTrue(guard.holdingRoute)
        now += 1_000
        assertEquals(RouteDecision.Wait, guard.routeDecision(routeBack = false, now))
        assertEquals(Action.None, standStill(3_000))
        assertEquals(RouteDecision.Write, guard.routeDecision(routeBack = true, now))
        guard.onWritten()
        assertFalse(guard.holdingRoute)
    }

    @Test
    fun `fails when the HDMI link stays away`() {
        playing()
        assertTrue(guard.onDeadTrack(now))
        now += 5_000
        assertEquals(RouteDecision.GiveUp, guard.routeDecision(routeBack = false, now))
        assertFalse(guard.holdingRoute)
    }

    @Test
    fun `gives drops of one switch one shared wait`() {
        playing()
        assertTrue(guard.onDeadTrack(now))
        now += 3_000
        guard.onWritten()
        assertTrue(guard.onDeadTrack(now))
        now += 2_000
        assertFalse(guard.onDeadTrack(now))

        // A drop much later gets its own wait.
        now += 20_000
        assertTrue(guard.onDeadTrack(now))
    }

    @Test
    fun `does not hold decoded sound for the link`() {
        guard.onConfigure(bitstream = false, now)
        assertFalse(guard.onDeadTrack(now))
    }
}
