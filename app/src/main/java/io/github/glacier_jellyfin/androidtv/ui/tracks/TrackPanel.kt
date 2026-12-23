package io.github.glacier_jellyfin.androidtv.ui.tracks

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierShapes
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillShape
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.ui.info.SectionLabel
import kotlinx.coroutines.launch

/** The design's track sheet: pick an audio or subtitle stream; Back closes without change. */
@Composable
fun TrackPanel(
    title: String,
    subtitle: String,
    options: List<TrackRow>,
    selected: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
    /** The trailer screen moves the sheet aside, clear of the YouTube player. */
    alignment: Alignment = Alignment.Center,
    /** A fixed row below the track list, which does not scroll with it and stays visible. */
    footer: (@Composable () -> Unit)? = null,
    /** Attached to the focusable part of [footer], so the panel can open with focus on it. Null when there is none. */
    footerFocus: FocusRequester? = null,
    /** Opens with focus on [footerFocus] instead of the selected track. */
    focusFooter: Boolean = false,
    /** Small heading above [footer], below a divider line. */
    footerTitle: String? = null,
) {
    BackHandler(onBack = onDismiss)
    val focus = remember { FocusRequester() }
    // A long track list keeps a margin to the screen edges and scrolls inside the sheet.
    Box(
        Modifier.fillMaxSize().background(Color(0xA805090F)).padding(horizontal = 80.dp, vertical = 54.dp),
        contentAlignment = alignment,
    ) {
        val shape = RoundedCornerShape(GlacierShapes.RadiusLg)
        Column(
            Modifier
                .width(560.dp)
                .clip(shape)
                .background(GlacierColors.Deep)
                .border(1.dp, GlacierColors.GlassBorder2, shape)
                .padding(32.dp)
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = GlacierText.display(27), color = GlacierColors.Ice)
                Text(subtitle, style = GlacierText.body(17), color = GlacierColors.Mist)
            }
            // Lazy: a title with 30 subtitles would build every row, flag and all, before the sheet shows.
            // It opens a few rows above the current track, so that one is built and gets the focus.
            val list = rememberLazyListState(initialFirstVisibleItemIndex = (selected - 3).coerceAtLeast(0))
            val scope = rememberCoroutineScope()
            LazyColumn(
                Modifier.weight(1f, fill = false),
                state = list,
                // The focused option grows by 2 %; the vertical padding keeps it from being clipped by the list.
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(options) { index, row ->
                    TrackOption(
                        row = row,
                        selected = index == selected,
                        onClick = { onPick(index) },
                        modifier = if (index == selected) Modifier.focusRequester(focus) else Modifier,
                    )
                }
            }
            if (footer != null) {
                Column {
                    // Divider and heading are plain, non-focusable decoration.
                    Box(Modifier.fillMaxWidth().height(1.dp).background(GlacierColors.GlassBorder))
                    if (footerTitle != null) {
                        SectionLabel(footerTitle, Modifier.padding(top = 14.dp, bottom = 10.dp))
                    }
                    // Up from the footer returns to the selected track, scrolled into view when it is far away.
                    Box(
                        Modifier.onPreviewKeyEvent { event ->
                            if (event.key != Key.DirectionUp) return@onPreviewKeyEvent false
                            if (event.type == KeyEventType.KeyDown) {
                                scope.launch {
                                    list.scrollToItem(selected)
                                    withFrameNanos { }
                                    ignoreErrors { focus.requestFocus() }
                                }
                            }
                            true
                        },
                    ) { footer() }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        // The list builds its rows while measuring, after this effect starts.
        withFrameNanos { }
        ignoreErrors { if (focusFooter && footerFocus != null) footerFocus.requestFocus() else focus.requestFocus() }
    }
}

@Composable
private fun TrackOption(
    row: TrackRow,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val accent = LocalAccent.current.main
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(GlacierShapes.RadiusMd)
    val scale by animateFloatAsState(if (focused) 1.02f else 1f, label = "option")
    val foreground = when {
        focused -> GlacierColors.Void
        selected -> accent
        else -> GlacierColors.Ice
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .scale(scale)
            .clip(shape)
            .background(if (focused) accent else GlacierColors.GlassFill)
            .border(2.dp, if (focused) accent else GlacierColors.GlassBorder, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (row.flag != null) LanguageFlag(row.flag, width = 27, height = 18)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.label, style = GlacierText.body(19), color = foreground)
            row.facts?.let {
                Text(
                    it,
                    style = GlacierText.body(15),
                    color = if (focused) GlacierColors.Void.copy(alpha = 0.7f) else GlacierColors.Mist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        row.marks.forEach { TrackBadge(it, focused) }
        // The check keeps its place on every row, so the badges line up whether a row is selected or not.
        Box(Modifier.size(22.dp)) {
            if (selected) {
                Icon(
                    GlacierIcons.Check,
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** A mark of a track ("Erzwungen", "Kommentar") at the end of its row. */
@Composable
private fun TrackBadge(text: String, focused: Boolean) {
    Box(
        Modifier
            .height(30.dp)
            .clip(PillShape)
            .background(if (focused) GlacierColors.Void.copy(alpha = 0.12f) else GlacierColors.GlassFill2)
            .border(1.dp, if (focused) GlacierColors.Void.copy(alpha = 0.3f) else GlacierColors.GlassBorder, PillShape)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = GlacierText.body(15, FontWeight.SemiBold),
            color = if (focused) GlacierColors.Void else GlacierColors.Mist,
            maxLines = 1,
        )
    }
}
