package io.github.glacier_jellyfin.androidtv.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.AgeLimit
import io.github.glacier_jellyfin.androidtv.core.data.Protection
import io.github.glacier_jellyfin.androidtv.core.data.settings.UiLanguage
import java.text.DateFormat
import java.util.Date

@Composable
internal fun accountRows(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    languageFocus: FocusRequester,
    pinOrigins: PinOrigins,
): List<SettingGroup> {
    val lock = state.lock
    val protection = lock.protection
    val signedInAs = SettingRow.Info(
        stringResource(R.string.settings_signed_in_as),
        stringResource(R.string.settings_signed_in_as_sub),
        value = state.userName,
    )
    if (protection.pinForSettings && lock.hasPin && !state.accountUnlocked) {
        return listOf(
            SettingGroup(
                stringResource(R.string.settings_group_profile),
                listOf(
                    signedInAs,
                    SettingRow.Action(
                        stringResource(R.string.settings_account_locked),
                        stringResource(R.string.settings_account_locked_sub),
                        button = stringResource(R.string.settings_account_unlock),
                        onClick = pinOrigins.tap("unlock", viewModel::unlockAccount),
                        focus = pinOrigins.of("unlock"),
                    ),
                ),
            ),
        )
    }
    val ages = AgeLimit.entries
    val ageLabel = ageLabel(protection.maxAge)

    @Composable
    fun pinToggle(
        key: String,
        label: Int,
        sub: Int,
        checked: Boolean,
        transform: (Protection, Boolean) -> Protection,
    ) = SettingRow.Toggle(
        stringResource(label),
        stringResource(sub),
        checked = checked,
        onToggle = pinOrigins.tap(key) { viewModel.setPinOption(!checked, transform) },
        focus = pinOrigins.of(key),
    )
    return listOf(
        SettingGroup(
            stringResource(R.string.settings_group_profile),
            listOfNotNull(
                signedInAs,
                SettingRow.Value(
                    stringResource(R.string.settings_ui_lang),
                    stringResource(
                        if (state.profile.uiLanguage == UiLanguage.System) {
                            R.string.settings_ui_lang_system_sub
                        } else {
                            R.string.settings_ui_lang_profile_sub
                        },
                    ),
                    value = UiLanguages.firstOrNull { it.code == state.profile.uiLanguage.tag }?.name
                        ?: stringResource(R.string.settings_ui_lang_system),
                    onClick = { viewModel.openLanguages(LanguageTarget.Ui) },
                    focus = languageFocus,
                ),
                // Only once a device has saved this profile's settings.
                if (state.copies.isNotEmpty()) {
                    SettingRow.Action(
                        stringResource(R.string.settings_copy_take),
                        stringResource(R.string.settings_copy_take_sub),
                        button = stringResource(R.string.settings_copy_take_value),
                        onClick = pinOrigins.tap("copies", viewModel::openCopies),
                        focus = pinOrigins.of("copies"),
                    )
                } else {
                    null
                },
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_parental),
            listOf(
                SettingRow.Choice(
                    stringResource(R.string.settings_max_age),
                    when {
                        protection.maxAge == AgeLimit.All -> stringResource(R.string.settings_max_age_all_sub)
                        protection.pinForLocked -> stringResource(R.string.settings_max_age_locked_sub, ageLabel)
                        else -> stringResource(R.string.settings_max_age_hidden_sub, ageLabel)
                    },
                    options = ages.map { ageLabel(it) },
                    selected = ages.indexOf(protection.maxAge),
                    onSelect = { viewModel.setMaxAge(ages[it]) },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_block_unrated),
                    stringResource(R.string.settings_block_unrated_sub),
                    checked = protection.blockUnrated,
                    onToggle = { viewModel.setBlockUnrated(!protection.blockUnrated) },
                ),
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_pin),
            listOf(
                pinToggle(
                    "profile",
                    R.string.settings_pin_profile,
                    R.string.settings_pin_profile_sub,
                    protection.pinOnProfileSwitch,
                ) { p, on ->
                    p.copy(pinOnProfileSwitch = on)
                },
                pinToggle(
                    "locked",
                    R.string.settings_pin_locked,
                    R.string.settings_pin_locked_sub,
                    protection.pinForLocked,
                ) { p, on ->
                    p.copy(pinForLocked = on)
                },
                pinToggle(
                    "settings",
                    R.string.settings_pin_settings,
                    R.string.settings_pin_settings_sub,
                    protection.pinForSettings,
                ) { p, on ->
                    p.copy(pinForSettings = on)
                },
                if (lock.hasPin) {
                    SettingRow.Action(
                        stringResource(R.string.settings_pin_change),
                        lock.pinChangedAt
                            ?.let {
                                stringResource(
                                    R.string.settings_pin_change_sub,
                                    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)),
                                )
                            }
                            .orEmpty(),
                        button = stringResource(R.string.settings_pin_change_value),
                        onClick = pinOrigins.tap("change", viewModel::changePin),
                        focus = pinOrigins.of("change"),
                        secondButton = stringResource(R.string.settings_pin_remove_value),
                        onSecondClick = pinOrigins.tap("remove", viewModel::removePin),
                        secondFocus = pinOrigins.of("remove"),
                    )
                } else {
                    SettingRow.Action(
                        stringResource(R.string.settings_pin_set),
                        stringResource(R.string.settings_pin_set_sub),
                        button = stringResource(R.string.settings_pin_set_value),
                        onClick = pinOrigins.tap("change", viewModel::changePin),
                        focus = pinOrigins.of("change"),
                    )
                },
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_session),
            listOf(
                SettingRow.Action(
                    stringResource(R.string.home_sign_out),
                    stringResource(R.string.settings_sign_out_sub),
                    button = stringResource(R.string.home_sign_out),
                    onClick = viewModel::signOut,
                ),
                SettingRow.Action(
                    stringResource(R.string.settings_remove),
                    stringResource(R.string.settings_remove_sub),
                    button = stringResource(R.string.settings_remove_value),
                    onClick = pinOrigins.tap("remove-profile", viewModel::askRemove),
                    focus = pinOrigins.of("remove-profile"),
                ),
            ),
        ),
    )
}

@Composable
private fun ageLabel(limit: AgeLimit): String = limit.age?.let { "$it+" } ?: stringResource(R.string.settings_age_all)

/** Buttons that open a dialog (the PIN, the device copies, removing the profile); focus goes back to the one used once it closes. */
internal class PinOrigins {
    private val requesters = mutableMapOf<String, FocusRequester>()
    private var last: String? = null

    fun of(key: String): FocusRequester = requesters.getOrPut(key) { FocusRequester() }

    fun tap(key: String, action: () -> Unit): () -> Unit = {
        last = key
        action()
    }

    fun restore(): Boolean = last?.let { runCatching { of(it).requestFocus() }.getOrDefault(false) } == true
}
