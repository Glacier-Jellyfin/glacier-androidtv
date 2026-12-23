package io.github.glacier_jellyfin.androidtv.settings

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.DisplayCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.BuildConfig
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.AgeLimit
import io.github.glacier_jellyfin.androidtv.core.data.Protection
import io.github.glacier_jellyfin.androidtv.core.data.StartMode
import io.github.glacier_jellyfin.androidtv.core.data.geodata.GeoFailure
import io.github.glacier_jellyfin.androidtv.core.data.geodata.GeoPacks
import io.github.glacier_jellyfin.androidtv.core.data.media.Languages
import io.github.glacier_jellyfin.androidtv.core.data.media.LibraryKind
import io.github.glacier_jellyfin.androidtv.core.data.media.mergeActivityPeople
import io.github.glacier_jellyfin.androidtv.core.data.playback.SegmentAction
import io.github.glacier_jellyfin.androidtv.core.data.playback.SegmentKind
import io.github.glacier_jellyfin.androidtv.core.data.playback.UpNextMode
import io.github.glacier_jellyfin.androidtv.core.data.settings.AccentColor
import io.github.glacier_jellyfin.androidtv.core.data.settings.AudioChannels
import io.github.glacier_jellyfin.androidtv.core.data.settings.Choice
import io.github.glacier_jellyfin.androidtv.core.data.settings.DolbyVisionProfile7Choice
import io.github.glacier_jellyfin.androidtv.core.data.settings.FavoriteRow
import io.github.glacier_jellyfin.androidtv.core.data.settings.FolderAspect
import io.github.glacier_jellyfin.androidtv.core.data.settings.FolderSettings
import io.github.glacier_jellyfin.androidtv.core.data.settings.HdAudioOutput
import io.github.glacier_jellyfin.androidtv.core.data.settings.HomeRow
import io.github.glacier_jellyfin.androidtv.core.data.settings.HomeRowChoice
import io.github.glacier_jellyfin.androidtv.core.data.settings.Language
import io.github.glacier_jellyfin.androidtv.core.data.settings.MaxBitrate
import io.github.glacier_jellyfin.androidtv.core.data.settings.SeekStep
import io.github.glacier_jellyfin.androidtv.core.data.settings.SkipButtonHide
import io.github.glacier_jellyfin.androidtv.core.data.settings.SpotlightCount
import io.github.glacier_jellyfin.androidtv.core.data.settings.SpotlightRotation
import io.github.glacier_jellyfin.androidtv.core.data.settings.SpotlightSource
import io.github.glacier_jellyfin.androidtv.core.data.settings.SpotlightType
import io.github.glacier_jellyfin.androidtv.core.data.settings.StillWatchingLimit
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleBackground
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleColor
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleEdge
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleFont
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleMode
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitlePosition
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleSize
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleStyleMode
import io.github.glacier_jellyfin.androidtv.core.data.settings.SubtitleWeight
import io.github.glacier_jellyfin.androidtv.core.data.settings.UiLanguage
import io.github.glacier_jellyfin.androidtv.core.data.settings.UpNextChoice
import io.github.glacier_jellyfin.androidtv.core.data.settings.UpNextCollapse
import io.github.glacier_jellyfin.androidtv.core.data.settings.arranged
import io.github.glacier_jellyfin.androidtv.core.data.settings.withMoved
import io.github.glacier_jellyfin.androidtv.core.data.settings.withShown
import io.github.glacier_jellyfin.androidtv.core.designsystem.Accent
import io.github.glacier_jellyfin.androidtv.core.designsystem.ActionButton
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalReduceMotion
import io.github.glacier_jellyfin.androidtv.core.designsystem.endKey
import io.github.glacier_jellyfin.androidtv.core.designsystem.startKey
import io.github.glacier_jellyfin.androidtv.core.jellyfin.playback.SubtitleBurnIn
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.core.updater.UpdateChannel
import io.github.glacier_jellyfin.androidtv.core.updater.UpdateState
import io.github.glacier_jellyfin.androidtv.core.updater.pending
import io.github.glacier_jellyfin.androidtv.diagnostics.LogShareScreen
import io.github.glacier_jellyfin.androidtv.diagnostics.PlaybackCheckActivity
import io.github.glacier_jellyfin.androidtv.navigation.LocalActivity
import io.github.glacier_jellyfin.androidtv.navigation.LocalLibraryKinds
import io.github.glacier_jellyfin.androidtv.navigation.LocalLiveTv
import io.github.glacier_jellyfin.androidtv.navigation.NavTarget
import io.github.glacier_jellyfin.androidtv.navigation.TopNav
import io.github.glacier_jellyfin.androidtv.navigation.navEntryIds
import io.github.glacier_jellyfin.androidtv.navigation.navTargetOf
import io.github.glacier_jellyfin.androidtv.parental.PinDialog
import io.github.glacier_jellyfin.androidtv.player.subtitleTypeface
import io.github.glacier_jellyfin.androidtv.ui.CollectEvents
import io.github.glacier_jellyfin.androidtv.ui.TvPlatform
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import io.github.glacier_jellyfin.androidtv.ui.UiLocale
import io.github.glacier_jellyfin.androidtv.ui.libraryTitle
import io.github.glacier_jellyfin.androidtv.ui.navTitle
import io.github.glacier_jellyfin.androidtv.ui.title
import io.github.glacier_jellyfin.androidtv.update.UpdateDialog
import io.github.glacier_jellyfin.androidtv.update.megabytes
import io.github.glacier_jellyfin.androidtv.update.message
import io.github.glacier_jellyfin.androidtv.update.openStorePage
import io.github.glacier_jellyfin.androidtv.update.publishedDate
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** One card of the settings list; built per category by [rows]. */
private sealed interface SettingRow {
    val label: String
    val sub: String
    val enabled: Boolean

