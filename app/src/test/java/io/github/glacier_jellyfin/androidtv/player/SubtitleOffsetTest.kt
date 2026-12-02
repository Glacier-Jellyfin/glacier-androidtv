package io.github.glacier_jellyfin.androidtv.player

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
    fun clampsToThirtySeconds() {
        assertEquals(30_000L, press(1, 0, 30_000))
        assertEquals(-30_000L, press(-1, 0, -30_000))
        press(1, 0, 29_800)
        assertEquals(30_000L, repeat(1, 1_000, 29_800))
        press(-1, 0, -29_800)
        assertEquals(-30_000L, repeat(-1, 1_000, -29_800))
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
