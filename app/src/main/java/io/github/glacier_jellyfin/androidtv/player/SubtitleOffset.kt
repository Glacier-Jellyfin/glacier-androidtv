package io.github.glacier_jellyfin.androidtv.player

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** Subtitle timing steps in ms. A press moves by [FINE_STEP_MS], a long hold by [COARSE_STEP_MS]. */
internal const val FINE_STEP_MS = 100L
internal const val COARSE_STEP_MS = 500L

/** Holding a key this long (from its first press) switches from fine to coarse steps. */
internal const val COARSE_AFTER_MS = 1_000L

/** After landing on 0, a held key is ignored for this long so that 0 is easy to hit. */
internal const val ZERO_HOLD_MS = 400L

/** The range the timing can be moved in, either way. */
internal const val MAX_OFFSET_MS = 30_000L

/**
 * Turns key events into the next subtitle offset (positive = later). The caller maps Left to later and
 * Right to earlier, in every language.
 * Kept free of Compose so the steps can be tested alone.
 */
internal class SubtitleOffsetStepper {
    private var pressedAtMs = 0L
    private var direction = 0
    private var swallowUntilMs = Long.MIN_VALUE

    /**
     * The offset after one key event. [direction] is -1 for earlier and 1 for later, [repeat] is true for the
     * events of a held key and [eventTimeMs] is the event's own time, not the wall clock.
     */
    fun step(
        direction: Int,
        repeat: Boolean,
        eventTimeMs: Long,
        current: Long,
    ): Long {
        if (!repeat || direction != this.direction) {
            pressedAtMs = eventTimeMs
            this.direction = direction
            swallowUntilMs = Long.MIN_VALUE
        } else if (eventTimeMs < swallowUntilMs) {
            return current
        }
        val heldMs = eventTimeMs - pressedAtMs
        val coarse = repeat && heldMs >= COARSE_AFTER_MS
        val moved = if (coarse) snapped(current, direction) else current + direction * FINE_STEP_MS
        // Stop on 0 when the step reaches or crosses it.
        val movedNegative = moved < 0
        val currentNegative = current < 0
        val crossed = current != 0L && (moved == 0L || movedNegative != currentNegative)
        if (crossed) {
            swallowUntilMs = eventTimeMs + ZERO_HOLD_MS
            return 0L
        }
        return moved.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)
    }

    /** Resets the hold, for a new pill. */
    fun reset() {
        direction = 0
        swallowUntilMs = Long.MIN_VALUE
    }

    /** The next multiple of [COARSE_STEP_MS] from [value] in [direction]. */
    private fun snapped(value: Long, direction: Int): Long = if (direction > 0) {
        Math.floorDiv(value, COARSE_STEP_MS) * COARSE_STEP_MS + COARSE_STEP_MS
    } else {
        -Math.floorDiv(-value, COARSE_STEP_MS) * COARSE_STEP_MS - COARSE_STEP_MS
    }
}

/** The size of [offsetMs] in seconds with one decimal and [locale]'s decimal separator, without a sign. */
internal fun formatOffsetSeconds(offsetMs: Long, locale: Locale): String =
    NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
        isGroupingUsed = false
    }.format(abs(offsetMs) / 1000.0)
