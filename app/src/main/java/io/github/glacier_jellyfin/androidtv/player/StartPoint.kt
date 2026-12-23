package io.github.glacier_jellyfin.androidtv.player

/** How a load starts: at [startMs] of the title, null for the resume point; [snap] as in [StreamRequest.snapStart]. */
internal data class LoadStart(val startMs: Long?, val snap: Boolean)

/** Where the next load starts: where the caller says at first, after a failure where playback was to go on. */
internal class StartPoint(private var startMs: Long?) {
    private var snap = true

    /** Playback failed at [positionMs]. A live source has no place to come back to. */
    fun failedAt(positionMs: Long, live: Boolean) {
        if (live) return
        startMs = positionMs
        snap = false
    }

    /** An open that was to start at [startMs] failed. */
    fun failedOpen(startMs: Long?, snap: Boolean) {
        this.startMs = startMs
        this.snap = snap
    }

    /** For a load, which uses it up. */
    fun take() = LoadStart(startMs, snap).also { forget() }

    fun forget() {
        startMs = null
        snap = true
    }
}
