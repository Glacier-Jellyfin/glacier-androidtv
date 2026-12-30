package io.github.glacier_jellyfin.androidtv.player

import io.github.glacier_jellyfin.androidtv.core.player.MAX_SUBTITLE_OFFSET_MS
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/**
 * Subtitle timing steps in ms. A press moves by [FINE_STEP_MS], a long hold by [COARSE_STEP_MS] and a longer one by
 * [FAST_STEP_MS], so that the far end of the range is reached in reasonable time.
 */
internal const val FINE_STEP_MS = 100L
internal const val COARSE_STEP_MS = 500L
internal const val FAST_STEP_MS = 5_000L

/** Holding a key this long (from its first press) switches from fine to coarse steps. */
internal const val COARSE_AFTER_MS = 1_000L

/** Holding it this long (from its first press) switches from coarse to fast steps. */
internal const val FAST_AFTER_MS = 2_000L

/** After landing on 0, a held key is ignored for this long so that 0 is easy to hit. */
internal const val ZERO_HOLD_MS = 400L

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
        val moved = when {
            repeat && heldMs >= FAST_AFTER_MS -> snapped(current, direction, FAST_STEP_MS)
            repeat && heldMs >= COARSE_AFTER_MS -> snapped(current, direction, COARSE_STEP_MS)
            else -> current + direction * FINE_STEP_MS
        }
        // Stop on 0 when the step reaches or crosses it.
        val movedNegative = moved < 0
        val currentNegative = current < 0
        val crossed = current != 0L && (moved == 0L || movedNegative != currentNegative)
        if (crossed) {
            swallowUntilMs = eventTimeMs + ZERO_HOLD_MS
            return 0L
        }
        return moved.coerceIn(-MAX_SUBTITLE_OFFSET_MS, MAX_SUBTITLE_OFFSET_MS)
    }

    /** Resets the hold, for a new pill. */
    fun reset() {
        direction = 0
        swallowUntilMs = Long.MIN_VALUE
    }

    /** The next multiple of [stepMs] from [value] in [direction]. */
    private fun snapped(
        value: Long,
        direction: Int,
        stepMs: Long,
    ): Long = if (direction > 0) {
        Math.floorDiv(value, stepMs) * stepMs + stepMs
    } else {
        -Math.floorDiv(-value, stepMs) * stepMs - stepMs
    }
}

/**
 * The size of [offsetMs] without a sign, rounded to tenths of a second and written with [locale]'s digits and decimal
 * separator: seconds ("59.9") below a minute, minutes and seconds ("1:05.0") from there on.
 */
internal fun formatOffsetSeconds(offsetMs: Long, locale: Locale): String {
    // Rounded before it is split, so that a value just below a minute never reads as 60.0 seconds.
    val tenths = (abs(offsetMs) + 50) / 100
    val minutes = tenths / 600
    val seconds = NumberFormat.getNumberInstance(locale).apply {
        minimumIntegerDigits = if (minutes > 0) 2 else 1
        minimumFractionDigits = 1
        maximumFractionDigits = 1
        isGroupingUsed = false
    }.format((tenths % 600) / 10.0)
    if (minutes == 0L) return seconds
    return NumberFormat.getIntegerInstance(locale).format(minutes) + ":" + seconds
}
