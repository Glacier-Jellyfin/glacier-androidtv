package io.github.glacier_jellyfin.androidtv.ui.info

/** The next test of the link: due at [atMs] (`SystemClock.elapsedRealtime`), or [running] now. */
data class LinkCheck(val atMs: Long, val running: Boolean = false)
