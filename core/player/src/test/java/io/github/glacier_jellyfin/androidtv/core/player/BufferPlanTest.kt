package io.github.glacier_jellyfin.androidtv.core.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(UnstableApi::class)
class BufferPlanTest {
    private val heap = 512L * 1024 * 1024

    /** Half the heap, as BufferSizing rounds it. */
    private val half = 268_435_450
    private val start = DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS

    /** Everything that is not a title gets Media3's buffer and byte target. */
    private val small = BufferPlan(
        minMs = DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
        maxMs = DefaultLoadControl.DEFAULT_MAX_BUFFER_MS,
        playbackMs = start,
        rebufferMs = 10_000,
        targetBytes = null,
    )

    private fun plan(
        title: Boolean,
        live: Boolean = false,
        patient: Boolean = false,
    ) = BufferPlan.of(title, live, patient, heap)

    @Test
    fun `a title gets the big buffer, sized by the heap`() {
        assertEquals(BufferPlan(120_000, 120_000, start, 10_000, half), plan(title = true))
    }

    @Test
    fun `a transcode of a title starts with more in the buffer`() {
        assertEquals(BufferPlan(120_000, 120_000, 8_000, 10_000, half), plan(title = true, patient = true))
    }

    @Test
    fun `live has no big buffer`() {
        assertEquals(small, plan(title = false, live = true))
        assertEquals(small, plan(title = true, live = true))
    }

    @Test
    fun `a preview has no big buffer`() {
        assertEquals(small, plan(title = false))
    }

    @Test
    fun `a patient preview only starts with more in the buffer`() {
        assertEquals(small.copy(playbackMs = 8_000), plan(title = false, patient = true))
    }
}
