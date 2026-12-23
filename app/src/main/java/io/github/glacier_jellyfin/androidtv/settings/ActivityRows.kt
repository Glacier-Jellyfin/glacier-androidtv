package io.github.glacier_jellyfin.androidtv.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.mergeActivityPeople

@Composable
internal fun activityRows(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    peopleFocus: FocusRequester,
    onPeople: () -> Unit,
): List<SettingGroup> {
    val activity = state.profile.activity
    val people = mergeActivityPeople(state.activityPeople, activity.hiddenUsers, activity.hiddenUserNames)
    val shown = people.count { it.id.toString() !in activity.hiddenUsers }
    // "Everyone", "Nobody", or "2 of 3 people" once some are switched off.
    val value = if (shown == people.size) {
        stringResource(R.string.settings_activity_everyone)
    } else if (shown == 0) {
        stringResource(R.string.settings_activity_nobody)
    } else {
        pluralStringResource(R.plurals.settings_activity_some, people.size, shown, people.size)
    }
    return listOf(
        SettingGroup(
            stringResource(R.string.settings_cat_activity),
            listOf(
                SettingRow.Toggle(
                    stringResource(R.string.settings_activity_avatars),
                    stringResource(R.string.settings_activity_avatars_sub),
                    activity.avatars,
                    onToggle = { viewModel.updateActivity { it.copy(avatars = !it.avatars) } },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_activity_detail),
                    stringResource(R.string.settings_activity_detail_sub),
                    activity.detail,
                    onToggle = { viewModel.updateActivity { it.copy(detail = !it.detail) } },
                ),
                SettingRow.Value(
                    stringResource(R.string.settings_activity_people),
                    stringResource(
                        if (people.isNotEmpty() && shown == 0) {
                            R.string.settings_activity_all_hidden
                        } else {
                            R.string.settings_activity_people_sub
                        },
                    ),
                    value,
                    onClick = onPeople,
                    enabled = people.isNotEmpty(),
                    focus = peopleFocus,
                ),
            ),
        ),
    )
}
