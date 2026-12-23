package io.github.glacier_jellyfin.androidtv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.LibraryKind
import io.github.glacier_jellyfin.androidtv.core.data.settings.HomeRow
import io.github.glacier_jellyfin.androidtv.core.data.settings.HomeRowChoice
import io.github.glacier_jellyfin.androidtv.core.data.settings.SpotlightCount
import io.github.glacier_jellyfin.androidtv.core.data.settings.SpotlightRotation
import io.github.glacier_jellyfin.androidtv.core.data.settings.SpotlightSource
import io.github.glacier_jellyfin.androidtv.core.data.settings.SpotlightType
import io.github.glacier_jellyfin.androidtv.core.data.settings.arranged
import io.github.glacier_jellyfin.androidtv.navigation.LocalLibraryKinds
import io.github.glacier_jellyfin.androidtv.navigation.LocalLiveTv
import io.github.glacier_jellyfin.androidtv.ui.libraryTitle

@Composable
internal fun homeRows(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    moving: String?,
    onMoving: (String?) -> Unit,
    libraryCardsFocus: FocusRequester,
    onLibraryCards: () -> Unit,
): List<SettingGroup> {
    val home = state.profile.home
    // The Live TV rows and the recordings only on servers with Live TV.
    val hasLiveTv = LocalLiveTv.current
    val sources = listOfNotNull(
        SpotlightSource.ContinueWatching to R.string.settings_spot_continue,
        SpotlightSource.RecentlyAdded to R.string.settings_spot_recent,
        SpotlightSource.Favorites to R.string.settings_spot_favorites,
        SpotlightSource.Random to R.string.settings_spot_random,
        (SpotlightSource.Recordings to R.string.livetv_recordings).takeIf { hasLiveTv },
    )
    val on = home.spotlightSources.isNotEmpty()
    // The music rows only exist on servers with a music library.
    val hasMusic = LibraryKind.Music in LocalLibraryKinds.current
    val visible = { choice: HomeRowChoice ->
        when (choice.row) {
            HomeRow.RecentAlbums, HomeRow.FavoriteSongs -> hasMusic
            HomeRow.LiveTvOnNow, HomeRow.LiveTvChannels, HomeRow.Recordings -> hasLiveTv
            HomeRow.Activity -> state.activityAvailable
            else -> true
        }
    }
    val libraries by viewModel.latestLibraries.collectAsStateWithLifecycle()
    val allLibraries by viewModel.libraries.collectAsStateWithLifecycle()
    // "3 cards", or "2 of 3 cards" once some are switched off.
    val cards = home.libraryCards.arranged(allLibraries.map { it.id.toString() })
    val shownCards = cards.count { it.shown }
    val cardsValue = if (shownCards == cards.size) {
        pluralStringResource(R.plurals.settings_cards_count, cards.size, cards.size)
    } else {
        pluralStringResource(R.plurals.settings_cards_some, cards.size, shownCards, cards.size)
    }
    val libraryIds = libraries.map { it.id.toString() }
    return listOf(
        SettingGroup(
            stringResource(R.string.settings_group_spotlight),
            listOf(
                SettingRow.MultiChoice(
                    stringResource(R.string.settings_spot_source),
                    stringResource(if (on) R.string.settings_spot_source_sub else R.string.settings_spot_source_off),
                    sources.map { stringResource(it.second) },
                    sources.indices.filterTo(HashSet()) { sources[it].first in home.spotlightSources },
                    onToggle = { i ->
                        val source = sources[i].first
                        viewModel.updateHome {
                            it.copy(
                                spotlightSources = if (source in
                                    it.spotlightSources
                                ) {
                                    it.spotlightSources - source
                                } else {
                                    it.spotlightSources + source
                                },
                            )
                        }
                    },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_spot_type),
                    stringResource(R.string.settings_spot_type_sub),
                    listOf(R.string.settings_spot_all, R.string.settings_spot_movies, R.string.settings_spot_shows)
                        .map { stringResource(it) },
                    home.spotlightType.ordinal,
                    onSelect = { i -> viewModel.updateHome { it.copy(spotlightType = SpotlightType.entries[i]) } },
                    enabled = on,
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_spot_count),
                    stringResource(R.string.settings_spot_count_sub),
                    SpotlightCount.entries.map { it.count.toString() },
                    home.spotlightCount.ordinal,
                    onSelect = { i -> viewModel.updateHome { it.copy(spotlightCount = SpotlightCount.entries[i]) } },
                    enabled = on,
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_spot_rotation),
                    stringResource(R.string.settings_spot_rotation_sub),
                    SpotlightRotation.entries.map {
                        if (it == SpotlightRotation.Off) {
                            stringResource(R.string.settings_off)
                        } else {
                            stringResource(R.string.settings_seconds, it.seconds)
                        }
                    },
                    home.spotlightRotation.ordinal,
                    onSelect = { i ->
                        viewModel.updateHome {
                            it.copy(
                                spotlightRotation = SpotlightRotation.entries[i],
                            )
                        }
                    },
                    enabled = on,
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_spot_unwatched),
                    stringResource(R.string.settings_spot_unwatched_sub),
                    home.spotlightUnwatched,
                    onToggle = { viewModel.updateHome { it.copy(spotlightUnwatched = !it.spotlightUnwatched) } },
                    enabled = on,
                ),
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_continue),
            listOf(
                SettingRow.Toggle(
                    stringResource(R.string.settings_episode_images),
                    stringResource(R.string.settings_episode_images_sub),
                    home.episodeImages,
                    onToggle = { viewModel.updateHome { it.copy(episodeImages = !it.episodeImages) } },
                ),
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_rows),
            home.homeRows(libraryIds).filter(visible).mapNotNull { choice ->
                val row = choice.row ?: return@mapNotNull null
                val id = choice.id
                val (label, sub) = rowTexts.getValue(row)
                SettingRow.Movable(
                    if (row == HomeRow.Latest) {
                        stringResource(
                            R.string.home_new_in,
                            libraries.firstOrNull { it.id.toString() == choice.library }?.let {
                                libraryTitle(it, allLibraries)
                            }.orEmpty(),
                        )
                    } else {
                        stringResource(label)
                    },
                    stringResource(if (moving == id) R.string.settings_row_moving_sub else sub),
                    choice.shown,
                    onToggle = { viewModel.updateHome { it.withRowShown(id, !choice.shown, libraryIds) } },
                    moving = moving == id,
                    onMoving = { lifted -> onMoving(if (lifted) id else null) },
                    onMove = { by -> viewModel.updateHome { it.withRowMoved(id, by, libraryIds, visible) } },
                    dimmed = moving != null && moving != id,
                    key = "row-$id",
                    onConfigure = onLibraryCards.takeIf { row == HomeRow.Libraries },
                    configureValue = if (row == HomeRow.Libraries) cardsValue else "",
                    configureFocus = libraryCardsFocus.takeIf { row == HomeRow.Libraries },
                )
            },
        ),
    )
}

/** Name and explanation of each home row in Settings › Home. */
private val rowTexts = mapOf(
    HomeRow.ContinueWatching to (R.string.home_continue_watching to R.string.settings_row_continue_sub),
    HomeRow.Favorites to (R.string.home_favorites to R.string.settings_row_favorites_sub),
    HomeRow.Activity to (R.string.home_activity to R.string.settings_row_activity_sub),
    HomeRow.Latest to (R.string.home_new_in to R.string.settings_row_latest_sub),
    HomeRow.RecentAlbums to (R.string.home_recent_albums to R.string.settings_row_recent_albums_sub),
    HomeRow.FavoriteSongs to (R.string.home_favorite_songs to R.string.settings_row_favorite_songs_sub),
    HomeRow.Libraries to (R.string.home_my_media to R.string.settings_row_libraries_sub),
    HomeRow.LiveTvOnNow to (R.string.home_live_now to R.string.settings_row_live_now_sub),
    HomeRow.LiveTvChannels to (R.string.home_live_channels to R.string.settings_row_live_channels_sub),
    HomeRow.Recordings to (R.string.livetv_recordings to R.string.settings_row_recordings_sub),
)
