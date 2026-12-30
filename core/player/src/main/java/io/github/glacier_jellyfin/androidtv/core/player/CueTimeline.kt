package io.github.glacier_jellyfin.androidtv.core.player

import androidx.media3.common.C

/**
 * The cues a subtitle track has delivered so far, ordered by start time, and which of them are on screen at a given time.
 * The times are those of the samples. The caller moves a subtitle in time by asking for another time: to show everything
 * [offsetUs] later it asks for `position - offsetUs`.
 *
 * It follows the two ways Media3 treats a track (`Format.cueReplacementBehavior`):
 * - Replace: the latest entry that has started is shown until its end, if it has one, and in any case until the next entry
 *   starts. An entry without cues therefore ends what came before.
 * - Merge: every entry from its start until its end is shown, also when they overlap. Media3 does not accept an unset
 *   duration here. Such an entry ends when the next one starts, so it can never stay on screen for good.
 *
 * [P] is what an entry carries. The player uses lists of cues, the tests use strings.
 */
class CueTimeline<P>(var replace: Boolean) {

    /** One delivery of cues. [id] is unique, so a changed set of entries is noticed by comparing ids. */
    class Entry<P>(
        val id: Long,
        val startUs: Long,
        var endUs: Long,
        val payload: P,
    )

    /** Sorted by start time, entries with the same start in the order they were added. */
    private val entries = ArrayList<Entry<P>>()
    private var nextId = 0L

    val size: Int get() = entries.size

    /** Adds the cues that start at [startUs] and last [durationUs] ([C.TIME_UNSET] when not known). */
    fun add(
        startUs: Long,
        durationUs: Long,
        payload: P,
    ) {
        val endUs = if (durationUs == C.TIME_UNSET) C.TIME_UNSET else startUs + durationUs
        val entry = Entry(nextId++, startUs, endUs, payload)
        var index = entries.size
        while (index > 0 && entries[index - 1].startUs > startUs) index--
        entries.add(index, entry)
    }

    /** The entries on screen at [timeUs], in the order they are drawn (the later one on top). */
    fun activeAt(timeUs: Long): List<Entry<P>> {
        val active = ArrayList<Entry<P>>()
        for (i in entries.indices) {
            val entry = entries[i]
            if (entry.startUs > timeUs) break
            if (timeUs < effectiveEndUs(i)) active.add(entry)
        }
        if (!replace && active.size > 1) {
            // Like Media3: by start time, and of two that start together the longer one first (the shorter on top).
            active.sortWith(
                compareBy<Entry<P>> { it.startUs }.thenByDescending { it.endUs - it.startUs },
            )
        }
        return active
    }

    /** The payloads on screen at [timeUs], see [activeAt]. */
    fun cuesAt(timeUs: Long): List<P> = activeAt(timeUs).map { it.payload }

    /** The ids of [activeAt]: what changes when something has to be drawn anew. */
    fun activeIdsAt(timeUs: Long): List<Long> = activeAt(timeUs).map { it.id }

    /**
     * The next time after [timeUs] at which what is on screen changes with what is known now, or
     * [C.TIME_END_OF_SOURCE] when it does not change again.
     */
    fun nextChangeUs(timeUs: Long): Long {
        // C.TIME_END_OF_SOURCE is Long.MIN_VALUE, so the smallest is searched with MAX_VALUE as the start.
        var next = Long.MAX_VALUE
        for (i in entries.indices) {
            val entry = entries[i]
            if (entry.startUs > timeUs) {
                next = minOf(next, entry.startUs)
                break
            }
            val end = effectiveEndUs(i)
            if (end > timeUs && end != Long.MAX_VALUE) next = minOf(next, end)
        }
        return if (next == Long.MAX_VALUE) C.TIME_END_OF_SOURCE else next
    }

    /** Drops what ended before [timeUs]. */
    fun discardBefore(timeUs: Long) {
        var i = 0
        while (i < entries.size) {
            if (entries[i].startUs >= timeUs) break
            if (effectiveEndUs(i) < timeUs) entries.removeAt(i) else i++
        }
    }

    /**
     * Drops what ends after [timeUs], also what is on screen then. For a new stream that starts at [timeUs] and delivers
     * what is active at its start again. What stays and has no end of its own ends where its successor started.
     */
    fun dropFrom(timeUs: Long) {
        val keep = ArrayList<Entry<P>>()
        for (i in entries.indices) {
            if (effectiveEndUs(i) <= timeUs) {
                val entry = entries[i]
                if (entry.endUs == C.TIME_UNSET) entry.endUs = effectiveEndUs(i)
                keep.add(entry)
            }
        }
        entries.clear()
        entries.addAll(keep)
    }

    /**
     * Drops what starts at [timeUs] or later. For a stream that delivers from [timeUs] on: it brings all of that again,
     * but nothing that started before.
     */
    fun dropStartingFrom(timeUs: Long) {
        entries.removeAll { it.startUs >= timeUs }
    }

    fun clear() {
        entries.clear()
    }

    /** Where entry [index] ends: its own end, cut short by the start of the next entry when replacing or without an end. */
    private fun effectiveEndUs(index: Int): Long {
        val entry = entries[index]
        val nextStart = if (index + 1 < entries.size) entries[index + 1].startUs else Long.MAX_VALUE
        return when {
            entry.endUs == C.TIME_UNSET -> nextStart
            replace -> minOf(entry.endUs, nextStart)
            else -> entry.endUs
        }
    }
}
