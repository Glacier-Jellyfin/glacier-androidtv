package io.github.glacier_jellyfin.androidtv.home

import io.github.glacier_jellyfin.androidtv.core.data.media.ItemKind
import io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem

/** The image of a "Continue watching" card: the series art, or an episode's own image when [episodeImages] is on. */
internal fun continueImage(item: MediaItem, episodeImages: Boolean): String? =
    if (episodeImages && item.kind == ItemKind.Episode) {
        item.thumbUrl ?: item.showThumbUrl ?: item.posterUrl
    } else {
        item.showThumbUrl ?: item.posterUrl
    }
