package io.github.glacier_jellyfin.androidtv.player

import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackSource
import io.github.glacier_jellyfin.androidtv.core.data.playback.SubtitleDelivery
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleOffsetKey
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleOffsets
import io.github.glacier_jellyfin.androidtv.core.player.MAX_SUBTITLE_OFFSET_MS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** The key of the subtitle [index] of [from]. Null when it is off, burned in or the file has no source id. */
internal fun offsetKeyOf(from: PlaybackSource, index: Int?): SubtitleOffsetKey? {
    val sourceId = from.mediaSourceId ?: return null
    val subtitle = from.subtitles.firstOrNull { it.track.index == index } ?: return null
    if (subtitle.delivery == SubtitleDelivery.BurnIn) return null
    return SubtitleOffsetKey(sourceId, subtitle.track.index)
}

/**
 * Which subtitle track the timing on screen belongs to, and remembering it per file and track. The shown value stays
 * with the caller: [current] reads it and [apply] shows a new one. Remembered values are read in [scope].
 */
internal class SubtitleTiming(
    private val offsets: SubtitleOffsets,
    private val scope: CoroutineScope,
    private val current: () -> Long,
    private val apply: (Long) -> Unit,
) {
    /** The subtitle track whose timing [current] holds. Null without a movable subtitle. */
    private var offsetKey: SubtitleOffsetKey? = null

    /** The timing was changed since it was loaded or saved. */
    private var offsetDirty = false
    private val offsetStepper = SubtitleOffsetStepper()

    /** Outlives the screen: the last timing is saved while it closes. */
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * The timing for a stream just opened. The same file and track keep the current value, as after a reopen
     * for quality or a retry. Anything else gets its own remembered value or 0, never the last title's.
     */
    suspend fun offsetFor(opened: PlaybackSource): Long {
        val key = offsetKeyOf(opened, opened.subtitleIndex)
        val offset = if (key == offsetKey) current() else remembered(key)
        offsetKey = key
        offsetDirty = false
        return offset
    }

    /** Another subtitle track in the same player: its remembered timing applies, 0 when it is off. Nothing is deleted. */
    fun switchTo(from: PlaybackSource, index: Int?) {
        val key = offsetKeyOf(from, index)
        offsetKey = key
        offsetDirty = false
        scope.launch {
            val offset = remembered(key)
            if (offsetKey == key) apply(offset)
        }
    }

    /** The stored timing of [key], 0 when none. An older or foreign value out of range is clamped. */
    private suspend fun remembered(key: SubtitleOffsetKey?): Long =
        key?.let { offsets.get(it).coerceIn(-MAX_SUBTITLE_OFFSET_MS, MAX_SUBTITLE_OFFSET_MS) } ?: 0L

    /** A new pill: false when there is no subtitle whose timing can be moved. */
    fun startAdjusting(): Boolean {
        if (offsetKey == null) return false
        offsetStepper.reset()
        return true
    }

    /** One key event of the pill, see [SubtitleOffsetStepper.step]. */
    fun step(
        direction: Int,
        repeat: Boolean,
        eventTimeMs: Long,
    ) {
        val offset = current()
        val next = offsetStepper.step(direction, repeat, eventTimeMs, offset)
        if (next != offset) {
            offsetDirty = true
            apply(next)
        }
    }

    /**
     * Saved when the pill or the track panel closes, the track changes or the player is released, not on every
     * step. Not on [scope], which may already be going away.
     */
    fun save() {
        val key = offsetKey?.takeIf { offsetDirty } ?: return
        offsetDirty = false
        val offset = current()
        saveScope.launch { offsets.set(key, offset) }
    }
}
