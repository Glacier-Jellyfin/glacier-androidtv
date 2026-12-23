package io.github.glacier_jellyfin.androidtv.core.player

/** Switching live channels or radio stations rests this long on one before its tuner stream opens. */
const val ZAP_DELAY_MS = 450L

/**
 * When a failed live stream (TV or radio) is tuned again by itself. It can stall for a moment (tuner,
 * network), so it is tried once; a second failure shortly after shows the error instead of tuning
 * over and over.
 */
class LiveRetry {
    /** When it last said yes. */
    private var lastMs = 0L

    /** Whether the failure at [nowMs] (System.currentTimeMillis) may tune again; remembers it when so. */
    fun mayRetry(nowMs: Long): Boolean {
        if (nowMs - lastMs <= WINDOW_MS) return false
        lastMs = nowMs
        return true
    }

    private companion object {
        /** A second failure within this time shows the error instead of tuning again. */
        const val WINDOW_MS = 60_000L
    }
}
