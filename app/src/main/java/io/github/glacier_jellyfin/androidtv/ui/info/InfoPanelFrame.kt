package io.github.glacier_jellyfin.androidtv.ui.info

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierShapes
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierTabs
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillShape
import io.github.glacier_jellyfin.androidtv.core.designsystem.horizontalStep
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.ui.osd.OsdSecondary

/** Good news on the sheet: hardware decoding, direct play, a track passed on as it is. */
internal val InfoOk = Color(0xFF8FD6B0)

/** Something is converted or does not fit: a transcode, a frame rate the TV does not show evenly. */
internal val InfoWarn = Color(0xFFE9BE74)

internal enum class Tone { Ok, Warn, Plain }

/**
 * The info panel's frame, also the music player's: a dimmed screen, a card with
 * [tabs] on top and the chosen tab's [content]. Left/Right switch tabs, OK or Back closes. With a single tab the
 * tab row is left out and Left/Right do nothing.
 *
 * The card sits on the bottom of the screen area (where it sat when centred) with a standard height. A tab for which
 * [growsWithContent] is true wraps its content instead: it keeps the standard height as a minimum and grows upward
 * (the bottom edge stays) when its content needs more. The other tabs keep the standard height.
 */
@Composable
internal fun InfoPanelFrame(
    tabs: List<String>,
    onDismiss: () -> Unit,
    growsWithContent: (tab: Int) -> Boolean = { false },
    content: @Composable (tab: Int) -> Unit,
) {
    val direction = LocalLayoutDirection.current
    BackHandler(onBack = onDismiss)
    val focus = remember { FocusRequester() }
    var tab by remember { mutableIntStateOf(0) }
    val shape = RoundedCornerShape(GlacierShapes.RadiusLg)
    // Focus stays in the panel: Up/Down must not reach the OSD behind it, and with nowhere to go the first
    // Back reaches the BackHandler instead of being spent on moving focus out.
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xA805090F))
            .focusProperties { onExit = { cancelFocusChange() } }
            .focusGroup()
            .padding(top = 60.dp, bottom = 150.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val grows = growsWithContent(tab)
        Column(
            Modifier
                .width(1440.dp)
                .then(if (grows) Modifier.heightIn(min = 780.dp) else Modifier.height(780.dp))
                .clip(shape)
                .background(GlacierColors.Deep)
                .border(1.dp, GlacierColors.GlassBorder2, shape)
                .focusRequester(focus)
                .onKeyEvent { event ->
                    when (event.key) {
                        Key.DirectionCenter, Key.Enter -> {
                            if (event.type == KeyEventType.KeyUp) onDismiss()
                            true
                        }

                        Key.DirectionLeft, Key.DirectionRight -> {
                            if (event.type == KeyEventType.KeyDown) {
                                tab = (tab + (direction.horizontalStep(event.key) ?: 0)).coerceIn(0, tabs.lastIndex)
                            }
                            true
                        }

                        else -> false
                    }
                }
                .focusable()
                .padding(horizontal = 48.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.spacedBy(30.dp),
        ) {
            if (tabs.size > 1) GlacierTabs(labels = tabs, selected = tab, modifier = Modifier.fillMaxWidth())
            Box(Modifier.fillMaxWidth().then(if (grows) Modifier else Modifier.weight(1f))) { content(tab) }
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        ignoreErrors { focus.requestFocus() }
    }
}

// Building blocks

@Composable
internal fun InfoSurface(
    modifier: Modifier,
    padding: Int = 24,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(GlacierShapes.RadiusMd)
    Box(
        modifier
            .clip(shape)
            .background(GlacierColors.GlassFill)
            .border(1.dp, GlacierColors.GlassBorder, shape)
            .padding(horizontal = (padding + 4).dp, vertical = padding.dp),
    ) { content() }
}

/** A tile of the technical tab: label and status on top, a big headline, details, then fact rows. */
@Composable
internal fun InfoCard(
    label: String,
    status: Pair<String, Tone>?,
    headline: String?,
    details: String?,
    modifier: Modifier,
    rows: @Composable ColumnScope.() -> Unit = {},
) {
    InfoSurface(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(label, Modifier.weight(1f))
                status?.let { (text, tone) -> StatusPill(text, tone) }
            }
            Text(
                headline ?: "–",
                style = GlacierText.body(28, FontWeight.Bold),
                color = GlacierColors.Ice,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            details?.let {
                Text(
                    it,
                    style = GlacierText.body(18),
                    color = OsdSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = rows)
        }
    }
}

@Composable
internal fun FactRow(
    label: String,
    value: String,
    labelWidth: Int = 150,
    mono: Boolean = false,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = GlacierText.body(17),
            color = GlacierColors.Mist,
            maxLines = 1,
            modifier = Modifier.width(labelWidth.dp),
        )
        Text(
            value,
            style = if (mono) GlacierText.mono(16) else GlacierText.body(17, FontWeight.Medium),
            color = if (mono) OsdSecondary else GlacierColors.Ice,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = GlacierText.label(14, 0.08),
        color = GlacierColors.Mist,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}

@Composable
internal fun StatusPill(
    text: String,
    tone: Tone,
    modifier: Modifier = Modifier,
    large: Boolean = false,
) {
    val color = tone.color()
    Row(
        modifier
            .clip(PillShape)
            .background(if (tone == Tone.Plain) GlacierColors.GlassFill2 else color.copy(alpha = 0.13f))
            .padding(horizontal = if (large) 18.dp else 14.dp, vertical = if (large) 8.dp else 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tone != Tone.Plain) Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(
            text,
            style = GlacierText.body(if (large) 20 else 16, FontWeight.SemiBold),
            color = color,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
internal fun Tone.color(): Color = when (this) {
    Tone.Ok -> InfoOk
    Tone.Warn -> InfoWarn
    Tone.Plain -> OsdSecondary
}

@Composable
internal fun InfoBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    thickness: Int = 6,
) {
    Box(modifier.fillMaxWidth().height(thickness.dp).clip(PillShape).background(GlacierColors.GlassFill2)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(PillShape).background(color))
    }
}

/**
 * [InfoBar] for a pending hand over: the playing stream's buffer up to the point where the next stream takes over, a thin
 * divider at the point, then what the next stream has loaded in [nextColor].
 */
@Composable
internal fun SplitInfoBar(
    split: BufferSplit,
    color: Color,
    nextColor: Color,
    modifier: Modifier = Modifier,
    thickness: Int = 6,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(thickness.dp)
            .clip(PillShape)
            .background(GlacierColors.GlassFill2)
            .drawBehind {
                val width = size.width
                drawRect(color, size = Size(width * split.playing, size.height))
                drawRect(
                    nextColor,
                    topLeft = Offset(width * split.point, 0f),
                    size = Size(width * (split.nextEnd - split.point), size.height),
                )
                val divider = 2.dp.toPx()
                drawRect(
                    GlacierColors.Ice,
                    topLeft = Offset((width * split.point - divider / 2).coerceAtLeast(0f), 0f),
                    size = Size(divider, size.height),
                )
            },
    )
}
