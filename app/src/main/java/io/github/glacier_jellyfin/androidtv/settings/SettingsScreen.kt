package io.github.glacier_jellyfin.androidtv.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.mergeActivityPeople
import io.github.glacier_jellyfin.androidtv.core.data.settings.Choice
import io.github.glacier_jellyfin.androidtv.core.data.settings.FavoriteRow
import io.github.glacier_jellyfin.androidtv.core.data.settings.HomeRow
import io.github.glacier_jellyfin.androidtv.core.data.settings.arranged
import io.github.glacier_jellyfin.androidtv.core.data.settings.withMoved
import io.github.glacier_jellyfin.androidtv.core.data.settings.withShown
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalReduceMotion
import io.github.glacier_jellyfin.androidtv.core.designsystem.endKey
import io.github.glacier_jellyfin.androidtv.core.designsystem.startKey
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.core.updater.UpdateState
import io.github.glacier_jellyfin.androidtv.core.updater.pending
import io.github.glacier_jellyfin.androidtv.diagnostics.LogShareScreen
import io.github.glacier_jellyfin.androidtv.diagnostics.PlaybackCheckActivity
import io.github.glacier_jellyfin.androidtv.navigation.LocalLibraryKinds
import io.github.glacier_jellyfin.androidtv.navigation.LocalLiveTv
import io.github.glacier_jellyfin.androidtv.navigation.NavTarget
import io.github.glacier_jellyfin.androidtv.navigation.TopNav
import io.github.glacier_jellyfin.androidtv.parental.PinDialog
import io.github.glacier_jellyfin.androidtv.ui.CollectEvents
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import io.github.glacier_jellyfin.androidtv.ui.UiLocale
import io.github.glacier_jellyfin.androidtv.ui.libraryTitle
import io.github.glacier_jellyfin.androidtv.ui.title
import io.github.glacier_jellyfin.androidtv.update.UpdateDialog
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onNavigate: (UiEvent.Navigate) -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEvents(viewModel.events, onNavigate)
    val categoryFocus = remember { SettingsCategory.entries.associateWith { FocusRequester() } }
    val focusManager = LocalFocusManager.current
    // Read right after a focus move, so a plain holder rather than state.
    val cardsFocus = remember {
        object {
            var value = false
        }
    }
    // Back among the cards first goes to the open category, from there to the navigation bar.
    val navFocus = remember { FocusRequester() }
    var inCards by remember { mutableStateOf(false) }
    var inCategories by remember { mutableStateOf(false) }
    BackHandler(enabled = inCards) { ignoreErrors { categoryFocus.getValue(state.category).requestFocus() } }
    BackHandler(enabled = inCategories) { ignoreErrors { navFocus.requestFocus() } }
    var initialFocusDone by rememberSaveable { mutableStateOf(false) }
    // Closing the language list returns to the button that opened it.
    val languageFocus = remember { FocusRequester() }
    var pickerWasOpen by remember { mutableStateOf(false) }
    // Closing the PIN dialog returns to the button that opened it.
    val pinPrompt by viewModel.pin.prompt.collectAsStateWithLifecycle()
    val pinOrigins = remember { PinOrigins() }
    var pinWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(pinPrompt == null) {
        if (pinPrompt == null && pinWasOpen) {
            withFrameNanos { }
            // The unlock button is gone once the account is open: its first row takes over.
            val restored = pinOrigins.restore() ||
                (
                    state.category == SettingsCategory.Account &&
                        runCatching { languageFocus.requestFocus() }.getOrDefault(false)
                    )
            if (!restored) ignoreErrors { categoryFocus.getValue(state.category).requestFocus() }
        }
        pinWasOpen = pinPrompt != null
    }
    // Closing the device copies or "Remove from this TV?" returns to the button that opened it.
    val accountDialog = state.copyPicker || state.copyOpened != null || state.deleteAsked != null || state.removeAsked
    var accountDialogWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(accountDialog) {
        if (!accountDialog && accountDialogWasOpen) {
            withFrameNanos { }
            pinOrigins.restore()
        }
        accountDialogWasOpen = accountDialog
    }
    LaunchedEffect(state.languagePicker) {
        if (state.languagePicker == null && pickerWasOpen) ignoreErrors { languageFocus.requestFocus() }
        pickerWasOpen = state.languagePicker != null
    }
    // A new interface language recreates the activity; once it runs in that language, focus goes back.
    val context = LocalContext.current
    // Back from a playback check whose process a decoder took down: it goes on with the next sample.
    val accent = LocalAccent.current
    LifecycleResumeEffect(Unit) {
        PlaybackCheckActivity.resumeIfInterrupted(context, accent, viewModel.playbackSetup)
        onPauseOrDispose { }
    }
    LaunchedEffect(state.refocusLanguage) {
        val language = state.refocusLanguage ?: return@LaunchedEffect
        if (UiLocale.current(context) != language.tag) return@LaunchedEffect
        withFrameNanos { }
        if (runCatching { languageFocus.requestFocus() }.isSuccess) viewModel.languageRefocused()
    }

    LaunchedEffect(Unit) {
        if (!initialFocusDone) {
            withFrameNanos { }
            initialFocusDone = runCatching { categoryFocus.getValue(state.category).requestFocus() }.isSuccess
        }
    }

    // Every category opens scrolled to the top, not where the previous one was left.
    val listState = remember(state.category) { LazyListState() }
    // Right out of the categories always lands on the first card, not the nearest one.
    val firstCard = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val direction = LocalLayoutDirection.current
    // The home row lifted with its grip in Settings › Home: Up and Down move it until OK or Back.
    var movingRow by remember { mutableStateOf<String?>(null) }
    // A list in a dialog ("My media" cards, favorites rows), opened with the pill on its row;
    // closing it returns to that pill.
    var openList by remember { mutableStateOf<ListDialog?>(null) }
    var lastList by remember { mutableStateOf<ListDialog?>(null) }
    val listFocus = remember { ListDialog.entries.associateWith { FocusRequester() } }
    LaunchedEffect(openList) {
        val closed = lastList
        if (openList == null && closed != null) {
            withFrameNanos { }
            ignoreErrors { listFocus.getValue(closed).requestFocus() }
        }
        lastList = openList
    }
    LaunchedEffect(state.category) { movingRow = null }
    val reduceMotion = LocalReduceMotion.current
    val moveMargin = with(LocalDensity.current) { 110.dp.roundToPx() }

    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(start = 80.dp, end = 80.dp, top = 150.dp),
            horizontalArrangement = Arrangement.spacedBy(56.dp),
        ) {
            Column(
                Modifier
                    .width(420.dp)
                    .onFocusChanged { inCategories = it.hasFocus }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown || event.key != direction.endKey) return@onKeyEvent false
                        scope.launch {
                            if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                                listState.scrollToItem(0)
                                withFrameNanos { }
                            }
                            ignoreErrors { firstCard.requestFocus() }
                        }
                        true
                    },
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.nav_settings), style = GlacierText.display(44), color = GlacierColors.Ice)
                Spacer(Modifier.height(12.dp))
                val categories = SettingsCategory.entries.filter {
                    (it != SettingsCategory.Activity || state.activityAvailable) &&
                        (it != SettingsCategory.Requests || state.requestsAvailable)
                }
                categories.forEach { category ->
                    CategoryPill(
                        label = stringResource(category.label),
                        active = category == state.category,
                        dot = category == SettingsCategory.System && state.update.pending,
                        onFocused = { viewModel.selectCategory(category) },
                        modifier = Modifier.focusRequester(categoryFocus.getValue(category)),
                    )
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .onFocusChanged {
                        cardsFocus.value = it.hasFocus
                        inCards = it.hasFocus
                    }
                    // Left out of the cards always lands on the open category, not the nearest one. Focus
                    // properties cannot redirect it reliably here, so the move is made by hand and corrected.
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown ||
                            event.key != direction.startKey
                        ) {
                            return@onKeyEvent false
                        }
                        val start = if (direction == LayoutDirection.Rtl) FocusDirection.Right else FocusDirection.Left
                        if (focusManager.moveFocus(start) && !cardsFocus.value) {
                            ignoreErrors { categoryFocus.getValue(state.category).requestFocus() }
                        }
                        true
                    },
            ) {
                if (state.category == SettingsCategory.Subtitles) {
                    SubtitlePreview(state.profile.subtitleStyle, state.previewImage)
                    Spacer(Modifier.height(18.dp))
                }
                val groups = rows(
                    state,
                    viewModel,
                    languageFocus,
                    pinOrigins,
                    movingRow,
                    { movingRow = it },
                    listFocus,
                ) { openList = it }
                // A lifted home row stays in sight while it moves, with a neighbour above and below it.
                val homeOrder = state.profile.home.rows to state.profile.navigation.entries
                LaunchedEffect(homeOrder) {
                    val row = movingRow ?: return@LaunchedEffect
                    val keys = groups.flatMap { group ->
                        listOf(group.title) + group.rows.map { "${group.title}/${it.key}" }
                    }
                    val index = keys.indexOfFirst {
                        it.endsWith("/row-$row")
                    }.takeIf { it >= 0 } ?: return@LaunchedEffect
                    withFrameNanos { }
                    val info = listState.layoutInfo
                    val item = info.visibleItemsInfo.firstOrNull { it.index == index }
                    val above = item?.let { it.offset - moveMargin - info.viewportStartOffset } ?: 0
                    val below = item?.let { it.offset + it.size + moveMargin - info.viewportEndOffset } ?: 0
                    val by = when {
                        item == null -> null
                        above < 0 -> above
                        below > 0 -> below
                        else -> return@LaunchedEffect
                    }
                    when {
                        by == null -> listState.scrollToItem(index, -moveMargin)
                        reduceMotion -> listState.scrollBy(by.toFloat())
                        else -> listState.animateScrollBy(by.toFloat())
                    }
                }
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = PaddingValues(bottom = 60.dp),
                ) {
                    groups.forEachIndexed { groupIndex, group ->
                        item(key = "${state.category}/${group.title}") {
                            GroupHeading(group.title, first = groupIndex == 0)
                        }
                        itemsIndexed(
                            group.rows,
                            key = { _, row -> "${state.category}/${group.title}/${row.key}" },
                        ) { rowIndex, row ->
                            // Home rows glide to their new place while one is moved.
                            val glide = if (row is SettingRow.Movable && !reduceMotion) {
                                Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
                            } else {
                                Modifier
                            }
                            // Every card has the same frame, so one moved onto or off the first place keeps its focus.
                            val first = if (groupIndex == 0 && rowIndex == 0) {
                                Modifier.focusRequester(firstCard)
                            } else {
                                Modifier
                            }
                            Box(glide.then(first).focusGroup()) { SettingCard(row) }
                        }
                        group.hint?.let { hint ->
                            item(key = "${state.category}/${group.title}/hint") {
                                Text(
                                    hint,
                                    style = GlacierText.body(17),
                                    color = GlacierColors.Mist,
                                    modifier = Modifier.padding(horizontal = 30.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        TopNav(
            active = NavTarget.Settings,
            kinds = LocalLibraryKinds.current,
            userName = state.userName,
            onSelect = viewModel::onNav,
            down = categoryFocus.getValue(state.category),
            focusRequester = navFocus,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 34.dp),
        )

        when (openList) {
            ListDialog.LibraryCards -> {
                val allLibraries by viewModel.libraries.collectAsStateWithLifecycle()
                val ids = allLibraries.map { it.id.toString() }
                ChoicesDialog(
                    title = stringResource(R.string.home_my_media),
                    body = stringResource(R.string.settings_cards_body),
                    sub = stringResource(R.string.settings_card_library_sub),
                    movingSub = stringResource(R.string.settings_card_moving_sub),
                    cards = state.profile.home.libraryCards.arranged(ids).mapNotNull { card ->
                        allLibraries.firstOrNull { it.id.toString() == card.id }?.let {
                            Triple(libraryTitle(it, allLibraries), card.shown, card.id)
                        }
                    },
                    onToggle = { id ->
                        viewModel.updateHome { home ->
                            home.copy(
                                libraryCards = home.libraryCards.withShown(
                                    id,
                                    !home.libraryCards.arranged(ids).first { it.id == id }.shown,
                                    ids,
                                ),
                            )
                        }
                    },
                    onMove = { id, by ->
                        viewModel.updateHome {
                            it.copy(
                                libraryCards = it.libraryCards.withMoved(id, by, ids),
                            )
                        }
                    },
                    onDismiss = { openList = null },
                )
            }

            ListDialog.FavoriteRows -> {
                val ids = FavoriteRow.entries.map { it.name }
                val hasLiveTv = LocalLiveTv.current
                ChoicesDialog(
                    title = stringResource(R.string.nav_favorites),
                    body = stringResource(R.string.settings_favorites_body),
                    sub = stringResource(R.string.settings_favorite_row_sub),
                    movingSub = stringResource(R.string.settings_row_moving_sub),
                    cards = state.profile.navigation.favoriteRows.arranged(ids)
                        .filter { it.offered(hasLiveTv) }
                        .map { row ->
                            Triple(stringResource(FavoriteRow.valueOf(row.id).title), row.shown, row.id)
                        },
                    onToggle = { id ->
                        viewModel.updateNavigation { nav ->
                            nav.copy(
                                favoriteRows = nav.favoriteRows.withShown(
                                    id,
                                    !nav.favoriteRows.arranged(ids).first { it.id == id }.shown,
                                    ids,
                                ),
                            )
                        }
                    },
                    onMove = { id, by ->
                        viewModel.updateNavigation {
                            it.copy(
                                favoriteRows = it.favoriteRows.withMoved(id, by, ids) { choice ->
                                    choice.offered(hasLiveTv)
                                },
                            )
                        }
                    },
                    onDismiss = { openList = null },
                )
            }

            ListDialog.ActivityPeople -> ActivityPeopleDialog(
                people = mergeActivityPeople(
                    state.activityPeople,
                    state.profile.activity.hiddenUsers,
                    state.profile.activity.hiddenUserNames,
                ),
                hidden = state.profile.activity.hiddenUsers,
                onToggle = { user ->
                    val id = user.id.toString()
                    viewModel.updateActivity { if (id in it.hiddenUsers) it.show(id) else it.hide(id, user.name) }
                },
                onDismiss = { openList = null },
            )

            ListDialog.PlaceNames -> PlaceNamesPicker(
                title = stringResource(R.string.place_names_title),
                body = stringResource(R.string.place_names_dialog_body),
                options = placeNamesOptions(),
                selected = state.placeLevel,
                onPick = { level ->
                    viewModel.setPlaceNames(level)
                    openList = null
                },
                onDismiss = { openList = null },
            )

            null -> Unit
        }

        state.languagePicker?.let { target ->
            val server = state.server
            when (target) {
                LanguageTarget.Ui -> LanguagePicker(
                    title = stringResource(R.string.settings_ui_lang),
                    top = LanguageEntry(
                        null,
                        stringResource(R.string.settings_ui_lang_system),
                        stringResource(R.string.settings_ui_lang_system_hint),
                    ),
                    languages = UiLanguages,
                    selected = state.profile.uiLanguage.tag,
                    onPick = viewModel::pickLanguage,
                    onDismiss = viewModel::closeLanguages,
                )

                else -> LanguagePicker(
                    title = stringResource(
                        if (target == LanguageTarget.Audio) {
                            R.string.settings_audio_lang
                        } else {
                            R.string.settings_sub_lang_title
                        },
                    ),
                    top = if (target == LanguageTarget.Audio) {
                        LanguageEntry(
                            null,
                            stringResource(R.string.settings_audio_original),
                            stringResource(R.string.settings_audio_original_hint),
                        )
                    } else {
                        LanguageEntry(
                            null,
                            stringResource(R.string.settings_lang_none),
                            stringResource(R.string.settings_lang_none_hint),
                        )
                    },
                    languages = state.languages,
                    selected = if (target == LanguageTarget.Audio) server?.audioLanguage else server?.subtitleLanguage,
                    onPick = viewModel::pickLanguage,
                    onDismiss = viewModel::closeLanguages,
                )
            }
        }

        val deleteAsked = state.deleteAsked
        val copyOpened = state.copyOpened
        if (deleteAsked != null) {
            DeleteCopyDialog(
                deleteAsked,
                own = deleteAsked.deviceId == state.thisDeviceId,
                userName = state.userName,
                onConfirm = viewModel::deleteCopy,
                onDismiss = viewModel::dismissDeleteCopy,
            )
        } else if (copyOpened != null) {
            DeviceCopyActions(
                copyOpened,
                own = copyOpened.deviceId == state.thisDeviceId,
                onTake = { viewModel.adoptCopy(copyOpened) },
                onDelete = { viewModel.askDeleteCopy(copyOpened) },
                onDismiss = viewModel::closeCopy,
            )
        } else if (state.copyPicker) {
            DeviceCopyPicker(
                title = stringResource(R.string.settings_copy_take),
                body = stringResource(R.string.settings_copy_pick_body),
                copies = state.copies,
                thisDeviceId = state.thisDeviceId,
                dismiss = null,
                onPick = viewModel::openCopy,
                onDismiss = viewModel::closeCopies,
                current = true,
            )
        }
        if (state.removeAsked) {
            RemoveProfileDialog(
                state.userName,
                hasCopy = state.hasOwnCopy,
                onRemove = viewModel::removeProfile,
                onDismiss = viewModel::dismissRemove,
            )
        }
        val updateCandidate = (state.update as? UpdateState.Available)?.candidate
        val installedVersion = viewModel.updates.installed
        if (state.updateDialog && updateCandidate != null && installedVersion != null) {
            UpdateDialog(
                updateCandidate,
                installedVersion,
                onNow = {
                    viewModel.closeUpdate()
                    viewModel.updates.download(install = true)
                },
                onLater = viewModel::closeUpdate,
            )
        }
        pinPrompt?.let { PinDialog(it, onKey = viewModel.pin::key, onDismiss = viewModel.pin::dismiss) }
        state.diagnostics.share?.let { LogShareScreen(it, onClose = viewModel::closeShare) }
    }
}

@Composable
private fun rows(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    languageFocus: FocusRequester,
    pinOrigins: PinOrigins,
    movingRow: String?,
    onMovingRow: (String?) -> Unit,
    listFocus: Map<ListDialog, FocusRequester>,
    onOpenList: (ListDialog) -> Unit,
): List<SettingGroup> = when (state.category) {
    SettingsCategory.Appearance -> appearanceRows(
        state,
        viewModel,
        movingRow,
        onMovingRow,
        listFocus.getValue(ListDialog.FavoriteRows),
    ) { onOpenList(ListDialog.FavoriteRows) }

    SettingsCategory.Home -> homeRows(
        state,
        viewModel,
        movingRow,
        onMovingRow,
        listFocus.getValue(ListDialog.LibraryCards),
    ) { onOpenList(ListDialog.LibraryCards) }

    SettingsCategory.Activity -> activityRows(
        state,
        viewModel,
        listFocus.getValue(ListDialog.ActivityPeople),
    ) { onOpenList(ListDialog.ActivityPeople) }

    SettingsCategory.Requests -> requestsRows(state, viewModel)

    SettingsCategory.Playback -> playbackRows(
        state,
        viewModel,
        listFocus.getValue(ListDialog.PlaceNames),
    ) { onOpenList(ListDialog.PlaceNames) }

    SettingsCategory.Audio -> audioRows(state, viewModel, languageFocus)

    SettingsCategory.Subtitles -> subtitleRows(state, viewModel, languageFocus)

    SettingsCategory.Account -> accountRows(state, viewModel, languageFocus, pinOrigins)

    SettingsCategory.System -> systemRows(state, viewModel)
}

/** The lists Settings opens in a dialog from a pill on their row. */
private enum class ListDialog { LibraryCards, FavoriteRows, ActivityPeople, PlaceNames }

/** Whether the profile can pick this favorites row here: recordings need a server with Live TV. */
internal fun Choice.offered(hasLiveTv: Boolean): Boolean = hasLiveTv || id != FavoriteRow.Recordings.name

/** Whether Settings › Home offers this row here: music needs a music library, live rows a server with Live TV. */
internal fun HomeRow.offered(
    hasMusic: Boolean,
    hasLiveTv: Boolean,
    activityAvailable: Boolean,
    requestsAvailable: Boolean,
): Boolean = when (this) {
    HomeRow.RecentAlbums, HomeRow.FavoriteSongs -> hasMusic
    HomeRow.LiveTvOnNow, HomeRow.LiveTvChannels, HomeRow.Recordings -> hasLiveTv
    HomeRow.Activity -> activityAvailable
    HomeRow.Requests -> requestsAvailable
    else -> true
}
