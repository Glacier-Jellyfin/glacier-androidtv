package io.github.glacier_jellyfin.androidtv.detail

import io.github.glacier_jellyfin.androidtv.core.data.media.ItemKind
import io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackStop
import java.util.UUID
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchedToEndTest {

    private fun episode(
        played: Boolean = true,
        resumePositionMs: Long = 0,
        runtimeMinutes: Int? = 21,
    ) = MediaItem(
        id = UUID.randomUUID(),
        kind = ItemKind.Episode,
        title = "Episode",
        sortName = null,
        year = null,
        communityRating = null,
        officialRating = null,
        runtimeMinutes = runtimeMinutes,
        genres = emptyList(),
        overview = null,
        parentTitle = null,
        seasonNumber = null,
        episodeNumber = null,
        progress = null,
        remainingMinutes = null,
        unwatchedCount = null,
        isFavorite = false,
        resumePositionMs = resumePositionMs,
        played = played,
        childCount = null,
        quality = null,
        posterUrl = null,
        thumbUrl = null,
        backdropUrl = null,
    )

    private fun stop(positionMs: Long, watched: Boolean = false) = PlaybackStop(UUID.randomUUID(), positionMs, watched)

    @Test
    fun movedOnCounts() {
        assertTrue(watchedToEnd(episode(), stop(positionMs = 0, watched = true)))
    }

    @Test
    fun replayStoppedEarlyDoesNot() {
        assertFalse(watchedToEnd(episode(), stop(positionMs = 5_000)))
    }

    @Test
    fun replayStoppedNearTheEndCounts() {
        assertTrue(watchedToEnd(episode(), stop(positionMs = 20 * 60_000L)))
    }

    @Test
    fun resumePointDoesNot() {
        assertFalse(watchedToEnd(episode(resumePositionMs = 600_000), stop(positionMs = 20 * 60_000L)))
    }

    @Test
    fun unwatchedDoesNot() {
        assertFalse(watchedToEnd(episode(played = false), stop(positionMs = 20 * 60_000L)))
    }

    @Test
    fun unknownRuntimeDoesNot() {
        assertFalse(watchedToEnd(episode(runtimeMinutes = null), stop(positionMs = 20 * 60_000L)))
    }
}
