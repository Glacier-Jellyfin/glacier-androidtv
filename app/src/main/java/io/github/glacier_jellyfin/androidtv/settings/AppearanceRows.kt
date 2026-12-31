package io.github.glacier_jellyfin.androidtv.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.LibraryKind
import io.github.glacier_jellyfin.androidtv.core.data.settings.AccentColor
import io.github.glacier_jellyfin.androidtv.core.data.settings.FavoriteRow
import io.github.glacier_jellyfin.androidtv.core.data.settings.FolderAspect
import io.github.glacier_jellyfin.androidtv.core.data.settings.arranged
import io.github.glacier_jellyfin.androidtv.core.data.settings.withMoved
import io.github.glacier_jellyfin.androidtv.core.data.settings.withShown
import io.github.glacier_jellyfin.androidtv.core.designsystem.Accent
import io.github.glacier_jellyfin.androidtv.navigation.LocalActivity
import io.github.glacier_jellyfin.androidtv.navigation.LocalLibraryKinds
import io.github.glacier_jellyfin.androidtv.navigation.LocalLiveTv
import io.github.glacier_jellyfin.androidtv.navigation.LocalRequests
import io.github.glacier_jellyfin.androidtv.navigation.NavTarget
import io.github.glacier_jellyfin.androidtv.navigation.navEntryIds
import io.github.glacier_jellyfin.androidtv.navigation.navTargetOf
import io.github.glacier_jellyfin.androidtv.ui.navTitle

@Composable
internal fun appearanceRows(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    moving: String?,
    onMoving: (String?) -> Unit,
    favoritesFocus: FocusRequester,
    onFavoriteRows: () -> Unit,
): List<SettingGroup> {
    val appearance = state.profile.appearance
    val navigation = state.profile.navigation
    val kinds = LocalLibraryKinds.current
    val navIds = navEntryIds(kinds, LocalLiveTv.current, LocalActivity.current, LocalRequests.current)
    val favoriteIds = FavoriteRow.entries.map { it.name }
    // Recordings only on servers with Live TV, so they do not count either.
    val hasLiveTv = LocalLiveTv.current
    val favoriteRows = navigation.favoriteRows.arranged(favoriteIds).filter { it.offered(hasLiveTv) }
    val shownRows = favoriteRows.count { it.shown }
    val rowsValue = if (shownRows == favoriteRows.size) {
        pluralStringResource(R.plurals.settings_rows_count, favoriteRows.size, favoriteRows.size)
    } else {
        pluralStringResource(R.plurals.settings_rows_some, favoriteRows.size, shownRows, favoriteRows.size)
    }
    val navGroup = SettingGroup(
        stringResource(R.string.settings_group_nav),
        navigation.entries.arranged(navIds).mapNotNull { entry ->
            val target = navTargetOf(entry.id) ?: return@mapNotNull null
            val id = "nav:${entry.id}"
            SettingRow.Movable(
                stringResource(
                    when (target) {
                        NavTarget.Home -> R.string.nav_home
                        NavTarget.Favorites -> R.string.nav_favorites
                        NavTarget.Activity -> R.string.activity_title
                        NavTarget.Requests -> R.string.requests_title
                        NavTarget.LiveTv -> R.string.nav_live_tv
                        is NavTarget.Library -> target.kind.navTitle
                        else -> R.string.nav_home
                    },
                ),
                stringResource(
                    when {
                        moving == id -> R.string.settings_entry_moving_sub
                        target == NavTarget.Home -> R.string.settings_nav_home_sub
                        target == NavTarget.Favorites -> R.string.settings_nav_favorites_sub
                        target == NavTarget.Activity -> R.string.settings_nav_activity_sub
                        target == NavTarget.Requests -> R.string.settings_requests_nav_sub
                        target == NavTarget.LiveTv -> R.string.settings_nav_live_tv_sub
                        else -> R.string.settings_nav_library_sub
                    },
                ),
                entry.shown,
                onToggle = {
                    viewModel.updateNavigation {
                        it.copy(
                            entries = it.entries.withShown(entry.id, !entry.shown, navIds),
                        )
                    }
                },
                moving = moving == id,
                onMoving = { lifted -> onMoving(if (lifted) id else null) },
                onMove = { by ->
                    viewModel.updateNavigation {
                        it.copy(
                            entries = it.entries.withMoved(entry.id, by, navIds),
                        )
                    }
                },
                dimmed = moving != null && moving != id,
                key = "row-$id",
                onConfigure = onFavoriteRows.takeIf { target == NavTarget.Favorites },
                configureValue = if (target == NavTarget.Favorites) rowsValue else "",
                configureFocus = favoritesFocus.takeIf { target == NavTarget.Favorites },
            )
        },
    )
    val names = listOf(
        R.string.settings_accent_alpenglow,
        R.string.settings_accent_dawn,
        R.string.settings_accent_midnightsun,
        R.string.settings_accent_aurora,
        R.string.settings_accent_crevasse,
        R.string.settings_accent_blueice,
        R.string.settings_accent_polarnight,
        R.string.settings_accent_twilight,
        R.string.settings_accent_firn,
    )
    return listOf(
        SettingGroup(
            stringResource(R.string.settings_group_look),
            listOf(
                SettingRow.Swatches(
                    stringResource(R.string.settings_accent),
                    stringResource(R.string.settings_accent_sub),
                    Accent.entries.mapIndexed { i, accent -> Swatch(stringResource(names[i]), accent.main) },
                    appearance.accent.ordinal,
                    onSelect = { i -> viewModel.updateAppearance { it.copy(accent = AccentColor.entries[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_density),
                    stringResource(R.string.settings_density_sub),
                    listOf(
                        stringResource(R.string.settings_density_comfortable),
                        stringResource(R.string.settings_density_compact),
                    ),
                    if (appearance.compact) 1 else 0,
                    onSelect = { i -> viewModel.updateAppearance { it.copy(compact = i == 1) } },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_reduce_motion),
                    stringResource(R.string.settings_reduce_motion_sub),
                    appearance.reduceMotion,
                    onToggle = { viewModel.updateAppearance { it.copy(reduceMotion = !it.reduceMotion) } },
                ),
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_library),
            listOf(
                SettingRow.Toggle(
                    stringResource(R.string.settings_group_sets),
                    stringResource(R.string.settings_group_sets_sub),
                    appearance.groupCollections,
                    onToggle = { viewModel.updateAppearance { it.copy(groupCollections = !it.groupCollections) } },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_ignore_articles),
                    stringResource(R.string.settings_ignore_articles_sub),
                    appearance.ignoreArticles,
                    onToggle = { viewModel.updateAppearance { it.copy(ignoreArticles = !it.ignoreArticles) } },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_collection_together),
                    stringResource(R.string.settings_collection_together_sub),
                    appearance.collectionMoviesWithShows,
                    onToggle = {
                        viewModel.updateAppearance {
                            it.copy(
                                collectionMoviesWithShows = !it.collectionMoviesWithShows,
                            )
                        }
                    },
                ),
            ) + listOfNotNull(
                // Only with a home video library.
                SettingRow.Choice(
                    stringResource(R.string.settings_folder_aspect),
                    stringResource(R.string.settings_folder_aspect_sub),
                    FolderAspect.entries.map { "${it.width}:${it.height}" },
                    state.profile.folders.aspect.ordinal,
                    onSelect = { i -> viewModel.updateFolders { it.copy(aspect = FolderAspect.entries[i]) } },
                ).takeIf { LibraryKind.HomeVideos in LocalLibraryKinds.current },
            ),
        ),
        navGroup,
    )
}