    /** Identifies the card in the list; stays the same while its texts change. */
    val key: String get() = label

    data class Toggle(
        override val label: String,
        override val sub: String,
        val checked: Boolean,
        val onToggle: () -> Unit,
        override val enabled: Boolean = true,
        val focus: FocusRequester? = null,
    ) : SettingRow

    data class Choice(
        override val label: String,
        override val sub: String,
        val options: List<String>,
        val selected: Int,
        val onSelect: (Int) -> Unit,
        override val enabled: Boolean = true,
        val dots: List<Color>? = null,
        val fonts: List<FontFamily>? = null,
    ) : SettingRow

    /** Options switched on and off each, any number of them. */
    data class MultiChoice(
        override val label: String,
        override val sub: String,
        val options: List<String>,
        val selected: Set<Int>,
        val onToggle: (Int) -> Unit,
        override val enabled: Boolean = true,
    ) : SettingRow

    data class Swatches(
        override val label: String,
        override val sub: String,
        val swatches: List<Swatch>,
        val selected: Int,
        val onSelect: (Int) -> Unit,
        override val enabled: Boolean = true,
    ) : SettingRow

    /** The current value at the end of the card, opening a list to pick another, e.g. a language. */
    data class Value(
        override val label: String,
        override val sub: String,
        val value: String,
        val onClick: () -> Unit,
        override val enabled: Boolean = true,
        val focus: FocusRequester? = null,
        /** 0..1 while a download runs: a bar below the card, like the update's. */
        val progress: Float? = null,
        val progressStart: String = "",
        val progressEnd: String = "",
    ) : SettingRow

    /** A home row: switched on and off, and moved up and down after OK on its move button. */
    data class Movable(
        override val label: String,
        override val sub: String,
        val checked: Boolean,
        val onToggle: () -> Unit,
        val moving: Boolean,
        val onMoving: (Boolean) -> Unit,
        val onMove: (Int) -> Unit,
        /** Another row is lifted: this one steps back. */
        val dimmed: Boolean,
        override val key: String,
        /** A gear before the switch, e.g. for the cards of "My media". */
        val onConfigure: (() -> Unit)? = null,
        val configureValue: String = "",
        val configureFocus: FocusRequester? = null,
    ) : SettingRow {
        override val enabled: Boolean get() = true
    }

    /** A read-only fact, its value as plain text. */
    data class Info(
        override val label: String,
        override val sub: String,
        val value: String,
    ) : SettingRow {
        override val enabled: Boolean get() = true
    }

    /** Something to do, e.g. sign out: a button like the ones on the rest of the app. */
    data class Action(
        override val label: String,
        override val sub: String,
        val button: String,
        val onClick: () -> Unit,
        override val enabled: Boolean = true,
        val focus: FocusRequester? = null,
        val primary: Boolean = false,
        /** A second button before [button], like Remove next to Change. */
        val secondButton: String? = null,
        val onSecondClick: () -> Unit = {},
        val secondFocus: FocusRequester? = null,
    ) : SettingRow

    /** The app update: its state, an action, a progress bar while downloading and the notes of a new version. */
    data class Update(
        override val label: String,
        override val sub: String,
        val value: String,
        val primary: Boolean,
        val onClick: () -> Unit,
        /** 0..1 while downloading. */
        val progress: Float? = null,
        val progressStart: String = "",
        val progressEnd: String = "",
        override val enabled: Boolean = true,
        val focus: FocusRequester? = null,
    ) : SettingRow {
        override val key: String get() = "update"
    }
}

