package io.github.glacier_jellyfin.androidtv.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleKeysTest {

    @Test
    fun `a press from before the title is stale`() {
        assertTrue(pressedBeforeTitle(downTime = 9_000, titleStartedAt = 10_000))
    }

    @Test
    fun `a press after the title started counts`() {
        assertFalse(pressedBeforeTitle(downTime = 10_500, titleStartedAt = 10_000))
    }

    @Test
    fun `a press in the very moment the title started counts`() {
        assertFalse(pressedBeforeTitle(downTime = 10_000, titleStartedAt = 10_000))
    }

    @Test
    fun `before the first title is ready every press counts`() {
        assertFalse(pressedBeforeTitle(downTime = 5, titleStartedAt = 0))
    }

    @Test
    fun `a scrub belongs to the title it began in`() {
        assertTrue(scrubBelongsTo(scrubTitle = 2, currentTitle = 2))
        assertFalse(scrubBelongsTo(scrubTitle = 2, currentTitle = 3))
    }
}
