package io.github.glacier_jellyfin.androidtv.ui

import androidx.annotation.StringRes
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.settings.FavoriteRow

/** Heading of a row on the favorites page, also its name in Settings. */
@get:StringRes
val FavoriteRow.title: Int
    get() = when (this) {
        FavoriteRow.Movies -> R.string.library_movies
        FavoriteRow.Shows -> R.string.library_shows
        FavoriteRow.Episodes -> R.string.favorites_episodes
        FavoriteRow.Albums -> R.string.scope_albums
        FavoriteRow.Artists -> R.string.scope_artists
        FavoriteRow.Songs -> R.string.favorites_songs
        FavoriteRow.Recordings -> R.string.livetv_recordings
    }
