package io.github.glacier_jellyfin.androidtv.core.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl

/** How much a video player loads ahead and how much it needs to start, for its load control. */
internal data class BufferPlan(
    val minMs: Int,
    val maxMs: Int,
    val playbackMs: Int,
    /** After a stall it takes more buffer to start again (default 5 s), so a link that just kept up does not run dry at once. */
    val rebufferMs: Int,
    /** The byte limit of the big buffer; null for Media3's default. */
    val targetBytes: Int?,
) {
    companion object {
        private const val REBUFFER_MS = 10_000
        private const val RUN_UP_MS = 8_000

        /** The server delivers a transcode about 2.8 times faster than real time; 120 s of it lasts through a tier switch. */
        private const val VIDEO_BUFFER_MS = 120_000

        @OptIn(UnstableApi::class)
        fun of(
            title: Boolean,
            live: Boolean,
            patient: Boolean,
            maxMemory: Long,
        ): BufferPlan {
            val bigBuffer = title && !live
            val bufferMs = if (bigBuffer) VIDEO_BUFFER_MS else DefaultLoadControl.DEFAULT_MAX_BUFFER_MS
            return BufferPlan(
                // Min = max: Media3 keeps loading instead of pausing between the two.
                minMs = if (bigBuffer) bufferMs else DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
                maxMs = bufferMs,
                // A transcode produces its segments at the server's pace: it starts with more in the buffer.
                playbackMs = if (patient) RUN_UP_MS else DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS,
                rebufferMs = REBUFFER_MS,
                // Sized by the heap: a high-bitrate remux hits the default byte limit after about 14 s.
                targetBytes = if (bigBuffer) {
                    BufferSizing.targetBytes(
                        maxMemory,
                        DefaultLoadControl.DEFAULT_VIDEO_BUFFER_SIZE + DefaultLoadControl.DEFAULT_AUDIO_BUFFER_SIZE,
                    )
                } else {
                    null
                },
            )
        }
    }
}
