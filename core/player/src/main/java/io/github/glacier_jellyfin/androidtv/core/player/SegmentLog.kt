package io.github.glacier_jellyfin.androidtv.core.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import io.github.glacier_jellyfin.androidtv.core.log.DebugOptions
import io.github.glacier_jellyfin.androidtv.core.log.Log

/** Which tier of a ladder plays, for tests of the switching. [ladder]: the stream is one, so its video tiers are logged. */
@OptIn(UnstableApi::class)
internal class SegmentLog(private val meter: SteeredBandwidthMeter, private val ladder: Boolean) : AnalyticsListener {
    override fun onLoadCompleted(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData,
    ) {
        if (!DebugOptions.segmentLog) return
        val kind = when (mediaLoadData.dataType) {
            C.DATA_TYPE_MEDIA -> "segment"
            C.DATA_TYPE_MEDIA_INITIALIZATION -> "init"
            C.DATA_TYPE_MANIFEST -> "playlist"
            else -> "type ${mediaLoadData.dataType}"
        }
        val ms = loadEventInfo.loadDurationMs.coerceAtLeast(1)
        val speed = loadEventInfo.bytesLoaded * 8 / ms
        Log.i(
            "Segment",
            "$kind ${loadEventInfo.bytesLoaded / 1024} KiB in $ms ms ($speed kbit/s), " +
                "tier ${tierOf(mediaLoadData)}, at ${mediaLoadData.mediaStartTimeMs / 1000} s, " +
                "ahead ${(eventTime.totalBufferedDurationMs) / 1000} s",
        )
    }

    override fun onLoadStarted(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData,
        retryCount: Int,
    ) {
        if (!DebugOptions.segmentLog || mediaLoadData.dataType != C.DATA_TYPE_MEDIA) return
        Log.i(
            "Segment",
            "load starts: tier ${tierOf(mediaLoadData)}, estimate ${meter.bitrateEstimate / 1000} kbit/s, " +
                "ahead ${eventTime.totalBufferedDurationMs / 1000} s",
        )
    }

    override fun onLoadError(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData,
        error: java.io.IOException,
        wasCanceled: Boolean,
    ) {
        if (DebugOptions.segmentLog) {
            Log.w(
                "Segment",
                "load failed after ${loadEventInfo.loadDurationMs} ms: ${error.javaClass.simpleName}",
            )
        }
    }

    override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
        if (DebugOptions.segmentLog) {
            val name = when (state) {
                Player.STATE_IDLE -> "idle"
                Player.STATE_BUFFERING -> "BUFFERING"
                Player.STATE_READY -> "ready"
                else -> "ended"
            }
            Log.i("Segment", "state $name, ahead ${eventTime.totalBufferedDurationMs / 1000} s")
        }
    }

    override fun onVideoInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: Format,
        decoderReuseEvaluation: DecoderReuseEvaluation?,
    ) {
        if (ladder) {
            Log.i(
                "Player",
                "Video tier ${format.bitrate / 1000} kbit/s ${format.width}x${format.height}",
            )
        }
    }

    private fun tierOf(data: MediaLoadData): String =
        "${data.trackFormat?.height}p ${(data.trackFormat?.bitrate ?: 0) / 1000} kbit/s"
}