private data class SettingGroup(val title: String, val rows: List<SettingRow>)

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
                    it != SettingsCategory.Activity || state.activityAvailable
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
private fun SettingCard(row: SettingRow) {
    when (row) {
        is SettingRow.Toggle -> OptionCard(row.label, row.sub, row.enabled, trailing = {
            ToggleSwitch(
                row.checked,
                row.onToggle,
                row.focus?.let { Modifier.focusRequester(it) } ?: Modifier,
                row.enabled,
            )
        })

        is SettingRow.Choice -> OptionCard(
            row.label,
            row.sub,
            row.enabled,
            below = {
                ChoicePills(
                    row.options,
                    { it == row.selected },
                    row.onSelect,
                    row.enabled,
                    dots = row.dots,
                    fonts = row.fonts,
                )
            },
        )

        is SettingRow.MultiChoice -> OptionCard(
            row.label,
            row.sub,
            row.enabled,
            below = { ChoicePills(row.options, { it in row.selected }, row.onToggle, row.enabled, check = true) },
        )

        is SettingRow.Swatches -> OptionCard(
            row.label,
            row.sub,
            row.enabled,
            below = { SwatchPicker(row.swatches, row.selected, row.onSelect) },
        )

        is SettingRow.Update -> UpdateCard(row)

        is SettingRow.Value -> OptionCard(
            row.label,
            row.sub,
            row.enabled,
            trailing = {
                ValueButton(
                    row.value,
                    onClick = row.onClick,
                    enabled = row.enabled,
                    modifier = row.focus?.let { Modifier.focusRequester(it) } ?: Modifier,
                )
            },
            below = row.progress?.let { progress -> { UpdateProgress(progress, row.progressStart, row.progressEnd) } },
        )

        is SettingRow.Info -> InfoCard(row.label, row.sub, row.value)

        is SettingRow.Movable -> MovableCard(row.label, row.sub, row.checked, row.onToggle, row.moving, row.onMoving, row.onMove, row.dimmed, row.onConfigure, row.configureValue, row.configureFocus)

        is SettingRow.Action -> OptionCard(
            row.label,
            row.sub,
            row.enabled,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row.secondButton?.let { label ->
                        ActionButton(
                            onClick = row.onSecondClick,
                            label = label,
                            enabled = row.enabled,
                            modifier = row.secondFocus?.let { Modifier.focusRequester(it) } ?: Modifier,
                        )
                    }
                    ActionButton(
                        onClick = row.onClick,
                        label = row.button,
                        primary = row.primary,
                        enabled = row.enabled,
                        modifier = row.focus?.let { Modifier.focusRequester(it) } ?: Modifier,
                    )
                }
            },
        )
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

