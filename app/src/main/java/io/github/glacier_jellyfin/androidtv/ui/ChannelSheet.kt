package io.github.glacier_jellyfin.androidtv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.LiveChannel
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.OptionRow
import io.github.glacier_jellyfin.androidtv.core.designsystem.OptionsPanel
import io.github.glacier_jellyfin.androidtv.core.designsystem.OptionsPanelScope

/** A channel's or station's sheet on its own, for the radio player: play it, mark it, move it. */
@Composable
fun ChannelSheet(
    channel: LiveChannel,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onMove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val first = remember(channel.id) { FocusRequester() }
    OptionsPanel(
        title = listOfNotNull(channel.number, channel.name).joinToString("  "),
        subtitle = channel.now?.title,
        onDismiss = onDismiss,
        first = first,
    ) {
        ChannelChoices(channel, first, onPlay, onFavorite, onMove)
    }
}

/** A channel's choices: watch or listen, the heart, and moving it between TV and radio. */
@Composable
internal fun OptionsPanelScope.ChannelChoices(
    channel: LiveChannel,
    first: FocusRequester,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onMove: () -> Unit,
) {
    if (channel.radio) {
        OptionRow(
            stringResource(R.string.radio_listen),
            stringResource(R.string.radio_listen_desc),
            onPlay,
            Modifier.focusRequester(first),
            GlacierIcons.Play,
        )
    } else {
        OptionRow(
            stringResource(R.string.livetv_watch),
            stringResource(R.string.livetv_watch_channel_desc),
            onPlay,
            Modifier.focusRequester(first),
            GlacierIcons.Play,
        )
    }
    FavoriteRow(channel.favorite, onFavorite)
    if (channel.radio) {
        OptionRow(
            stringResource(R.string.livetv_move_tv),
            stringResource(R.string.livetv_move_tv_desc),
            onMove,
            icon = GlacierIcons.Film,
        )
    } else {
        OptionRow(
            stringResource(R.string.livetv_move_radio),
            stringResource(R.string.livetv_move_radio_desc),
            onMove,
            icon = GlacierIcons.Speaker,
        )
    }
}

@Composable
internal fun OptionsPanelScope.FavoriteRow(favorite: Boolean, onClick: () -> Unit) {
    OptionRow(
        stringResource(if (favorite) R.string.livetv_favorite_remove else R.string.livetv_favorite_add),
        stringResource(if (favorite) R.string.livetv_favorite_remove_desc else R.string.livetv_favorite_add_desc),
        onClick,
        icon = if (favorite) GlacierIcons.HeartFilled else GlacierIcons.Heart,
    )
}
