package io.github.glacier_jellyfin.androidtv.core.data.settings

import io.github.glacier_jellyfin.androidtv.core.data.media.Track
import io.github.glacier_jellyfin.androidtv.core.data.media.TrackChoices
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackSubtitle
import io.github.glacier_jellyfin.androidtv.core.data.playback.SubtitleDelivery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackMemoryTest {

    private val german = Track(index = 1, language = "ger", codec = "dts", channels = 6)
    private val japanese = Track(index = 2, language = "jpn", codec = "flac", channels = 2)
    private val germanForced = Track(
        index = 3,
        language = "ger",
        codec = "ass",
        channels = null,
        forced = true,
        title = "Signs",
    )
    private val germanFull = Track(index = 4, language = "deu", codec = "ass", channels = null, title = "Full")
    private val englishSdh = Track(index = 5, language = "eng", codec = "srt", channels = null, hearingImpaired = true)

    private val choices = TrackChoices(
        audio = listOf(german, japanese),
        subtitles = listOf(germanForced, germanFull, englishSdh),
        defaultAudio = 1,
        defaultSubtitle = null,
    )

    @Test
    fun `language decides, whichever code form the file uses`() {
        assertEquals(germanFull, closestTrack(TrackKey("ger"), choices.subtitles))
        assertEquals(japanese, closestTrack(TrackKey("jpn"), choices.audio))
        assertNull(closestTrack(TrackKey("fra"), choices.audio))
    }

    @Test
    fun `forced subtitles follow forced ones`() {
        assertEquals(germanForced, closestTrack(TrackKey("deu", forced = true), choices.subtitles))
    }

    @Test
    fun `the name breaks a tie`() {
        val second = germanFull.copy(index = 6, title = "Commentary")
        assertEquals(second, closestTrack(TrackKey("ger", title = "commentary"), listOf(germanFull, second)))
    }

    @Test
    fun `remembered tracks respect the switches`() {
        val last = LastTracks(audio = japanese.toKey(), subtitle = null, subtitlesOff = true)
        assertEquals(
            RememberedTracks(2, RememberedTracks.SUBTITLES_OFF),
            rememberedTracks(last, ServerPreferences(), choices),
        )
        assertEquals(
            RememberedTracks(null, null),
            rememberedTracks(last, ServerPreferences(rememberAudio = false, rememberSubtitles = false), choices),
        )
    }

    @Test
    fun `an active pick of no subtitles is kept as off`() {
        val off = lastTracksOf(choices, audio = 2, subtitle = null)
        assertEquals(LastTracks(audio = japanese.toKey(), subtitle = null, subtitlesOff = true), off)
        assertEquals(
            RememberedTracks(2, RememberedTracks.SUBTITLES_OFF),
            rememberedTracks(off, ServerPreferences(), choices),
        )
    }

    @Test
    fun `a picked subtitle is kept as that track`() {
        val last = lastTracksOf(choices, audio = 1, subtitle = 5)
        assertEquals(LastTracks(audio = german.toKey(), subtitle = englishSdh.toKey(), subtitlesOff = false), last)
    }

    @Test
    fun `nothing remembered leaves the choice to the server`() {
        assertEquals(RememberedTracks(null, null), rememberedTracks(LastTracks(), ServerPreferences(), choices))
        assertEquals(RememberedTracks(null, null), rememberedTracks(null, ServerPreferences(), choices))
    }

    @Test
    fun `picks are found by their stream index, not by their place in the list`() {
        val last = lastTracksOf(choices, audio = 2, subtitle = 4)
        assertEquals(LastTracks(audio = japanese.toKey(), subtitle = germanFull.toKey()), last)
    }

    @Test
    fun `subtitles off is not the same as no known subtitle`() {
        assertEquals(LastTracks(audio = german.toKey(), subtitlesOff = true), lastTracksOf(choices, 1, null))
        assertEquals(LastTracks(audio = german.toKey(), subtitlesOff = false), lastTracksOf(choices, 1, 9))
    }

    @Test
    fun `an unknown or missing audio index leaves no audio`() {
        assertNull(lastTracksOf(choices, audio = 9, subtitle = 4).audio)
        assertNull(lastTracksOf(choices, audio = null, subtitle = 4).audio)
    }

    @Test
    fun `the player's lists leave the same as the detail page's choices`() {
        val subtitles = choices.subtitles.map { PlaybackSubtitle(it, SubtitleDelivery.External, url = null) }
        listOf(1 to 5, 2 to null, 9 to 9).forEach { (audio, subtitle) ->
            assertEquals(
                lastTracksOf(choices, audio, subtitle),
                lastTracksOf(choices.audio, subtitles.map { it.track }, audio, subtitle),
            )
        }
    }
}
