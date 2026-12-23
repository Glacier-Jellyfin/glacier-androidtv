package io.github.glacier_jellyfin.androidtv.player

/** What can keep the "Up next" card away, wherever playback is. */
internal data class UpNextGate(
    val hasNext: Boolean,
    val dismissed: Boolean,
    val loading: Boolean,
    /** False for a queue that moves on without asking. */
    val promptAllowed: Boolean,
)

/**
 * The "Up next" card at [positionMs], null while it does not show. [upNextAtMs] says where it appears (null for never)
 * and is only asked when the [gate] lets the card through.
 */
internal fun upNextCountdown(
    gate: UpNextGate,
    positionMs: Long,
    durationMs: Long,
    upNextAtMs: () -> Long?,
): UpNextCountdown? {
    if (!gate.hasNext || gate.dismissed || gate.loading) return null
    if (!gate.promptAllowed) return null
    val at = upNextAtMs() ?: return null
    if (positionMs < at) return null
    val remaining = (durationMs - positionMs).coerceAtLeast(0)
    return UpNextCountdown(remaining, (durationMs - at).coerceAtLeast(1))
}
