package io.github.glacier_jellyfin.androidtv.core.data.media

import org.jellyfin.sdk.model.api.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistOfferTest {

    @Test
    fun `a video goes into every playlist but the audio ones`() {
        assertEquals(
            listOf(MediaType.VIDEO, MediaType.UNKNOWN),
            listOf(MediaType.AUDIO, MediaType.VIDEO, MediaType.UNKNOWN).filter { offersPlaylist(it, video = true) },
        )
    }

    @Test
    fun `music takes what the server listed`() {
        assertEquals(true, offersPlaylist(MediaType.AUDIO, video = false))
    }
}
