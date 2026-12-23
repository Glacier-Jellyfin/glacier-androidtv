package io.github.glacier_jellyfin.androidtv.settings

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.core.view.DisplayCompat
import io.github.glacier_jellyfin.androidtv.BuildConfig
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.StartMode
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.core.updater.UpdateChannel
import io.github.glacier_jellyfin.androidtv.core.updater.UpdateState
import io.github.glacier_jellyfin.androidtv.diagnostics.PlaybackCheckActivity
import io.github.glacier_jellyfin.androidtv.update.megabytes
import io.github.glacier_jellyfin.androidtv.update.message
import io.github.glacier_jellyfin.androidtv.update.openStorePage
import io.github.glacier_jellyfin.androidtv.update.publishedDate
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
internal fun systemRows(state: SettingsUiState, viewModel: SettingsViewModel): List<SettingGroup> {
    val context = LocalContext.current
    val device = remember { deviceSummary(context) }
    val server = state.serverSummary
    fun info(
        label: String,
        sub: String,
        value: String,
    ) = SettingRow.Info(label, sub, value)
    return listOf(
        // A store build gets its updates from the store.
        if (BuildConfig.STORE.isNotEmpty()) {
            storeUpdateGroup(state, viewModel)
        } else {
            SettingGroup(
                stringResource(R.string.settings_group_update),
                listOf(
                    updateRow(state, viewModel),
                    SettingRow.Choice(
                        stringResource(R.string.update_channel),
                        stringResource(
                            if (state.updateChannel == UpdateChannel.Beta) {
                                R.string.update_channel_beta_sub
                            } else {
                                R.string.update_channel_stable_sub
                            },
                        ),
                        UpdateChannel.entries.map { it.name },
                        state.updateChannel.ordinal,
                        onSelect = { viewModel.updates.setChannel(UpdateChannel.entries[it]) },
                    ),
                    SettingRow.Toggle(
                        stringResource(R.string.update_auto),
                        stringResource(R.string.update_auto_sub),
                        state.autoUpdate,
                        onToggle = { viewModel.updates.setAutoCheck(!state.autoUpdate) },
                    ),
                    SettingRow.Toggle(
                        stringResource(R.string.update_prompt),
                        stringResource(R.string.update_prompt_sub),
                        state.updatePrompt,
                        onToggle = { viewModel.updates.setShowPrompt(!state.updatePrompt) },
                        enabled = state.autoUpdate,
                    ),
                ),
            )
        },
        startGroup(state, viewModel),
        SettingGroup(
            stringResource(R.string.settings_group_device),
            listOf(
                info(
                    stringResource(R.string.settings_device_name),
                    stringResource(
                        R.string.settings_device_sub,
                        Build.VERSION.RELEASE,
                        device.width,
                        device.height,
                        device.refreshRate,
                    ),
                    device.name,
                ),
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_server),
            listOf(
                info(
                    stringResource(R.string.settings_server_address),
                    server?.name.orEmpty(),
                    server?.address?.let(::hostOf).orEmpty(),
                ),
                info(
                    stringResource(R.string.settings_server_version),
                    stringResource(R.string.settings_server_version_sub),
                    server?.version ?: stringResource(R.string.settings_unknown),
                ),
            ),
        ),
        diagnosticsGroup(state.diagnostics, viewModel),
        SettingGroup(
            stringResource(R.string.settings_group_about),
            listOf(
                info(
                    stringResource(R.string.app_name),
                    stringResource(R.string.settings_about_sub),
                    BuildConfig.VERSION_NAME,
                ),
                info(
                    stringResource(R.string.settings_source),
                    stringResource(R.string.settings_source_sub),
                    SOURCE_URL,
                ),
                info(
                    stringResource(R.string.settings_ffmpeg),
                    stringResource(R.string.settings_ffmpeg_sub),
                    state.ffmpegVersion ?: stringResource(R.string.settings_ffmpeg_missing),
                ),
                info(
                    stringResource(R.string.place_names_title),
                    stringResource(R.string.settings_about_places_sub),
                    GEONAMES_CREDIT,
                ),
            ),
        ),
    )
}

/** The profile that opens by itself when the app starts; device-wide. */
@Composable
private fun startGroup(state: SettingsUiState, viewModel: SettingsViewModel): SettingGroup {
    val start = state.startProfile
    val modes = StartMode.entries
    val mode = SettingRow.Choice(
        stringResource(R.string.settings_start_profile),
        stringResource(
            when (start.mode) {
                StartMode.Picker -> R.string.settings_start_picker_sub
                StartMode.Single -> R.string.settings_start_single_sub
                StartMode.Last -> R.string.settings_start_last_sub
                StartMode.Fixed -> R.string.settings_start_fixed_sub
            },
        ),
        modes.map {
            stringResource(
                when (it) {
                    StartMode.Picker -> R.string.settings_start_picker
                    StartMode.Single -> R.string.settings_start_single
                    StartMode.Last -> R.string.settings_start_last
                    StartMode.Fixed -> R.string.settings_start_fixed
                },
            )
        },
        modes.indexOf(start.mode),
        onSelect = { viewModel.setStartMode(modes[it]) },
    )
    val users = state.startCandidates
    val user = SettingRow.Choice(
        stringResource(R.string.settings_start_user),
        stringResource(R.string.settings_start_user_sub),
        users.map { it.name },
        users.indexOfFirst { it.serverId == start.serverId && it.userId == start.userId },
        onSelect = { viewModel.setStartUser(users[it]) },
    )
    return SettingGroup(
        stringResource(R.string.settings_group_start),
        if (start.mode == StartMode.Fixed && users.isNotEmpty()) listOf(mode, user) else listOf(mode),
    )
}

