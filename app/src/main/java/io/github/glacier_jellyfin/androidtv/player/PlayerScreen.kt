package io.github.glacier_jellyfin.androidtv.player

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.OverlayCard
import io.github.glacier_jellyfin.androidtv.core.designsystem.SpinningDiamond
import io.github.glacier_jellyfin.androidtv.core.designsystem.blockKeysWhile
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.ui.Artwork
import io.github.glacier_jellyfin.androidtv.ui.CollectEvents
import io.github.glacier_jellyfin.androidtv.ui.tracks.TrackKind
import kotlinx.coroutines.delay

/** OSD hides after this long without input while playing (agreed: 3 s). */
private const val OSD_TIMEOUT_MS = 3_000L

/** Scrubbing on the timeline only moves the preview; the jump happens after this pause (design: 1.2 s). */
private const val SCRUB_COMMIT_MS = 1_200L

/** How long the skip button takes to fade away over the bare picture. */
private const val SKIP_FADE_MS = 1_000

/** Room around the skip button inside its fading layer: the focus scale-up and ring at the sides, the drop shadow below. */
private val SKIP_LAYER_SIDE = 40.dp

private val SKIP_LAYER_BOTTOM = 64.dp

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(onBack: () -> Unit, viewModel: PlayerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) { viewModel.finished.collect { onBack() } }
    CollectEvents(viewModel.events, onNavigate = {})
    BackHandler { viewModel.stop() }
    // Registered after the one above, so it wins: Back closes the timing pill, shows the subtitle panel again and keeps playing.
    BackHandler(enabled = state.subtitleOffsetOpen) { viewModel.closeSubtitleOffset(backToPanel = true) }
    // Leaving the app (Home button) pauses; nobody is watching.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.pause() }
    MatchFrameRate(state.file?.video?.frameRate?.takeIf { it > 0 }, state.matchFrameRate)
    val view = LocalView.current
    // Only while playback is meant to run: a paused or failed screen lets the TV start its screensaver (OLED burn-in).
    val keepOn = state.playWhenReady && !state.failed && !state.stillWatching
    DisposableEffect(view, keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }

    val rootFocus = remember { FocusRequester() }
    val seekFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val buttonFocus = remember { OsdButton.entries.associateWith { FocusRequester() } }
    val skipFocus = remember { FocusRequester() }
    val upNextFocus = remember { FocusRequester() }
    val asking = state.stillWatching
    // The "Are you still watching?" prompt counts as an overlay: it has the keys, and there is no OSD or prompt.
    val overlayOpen = state.trackPanel != null || state.chaptersOpen || state.infoOpen || asking
    val offsetOpen = state.subtitleOffsetOpen

    /** The press that opened the pill (the OK on the panel row) must not close it with its release. */
    var offsetOkDownTime by remember { mutableStateOf<Long?>(null) }
    // Back's release only counts when its press came here too, not to an overlay that closed on it.
    var backDown by remember { mutableStateOf(false) }
    val upNext = progress.upNext?.let { countdown -> state.next?.let { it to countdown } }

    /** Faded away over the bare picture; Up or the OSD brings it back. */
    var skipHidden by remember { mutableStateOf(false) }
    val skip = progress.skip?.takeUnless { skipHidden }

    /** Shrunk to its countdown over the bare picture; Up or the OSD brings the card back. */
    var upNextCollapsed by remember { mutableStateOf(false) }
    var upNextWake by remember { mutableIntStateOf(0) }
    val promptsAllowed = !overlayOpen && !state.loading && !state.failed

    /** Skip button or "Up next" card on screen; with the OSD hidden, it holds the focus. The shrunk card does not. */
    val prompt = when {
        !promptsAllowed -> null
        upNext != null -> upNextFocus.takeUnless { upNextCollapsed }
        skip != null -> skipFocus
        else -> null
    }
    var promptFocused by remember { mutableStateOf(false) }
    // Set while the failure card shows, until the player has taken the focus back from it.
    var backFromFailure by remember { mutableStateOf(false) }
    var playFocused by remember { mutableStateOf(false) }
    val currentPrompt by rememberUpdatedState(prompt)
    var osdVisible by remember { mutableStateOf(true) }

    /** Which control gets focus when the OSD appears. */
    var osdTarget by remember { mutableStateOf(playFocus) }
    var interaction by remember { mutableIntStateOf(0) }
    var scrubMs by remember { mutableStateOf<Long?>(null) }

    /** The title [scrubMs] began in; a scrub of a title that has been left is dropped, never committed. */
    var scrubTitle by remember { mutableIntStateOf(state.titleSerial) }
    val currentTitle by rememberUpdatedState(state.titleSerial)
    val skipAlpha = remember { Animatable(1f) }
    var skipWake by remember { mutableIntStateOf(0) }

    fun showOsd(target: FocusRequester) {
        osdTarget = target
        osdVisible = true
        interaction++
    }

    /** Pausing focuses the timeline, ready to scrub; OK there plays on. */
    fun togglePlay() {
        val pausing = state.playWhenReady
        viewModel.togglePlay()
        if (!pausing) return showOsd(playFocus)
        // Already showing, the OSD's focus effect does not run again.
        if (osdVisible) ignoreErrors { seekFocus.requestFocus() }
        showOsd(seekFocus)
    }

    fun scrub(deltaMs: Long) {
        val duration = progress.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE
        val pending = scrubMs?.takeIf { scrubBelongsTo(scrubTitle, state.titleSerial) }
        scrubTitle = state.titleSerial
        scrubMs = ((pending ?: progress.positionMs) + deltaMs).coerceIn(0, duration)
        interaction++
    }

    var offsetBackDown by remember { mutableStateOf(false) }

    /**
     * Keys while the timing pill is open. Left is later and Right earlier in every language. Left pulls the
     * subtitles back, Right pushes them forward. OK closes it on release, Back too and then reopens the
     * subtitle panel. Play and pause keep working, all else is eaten.
     */
    fun offsetKey(event: KeyEvent): Boolean {
        val native = event.nativeKeyEvent
        val down = event.type == KeyEventType.KeyDown
        when (event.key) {
            Key.DirectionLeft, Key.DirectionRight -> if (down) {
                val direction = if (event.key == Key.DirectionLeft) 1 else -1
                viewModel.stepSubtitleOffset(direction, native.repeatCount > 0, native.eventTime)
            }

            // Only a press that began while the pill was open counts, not the OK that opened it.
            Key.DirectionCenter, Key.Enter -> if (down) {
                offsetOkDownTime = native.downTime
            } else if (event.type == KeyEventType.KeyUp && offsetOkDownTime == native.downTime) {
                offsetOkDownTime = null
                viewModel.closeSubtitleOffset()
            }

            // Newer Android also sends Back to the BackHandler, which closes the pill too. Never stop from here.
            Key.Back -> if (down) {
                offsetBackDown = true
            } else if (event.type == KeyEventType.KeyUp && offsetBackDown) {
                offsetBackDown = false
                viewModel.closeSubtitleOffset(backToPanel = true)
            }

            Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> if (down) viewModel.togglePlay()
        }
        return true
    }

    LaunchedEffect(scrubMs) {
        val target = scrubMs ?: return@LaunchedEffect
        delay(SCRUB_COMMIT_MS)
        if (scrubBelongsTo(scrubTitle, currentTitle)) viewModel.seekTo(target)
        scrubMs = null
    }
    // A new title drops the scrub still waiting for its commit.
    LaunchedEffect(state.titleSerial) { scrubMs = null }
    LaunchedEffect(osdVisible, interaction, state.playing, scrubMs, overlayOpen) {
        if (osdVisible && state.playing && scrubMs == null && !overlayOpen) {
            delay(OSD_TIMEOUT_MS)
            osdVisible = false
        }
    }
    // With the OSD hidden, the skip button fades away after the time set in Settings › Playback.
    // A new segment, the OSD or Up (skipWake) bring it back and start the wait again.
    LaunchedEffect(progress.skip, osdVisible, skipWake, state.skipHideMs) {
        skipHidden = false
        skipAlpha.animateTo(1f, tween(300))
        if (progress.skip == null || osdVisible || state.skipHideMs <= 0) return@LaunchedEffect
        delay(state.skipHideMs)
        skipAlpha.animateTo(0f, tween(SKIP_FADE_MS, easing = LinearEasing))
        skipHidden = true
    }
    // Likewise the "Up next" card shrinks to its countdown after its own time; the countdown keeps running.
    LaunchedEffect(upNext != null, osdVisible, upNextWake, state.upNextCollapseMs) {
        upNextCollapsed = false
        if (upNext == null || osdVisible || state.upNextCollapseMs <= 0) return@LaunchedEffect
        delay(state.upNextCollapseMs)
        upNextCollapsed = true
    }
    var lastOverlay by remember { mutableStateOf<OsdButton?>(null) }
    // Asking hides the OSD for good: after "Continue watching" the next title starts over the bare picture.
    LaunchedEffect(asking) {
        if (!asking) return@LaunchedEffect
        osdVisible = false
        lastOverlay = null
        scrubMs = null
    }
    // Closing an overlay returns focus to the button that opened it.
    LaunchedEffect(overlayOpen) {
        if (overlayOpen) return@LaunchedEffect
        if (!osdVisible && !offsetOpen) {
            // The panel came back from the timing pill with the OSD hidden: the root takes the keys again.
            withFrameNanos { }
            ignoreErrors { rootFocus.requestFocus() }
            return@LaunchedEffect
        }
        val button = lastOverlay ?: return@LaunchedEffect
        if (!osdVisible) return@LaunchedEffect
        withFrameNanos { }
        ignoreErrors { buttonFocus.getValue(button).requestFocus() }
        lastOverlay = null
    }
    // Showing the OSD focuses its target. Keyed here rather than inside the OSD: an OSD shown again while
    // still fading out keeps its composition, so an effect in there would not run and the root would keep focus.
    LaunchedEffect(osdVisible) {
        if (!osdVisible) return@LaunchedEffect
        withFrameNanos { }
        ignoreErrors { osdTarget.requestFocus() }
    }
    // The pill hides the OSD and takes the keys on the root. Closing it leaves the OSD hidden.
    LaunchedEffect(offsetOpen) {
        if (!offsetOpen) return@LaunchedEffect
        osdVisible = false
        lastOverlay = null
        offsetOkDownTime = null
        offsetBackDown = false
        withFrameNanos { }
        ignoreErrors { rootFocus.requestFocus() }
    }
    // Hidden, a prompt or the root takes the keys.
    LaunchedEffect(osdVisible, prompt, asking, state.failed) {
        // The failure card and "Are you still watching?" focus their own buttons.
        if (state.failed) backFromFailure = true
        if (asking || state.failed) {
            promptFocused = false
            return@LaunchedEffect
        }
        if (osdVisible) {
            // The card left with the focus.
            if (backFromFailure) {
                withFrameNanos { }
                ignoreErrors { osdTarget.requestFocus() }
                backFromFailure = false
            } else if (prompt == null && promptFocused) {
                // A prompt that went away while focused hands focus back to the OSD.
                promptFocused = false
                withFrameNanos { }
                ignoreErrors { playFocus.requestFocus() }
            }
            return@LaunchedEffect
        }
        if (prompt == null) promptFocused = false
        withFrameNanos { }
        ignoreErrors { (prompt ?: rootFocus).requestFocus() }
        backFromFailure = false
    }
    // A prompt that appears while the OSD rests on the play button takes the focus, e.g. an intro at the start
    // or a recap right after skipping the intro. Runs after the effects above, which may focus the play button first.
    LaunchedEffect(prompt, skip) {
        if (prompt == null || !osdVisible) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        if (playFocused) ignoreErrors { prompt.requestFocus() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            // Outermost, so keys that are blocked below or go to an overlay count too.
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) viewModel.onUserInput()
                false
            }
            // Loading shows over a live OSD: nothing behind the loader may react to the remote.
            .blockKeysWhile(state.loading && !state.failed)
            .onPreviewKeyEvent { event ->
                // Repeats of a press that began before this title was ready are not meant for it. Back still leaves.
                if (event.key != Key.Back && pressedBeforeTitle(event.nativeKeyEvent.downTime, state.titleStartedAt)) {
                    return@onPreviewKeyEvent true
                }
                // A failure can leave the pill open; the card has the keys then.
                if (offsetOpen && !state.failed) return@onPreviewKeyEvent offsetKey(event)
                // Back on the "Are you still watching?" prompt stops like anywhere else, see below.
                if (overlayOpen && !(asking && event.key == Key.Back)) return@onPreviewKeyEvent false
                // Compose turns an unhandled Back into "exit focus": with focus on an OSD control it would
                // first move focus to the root and only the second Back would stop. Stop on the first one.
                // Key up, like the system's back; newer Android also sends Back to the BackHandler.
                if (event.key == Key.Back) {
                    if (event.type == KeyEventType.KeyDown) {
                        backDown = true
                    } else if (event.type == KeyEventType.KeyUp && backDown) {
                        backDown = false
                        viewModel.stop()
                    }
                    return@onPreviewKeyEvent true
                }
                // The failure card has the focus; its keys must not reach the player.
                if (state.failed) return@onPreviewKeyEvent false
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                interaction++
                when (event.key) {
                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                        togglePlay()
                        true
                    }

                    Key.MediaRewind -> {
                        viewModel.seekBy(-state.seekBackMs)
                        true
                    }

                    Key.MediaFastForward -> {
                        viewModel.seekBy(state.seekForwardMs)
                        true
                    }

                    // With the OSD hidden, Left/Right scrub straight away by the seek steps, except between the card's buttons.
                    Key.DirectionLeft, Key.DirectionRight -> if (!osdVisible && !state.loading &&
                        prompt != upNextFocus
                    ) {
                        showOsd(seekFocus)
                        scrub(if (event.key == Key.DirectionLeft) -state.seekBackMs else state.seekForwardMs)
                        true
                    } else {
                        false
                    }

                    // OK presses a focused prompt; otherwise, with the OSD hidden, it pauses like a click on the picture.
                    Key.DirectionCenter, Key.Enter -> if (!osdVisible && prompt == null) {
                        togglePlay()
                        true
                    } else {
                        false
                    }

                    // Up first brings back a shrunk "Up next" card or a skip button that faded away; the OSD comes with the next press.
                    Key.DirectionUp, Key.DirectionDown -> if (!osdVisible) {
                        val up = event.key == Key.DirectionUp
                        when {
                            up && upNextCollapsed && upNext != null -> upNextWake++

                            up && skipHidden && progress.skip != null && prompt == null -> skipWake++

                            // Down from the "Up next" card or a skip button lands on the timeline right below it.
                            !up && prompt != null -> showOsd(seekFocus)

                            else -> showOsd(playFocus)
                        }
                        true
                    } else {
                        false
                    }

                    else -> false
                }
            }
            .focusable(),
    ) {
        state.playback?.let { playback ->
            val player = playback.player
            ContentFrame(player = player, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            val lift = when {
                offsetOpen -> SubtitleLift.None
                state.chaptersOpen -> SubtitleLift.Chapters
                osdVisible -> SubtitleLift.Osd
                else -> SubtitleLift.None
            }
            PlayerSubtitles(playback, lift, state.subtitleStyle, modifier = Modifier.fillMaxSize())
        }

        if (state.loading || state.failed || asking) {
            Artwork(state.details?.item?.backdropUrl, Modifier.fillMaxSize())
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.radialGradient(listOf(Color.Transparent, Color(0x99050910)), radius = 1400f)),
            )
        }

        // The chapter sheet takes the OSD's place at the bottom (design); it would show through otherwise.
        AnimatedVisibility(
            visible = osdVisible && !state.failed && !state.chaptersOpen && !offsetOpen && !asking,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            PlayerOsd(
                state = state,
                progress = progress,
                scrubMs = scrubMs,
                seekFocus = seekFocus,
                playFocus = playFocus,
                buttonFocus = buttonFocus,
                onPlayFocused = { playFocused = it },
                onOpen = { button ->
                    lastOverlay = button
                    when (button) {
                        OsdButton.Audio -> viewModel.openTracks(TrackKind.Audio)
                        OsdButton.Subtitles -> viewModel.openTracks(TrackKind.Subtitles)
                        OsdButton.Chapters -> viewModel.openChapters()
                        OsdButton.Info -> viewModel.openInfo()
                    }
                },
                onScrub = ::scrub,
                onCommitScrub = {
                    scrubMs?.takeIf { scrubBelongsTo(scrubTitle, currentTitle) }?.let(viewModel::seekTo)
                    scrubMs = null
                },
                onTogglePlay = ::togglePlay,
                onSeekBy = viewModel::seekBy,
                onPrevious = viewModel::playPrevious,
                onNext = viewModel::playNext,
            )
        }

        // Above the OSD while it shows; lower down over the bare picture.
        val promptBottom by animateDpAsState(if (osdVisible) 300.dp else 96.dp, label = "promptBottom")
        if (prompt != null || (promptsAllowed && upNext != null)) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 80.dp, bottom = promptBottom)
                    // Losing focus because the prompt is going away must not clear the flag the refocus above relies on.
                    .onFocusChanged { if (currentPrompt != null || it.hasFocus) promptFocused = it.hasFocus },
            ) {
                if (upNext != null) {
                    AnimatedContent(
                        targetState = upNextCollapsed,
                        contentAlignment = Alignment.BottomEnd,
                        transitionSpec = {
                            (fadeIn(tween(300)) togetherWith fadeOut(tween(300))).using(SizeTransform(clip = false))
                        },
                        label = "upNext",
                    ) { collapsed ->
                        if (collapsed) {
                            UpNextRing(upNext.second, playing = state.playing)
                        } else {
                            UpNextCard(
                                next = upNext.first,
                                countdown = upNext.second,
                                playing = state.playing,
                                playFocus = upNextFocus,
                                onPlay = viewModel::playNext,
                                onDismiss = viewModel::dismissUpNext,
                            )
                        }
                    }
                } else if (skip != null) {
                    // The button fades as one picture: with the alpha on each draw, the border over the
                    // glass fill added up and stayed last. The offscreen layer gets room around the button
                    // for the focus scale-up, ring and shadow, and the offset puts the button back in place.
                    Box(
                        Modifier
                            .offset(x = SKIP_LAYER_SIDE, y = SKIP_LAYER_BOTTOM)
                            .graphicsLayer {
                                alpha = skipAlpha.value
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                            .padding(
                                start = SKIP_LAYER_SIDE,
                                top = SKIP_LAYER_SIDE,
                                end = SKIP_LAYER_SIDE,
                                bottom = SKIP_LAYER_BOTTOM,
                            ),
                    ) {
                        SkipButton(
                            skip,
                            progress.positionMs,
                            playing = state.playing,
                            onClick = viewModel::skipSegment,
                            modifier = Modifier.focusRequester(skipFocus),
                        )
                    }
                }
            }
        }

        state.trackPanel?.let { PlayerTrackPanel(state, it, viewModel) }
        if (offsetOpen) {
            SubtitleOffsetPill(state.subtitleOffsetMs, Modifier.align(Alignment.TopCenter).padding(top = 40.dp))
        }
        if (state.infoOpen) {
            val activity by viewModel.activity.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { viewModel.refreshActivity() }
            InfoPanel(
                state,
                progress,
                activity = activity,
                transcodeStatus = viewModel::transcodeStatus,
                onDismiss = viewModel::closeInfo,
            )
        }
        if (state.chaptersOpen) {
            ChapterSheet(
                chapters = state.chapters,
                positionMs = progress.positionMs,
                fallbackImage = state.details?.item?.backdropUrl,
                onPick = viewModel::playChapter,
                onDismiss = viewModel::closeChapters,
            )
        }

        if (state.loading && !state.failed) {
            OverlayCard {
                SpinningDiamond(110)
                Text(stringResource(R.string.player_loading), style = GlacierText.body(21), color = GlacierColors.Mist)
            }
        }

        state.next?.takeIf { asking }?.let { next ->
            StillWatchingDialog(next, onContinue = viewModel::continueWatching, onStop = viewModel::stop)
        }

        if (state.failed) PlaybackFailureCard(state, onRetry = viewModel::load, onBack = viewModel::stop)
    }
}
