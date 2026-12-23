package io.github.glacier_jellyfin.androidtv.core.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TrackControlTest {

    private val video = group("0:0", MimeTypes.VIDEO_H264)
    private val ac3 = group("0:1", MimeTypes.AUDIO_AC3)
    private val mp3 = group("0:2", MimeTypes.AUDIO_MPEG)

    @Test
    fun `counts audio in the file's order when two renderers reverse it`() {
        val file = TrackGroupArray(video, ac3, mp3)
        // MediaCodec's renderer comes before FFmpeg's.
        val tracks = tracks(video, mp3, ac3)

        assertEquals(ac3, audio(tracks, file, 0))
        assertEquals(mp3, audio(tracks, file, 1))
    }

    @Test
    fun `counts embedded text over two renderers and leaves out the external one`() {
        val ass = group("0:3", MimeTypes.TEXT_SSA)
        val srt = group("0:4", MimeTypes.APPLICATION_SUBRIP)
        val secondAss = group("0:5", MimeTypes.TEXT_SSA)
        val external = group("1:0", MimeTypes.APPLICATION_SUBRIP, "1:${TrackControl.externalId(6)}")
        val file = TrackGroupArray(video, ass, srt, secondAss, external)
        val tracks = tracks(video, srt, external, ass, secondAss)

        assertEquals(ass, text(tracks, file, 0))
        assertEquals(srt, text(tracks, file, 1))
        assertEquals(secondAss, text(tracks, file, 2))
        assertNull(text(tracks, file, 3))
    }

    @Test
    fun `finds the only track of its kind`() {
        assertEquals(ac3, audio(tracks(video, ac3), TrackGroupArray(video, ac3), 0))
    }

    @Test
    fun `finds nothing for an ordinal out of range`() {
        val file = TrackGroupArray(video, ac3, mp3)
        val tracks = tracks(video, ac3, mp3)

        assertNull(audio(tracks, file, 2))
        assertNull(audio(tracks, file, -1))
        assertNull(text(tracks, file, 0))
    }

    @Test
    fun `finds nothing while the tracks are not known`() {
        assertNull(audio(Tracks.EMPTY, TrackGroupArray.EMPTY, 0))
        assertNull(text(Tracks.EMPTY, TrackGroupArray.EMPTY, 0))
    }

    private fun audio(
        tracks: Tracks,
        file: TrackGroupArray,
        ordinal: Int,
    ) = TrackControl.embeddedTrack(tracks, file, C.TRACK_TYPE_AUDIO, ordinal)?.mediaTrackGroup

    private fun text(
        tracks: Tracks,
        file: TrackGroupArray,
        ordinal: Int,
    ) = TrackControl.embeddedTrack(tracks, file, C.TRACK_TYPE_TEXT, ordinal)?.mediaTrackGroup

    private fun group(
        id: String,
        mimeType: String,
        formatId: String = id,
    ) = TrackGroup(id, Format.Builder().setId(formatId).setSampleMimeType(mimeType).build())

    private fun tracks(vararg groups: TrackGroup) = Tracks(
        groups.map { Tracks.Group(it, false, intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(false)) },
    )
}