@Composable
private fun appearanceRows(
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
    val navIds = navEntryIds(kinds, LocalLiveTv.current, LocalActivity.current)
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

@Composable
private fun homeRows(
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

@Composable
private fun activityRows(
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

@Composable
private fun playbackRows(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    placeNamesFocus: FocusRequester,
    onPlaceNames: () -> Unit,
): List<SettingGroup> {
    val playback = state.profile.playback
    val context = LocalContext.current
    val platform = remember(context) { TvPlatform.of(context) }
    val upNextLabels = UpNextChoice.entries.map { choice ->
        when (val mode = choice.mode) {
            UpNextMode.Off -> stringResource(R.string.settings_off)
            UpNextMode.WithCredits -> stringResource(R.string.settings_up_next_credits)
            is UpNextMode.Before -> seconds(mode.ms)
        }
    }
    val segmentOptions = listOf(
        stringResource(R.string.settings_segment_none),
        stringResource(R.string.settings_segment_ask),
        stringResource(R.string.settings_segment_skip),
    )
    val segmentActions = listOf(SegmentAction.None, SegmentAction.Ask, SegmentAction.Skip)
    val policy = playback.segmentPolicy
    val segments = listOf(
        Triple(SegmentKind.Intro, R.string.settings_segment_intro, R.string.settings_segment_intro_sub),
        Triple(SegmentKind.Recap, R.string.settings_segment_recap, R.string.settings_segment_recap_sub),
        Triple(SegmentKind.Preview, R.string.settings_segment_preview, R.string.settings_segment_preview_sub),
        Triple(SegmentKind.Commercial, R.string.settings_segment_commercial, R.string.settings_segment_commercial_sub),
        Triple(SegmentKind.Outro, R.string.settings_segment_outro, R.string.settings_segment_outro_sub),
    ).map { (kind, label, sub) ->
        SettingRow.Choice(
            stringResource(label),
            stringResource(sub),
            segmentOptions,
            segmentActions.indexOf(policy.action(kind)),
            onSelect = { i ->
                viewModel.updatePlayback {
                    it.copy(
                        segments = policy.actions + (kind to segmentActions[i]),
                    )
                }
            },
        )
    } + SettingRow.Choice(
        stringResource(R.string.settings_skip_hide),
        stringResource(R.string.settings_skip_hide_sub),
        SkipButtonHide.entries.map {
            if (it == SkipButtonHide.Off) {
                stringResource(R.string.settings_off)
            } else {
                seconds(it.ms)
            }
        },
        playback.skipButtonHide.ordinal,
        onSelect = { i -> viewModel.updatePlayback { it.copy(skipButtonHide = SkipButtonHide.entries[i]) } },
    )

    return listOf(
        SettingGroup(
            stringResource(R.string.settings_group_general),
            listOf(
                SettingRow.Toggle(
                    stringResource(R.string.settings_theme_songs),
                    stringResource(R.string.settings_theme_songs_sub),
                    playback.themeSongs,
                    onToggle = { viewModel.updatePlayback { it.copy(themeSongs = !it.themeSongs) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_up_next),
                    stringResource(R.string.settings_up_next_sub),
                    upNextLabels,
                    playback.upNext.ordinal,
                    onSelect = { i -> viewModel.updatePlayback { it.copy(upNext = UpNextChoice.entries[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_up_next_collapse),
                    stringResource(R.string.settings_up_next_collapse_sub),
                    UpNextCollapse.entries.map {
                        if (it == UpNextCollapse.Off) {
                            stringResource(R.string.settings_off)
                        } else {
                            seconds(it.ms)
                        }
                    },
                    playback.upNextCollapse.ordinal,
                    onSelect = { i ->
                        viewModel.updatePlayback {
                            it.copy(
                                upNextCollapse = UpNextCollapse.entries[i],
                            )
                        }
                    },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_still_watching),
                    stringResource(R.string.settings_still_watching_sub),
                    StillWatchingLimit.entries.map {
                        if (it == StillWatchingLimit.Off) {
                            stringResource(R.string.settings_off)
                        } else {
                            pluralStringResource(
                                R.plurals.settings_still_watching_limit,
                                it.episodes,
                                it.episodes,
                                it.minutes,
                            )
                        }
                    },
                    playback.stillWatching.ordinal,
                    onSelect = { i ->
                        viewModel.updatePlayback { it.copy(stillWatching = StillWatchingLimit.entries[i]) }
                    },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_trailer_auto),
                    stringResource(R.string.settings_trailer_auto_sub),
                    playback.trailerAutoNext,
                    onToggle = { viewModel.updatePlayback { it.copy(trailerAutoNext = !it.trailerAutoNext) } },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_match_frame_rate),
                    stringResource(
                        if (platform == TvPlatform.FireTv) {
                            R.string.settings_match_frame_rate_sub_fire_tv
                        } else {
                            R.string.settings_match_frame_rate_sub
                        },
                    ),
                    playback.matchFrameRate,
                    onToggle = { viewModel.updatePlayback { it.copy(matchFrameRate = !it.matchFrameRate) } },
                ),
            ) + listOfNotNull(
                // Only where the decoder takes profile 8 but not 7; otherwise there is nothing to choose.
                SettingRow.Choice(
                    stringResource(R.string.settings_dv_profile7),
                    stringResource(R.string.settings_dv_profile7_sub),
                    listOf("Dolby Vision", "HDR10"),
                    playback.dolbyVisionProfile7.ordinal,
                    onSelect = { i ->
                        viewModel.updatePlayback {
                            it.copy(
                                dolbyVisionProfile7 = DolbyVisionProfile7Choice.entries[i],
                            )
                        }
                    },
                ).takeIf { viewModel.choosesDolbyVisionProfile7 },
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_seeking),
            listOf(
                SettingRow.Choice(
                    stringResource(R.string.settings_seek_back),
                    stringResource(R.string.settings_seek_sub),
                    SeekStep.Back.map { seconds(it.ms) },
                    SeekStep.Back.indexOf(playback.seekBack),
                    onSelect = { i -> viewModel.updatePlayback { it.copy(seekBack = SeekStep.Back[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_seek_forward),
                    stringResource(R.string.settings_seek_sub),
                    SeekStep.Forward.map { seconds(it.ms) },
                    SeekStep.Forward.indexOf(playback.seekForward),
                    onSelect = { i -> viewModel.updatePlayback { it.copy(seekForward = SeekStep.Forward[i]) } },
                ),
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_streaming),
            listOfNotNull(
                SettingRow.Choice(
                    stringResource(R.string.settings_bitrate),
                    stringResource(R.string.settings_bitrate_sub),
                    MaxBitrate.entries.map { bitrate ->
                        when (bitrate) {
                            MaxBitrate.Auto -> stringResource(R.string.settings_auto)
                            MaxBitrate.M1_5 -> stringResource(R.string.settings_bitrate_low)
                            else -> (bitrate.bitsPerSecond!! / 1_000_000).toString()
                        }
                    },
                    playback.maxBitrate.ordinal,
                    onSelect = { i -> viewModel.updatePlayback { it.copy(maxBitrate = MaxBitrate.entries[i]) } },
                ),
            ),
        ),
        SettingGroup(stringResource(R.string.settings_group_segments), segments),
    ) + listOfNotNull(
        // Only with a home video library, whose photos have slideshows.
        SettingGroup(
            stringResource(R.string.settings_group_slideshow),
            listOf(
                SettingRow.Choice(
                    stringResource(R.string.settings_slide_time),
                    stringResource(R.string.settings_slide_time_sub),
                    FolderSettings.SlideSeconds.map { stringResource(R.string.settings_slide_seconds, it) },
                    FolderSettings.SlideSeconds.indexOf(state.profile.folders.slideSeconds).coerceAtLeast(0),
                    onSelect = { i ->
                        viewModel.updateFolders {
                            it.copy(
                                slideSeconds = FolderSettings.SlideSeconds[i],
                            )
                        }
                    },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_blurred_background),
                    stringResource(R.string.settings_blurred_background_sub),
                    state.profile.folders.blurredBackground,
                    onToggle = { viewModel.updateFolders { it.copy(blurredBackground = !it.blurredBackground) } },
                ),
                placeNamesRow(state, placeNamesFocus, onPlaceNames),
            ),
        ).takeIf { LibraryKind.HomeVideos in LocalLibraryKinds.current },
    )
}

/** Glacier packing the bursts is a choice only where HDMI takes IEC 61937; there it stands for Android. */
@Composable
private fun hdAudioRow(current: HdAudioOutput, viewModel: SettingsViewModel): SettingRow {
    val choices = HdAudioOutput.entries.filter { it != HdAudioOutput.Glacier || viewModel.iec61937Available }
    val shown = if (current in choices) current else HdAudioOutput.Android
    return SettingRow.Choice(
        stringResource(R.string.settings_hd_audio),
        stringResource(
            if (viewModel.iec61937Available) R.string.settings_hd_audio_sub else R.string.settings_hd_audio_sub_no_iec,
        ),
        choices.map {
            stringResource(
                when (it) {
                    HdAudioOutput.Glacier -> R.string.settings_hd_audio_glacier
                    HdAudioOutput.Android -> R.string.settings_hd_audio_android
                    HdAudioOutput.ServerEac3 -> R.string.settings_hd_audio_server
                },
            )
        },
        choices.indexOf(shown),
        onSelect = { i -> viewModel.updatePlayback { it.copy(hdAudio = choices[i]) } },
    )
}

@Composable
private fun audioRows(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    languageFocus: FocusRequester,
): List<SettingGroup> {
    val playback = state.profile.playback
    val server = state.server
    val unavailable = stringResource(R.string.settings_server_unavailable).takeIf { state.serverFailed }
    return listOf(
        SettingGroup(
            stringResource(R.string.settings_group_output),
            listOf(
                SettingRow.Choice(
                    stringResource(R.string.settings_audio_channels),
                    stringResource(R.string.settings_audio_channels_sub),
                    listOf(
                        stringResource(R.string.settings_auto),
                        stringResource(R.string.settings_audio_stereo),
                        "5.1",
                        "7.1",
                    ),
                    playback.audioChannels.ordinal,
                    onSelect = { i -> viewModel.updatePlayback { it.copy(audioChannels = AudioChannels.entries[i]) } },
                ),
                hdAudioRow(playback.hdAudio, viewModel),
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_language),
            listOf(
                SettingRow.Value(
                    stringResource(R.string.settings_audio_lang),
                    unavailable ?: stringResource(R.string.settings_audio_lang_sub),
                    value = server?.audioLanguage?.let {
                        languageName(state, it)
                    } ?: stringResource(R.string.settings_audio_original),
                    onClick = { viewModel.openLanguages(LanguageTarget.Audio) },
                    enabled = server != null,
                    focus = languageFocus,
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_default_track),
                    unavailable ?: stringResource(R.string.settings_default_track_sub),
                    server?.playDefaultAudioTrack == true,
                    onToggle = {
                        viewModel.updateServer {
                            it.copy(
                                playDefaultAudioTrack = !it.playDefaultAudioTrack,
                            )
                        }
                    },
                    enabled = server != null,
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_remember_audio),
                    unavailable ?: stringResource(R.string.settings_remember_audio_sub),
                    server?.rememberAudio == true,
                    onToggle = { viewModel.updateServer { it.copy(rememberAudio = !it.rememberAudio) } },
                    enabled = server != null,
                ),
            ),
        ),
    )
}

@Composable
private fun subtitleRows(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    languageFocus: FocusRequester,
): List<SettingGroup> {
    val style = state.profile.subtitleStyle
    val context = LocalContext.current
    val fonts = remember {
        SubtitleFont.entries.map {
            FontFamily(
                subtitleTypeface(context, it, SubtitleWeight.Regular),
            )
        }
    }
    val server = state.server
    val unavailable = stringResource(R.string.settings_server_unavailable).takeIf { state.serverFailed }
    val modes = listOf(
        Triple(SubtitleMode.Default, R.string.settings_sub_mode_default, R.string.settings_sub_mode_default_sub),
        Triple(SubtitleMode.Smart, R.string.settings_sub_mode_smart, R.string.settings_sub_mode_smart_sub),
        Triple(SubtitleMode.OnlyForced, R.string.settings_sub_mode_forced, R.string.settings_sub_mode_forced_sub),
        Triple(SubtitleMode.Always, R.string.settings_sub_mode_always, R.string.settings_sub_mode_always_sub),
        Triple(SubtitleMode.None, R.string.settings_sub_mode_none, R.string.settings_sub_mode_none_sub),
    )
    val mode = modes.firstOrNull { it.first == (server?.subtitleMode ?: SubtitleMode.Smart) } ?: modes[1]
    val burnIn = state.profile.playback.subtitleBurnIn
    return listOf(
        SettingGroup(
            stringResource(R.string.settings_group_selection),
            listOf(
                SettingRow.Value(
                    stringResource(R.string.settings_sub_lang),
                    unavailable ?: stringResource(R.string.settings_sub_lang_sub),
                    value = server?.subtitleLanguage?.let {
                        languageName(state, it)
                    } ?: stringResource(R.string.settings_lang_none),
                    onClick = { viewModel.openLanguages(LanguageTarget.Subtitles) },
                    enabled = server != null,
                    focus = languageFocus,
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_mode),
                    unavailable ?: stringResource(mode.third),
                    modes.map { stringResource(it.second) },
                    modes.indexOf(mode),
                    onSelect = { i -> viewModel.updateServer { it.copy(subtitleMode = modes[i].first) } },
                    enabled = server != null,
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_burn),
                    stringResource(R.string.settings_burn_sub),
                    listOf(
                        stringResource(R.string.settings_auto),
                        stringResource(R.string.settings_burn_picture),
                        stringResource(R.string.settings_burn_complex),
                        stringResource(R.string.settings_burn_always),
                    ),
                    burnIn.ordinal,
                    onSelect = { i ->
                        viewModel.updatePlayback {
                            it.copy(
                                subtitleBurnIn = SubtitleBurnIn.entries[i],
                            )
                        }
                    },
                ),
                SettingRow.Toggle(
                    stringResource(R.string.settings_remember_subs),
                    unavailable ?: stringResource(R.string.settings_remember_subs_sub),
                    server?.rememberSubtitles == true,
                    onToggle = { viewModel.updateServer { it.copy(rememberSubtitles = !it.rememberSubtitles) } },
                    enabled = server != null,
                ),
            ),
        ),
        SettingGroup(
            stringResource(R.string.settings_group_style),
            listOf(
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_style),
                    stringResource(
                        when (style.mode) {
                            SubtitleStyleMode.Auto -> R.string.settings_sub_style_auto_sub
                            SubtitleStyleMode.Custom -> R.string.settings_sub_style_custom_sub
                            SubtitleStyleMode.Native -> R.string.settings_sub_style_native_sub
                        },
                    ),
                    listOf(
                        stringResource(R.string.settings_auto),
                        stringResource(R.string.settings_sub_style_custom),
                        stringResource(R.string.settings_sub_style_native),
                    ),
                    style.mode.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(mode = SubtitleStyleMode.entries[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_size),
                    stringResource(R.string.settings_sub_size_sub),
                    listOf(
                        R.string.settings_sub_size_xs,
                        R.string.settings_sub_size_s,
                        R.string.settings_sub_size_m,
                        R.string.settings_sub_size_l,
                        R.string.settings_sub_size_xl,
                    ).map { stringResource(it) },
                    style.size.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(size = SubtitleSize.entries[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_weight),
                    stringResource(R.string.settings_sub_weight_sub),
                    listOf(
                        R.string.settings_sub_weight_regular,
                        R.string.settings_sub_weight_medium,
                        R.string.settings_sub_weight_semibold,
                        R.string.settings_sub_weight_bold,
                    ).map { stringResource(it) },
                    style.weight.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(weight = SubtitleWeight.entries[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_font),
                    stringResource(R.string.settings_sub_font_sub),
                    listOf(
                        R.string.settings_sub_font_default,
                        R.string.settings_sub_font_sans,
                        R.string.settings_sub_font_condensed,
                        R.string.settings_sub_font_serif,
                        R.string.settings_sub_font_mono,
                        R.string.settings_sub_font_serif_mono,
                        R.string.settings_sub_font_casual,
                        R.string.settings_sub_font_cursive,
                        R.string.settings_sub_font_smallcaps,
                    ).map { stringResource(it) },
                    style.font.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(font = SubtitleFont.entries[i]) } },
                    fonts = fonts,
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_color),
                    "#%06X".format(style.color.argb and 0xFFFFFF),
                    listOf(
                        R.string.settings_sub_color_white,
                        R.string.settings_sub_color_grey,
                        R.string.settings_sub_color_yellow,
                        R.string.settings_sub_color_amber,
                        R.string.settings_sub_color_green,
                        R.string.settings_sub_color_cyan,
                        R.string.settings_sub_color_ice,
                        R.string.settings_sub_color_pink,
                    ).map { stringResource(it) },
                    style.color.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(color = SubtitleColor.entries[i]) } },
                    dots = SubtitleColor.entries.map { Color(it.argb) },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_background),
                    stringResource(R.string.settings_sub_background_sub),
                    listOf(
                        R.string.settings_sub_background_none,
                        R.string.settings_sub_background_translucent,
                        R.string.settings_sub_background_solid,
                    ).map { stringResource(it) },
                    style.background.ordinal,
                    onSelect = { i ->
                        viewModel.updateSubtitleStyle {
                            it.copy(
                                background = SubtitleBackground.entries[i],
                            )
                        }
                    },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_edge),
                    stringResource(R.string.settings_sub_edge_sub),
                    listOf(
                        R.string.settings_sub_edge_none,
                        R.string.settings_sub_edge_raised,
                        R.string.settings_sub_edge_depressed,
                        R.string.settings_sub_edge_outline,
                        R.string.settings_sub_edge_shadow,
                    ).map { stringResource(it) },
                    style.edge.ordinal,
                    onSelect = { i -> viewModel.updateSubtitleStyle { it.copy(edge = SubtitleEdge.entries[i]) } },
                ),
                SettingRow.Choice(
                    stringResource(R.string.settings_sub_position),
                    stringResource(R.string.settings_sub_position_sub),
                    SubtitlePosition.entries.map {
                        stringResource(
                            R.string.settings_sub_line,
                            if (it.line < 0) "−${-it.line}" else it.line.toString(),
                        )
                    },
                    style.position.ordinal,
                    onSelect = { i ->
                        viewModel.updateSubtitleStyle {
                            it.copy(position = SubtitlePosition.entries[i])
                        }
                    },
                ),
            ),
        ),
    )
}

