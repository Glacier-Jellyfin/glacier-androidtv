package io.github.glacier_jellyfin.androidtv.core.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId
import androidx.media3.exoplayer.upstream.DefaultAllocator

/**
 * The load control of a title (min = max buffer, time not over size: the byte limit must keep deciding, or a full heap ends
 * in an OutOfMemoryError). Media3 preloads the next item of the playlist only while no player loads, which the stream that
 * plays always does on a link slower than the stream; during a hand over ([GlacierPlayback.handOver]) it is wanted at once,
 * and the stream that plays stops loading a little beyond the hand over point, so the connection goes to the one that is
 * loaded ahead.
 */
@OptIn(UnstableApi::class)
class HandoverLoadControl(
    minBufferMs: Int,
    maxBufferMs: Int,
    bufferForPlaybackMs: Int,
    bufferForPlaybackAfterRebufferMs: Int,
    targetBufferBytes: Int,
) : DefaultLoadControl(
    DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
    minBufferMs,
    minBufferMs,
    maxBufferMs,
    maxBufferMs,
    bufferForPlaybackMs,
    bufferForPlaybackMs,
    bufferForPlaybackAfterRebufferMs,
    bufferForPlaybackAfterRebufferMs,
    targetBufferBytes,
    false,
    false,
    DefaultLoadControl.DEFAULT_BACK_BUFFER_DURATION_MS,
    DefaultLoadControl.DEFAULT_RETAIN_BACK_BUFFER_FROM_KEYFRAME,
) {
    /** Set while a stream waits to take over; read on the playback thread. */
    @Volatile
    var preloadNext = false
        private set

    /** The position in the playing item (ms) beyond which it loads no more while [preloadNext]. */
    @Volatile
    private var stopAtMs = Long.MAX_VALUE

    /**
     * How much of the stream that waits is loaded, in ms from its start. Media3 asks when the stream is between two loads (after
     * a segment of a ladder, every few hundred KB of a file), which is how often this moves.
     */
    @Volatile
    var preloadedMs = 0L
        private set

    internal fun beginPreloading(untilPlayingMs: Long) {
        preloadedMs = 0
        stopAtMs = untilPlayingMs
        preloadNext = true
    }

    internal fun endPreloading() {
        preloadNext = false
        stopAtMs = Long.MAX_VALUE
        preloadedMs = 0
    }

    override fun shouldContinuePreloading(
        playerId: PlayerId,
        timeline: Timeline,
        mediaPeriodId: MediaPeriodId,
        bufferedDurationUs: Long,
    ): Boolean {
        if (!preloadNext) return super.shouldContinuePreloading(playerId, timeline, mediaPeriodId, bufferedDurationUs)
        // What is passed as the buffered duration is the buffered position of the period: its position in its item, once the
        // start of the item (the clipping start, which is where the period starts) is taken off. Nothing before it is prepared.
        val period = timeline.getPeriodByUid(mediaPeriodId.periodUid, Timeline.Period())
        preloadedMs = when (bufferedDurationUs) {
            C.TIME_END_OF_SOURCE -> Long.MAX_VALUE
            else -> ((bufferedDurationUs + period.positionInWindowUs) / 1000).coerceAtLeast(0)
        }
        return true
    }

    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        val loads = super.shouldContinueLoading(parameters)
        if (!loads || stopAtMs == Long.MAX_VALUE) return loads
        val period = parameters.timeline.getPeriodByUid(parameters.mediaPeriodId.periodUid, Timeline.Period())
        // Only the playing item (the first); the one that waits is preloaded, and takes the connection.
        if (period.windowIndex != 0) return true
        val bufferedUntilMs =
            (parameters.playbackPositionUs + period.positionInWindowUs + parameters.bufferedDurationUs) / 1000
        return bufferedUntilMs < stopAtMs
    }
}
