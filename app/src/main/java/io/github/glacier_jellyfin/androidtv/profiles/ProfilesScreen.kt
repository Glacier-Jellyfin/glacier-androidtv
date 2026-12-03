package io.github.glacier_jellyfin.androidtv.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.github.glacier_jellyfin.androidtv.BuildConfig
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.designsystem.Accent
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierClickable
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierMark
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierShapes
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.ModalSheet
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillButton
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillShape
import io.github.glacier_jellyfin.androidtv.core.designsystem.PinDots
import io.github.glacier_jellyfin.androidtv.core.designsystem.blockKeysWhile
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.parental.PinEntry
import io.github.glacier_jellyfin.androidtv.ui.CollectEvents
import io.github.glacier_jellyfin.androidtv.ui.TvPlatform
import io.github.glacier_jellyfin.androidtv.ui.UiEvent

@Composable
fun ProfilesScreen(onNavigate: (UiEvent.Navigate) -> Unit, viewModel: ProfilesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val platform = remember { TvPlatform.of(context) }
    CollectEvents(viewModel.events, onNavigate)

    val firstFocus = remember { FocusRequester() }
    val ready = !state.loading && !state.starting
    LaunchedEffect(ready) {
        if (ready) ignoreErrors { firstFocus.requestFocus() }
    }

    // Until the profiles are there (or the start profile opens) the tiles must not react: the
    // blocker holds focus meanwhile and hands it to the first tile once ready.
    Box(Modifier.fillMaxSize().blockKeysWhile(!ready, takeFocus = true)) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(64.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                GlacierMark(size = 62)
                Text(
                    stringResource(R.string.app_name).uppercase(),
                    style = GlacierText.body(26, FontWeight.Bold).copy(letterSpacing = 0.34.em),
                    color = GlacierColors.Ice,
                )
                Text(stringResource(platform.label), style = GlacierText.body(19), color = GlacierColors.Mist)
            }
            // While the start profile opens only the brand shows, so the profiles do not flash up.
            if (!state.starting) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(36.dp),
                ) {
                    Text(
                        stringResource(R.string.profiles_title),
                        style = GlacierText.display(38),
                        color = GlacierColors.Ice,
                    )
                    val focusIndex = state.profiles.indexOfFirst {
                        it.profile.userId == state.focusUserId
                    }.coerceAtLeast(0)
                    Row(horizontalArrangement = Arrangement.spacedBy(52.dp)) {
                        state.profiles.forEachIndexed { index, card ->
                            ProfileTile(
                                card = card,
                                onClick = { viewModel.select(card.profile) },
                                focusRequester = firstFocus.takeIf { index == focusIndex },
                            )
                        }
                    }
                    PillButton(
                        text = stringResource(R.string.profiles_other_user),
                        onClick = viewModel::otherUser,
                        icon = GlacierIcons.Plus,
                        height = 56,
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .then(if (state.profiles.isEmpty()) Modifier.focusRequester(firstFocus) else Modifier),
                    )
                }
            }
        }

        // Provisional: the design will get its own way to switch servers.
        state.server?.takeUnless { state.starting }?.let { server ->
            GlacierClickable(
                onClick = viewModel::changeServer,
                shape = PillShape,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 46.dp),
                contentAlignment = Alignment.Center,
            ) { focused ->
                Text(
                    stringResource(
                        R.string.profiles_server_line,
                        server.address,
                        server.version.orEmpty(),
                        BuildConfig.VERSION_NAME,
                    ),
                    style = GlacierText.body(17),
                    color = if (focused) LocalAccent.current.main else GlacierColors.Mist,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }

    state.pinFor?.let { profile ->
        ModalSheet(onDismiss = viewModel::dismissPin) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.pin_title, profile.name),
                    style = GlacierText.display(28),
                    color = GlacierColors.Ice,
                )
                Text(
                    stringResource(if (state.pinWrong) R.string.pin_wrong else R.string.pin_hint),
                    style = GlacierText.body(17),
                    color = if (state.pinWrong) LocalAccent.current.main else GlacierColors.Mist,
                )
            }
            PinDots(filled = state.pin.length)
            val padFocus = remember { FocusRequester() }
            PinEntry(state.pin.length, viewModel::pinKey, padFocus)
            LaunchedEffect(Unit) { ignoreErrors { padFocus.requestFocus() } }
        }
    }
}

@Composable
private fun ProfileTile(
    card: ProfileCard,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    val shape = RoundedCornerShape(GlacierShapes.RadiusLg)
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.width(200.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        val profileAccent = Accent.valueOf(card.accent.name)
        // Only the avatar is the focus target; the name below follows its focus.
        // Focus ring and name show the profile's own accent, like its surface.
        CompositionLocalProvider(LocalAccent provides profileAccent) {
            GlacierClickable(
                onClick = onClick,
                shape = shape,
                modifier = Modifier
                    .onFocusChanged { focused = it.hasFocus }
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            ) {
                Box(
                    Modifier
                        .size(168.dp)
                        .clip(shape)
                        // No photo: the surface comes from the profile's own accent, not from an image.
                        .background(Brush.linearGradient(listOf(profileAccent.deep, GlacierColors.Void))),
                    contentAlignment = Alignment.Center,
                ) {
                    // The initial stands in until the profile picture has loaded, or when there is none.
                    var imageLoaded by remember(card.imageUrl) { mutableStateOf(false) }
                    if (!imageLoaded) {
                        Text(
                            card.profile.name.take(1).uppercase(),
                            style = GlacierText.display(64)
                                .copy(shadow = Shadow(Color.Black.copy(alpha = 0.5f), blurRadius = 18f)),
                            color = GlacierColors.Ice,
                        )
                    }
                    if (card.imageUrl != null) {
                        AsyncImage(
                            model = card.imageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            onSuccess = { imageLoaded = true },
                            modifier = Modifier.size(168.dp),
                        )
                    }
                    if (card.profile.pinLocked) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(36.dp)
                                .clip(PillShape)
                                .background(GlacierColors.GlassFill2)
                                .border(1.dp, GlacierColors.GlassBorder2, PillShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                GlacierIcons.Lock,
                                contentDescription = null,
                                tint = GlacierColors.Ice,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
        Text(
            card.profile.name,
            style = GlacierText.body(21, FontWeight.SemiBold),
            color = if (focused) profileAccent.main else GlacierColors.Ice,
            maxLines = 1,
        )
    }
}