/** Sending the app log to the server for bug reports, and deleting it. */
@Composable
private fun diagnosticsGroup(diagnostics: DiagnosticsState, viewModel: SettingsViewModel): SettingGroup {
    // Back on "Show" when the download dialog closes; otherwise focus would fall to the top bar.
    val shareFocus = remember { FocusRequester() }
    var shareOpened by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val accent = LocalAccent.current
    LaunchedEffect(diagnostics.share) {
        if (diagnostics.share != null) {
            shareOpened = true
        } else if (shareOpened) {
            shareOpened = false
            withFrameNanos { }
            ignoreErrors { shareFocus.requestFocus() }
        }
    }
    val sub = when {
        diagnostics.sentAs != null -> stringResource(R.string.diag_send_done_sub, diagnostics.sentAs)

        diagnostics.lastCrash != null -> stringResource(
            R.string.diag_send_crash_sub,
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(diagnostics.lastCrash)),
        )

        else -> stringResource(R.string.diag_send_sub)
    }
    return SettingGroup(
        stringResource(R.string.settings_group_diagnostics),
        listOf(
            // Stays enabled while sending: a disabled button would lose the focus.
            SettingRow.Action(
                stringResource(R.string.diag_send),
                sub,
                stringResource(if (diagnostics.sending) R.string.diag_sending else R.string.diag_send_button),
                onClick = viewModel::sendLog,
                primary = diagnostics.lastCrash != null,
            ),
            SettingRow.Action(
                stringResource(R.string.diag_share),
                stringResource(R.string.diag_share_sub),
                stringResource(R.string.diag_share_button),
                onClick = viewModel::shareLog,
                focus = shareFocus,
            ),
            SettingRow.Action(
                stringResource(R.string.diag_check),
                stringResource(R.string.diag_check_sub),
                stringResource(R.string.diag_check_button),
                onClick = { PlaybackCheckActivity.start(context, accent, viewModel.playbackSetup) },
            ),
            SettingRow.Toggle(
                stringResource(R.string.diag_verbose),
                diagnostics.verboseUntil?.let {
                    stringResource(
                        R.string.diag_verbose_on_sub,
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)),
                    )
                } ?: stringResource(R.string.diag_verbose_sub),
                diagnostics.verboseUntil != null,
                onToggle = viewModel::toggleVerbose,
            ),
            SettingRow.Action(
                stringResource(R.string.diag_clear),
                stringResource(R.string.diag_clear_sub),
                stringResource(R.string.diag_clear_button),
                onClick = viewModel::clearLog,
            ),
        ),
    )
}

/** A store build's update group: the store page and "What's new" after an update. */
@Composable
private fun storeUpdateGroup(state: SettingsUiState, viewModel: SettingsViewModel): SettingGroup {
    val context = LocalContext.current
    val play = BuildConfig.STORE == "play"
    return SettingGroup(
        stringResource(R.string.settings_group_update),
        listOf(
            SettingRow.Update(
                stringResource(if (play) R.string.update_store_play else R.string.update_store_amazon),
                stringResource(
                    if (play) R.string.update_store_play_sub else R.string.update_store_amazon_sub,
                    BuildConfig.VERSION_NAME,
                ),
                value = stringResource(
                    if (play) R.string.update_store_play_open else R.string.update_store_amazon_open,
                ),
                primary = false,
                onClick = { openStorePage(context, BuildConfig.STORE) },
            ),
            SettingRow.Toggle(
                stringResource(R.string.whats_new_setting),
                stringResource(R.string.whats_new_setting_sub),
                state.whatsNew,
                onToggle = { viewModel.whatsNew.setEnabled(!state.whatsNew) },
            ),
        ),
    )
}

