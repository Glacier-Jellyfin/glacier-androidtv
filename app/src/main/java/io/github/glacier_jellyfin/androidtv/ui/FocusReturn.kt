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

/**
 * The card to focus after a reload: [wanted] while it is still there, else the card at its old position in [before]
 * (the same index in [after], or the last one); null when [wanted] was not a card of the list at all.
 */
fun focusAfterReload(
    wanted: String,
    before: List<String>,
    after: List<String>,
): String? {
    if (wanted in after) return wanted
    val index = before.indexOf(wanted).takeIf { it >= 0 } ?: return null
    return after.getOrNull(index) ?: after.lastOrNull()
}
