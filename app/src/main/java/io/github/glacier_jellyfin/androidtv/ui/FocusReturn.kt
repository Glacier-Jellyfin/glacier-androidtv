package io.github.glacier_jellyfin.androidtv.ui

import androidx.compose.runtime.withFrameNanos

/** Frames to wait for a card to take the focus back before the page falls back to its list. */
const val FOCUS_RETURN_FRAMES = 30

/**
 * Asks [request] for the focus once a frame until [holds] says the wanted card has it, a frame after the
 * request. The cards of a page that is composed anew exist a few frames late, and the focus system may put
 * the focus on a card of its own choosing in between, so one request is not enough. Returns whether the card
 * holds the focus at the end.
 */
suspend fun requestFocusUntilHeld(
    holds: () -> Boolean,
    request: () -> Unit,
    frames: Int = FOCUS_RETURN_FRAMES,
): Boolean {
    repeat(frames) {
        withFrameNanos { }
        if (holds()) return true
        request()
    }
    withFrameNanos { }
    return holds()
}