@Composable
private fun accountRows(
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
private class PinOrigins {
    private val requesters = mutableMapOf<String, FocusRequester>()
    private var last: String? = null

    fun of(key: String): FocusRequester = requesters.getOrPut(key) { FocusRequester() }

    fun tap(key: String, action: () -> Unit): () -> Unit = {
        last = key
        action()
    }

    fun restore(): Boolean = last?.let { runCatching { of(it).requestFocus() }.getOrDefault(false) } == true
}

/** The lists Settings opens in a dialog from a pill on their row. */
private enum class ListDialog { LibraryCards, FavoriteRows, ActivityPeople, PlaceNames }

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

/** Languages of Glacier itself, each named in its own language. */
private val UiLanguages = listOf(
    Language("de", "Deutsch"),
    Language("en", "English"),
    Language("es", "Español"),
    Language("fr", "Français"),
    Language("hu", "Magyar"),
    Language("it", "Italiano"),
    Language("nl", "Nederlands"),
    Language("pl", "Polski"),
    Language("pt-BR", "Português (Brasil)"),
    Language("pt-PT", "Português (Portugal)"),
    Language("ro", "Română"),
    Language("zh-CN", "简体中文"),
)

/** A language code as the server keeps it, named in the device language. */
private fun languageName(state: SettingsUiState, code: String): String =
    state.languages.firstOrNull { it.code.equals(code, ignoreCase = true) }?.name
        ?: Languages.name(code)
        ?: code

@Composable
private fun seconds(ms: Long): String = if (ms >= 60_000) {
    stringResource(R.string.settings_minute)
} else {
    stringResource(R.string.settings_seconds, (ms / 1000).toInt())
}

@Composable
private fun systemRows(state: SettingsUiState, viewModel: SettingsViewModel): List<SettingGroup> {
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

@Composable
private fun UpdateCard(row: SettingRow.Update) {
    OptionCard(
        row.label,
        row.sub,
        row.enabled,
        trailing = {
            ActionButton(
                onClick = row.onClick,
                label = row.value,
                primary = row.primary,
                enabled = row.enabled,
                modifier = row.focus?.let { Modifier.focusRequester(it) } ?: Modifier,
            )
        },
        below = row.progress?.let { progress -> { UpdateProgress(progress, row.progressStart, row.progressEnd) } },
    )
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

/** Whether the profile can pick this favorites row here: recordings need a server with Live TV. */
private fun Choice.offered(hasLiveTv: Boolean): Boolean = hasLiveTv || id != FavoriteRow.Recordings.name

/** The "Place names" row: the chosen level at the end, the state under the label; OK opens the list of levels. */
@Composable
private fun placeNamesRow(
    state: SettingsUiState,
    focus: FocusRequester,
    onClick: () -> Unit,
): SettingRow {
    val locale = LocalConfiguration.current.locales[0]
    val level = state.placeLevel
    val value = when (level) {
        null -> stringResource(R.string.place_names_off)
        0 -> stringResource(R.string.place_names_all)
        else -> stringResource(R.string.place_names_value_from, NumberFormat.getIntegerInstance(locale).format(level))
    }
    val status = placeNamesStatus(level, state.placeState)
    val sub = when (status) {
        PlaceNamesStatus.Off -> stringResource(R.string.place_names_sub_off)

        PlaceNamesStatus.Builtin -> stringResource(R.string.place_names_sub_builtin)

        PlaceNamesStatus.Preparing -> stringResource(R.string.place_names_sub_preparing)

        is PlaceNamesStatus.Downloading -> stringResource(R.string.place_names_sub_downloading)

        is PlaceNamesStatus.Ready -> stringResource(
            R.string.place_names_sub_ready,
            stringResource(R.string.place_names_size, megabytesNumber(status.bytesOnDisk, locale)),
        )

        is PlaceNamesStatus.Failed -> stringResource(
            if (status.usingFallback) R.string.place_names_sub_failed_fallback else R.string.place_names_sub_failed,
            stringResource(
                when (status.reason) {
                    GeoFailure.Network -> R.string.place_names_fail_network
                    GeoFailure.Checksum -> R.string.place_names_fail_checksum
                    GeoFailure.Storage -> R.string.place_names_fail_storage
                    GeoFailure.Other -> R.string.place_names_fail_other
                },
            ),
        )
    }
    val downloading = status as? PlaceNamesStatus.Downloading
    val fraction = downloading?.fraction
    return SettingRow.Value(
        stringResource(R.string.place_names_title),
        sub,
        value,
        onClick = onClick,
        focus = focus,
        progress = fraction,
        progressStart = downloading?.takeIf { fraction != null }
            ?.let { stringResource(R.string.update_percent, it.percent) }.orEmpty(),
        progressEnd = downloading?.takeIf { fraction != null }?.let {
            stringResource(
                R.string.place_names_size,
                stringResource(
                    R.string.update_bar_size,
                    progressMegabytes(it.bytes, locale),
                    progressMegabytes(it.total, locale),
                ),
            )
        }.orEmpty(),
    )
}

/** The levels of the place names list with their sizes: "built in" for the bundled pack, else the download size. */
@Composable
private fun placeNamesOptions(): List<PlaceNamesOption> {
    val locale = LocalConfiguration.current.locales[0]
    val integers = NumberFormat.getIntegerInstance(locale)
    return placeNamesChoices().map { level ->
        // The size of the pack of the UI language: the manager downloads only that one.
        val pack = level?.let { GeoPacks.packFor(it, locale.toLanguageTag()) }
        val raw = pack?.let { stringResource(R.string.place_names_size, megabytesNumber(it.rawSize, locale)) }.orEmpty()
        PlaceNamesOption(
            level = level,
            name = when (level) {
                null -> stringResource(R.string.place_names_off)
                0 -> stringResource(R.string.place_names_all)
                else -> stringResource(R.string.place_names_level, integers.format(level))
            },
            hint = when {
                pack == null -> ""
                level == GeoPacks.BUNDLED_LEVEL -> stringResource(R.string.place_names_builtin)
                else -> stringResource(R.string.place_names_size, megabytesNumber(pack.size, locale))
            },
            explanation = when (level) {
                null -> stringResource(R.string.place_names_expl_off)
                GeoPacks.BUNDLED_LEVEL -> stringResource(R.string.place_names_expl_bundled)
                0 -> stringResource(R.string.place_names_expl_all, raw)
                else -> stringResource(R.string.place_names_expl_finer, raw)
            },
        )
    }
}
