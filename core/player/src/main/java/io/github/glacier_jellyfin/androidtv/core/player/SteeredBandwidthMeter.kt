package io.github.glacier_jellyfin.androidtv.core.player

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.upstream.BandwidthMeter

/**
 * Media3's speed meter, with an estimate the app can set (see [GlacierPlayback.steer]); it measures on as usual, so
 * the info panel still shows what the link did.
 */
@UnstableApi
class SteeredBandwidthMeter(private val real: BandwidthMeter) : BandwidthMeter by real {

    @Volatile
    private var steered = 0L

    /** The estimate that makes Media3 take the tier of [bitrate]: its share of it just fits, the next tier up does not. */
    fun steer(bitrate: Int) {
        steered = (bitrate * 1.05 / GlacierPlayer.STEER_FRACTION).toLong()
    }

    /** Back to Media3's own estimate. */
    fun unsteer() {
        steered = 0
    }

    override fun getBitrateEstimate(): Long = steered.takeIf { it > 0 } ?: real.bitrateEstimate

    /** A transcode answers late for every segment; Media3 would take that off the speed it allows a tier. */
    override fun getTimeToFirstByteEstimateUs(): Long = if (steered > 0) {
        C.TIME_UNSET
    } else {
        real.timeToFirstByteEstimateUs
    }
}
