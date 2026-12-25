package io.github.glacier_jellyfin.androidtv.core.player

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The header of a big-endian DTS core frame, which DTS-HD frames start with too. */
internal object DtsCore {
    private const val SYNCWORD = 0x7FFE8001

    /** The sync word up to the byte with the sample rate. */
    private const val HEADER_SIZE = 9

    private val SAMPLE_RATES = intArrayOf(
        0, 8000, 16000, 32000, 0, 0, 11025, 22050, 44100, 0, 0, 12000, 24000, 48000, 96000, 192000,
    )

    /** The sample rate of the core frame at [frame]'s position, or 0 without one. The position stays. */
    fun sampleRate(frame: ByteBuffer): Int {
        if (frame.remaining() < HEADER_SIZE) return 0
        val start = frame.position()
        val word = frame.getInt(start)
        val sync = if (frame.order() == ByteOrder.BIG_ENDIAN) word else Integer.reverseBytes(word)
        return if (sync == SYNCWORD) SAMPLE_RATES[(frame.get(start + HEADER_SIZE - 1).toInt() shr 2) and 0x0f] else 0
    }

    /**
     * How many core frames' worth of samples at [containerRate] one frame lasts. Media3 takes a frame's sample count
     * from the core but its duration from the container's rate, so DTS-HD at 96 kHz over a 48 kHz core would count as
     * half as long as it is (#74). 1 where the rates do not tell.
     */
    fun rateFactor(containerRate: Int, frame: ByteBuffer): Int {
        val coreRate = sampleRate(frame)
        if (coreRate == 0 || containerRate % coreRate != 0) return 1
        return maxOf(containerRate / coreRate, 1)
    }
}
