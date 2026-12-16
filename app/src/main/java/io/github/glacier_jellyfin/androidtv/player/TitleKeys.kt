package io.github.glacier_jellyfin.androidtv.player

/**
 * True when a key press began before the current title was ready. Its repeats are not meant for the
 * title that followed, say a held Right while the next episode starts. Both times are `uptimeMillis`.
 */
internal fun pressedBeforeTitle(downTime: Long, titleStartedAt: Long): Boolean = downTime < titleStartedAt

/** True when a scrub begun in title [scrubTitle] still belongs to the title [currentTitle] on screen. */
internal fun scrubBelongsTo(scrubTitle: Int, currentTitle: Int): Boolean = scrubTitle == currentTitle
