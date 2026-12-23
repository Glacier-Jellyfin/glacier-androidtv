package io.github.glacier_jellyfin.androidtv.player

import io.github.glacier_jellyfin.androidtv.core.data.settings.StillWatchingLimit
import java.util.concurrent.TimeUnit

/** The time limit alone asks only from this many episodes on, so long episodes do not ask after each one. */
private const val MIN_EPISODES_FOR_TIME_LIMIT = 2

/**
 * Counts the episodes that played to their end and the time since the last key press. Times are
 * `SystemClock.elapsedRealtime()`, passed in; [nowMs] of the constructor is when watching began.
 */
internal class StillWatchingCounter(nowMs: Long) {
    private var lastKeyMs = nowMs
    private var finished = 0

    fun onKey(nowMs: Long) {
        lastKeyMs = nowMs
        finished = 0
    }

    /** An episode ended by itself. True: ask before the next one starts. */
    fun onEpisodeEnded(nowMs: Long, limit: StillWatchingLimit): Boolean {
        finished++
        if (limit == StillWatchingLimit.Off) return false
        val longAgo = nowMs - lastKeyMs >= TimeUnit.MINUTES.toMillis(limit.minutes.toLong())
        return finished >= limit.episodes || (finished >= MIN_EPISODES_FOR_TIME_LIMIT && longAgo)
    }
}
