package io.github.glacier_jellyfin.androidtv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.settings.HomeRow
import io.github.glacier_jellyfin.androidtv.core.data.settings.arranged
import io.github.glacier_jellyfin.androidtv.core.data.settings.withShown
import io.github.glacier_jellyfin.androidtv.navigation.LocalActivity
import io.github.glacier_jellyfin.androidtv.navigation.LocalLibraryKinds
import io.github.glacier_jellyfin.androidtv.navigation.LocalLiveTv
import io.github.glacier_jellyfin.androidtv.navigation.NAV_REQUESTS
import io.github.glacier_jellyfin.androidtv.navigation.navEntryIds

/** Where the user's requests show. The first two switches are those of Appearance and Home. */
@Composable
internal fun requestsRows(state: SettingsUiState, viewModel: SettingsViewModel): List<SettingGroup> {
    val navIds = navEntryIds(LocalLibraryKinds.current, LocalLiveTv.current, LocalActivity.current, requests = true)
    val inNav = state.profile.navigation.entries.arranged(navIds).any { it.id == NAV_REQUESTS && it.shown }
    val libraries by viewModel.latestLibraries.collectAsStateWithLifecycle()
    val libraryIds = libraries.map { it.id.toString() }
    val row = state.profile.home.homeRows(libraryIds).first { it.row == HomeRow.Requests }
    return listOf(
        SettingGroup(
            stringResource(R.string.settings_requests_group),
            listOf(
                SettingRow.Toggle(
                    stringResource(R.string.settings_requests_nav),
                    stringResource(R.string.settings_requests_nav_sub),
                    inNav,
                    onToggle = {
                        viewModel.updateNavigation {
                            it.copy(entries = it.entries.withShown(NAV_REQUESTS, !inNav, navIds))
                        }
                    },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_requests_home),
                    stringResource(R.string.settings_requests_home_sub),
                    row.shown,
                    onToggle = { viewModel.updateHome { it.withRowShown(row.id, !row.shown, libraryIds) } },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_requests_search),
                    stringResource(R.string.settings_requests_search_sub),
                    state.profile.requestsInSearch,
                    onToggle = { viewModel.setRequestsInSearch(!state.profile.requestsInSearch) },
                ),
            ),
            hint = stringResource(R.string.settings_requests_hint),
        ),
    )
}
