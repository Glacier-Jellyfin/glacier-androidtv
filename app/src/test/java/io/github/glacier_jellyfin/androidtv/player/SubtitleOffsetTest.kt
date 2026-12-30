package io.github.glacier_jellyfin.androidtv.player

import io.github.glacier_jellyfin.androidtv.core.player.MAX_SUBTITLE_OFFSET_MS
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleOffsetTest {

    private val stepper = SubtitleOffsetStepper()

    private fun press(
        direction: Int,
        at: Long,
        current: Long,
    ) = stepper.step(direction, false, at, current)

    private fun repeat(
        direction: Int,
        at: Long,
        current: Long,
    ) = stepper.step(direction, true, at, current)

    @Test
    fun pressesMoveByTenthsBothWays() {
        assertEquals(100L, press(1, 0, 0))
        assertEquals(-100L, press(-1, 0, 0))
        assertEquals(400L, press(1, 0, 300))
        assertEquals(-400L, press(-1, 0, -300))
    }

    @Test
    fun heldKeyStaysFineForTheFirstSecond() {
        var value = press(1, 0, 0)
        value = repeat(1, 500, value)
        value = repeat(1, 999, value)
        assertEquals(300L, value)
    }

    @Test
    fun heldKeySnapsToHalfSecondsAfterOneSecond() {
        var value = 300L
        press(1, 0, value)
        value = repeat(1, 1_000, value)
        assertEquals(500L, value)
        value = repeat(1, 1_100, value)
        assertEquals(1_000L, value)
        value = repeat(1, 1_200, value)
        assertEquals(1_500L, value)
    }

    @Test
    fun coarseStepsSnapNegativeToo() {
        var value = -300L
        press(-1, 0, value)
        value = repeat(-1, 1_000, value)
        assertEquals(-500L, value)
        value = repeat(-1, 1_100, value)
        assertEquals(-1_000L, value)
    }

    @Test
    fun coarseStepsStopAtZero() {
        press(-1, 0, 300)
        assertEquals(0L, repeat(-1, 1_000, 300))
    }

    @Test
    fun fineStepStopsAtZeroAndSwallowsRepeats() {
        assertEquals(0L, press(-1, 0, 100))
        assertEquals(0L, repeat(-1, 100, 0))
        assertEquals(0L, repeat(-1, 399, 0))
        assertEquals(-100L, repeat(-1, 400, 0))
    }

    @Test
    fun crossingZeroStopsOnIt() {
        press(1, 0, -300)
        assertEquals(0L, repeat(1, 1_000, -300))
        assertEquals(0L, repeat(1, 1_200, 0))
    }

    @Test
    fun newPressMovesOnAtOnceAfterZero() {
        assertEquals(0L, press(-1, 0, 100))
        assertEquals(-100L, press(-1, 50, 0))
    }

    @Test
    fun startingAtZeroDoesNotSwallow() {
        assertEquals(100L, press(1, 0, 0))
        assertEquals(200L, repeat(1, 50, 100))
    }

    @Test
    fun changingDirectionStartsANewHold() {
        press(1, 0, 0)
        // Held for over a second, then the other key: fine steps again.
        assertEquals(700L, press(-1, 2_000, 800))
    }

    @Test
    fun heldKeyMovesByFiveSecondsAfterTwoSeconds() {
        press(1, 0, 0)
        assertEquals(1_500L, repeat(1, 1_999, 1_200))
        assertEquals(5_000L, repeat(1, 2_000, 1_200))
        assertEquals(10_000L, repeat(1, 2_100, 5_000))
    }

    @Test
    fun fastStepsSnapNegativeToo() {
        press(-1, 0, 0)
        assertEquals(-5_000L, repeat(-1, 2_000, -1_500))
        assertEquals(-10_000L, repeat(-1, 2_100, -5_000))
        // Back towards 0 from a value that is no multiple.
        press(1, 3_000, -12_300)
        assertEquals(-10_000L, repeat(1, 5_000, -12_300))
    }

    @Test
    fun fastStepsStopAtZeroAndPause() {
        press(1, 0, -7_300)
        assertEquals(-5_000L, repeat(1, 2_000, -7_300))
        press(1, 0, -1_500)
        assertEquals(0L, repeat(1, 2_000, -1_500))
        assertEquals(0L, repeat(1, 2_399, 0))
        assertEquals(5_000L, repeat(1, 2_400, 0))

        press(-1, 0, 1_500)
        assertEquals(0L, repeat(-1, 2_000, 1_500))
        assertEquals(0L, repeat(-1, 2_100, 0))
        assertEquals(-5_000L, repeat(-1, 2_400, 0))
    }

    @Test
    fun clampsToTheLargestOffset() {
        val max = MAX_SUBTITLE_OFFSET_MS
        assertEquals(max, press(1, 0, max))
        assertEquals(-max, press(-1, 0, -max))
        press(1, 0, max - 200)
        assertEquals(max, repeat(1, 1_000, max - 200))
        press(1, 0, max - 2_000)
        assertEquals(max, repeat(1, 2_000, max - 2_000))
        press(-1, 0, -max + 2_000)
        assertEquals(-max, repeat(-1, 2_000, -max + 2_000))
    }

    @Test
    fun formatsMinutesFromSixtySecondsOn() {
        assertEquals("59,9", formatOffsetSeconds(59_900, Locale.GERMAN))
        assertEquals("1:00,0", formatOffsetSeconds(59_960, Locale.GERMAN))
        assertEquals("1:00.0", formatOffsetSeconds(60_000, Locale.US))
        assertEquals("1:05,0", formatOffsetSeconds(65_000, Locale.GERMAN))
        assertEquals("1:05.0", formatOffsetSeconds(65_000, Locale.US))
        assertEquals("2:05,3", formatOffsetSeconds(-125_300, Locale.forLanguageTag("es-ES")))
        assertEquals("2:05.3", formatOffsetSeconds(-125_300, Locale.US))
        assertEquals("5:00,0", formatOffsetSeconds(300_000, Locale.GERMAN))
        assertEquals("5:00.0", formatOffsetSeconds(300_000, Locale.US))
        assertEquals("5:00,0", formatOffsetSeconds(300_000, Locale.forLanguageTag("es-ES")))
        assertEquals("10:00,0", formatOffsetSeconds(MAX_SUBTITLE_OFFSET_MS, Locale.GERMAN))
        assertEquals("10:00.0", formatOffsetSeconds(-MAX_SUBTITLE_OFFSET_MS, Locale.US))
        assertEquals("10:00,0", formatOffsetSeconds(MAX_SUBTITLE_OFFSET_MS, Locale.forLanguageTag("es-ES")))
    }

    @Test
    fun formatsWithTheLocalesSeparator() {
        assertEquals("0,4", formatOffsetSeconds(400, Locale.GERMAN))
        assertEquals("0.4", formatOffsetSeconds(400, Locale.US))
        assertEquals("0,4", formatOffsetSeconds(-400, Locale.GERMAN))
        assertEquals("30,0", formatOffsetSeconds(30_000, Locale.GERMAN))
        assertEquals("30.0", formatOffsetSeconds(-30_000, Locale.US))
        assertEquals("1.5", formatOffsetSeconds(1_500, Locale.US))
    }
}
