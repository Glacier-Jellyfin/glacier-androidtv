@file:Suppress("MatchingDeclarationName") // the tile, its model is only what it takes

package io.github.glacier_jellyfin.androidtv.seerr

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierShapes
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.focusScale
import io.github.glacier_jellyfin.androidtv.requests.TileStatus
import io.github.glacier_jellyfin.androidtv.ui.ImagePageGround

/** What a tile shows. */
internal data class RequestTileModel(
    val title: String,
    val status: String,
    val icon: ImageVector,
    /** The icon steps back, for what will not arrive. */
    val muted: Boolean = false,
    /** The small line; empty keeps its room, so that the tiles of a row are equally high. */
    val note: String = "",
    /** Null for a tile that cannot be picked. */
    val selected: Boolean? = null,
    /** Set on the switch for all seasons: a narrow tile with only its box under the title. */
    val toggle: ToggleableState? = null,
)

/** A tile of the title page. Without [onClick] it takes no focus. */
@Composable
internal fun RequestTile(
    model: RequestTileModel,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val accent = LocalAccent.current.main
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(GlacierShapes.RadiusMd)
    // The switch with all seasons picked looks like a picked one.
    val selected = model.selected == true || model.toggle == ToggleableState.On
    val textColor = if (focused) GlacierColors.Void else GlacierColors.Ice
    Column(
        modifier
            .focusScale(focused)
            .widthIn(min = if (model.toggle == null) 230.dp else Dp.Unspecified, max = 340.dp)
            // Keeps the text readable over bright parts of the backdrop; unseen on the page's ground.
            .then(if (focused) Modifier else Modifier.background(ImagePageGround.copy(alpha = 0.72f), shape))
            // A season left open steps back behind the ones that are spoken for.
            .background(
                when {
                    focused -> accent
                    selected -> accent.copy(alpha = 0.18f)
                    model.selected == false -> GlacierColors.GlassFill.copy(alpha = GlacierColors.GlassFill.alpha / 2)
                    else -> GlacierColors.GlassFill
                },
                shape,
            )
            .border(
                if (focused || selected) 2.dp else 1.dp,
                when {
                    focused -> accent
                    selected -> accent.copy(alpha = 0.45f)
                    else -> GlacierColors.GlassBorder
                },
                shape,
            )
            .then(
                when {
                    onClick == null -> Modifier

                    model.toggle != null -> Modifier.triStateToggleable(
                        state = model.toggle,
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick,
                    )

                    else -> Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                },
            )
            .then(model.selected?.let { Modifier.semantics { this.selected = it } } ?: Modifier)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Fixed line heights: an empty small line is then as high as a filled one, in every script.
        Text(model.title, style = GlacierText.body(20, FontWeight.SemiBold).copy(lineHeight = 26.sp), color = textColor)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                model.icon,
                contentDescription = null,
                tint = when {
                    focused -> GlacierColors.Void
                    model.muted -> GlacierColors.Mist
                    else -> accent
                },
                modifier = Modifier.size(20.dp),
            )
            Text(model.status, style = GlacierText.body(17).copy(lineHeight = 23.sp), color = textColor)
        }
        Text(
            model.note,
            style = GlacierText.body(15).copy(lineHeight = 20.sp),
            color = if (focused) GlacierColors.Void else GlacierColors.Mist,
        )
    }
}

/** The switch over all open seasons. */
@Composable
internal fun allSeasonsTileModel(state: ToggleableState): RequestTileModel = RequestTileModel(
    title = stringResource(R.string.requests_season_all),
    status = "",
    icon = when (state) {
        ToggleableState.On -> GlacierIcons.SquareCheck
        ToggleableState.Off -> GlacierIcons.Square
        ToggleableState.Indeterminate -> GlacierIcons.SquareMinus
    },
    toggle = state,
)

/** The model of a tile that stands at [status]. */
@Composable
internal fun requestTileModel(
    title: String,
    status: TileStatus,
    note: String = "",
): RequestTileModel = RequestTileModel(
    title = title,
    status = stringResource(statusText(status)),
    icon = statusIcon(status),
    muted = status == TileStatus.Failed || status == TileStatus.Declined,
    note = note,
    selected = when (status) {
        TileStatus.Selected -> true
        TileStatus.Unselected -> false
        else -> null
    },
)

@StringRes
private fun statusText(status: TileStatus): Int = when (status) {
    TileStatus.Unselected -> R.string.requests_season_unselected
    TileStatus.Selected -> R.string.requests_season_selected
    TileStatus.Waiting -> R.string.requests_state_pending
    TileStatus.Approved -> R.string.requests_state_approved
    TileStatus.Available -> R.string.seerr_status_available
    TileStatus.Failed -> R.string.requests_failed
    TileStatus.Declined -> R.string.requests_state_declined
    TileStatus.Requested -> R.string.seerr_status_pending
    TileStatus.Processing -> R.string.seerr_status_processing
    TileStatus.PartlyAvailable -> R.string.seerr_status_partial
    TileStatus.Blocked -> R.string.seerr_status_blocked
}

private fun statusIcon(status: TileStatus): ImageVector = when (status) {
    TileStatus.Unselected -> GlacierIcons.Square

    TileStatus.Selected -> GlacierIcons.SquareCheck

    TileStatus.Waiting, TileStatus.Requested -> GlacierIcons.Clock

    TileStatus.Approved,
    TileStatus.Available,
    TileStatus.Processing,
    TileStatus.PartlyAvailable,
    -> GlacierIcons.CircleCheck

    TileStatus.Failed -> GlacierIcons.Alert

    TileStatus.Declined -> GlacierIcons.Close

    TileStatus.Blocked -> GlacierIcons.Lock
}
