package io.github.glacier_jellyfin.androidtv.music

import android.content.Context
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.LiveChannel
import io.github.glacier_jellyfin.androidtv.core.data.media.LiveTvRepository
import io.github.glacier_jellyfin.androidtv.core.data.media.channelAfter
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackPosition
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackRepository
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackSource
import io.github.glacier_jellyfin.androidtv.core.log.Log
import io.github.glacier_jellyfin.androidtv.core.player.GlacierPlayer
import io.github.glacier_jellyfin.androidtv.core.player.LiveRetry
import io.github.glacier_jellyfin.androidtv.core.player.SongMetadata
import io.github.glacier_jellyfin.androidtv.core.player.ZAP_DELAY_MS
import io.github.glacier_jellyfin.androidtv.ui.UiEvent
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The radio of [MusicController]: a station's live stream on its own player,
 * kept while switching stations. What it shows lives in the controller's
 * [state]; what belongs to the controller comes back to it: [handOver] makes a
 * new player the app's, [onPlayWhenReady] runs the wait of paused music and
 * [emit] sends notes to the player screen.
 */
internal class RadioPlayback(
    private val context: Context,
    private val scope: CoroutineScope,
    private val liveTv: LiveTvRepository,
    private val playback: PlaybackRepository,
    private val state: MutableStateFlow<MusicUiState>,
    private val handOver: (ExoPlayer) -> Unit,
    private val onPlayWhenReady: (Boolean) -> Unit,
    private val emit: (UiEvent) -> Unit,
) {
    private val _clock = MutableStateFlow(0L)

    /** Ticks while the radio plays, so [MusicController.nowPlaying] moves on to the next programme. */
    val clock: StateFlow<Long> = _clock.asStateFlow()

    /** The radio's own player, kept while switching stations; null while songs play. */
    private var radioPlayer: ExoPlayer? = null

    /** The station's live stream on the server; closing it frees the tuner. */
    private var radioSource: PlaybackSource? = null
    private var radioStarted = false
    private var tuneJob: Job? = null
    private var programsJob: Job? = null
    private var ticker: Job? = null
    private val radioRetry = LiveRetry()

    val radioListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_READY -> {
                    state.update { it.copy(loading = false) }
                    if (!radioStarted) {
                        radioStarted = true
                        radioSource?.let { playback.reportStart(it, radioPosition()) }
                    }
                }

                // A live stream has no end: the server stopped sending.
                Player.STATE_ENDED -> radioFailed(null)

                else -> Unit
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            state.update { it.copy(playWhenReady = playWhenReady) }
            onPlayWhenReady(playWhenReady)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            state.update { it.copy(playing = isPlaying) }
        }

        override fun onPlayerError(error: PlaybackException) {
            // Fell behind the live window: on from the live edge.
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                radioPlayer?.let {
                    it.seekToDefaultPosition()
                    it.prepare()
                }
                return
            }
            radioFailed(error)
        }
    }

    /** Whether the radio's player exists: the songs' player is not the app's anymore, or about to go. */
    val hasPlayer: Boolean get() = radioPlayer != null

    /**
     * When [stationId] is on already, takes the new list of [stations] (favorites may have changed) and
     * returns true: its stream goes on.
     */
    fun keepPlaying(stations: List<LiveChannel>, stationId: UUID): Boolean {
        if (state.value.radio?.station?.id != stationId || radioSource == null) return false
        state.update { it.copy(radio = it.radio?.copy(stations = stations)) }
        return true
    }

    /** Tunes to [station], the radio's first one; the controller has put it into the state. */
    fun start(station: LiveChannel) {
        tune(station, delayMs = 0)
        startTicker()
    }

    /** The songs tick now. */
    fun stopTicker() {
        ticker?.cancel()
    }

    /** The next station ([by] 1) or the one before (-1), wrapping around. */
    fun zap(by: Int) {
        val radio = state.value.radio ?: return
        val target = channelAfter(radio.stations, radio.station.id, by) ?: return
        if (target.id != radio.station.id) tune(target)
    }

    /** A station picked from the list in the player. */
    fun tuneTo(station: LiveChannel) {
        if (station.id != state.value.radio?.station?.id) tune(station, delayMs = 0)
    }

    /**
     * Shows [station] at once and opens its stream after a short rest, so
     * switching through several stations does not open a tuner stream for each.
     */
    fun tune(station: LiveChannel, delayMs: Long = ZAP_DELAY_MS) {
        liveTv.watched(station.id)
        state.update {
            it.copy(
                radio = it.radio?.let { r ->
                    val same = r.station.id == station.id
                    r.copy(
                        station = station,
                        programs = if (same) r.programs else emptyList(),
                        programsLoaded = same && r.programsLoaded,
                    )
                },
                loading = true,
                failed = false,
                playWhenReady = true,
            )
        }
        loadPrograms(station.id)
        tuneJob?.cancel()
        tuneJob = scope.launch {
            delay(delayMs)
            stopRadioStream()
            try {
                val opened = playback.open(station.id, startMs = 0, audioIndex = null, subtitleIndex = null)
                radioSource = opened
                Log.i(TAG, "Tuned to radio ${station.id}: ${opened.method}")
                val p = radioPlayer ?: startRadioPlayer(opened)
                val program = state.value.radio?.nowAndNextAt(System.currentTimeMillis())?.first
                p.setMediaItem(
                    GlacierPlayer.audioItem(
                        station.id.toString(),
                        opened.url,
                        opened.isHls,
                        SongMetadata(station.name, program?.title, null, station.logoUrl),
                    ),
                )
                p.prepare()
                p.play()
                state.update { it.copy(method = opened.method) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Tuning to radio ${station.id} failed", e)
                state.update { it.copy(loading = false, failed = true) }
            }
        }
    }

    private fun startRadioPlayer(source: PlaybackSource): ExoPlayer {
        val p = GlacierPlayer.createAudio(context, source.headers)
        p.addListener(radioListener)
        radioPlayer = p
        handOver(p)
        return p
    }

    /** A stream can stall for a moment (tuner, network): tune again once before giving up. */
    private fun radioFailed(error: PlaybackException?) {
        val station = state.value.radio?.station ?: return
        if (radioRetry.mayRetry(System.currentTimeMillis())) {
            Log.w(TAG, "Radio playback failed, tuning again", error)
            // After the callback, not inside it.
            scope.launch { tune(station, delayMs = 0) }
            return
        }
        Log.w(TAG, "Radio playback failed", error)
        radioSource?.let { playback.reportStopped(it, 0, failed = true) }
        radioSource = null
        radioStarted = false
        state.update { it.copy(loading = false, failed = true) }
    }

    /** Closes the live stream, so the server frees the tuner; the player stays for the next station. */
    private fun stopRadioStream() {
        radioSource?.let { playback.reportStopped(it, 0) }
        radioSource = null
        radioStarted = false
        radioPlayer?.stop()
    }

    private fun loadPrograms(stationId: UUID) {
        programsJob?.cancel()
        programsJob = scope.launch {
            try {
                val programs = liveTv.programs(stationId, hours = RADIO_GUIDE_HOURS)
                state.update { s ->
                    if (s.radio?.station?.id == stationId) {
                        s.copy(
                            radio = s.radio.copy(programs = programs, programsLoaded = true),
                        )
                    } else {
                        s
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Loading the programmes of radio $stationId failed", e)
                state.update { s ->
                    if (s.radio?.station?.id == stationId) {
                        s.copy(
                            radio = s.radio.copy(programsLoaded = true),
                        )
                    } else {
                        s
                    }
                }
            }
        }
    }

    /** Keeps the server's session alive and the programme current. */
    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                delay(REPORT_INTERVAL_MS)
                val radio = state.value.radio ?: break
                if (radioStarted) radioSource?.let { playback.reportProgress(it, radioPosition()) }
                val now = radio.nowAndNextAt(System.currentTimeMillis()).first
                if (now == null || now.endMs <= System.currentTimeMillis()) {
                    if (programsJob?.isActive != true && radio.programs.isNotEmpty()) loadPrograms(radio.station.id)
                }
                // A new programme may be on air: the mini player follows.
                _clock.value = System.currentTimeMillis()
            }
        }
    }

    private fun radioPosition() = PlaybackPosition(0, paused = radioPlayer?.isPlaying != true)

    /** Pausing the radio closes its stream; playing tunes in again, live. */
    fun pause() {
        tuneJob?.cancel()
        radioPlayer?.pause()
        state.update { it.copy(playWhenReady = false, loading = false) }
        stopRadioStream()
    }

    /** Leaves the radio for songs: its stream closes, its player goes once the songs' player is there. */
    fun end() {
        if (state.value.radio == null && radioPlayer == null) return
        tuneJob?.cancel()
        programsJob?.cancel()
        ticker?.cancel()
        stopRadioStream()
        radioPlayer = null
        state.update { it.copy(radio = null, method = null) }
    }

    /** A heart in the radio player: the station becomes a favorite of Live TV, or stops being one. */
    fun toggleStationFavorite(station: LiveChannel) {
        // The list may hold an older copy of the station.
        val favorite = !(state.value.radio?.stations?.firstOrNull { it.id == station.id } ?: station).favorite
        setStationFavorite(station.id, favorite)
        scope.launch {
            try {
                liveTv.setFavorite(station.id, favorite)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Changing the favorite failed", e)
                setStationFavorite(station.id, !favorite)
                emit(UiEvent.Toast(R.string.livetv_favorite_failed))
            }
        }
    }

    /**
     * The station has a picture after all: it moves to Live TV's channels and
     * leaves the stations. The one that plays goes on until another is picked.
     */
    fun moveStationToTv(station: LiveChannel) {
        scope.launch {
            try {
                liveTv.moveChannel(station.id, toRadio = false)
                state.update { s ->
                    s.copy(
                        radio = s.radio?.let { r ->
                            r.copy(
                                stations = r.stations.filter { it.id != station.id || it.id == r.station.id },
                            )
                        },
                    )
                }
                emit(UiEvent.Toast(R.string.livetv_moved_tv, listOf(station.name)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Moving ${station.id} to TV failed", e)
            }
        }
    }

    private fun setStationFavorite(stationId: UUID, favorite: Boolean) {
        val change = { channel: LiveChannel ->
            if (channel.id == stationId) {
                channel.copy(favorite = favorite)
            } else {
                channel
            }
        }
        state.update { s ->
            s.copy(radio = s.radio?.let { it.copy(stations = it.stations.map(change), station = change(it.station)) })
        }
    }

    private companion object {
        /** The controller's tag: the radio is part of the music in the log. */
        const val TAG = "MusicController"
        const val REPORT_INTERVAL_MS = 10_000L
        const val RADIO_GUIDE_HOURS = 6L
    }
}
