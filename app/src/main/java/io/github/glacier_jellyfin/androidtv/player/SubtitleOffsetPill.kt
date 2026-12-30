package io.github.glacier_jellyfin.androidtv.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierShapes
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LeftToRight
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillShape
import io.github.glacier_jellyfin.androidtv.core.designsystem.isolate

/**
 * "0.4 s later", "0.4 s earlier" or "In sync", with the language's decimal separator; from a minute on the number is
 * in minutes and seconds ("1:05.0"), see [formatOffsetSeconds]. Only the number is
 * isolated, so the phrase keeps the direction of its own text and the number does not get reordered in RTL.
 */
@Composable
internal fun subtitleOffsetText(offsetMs: Long): String {
    if (offsetMs == 0L) return stringResource(R.string.subtitle_offset_in_sync)
    val seconds = formatOffsetSeconds(offsetMs, LocalConfiguration.current.locales[0])
    return stringResource(
        if (offsetMs > 0) R.string.subtitle_offset_later else R.string.subtitle_offset_earlier,
        LocalLayoutDirection.current.isolate(seconds),
    )
}

/**
 * The slim timing control at the top center: arrows and the value. It takes no focus. The keys come
 * from the player screen, which reads Left as later and Right as earlier in every language.
 */
@Composable
internal fun SubtitleOffsetPill(offsetMs: Long, modifier: Modifier = Modifier) {
    // Read before the row turns left to right: the number must still be isolated for the real direction.
    val value = subtitleOffsetText(offsetMs)
    val description = stringResource(R.string.subtitle_offset_pill)
    Box(
        modifier
            .fillMaxWidth(PILL_WIDTH)
            .heightIn(min = 44.dp)
            .clip(PillShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .border(1.dp, GlacierColors.Ice.copy(alpha = 0.12f), PillShape)
            .semantics {
                contentDescription = description
                stateDescription = value
            }
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        // The arrows show the keys, so they keep their sides in every language.
        LeftToRight {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    GlacierIcons.ChevronLeft,
                    contentDescription = null,
                    tint = GlacierColors.Ice.copy(alpha = 0.45f),
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    value,
                    style = GlacierText.body(20),
                    color = GlacierColors.Ice.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    GlacierIcons.ChevronRight,
                    contentDescription = null,
                    tint = GlacierColors.Ice.copy(alpha = 0.45f),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

private const val PILL_WIDTH = 0.35f

/**
 * The fixed "Timing" row below the subtitle list, a plain button like a track option: timer icon, label and
 * the current value at the end. OK opens the pill at the top, where Left and Right change the timing. With
 * burned-in subtitles it is dimmed, takes no focus and explains why.
 */
@Composable
internal fun SubtitleOffsetRow(
    offsetMs: Long,
    burnedIn: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    val accent = LocalAccent.current.main
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(GlacierShapes.RadiusMd)
    val scale by animateFloatAsState(if (focused) 1.02f else 1f, label = "offsetRow")
    val title = stringResource(R.string.subtitle_offset_row)
    val value = if (burnedIn) "" else subtitleOffsetText(offsetMs)
    val textColor = if (focused) GlacierColors.Void else GlacierColors.Ice
    val valueColor = if (focused) GlacierColors.Void.copy(alpha = 0.7f) else GlacierColors.Mist
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .scale(scale)
            .alpha(if (burnedIn) 0.5f else 1f)
            .clip(shape)
            .background(if (focused) accent else GlacierColors.GlassFill)
            .border(2.dp, if (focused) accent else GlacierColors.GlassBorder, shape)
            .then(
                if (burnedIn) {
                    Modifier
                        .focusProperties { canFocus = false }
                } else {
                    Modifier
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                        .semantics {
                            contentDescription = title
                            stateDescription = value
                        }
                        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                },
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(GlacierIcons.Timer, contentDescription = null, tint = textColor, modifier = Modifier.size(24.dp))
        if (burnedIn) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = GlacierText.body(19), color = textColor)
                Text(
                    stringResource(R.string.subtitle_offset_burned_in),
                    style = GlacierText.body(15),
                    color = GlacierColors.Mist,
                )
            }
        } else {
            Text(title, style = GlacierText.body(19), color = textColor, modifier = Modifier.weight(1f))
            Text(
                value,
                style = GlacierText.body(19),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