/** The update card for each state of the updater (design `updRow()`). */
@Composable
private fun updateRow(state: SettingsUiState, viewModel: SettingsViewModel): SettingRow.Update {
    val updates = viewModel.updates
    val installed = updates.installed
    val resources = LocalResources.current
    val channel = state.updateChannel.name
    // Back on "Show update" when its dialog closes; otherwise focus would fall to the top bar.
    val showFocus = remember { FocusRequester() }
    var dialogOpened by remember { mutableStateOf(false) }
    LaunchedEffect(state.updateDialog) {
        if (state.updateDialog) {
            dialogOpened = true
        } else if (dialogOpened) {
            dialogOpened = false
            withFrameNanos { }
            ignoreErrors { showFocus.requestFocus() }
        }
    }
    // Busy states keep a button that does nothing: disabling it would drop the focus.
    val none = {}
    if (installed == null) {
        return SettingRow.Update(
            stringResource(R.string.update_unsupported),
            stringResource(R.string.update_unsupported_sub, BuildConfig.VERSION_NAME),
            value = stringResource(R.string.update_check),
            primary = false,
            onClick = none,
            enabled = false,
        )
    }
    return when (val update = state.update) {
        UpdateState.Unchecked -> SettingRow.Update(
            stringResource(R.string.update_unchecked),
            stringResource(R.string.update_unchecked_sub, installed.toString(), channel),
            stringResource(R.string.update_check),
            primary = false,
            onClick = updates::check,
        )

        UpdateState.Checking -> SettingRow.Update(
            stringResource(R.string.update_checking),
            stringResource(R.string.update_checking_sub),
            stringResource(R.string.update_checking_value),
            primary = false,
            onClick = none,
        )

        is UpdateState.Current -> SettingRow.Update(
            stringResource(R.string.update_current),
            stringResource(
                R.string.update_current_sub,
                installed.toString(),
                channel,
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(update.checkedAt)),
            ),
            stringResource(R.string.update_check),
            primary = false,
            onClick = updates::check,
        )

        is UpdateState.Available -> {
            val candidate = update.candidate
            SettingRow.Update(
                stringResource(
                    if (candidate.version.isBeta) R.string.update_available_beta else R.string.update_available,
                    candidate.version.displayName,
                ),
                stringResource(
                    R.string.update_available_sub,
                    installed.toString(),
                    megabytes(resources, candidate.apk.sizeBytes),
                    publishedDate(candidate).orEmpty(),
                ),
                // The dialog from the home screen, where the full release notes can be read.
                stringResource(R.string.update_show),
                primary = true,
                onClick = viewModel::showUpdate,
                focus = showFocus,
            )
        }

        is UpdateState.Downloading -> {
            val total = update.candidate.apk.sizeBytes.coerceAtLeast(1)
            val share = (update.bytes.toFloat() / total).coerceIn(0f, 1f)
            SettingRow.Update(
                stringResource(R.string.update_downloading),
                stringResource(R.string.update_downloading_sub),
                stringResource(R.string.update_percent, (share * 100).toInt()),
                primary = false,
                onClick = none,
                progress = share,
                progressStart = stringResource(R.string.update_bar_version, update.candidate.version.toString()),
                progressEnd = stringResource(
                    R.string.update_bar_size,
                    megabytes(resources, update.bytes),
                    megabytes(resources, total),
                ),
            )
        }

        is UpdateState.Ready -> SettingRow.Update(
            stringResource(R.string.update_ready, update.candidate.version.displayName),
            stringResource(R.string.update_ready_sub),
            stringResource(R.string.update_install_now),
            primary = true,
            onClick = updates::install,
        )

        is UpdateState.Installing -> SettingRow.Update(
            stringResource(R.string.update_installing),
            stringResource(R.string.update_installing_sub),
            stringResource(R.string.update_installing),
            primary = false,
            onClick = none,
        )

        is UpdateState.Failed -> SettingRow.Update(
            update.candidate?.let {
                stringResource(R.string.update_failed, it.version.displayName)
            } ?: stringResource(R.string.update_check_failed),
            stringResource(update.error.message()),
            stringResource(R.string.update_retry),
            primary = false,
            onClick = updates::retry,
        )
    }
}

private data class DeviceSummary(
    val name: String,
    val width: Int,
    val height: Int,
    val refreshRate: Int,
)

/** The name the device has in the Android settings, and its current display mode. */
private fun deviceSummary(context: Context): DeviceSummary {
    val name = Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
        ?.takeIf { it.isNotBlank() }
        ?: "${Build.MANUFACTURER} ${Build.MODEL}"
    val display = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
    // Sony and others report the 1080p UI mode in Display.mode; DisplayCompat knows the panel's real size.
    val panel = display?.let { DisplayCompat.getMode(context, it) }
    return DeviceSummary(
        name,
        panel?.physicalWidth ?: 0,
        panel?.physicalHeight ?: 0,
        display?.mode?.refreshRate?.roundToInt() ?: 0,
    )
}

/** "https://jellyfin.example.org:8920" -> "jellyfin.example.org:8920". */
private fun hostOf(address: String): String = address.substringAfter("://").trimEnd('/')

private const val SOURCE_URL = "github.com/Glacier-Jellyfin/glacier-androidtv"
private const val GEONAMES_CREDIT = "GeoNames (geonames.org), CC BY 4.0"
