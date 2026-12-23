package io.github.glacier_jellyfin.androidtv.player

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.ModalSheet
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillButton
import io.github.glacier_jellyfin.androidtv.core.designsystem.ignoreHeldOk
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors

/**
 * "Are you still watching?" between two episodes, naming [next]. "Continue watching" has the focus first.
 * A key held while the episode ended is ignored until it is pressed anew.
 */
@Composable
internal fun StillWatchingDialog(
    next: MediaItem,
    onContinue: () -> Unit,
    onStop: () -> Unit,
) {
    val first = remember { FocusRequester() }
    val season = next.seasonNumber
    val episode = next.episodeNumber
    val number = if (season != null && episode != null) {
        stringResource(R.string.up_next_episode, season, episode)
    } else {
        null
    }
    val name = listOfNotNull(number, next.title).joinToString(" · ")
    ModalSheet(onDismiss = onStop, width = 680) {
        Column(
            Modifier
                .ignoreHeldOk()
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.still_watching_title),
                    style = GlacierText.display(30),
                    color = GlacierColors.Ice,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.still_watching_body, name),
                    style = GlacierText.body(17),
                    color = GlacierColors.Mist,
                    textAlign = TextAlign.Center,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                PillButton(
                    stringResource(R.string.still_watching_continue),
                    onClick = onContinue,
                    primary = true,
                    modifier = Modifier.focusRequester(first),
                )
                PillButton(stringResource(R.string.still_watching_stop), onClick = onStop)
            }
        }
    }
    LaunchedEffect(first) {
        withFrameNanos { }
        ignoreErrors { first.requestFocus() }
    }
}
