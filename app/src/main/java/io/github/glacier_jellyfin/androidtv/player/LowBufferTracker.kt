package io.github.glacier_jellyfin.androidtv.player

/**
 * Counts how long the buffer has been nearly empty (under [lowMs] ahead) while playing; draining is a stall that has not
 * happened yet. Between [lowMs] and [recoveredMs] the count holds: it neither grows nor starts again.
 */
internal class LowBufferTracker(
    private val lowMs: Long = 4_000,
    private val recoveredMs: Long = 10_000,
    private val drainMs: Long = 5_000,
) {
    private var emptyMs = 0L

    /**
     * One sample, [elapsedMs] after the last; true when the buffer was nearly empty for [drainMs], which starts the count
     * again. So does a sample that is not [watched] (paused, or the buffer still filling).
     */
    fun record(
        aheadMs: Long,
        watched: Boolean,
        elapsedMs: Long,
    ): Boolean {
        if (!watched || aheadMs >= recoveredMs) {
            clear()
        } else if (aheadMs < lowMs) {
            emptyMs += elapsedMs
            if (emptyMs >= drainMs) {
                clear()
                return true
            }
        }
        return false
    }

    fun clear() {
        emptyMs = 0
    }
}
