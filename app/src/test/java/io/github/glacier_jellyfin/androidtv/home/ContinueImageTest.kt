package io.github.glacier_jellyfin.androidtv.home

import io.github.glacier_jellyfin.androidtv.core.data.media.ItemKind
import io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test

class ContinueImageTest {

    private fun item(
        kind: ItemKind = ItemKind.Episode,
        poster: String? = "poster",
        thumb: String? = "thumb",
        showThumb: String? = "show",
    ) = MediaItem(
        id = UUID.randomUUID(),
        kind = kind,
        title = "Title",
        sortName = null,
        year = null,
        communityRating = null,
        officialRating = null,
        runtimeMinutes = null,
        genres = emptyList(),
        overview = null,
        parentTitle = null,
        seasonNumber = null,
        episodeNumber = null,
        progress = null,
        remainingMinutes = null,
        unwatchedCount = null,
        isFavorite = false,
        resumePositionMs = 0,
        played = false,
        childCount = null,
        quality = null,
        posterUrl = poster,
        thumbUrl = thumb,
        backdropUrl = null,
        showThumbUrl = showThumb,
    )

    @Test
    fun defaultKeepsSeriesArt() {
        assertEquals("show", continueImage(item(), episodeImages = false))
        assertEquals("poster", continueImage(item(showThumb = null), episodeImages = false))
    }

    @Test
    fun episodeImagesUseTheEpisodeStill() {
        assertEquals("thumb", continueImage(item(), episodeImages = true))
    }

    @Test
    fun episodeImagesFallBackToSeriesArt() {
        assertEquals("show", continueImage(item(thumb = null), episodeImages = true))
        assertEquals("poster", continueImage(item(thumb = null, showThumb = null), episodeImages = true))
    }

    @Test
    fun otherKindsIgnoreTheSetting() {
        assertEquals("show", continueImage(item(kind = ItemKind.Movie), episodeImages = true))
    }
}
