package io.github.glacier_jellyfin.androidtv.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.data.media.ItemDetails
import io.github.glacier_jellyfin.androidtv.core.data.media.ItemKind
import io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem
import io.github.glacier_jellyfin.androidtv.core.data.media.MusicTrack
import io.github.glacier_jellyfin.androidtv.core.designsystem.ActionButton
import io.github.glacier_jellyfin.androidtv.core.designsystem.Breadcrumb
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierShapes
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.ROW_PIVOT
import io.github.glacier_jellyfin.androidtv.core.designsystem.hasFocusable
import io.github.glacier_jellyfin.androidtv.core.designsystem.rememberRowPivotSpec
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.library.focusAfterReload
import io.github.glacier_jellyfin.androidtv.music.MusicActionsSheet
import io.github.glacier_jellyfin.androidtv.music.SONG_ROW_GAP
import io.github.glacier_jellyfin.androidtv.music.SONG_ROW_HEIGHT
import io.github.glacier_jellyfin.androidtv.music.SongRow
import io.github.glacier_jellyfin.androidtv.music.audioFormatText
import io.github.glacier_jellyfin.androidtv.parental.showsLock
import io.github.glacier_jellyfin.androidtv.ui.CardShape
import io.github.glacier_jellyfin.androidtv.ui.ContinueCard
import io.github.glacier_jellyfin.androidtv.ui.FactsRow
import io.github.glacier_jellyfin.androidtv.ui.GridCard
import io.github.glacier_jellyfin.androidtv.ui.ImagePageGround
import io.github.glacier_jellyfin.androidtv.ui.MediaRow
import io.github.glacier_jellyfin.androidtv.ui.PAGE_EDGE
import io.github.glacier_jellyfin.androidtv.ui.page.HEADER_REGION
import io.github.glacier_jellyfin.androidtv.ui.page.Overview
import io.github.glacier_jellyfin.androidtv.ui.page.ScrollingBackdrop
import io.github.glacier_jellyfin.androidtv.ui.page.Title
import io.github.glacier_jellyfin.androidtv.ui.page.crumbLevel
import io.github.glacier_jellyfin.androidtv.ui.requestFocusUntilHeld
import io.github.glacier_jellyfin.androidtv.ui.runtimeText
import java.util.UUID
import kotlinx.coroutines.launch

private const val MUSIC_BACKDROP = 760

/** The cover left of the songs, and the space between them. */
private const val COVER_SIZE = 400
private const val COVER_GAP = 48

/** Room below a playlist's cover for the focused song's album, artist and year. */
private const val CAPTION_HEIGHT = 90

/** Focus key of the options button (the others are song ids, or null for Play). */
private const val MORE_KEY = "more"

/** What a reload of a playlist compares with. Not state: it is only read when the entries change. */
private class PageFocus {
    var songs = emptyList<String>()
    var videos = emptyList<String>()

    /** The entry that has the focus right now; [MusicDetail]'s focus key stays when the focus moves on. */
    var entry: String? = null
    var play = false
}

/** Where the focus goes after the focused entry left the page; null is Play. */
internal data class LostFocus(val target: String?)

/**
 * The focus stays among the songs or among the videos, and crosses over only when its own part is empty.
 * Null when [held] is still there or never was an entry: then the focus is left alone.
 */
internal fun lostFocus(
    held: String,
    songsBefore: List<String>,
    songsAfter: List<String>,
    videosBefore: List<String>,
    videosAfter: List<String>,
): LostFocus? = when {
    held in songsAfter || held in videosAfter -> null
    held in songsBefore -> LostFocus(focusAfterReload(held, songsBefore, songsAfter) ?: videosAfter.firstOrNull())
    held in videosBefore -> LostFocus(focusAfterReload(held, videosBefore, videosAfter) ?: songsAfter.lastOrNull())
    else -> null
}

/**
 * List keys of the song rows that survive the removal of another row, or the focused row would be composed
 * anew. A playlist may hold a song twice, so the key counts the occurrences.
 */
internal fun trackKeys(ids: List<UUID>): List<String> {
    val seen = HashMap<UUID, Int>()
    return ids.map { id ->
        val occurrence = seen.getOrDefault(id, 0)
        seen[id] = occurrence + 1
        "track-$id-$occurrence"
    }
}

/** Album, artist and playlist pages (design: `det.isAlbum`, `isArtist`, `isPlaylist`). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicDetail(
    state: DetailState,
    details: ItemDetails,
    viewModel: DetailViewModel,
) {
    val item = details.item
    val listState = rememberLazyListState()
    val playFocus = remember { FocusRequester() }
    val crumbFocus = remember { FocusRequester() }
    val moreFocus = remember { FocusRequester() }
    val trackFocus = remember { mutableMapOf<UUID, FocusRequester>() }
    // What had focus, to land there again when the user comes back (from the player, say).
    var focusKey by rememberSaveable(item.id) { mutableStateOf<String?>(null) }
    val tracks = state.musicTracks
    val crumb = listOfNotNull(
        crumbLevel(stringResource(R.string.library_music), viewModel::openLibrary.takeIf { state.library != null }),
        // The list the page belongs to: it opens that tab of the music library.
        crumbLevel(
            stringResource(if (item.kind == ItemKind.Playlist) R.string.scope_playlists else R.string.scope_artists),
            viewModel::openMusicList.takeIf { state.library != null },
        ),
        if (item.kind == ItemKind.Album) {
            item.parentTitle?.let { artist ->
                crumbLevel(artist, viewModel::openArtistLevel.takeIf { item.artistId != null })
            }
        } else {
            null
        },
    )

    /** A playlist with videos and neither songs nor music videos: Play starts the videos in the video player. */
    val videosOnly = item.kind == ItemKind.Playlist && tracks.isEmpty() && state.playlistVideos.isNotEmpty() &&
        state.playlistVideos.none { it.kind == ItemKind.MusicVideo }
    val playlist = item.kind == ItemKind.Playlist
    // Albums and playlists show a cover left of the songs. It stays put while the songs scroll past.
    // A playlist's follows the focused song, with its album below; before that it shows the playlist.
    val focusedTrack = if (playlist) tracks.firstOrNull { it.id.toString() == focusKey } else null
    val coverUrl = when {
        tracks.isEmpty() -> null
        item.kind == ItemKind.Album -> item.posterUrl
        playlist -> focusedTrack?.coverUrl ?: item.posterUrl ?: tracks.first().coverUrl
        else -> null
    }
    val coverHeight = COVER_SIZE + if (playlist) CAPTION_HEIGHT else 0
    val songIndent = if (coverUrl != null) (COVER_SIZE + COVER_GAP).dp else 0.dp
    val discs = tracks.mapNotNull { it.disc }.distinct().size > 1
    // Songs that open a new disc get a heading above them.
    val discStarts = if (discs && !playlist) {
        tracks.indices.filter { tracks[it].disc != null && tracks[it].disc != tracks.getOrNull(it - 1)?.disc }.toSet()
    } else {
        emptySet()
    }
    val rowKeys = remember(tracks) { trackKeys(tracks.map { it.id }) }
    val sheet by viewModel.musicActions.sheet.collectAsStateWithLifecycle()
    // Removing the focused entry of a playlist would throw the focus to the top of the page.
    val pageFocus = remember(item.id) { PageFocus() }
    var keyAtSheet by remember { mutableStateOf<String?>(null) }
    val songIds = if (playlist) tracks.map { it.id.toString() }.distinct() else emptyList()
    val videoIds = if (playlist) state.playlistVideos.map { it.id.toString() }.distinct() else emptyList()
    // Worked out while composing: the entry is still there, so it has not lost the focus yet.
    val lost = remember(songIds, videoIds) {
        (pageFocus.entry ?: keyAtSheet)?.let {
            lostFocus(it, pageFocus.songs, songIds, pageFocus.videos, videoIds)
        }
    }
    SideEffect {
        pageFocus.songs = songIds
        pageFocus.videos = videoIds
    }
    // Keyed by the lists: two removals in a row may end on the same entry.
    LaunchedEffect(songIds, videoIds) {
        val target = (lost ?: return@LaunchedEffect).target
        trackFocus.keys.retainAll { it.toString() in songIds || it.toString() in videoIds }
        focusKey = target
        // The options sheet may still be open or closing: it then returns to the target too.
        if (keyAtSheet != null) keyAtSheet = target
        // A song to go to may be out of view (from the videos below), and its row then does not exist.
        val song = tracks.indexOfFirst { it.id.toString() == target }
        if (song >= 0) {
            withFrameNanos { }
            // Before the songs: the header and their title.
            if (listState.layoutInfo.visibleItemsInfo.none { it.key == rowKeys[song] }) listState.scrollToItem(2 + song)
        }
        if (sheet != null) return@LaunchedEffect
        requestFocusUntilHeld(
            holds = { if (target == null) pageFocus.play else pageFocus.entry == target },
            request = {
                val requester = if (target == null) {
                    playFocus
                } else {
                    trackFocus.entries.firstOrNull { it.key.toString() == target }?.value
                }
                ignoreErrors { requester?.requestFocus() }
            },
        )
    }

    // Also once the options sheet closes, which takes the focus with it. The key is kept from when it
    // opened: on closing, focus falls on Play for a moment before this runs.
    LaunchedEffect(item.id, sheet == null) {
        if (sheet != null) {
            keyAtSheet = focusKey
            return@LaunchedEffect
        }
        withFrameNanos { }
        val key = keyAtSheet ?: focusKey
        keyAtSheet = null
        val requester = when (key) {
            null -> playFocus
            MORE_KEY -> moreFocus
            else -> trackFocus.entries.firstOrNull { it.key.toString() == key }?.value ?: playFocus
        }
        ignoreErrors { requester.requestFocus() }
    }

    // Back among the songs and rows below first goes up to Play. Pressed again, it leaves the page.
    var listFocused by remember { mutableStateOf(false) }
    var headerFocused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = listFocused && !headerFocused) {
        scope.launch {
            listState.scrollToItem(0)
            withFrameNanos { }
            ignoreErrors { playFocus.requestFocus() }
        }
    }

    Box(Modifier.fillMaxSize().background(ImagePageGround)) {
        ScrollingBackdrop(item.backdropUrl ?: item.posterUrl, MUSIC_BACKDROP, listState)
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberRowPivotSpec(listState, HEADER_REGION)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().onFocusChanged { listFocused = it.hasFocus },
            ) {
                item(key = "header") {
                    Column(
                        Modifier
                            .padding(start = PAGE_EDGE.dp, end = PAGE_EDGE.dp, top = 130.dp)
                            .onFocusChanged { headerFocused = it.hasFocus },
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        Breadcrumb(
                            crumb,
                            modifier = Modifier.aroundCrumb(LocalMiniPlayerFocus.current, playFocus),
                            lowestFocus = crumbFocus,
                            focusable = LocalCrumbFocusable.current,
                        )
                        Title(item.title, size = 84, maxWidth = 1180)
                        // Age ratings are a film thing: the design leaves them off music.
                        FactsRow(item.copy(officialRating = null), musicFacts(state, item), tech = musicTech(tracks))
                        item.overview?.takeIf { it.isNotBlank() }?.let { Overview(it, maxWidth = 900) }
                        Row(
                            Modifier.padding(top = 10.dp)
                                .upTo(crumbFocus.takeIf { crumb.hasFocusable }, LocalMiniPlayerFocus.current),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ActionButton(
                                // A playlist of other videos only plays them in the video player.
                                onClick = {
                                    if (videosOnly) {
                                        viewModel.playVideo(state.playlistVideos.first())
                                    } else {
                                        viewModel.playMusic()
                                    }
                                },
                                label = stringResource(
                                    when (item.kind) {
                                        ItemKind.Artist -> R.string.music_play_discography
                                        ItemKind.Playlist -> R.string.music_play_all
                                        else -> R.string.hero_play
                                    },
                                ),
                                icon = GlacierIcons.Play,
                                primary = true,
                                modifier = Modifier
                                    .focusRequester(playFocus)
                                    .onFocusChanged {
                                        pageFocus.play = it.isFocused
                                        if (it.isFocused) focusKey = null
                                    },
                            )
                            // Shuffle and an instant mix next to Play, as in Jellyfin's web client.
                            if (!videosOnly) {
                                ActionButton(
                                    onClick = viewModel::shuffleMusic,
                                    icon = GlacierIcons.Shuffle,
                                    contentDescription = stringResource(R.string.music_shuffle_play),
                                )
                            }
                            if (!videosOnly) {
                                ActionButton(
                                    onClick = viewModel::playInstantMix,
                                    icon = GlacierIcons.Compass,
                                    contentDescription = stringResource(R.string.music_options_mix),
                                )
                            }
                            // An artist's music videos play on their own in the music player.
                            if (item.kind == ItemKind.Artist && state.artistVideos.isNotEmpty()) {
                                ActionButton(
                                    onClick = { viewModel.playArtistVideos() },
                                    label = stringResource(R.string.music_play_videos),
                                    icon = GlacierIcons.Film,
                                )
                            }
                            ActionButton(
                                onClick = viewModel::toggleFavorite,
                                icon = if (item.isFavorite) GlacierIcons.HeartFilled else GlacierIcons.Heart,
                                on = item.isFavorite,
                                contentDescription = stringResource(
                                    if (item.isFavorite) R.string.action_unfavorite else R.string.action_favorite,
                                ),
                            )
                            // The song options are about songs.
                            if (!videosOnly) {
                                ActionButton(
                                    onClick = viewModel::sourceOptions,
                                    icon = GlacierIcons.More,
                                    contentDescription = stringResource(R.string.music_options),
                                    modifier = Modifier
                                        .focusRequester(moreFocus)
                                        .onFocusChanged { if (it.isFocused) focusKey = MORE_KEY },
                                )
                            }
                            // An album leads on to its artist's page.
                            val artist = item.parentTitle
                            if (item.kind == ItemKind.Album && item.artistId != null && artist != null) {
                                ActionButton(
                                    onClick = viewModel::openArtist,
                                    label = artist,
                                    icon = GlacierIcons.User,
                                    contentDescription = stringResource(R.string.music_artist) + ": " + artist,
                                    modifier = Modifier.widthIn(max = 420.dp),
                                )
                            }
                        }
                    }
                }
                if (tracks.isNotEmpty()) {
                    item(key = "tracks-title") {
                        Text(
                            stringResource(R.string.music_tracks),
                            style = GlacierText.display(28),
                            color = GlacierColors.Ice,
                            modifier = Modifier.padding(
                                start = PAGE_EDGE.dp + songIndent,
                                end = PAGE_EDGE.dp,
                                top = 34.dp,
                                bottom = 20.dp,
                            ),
                        )
                    }
                    // One column: Up and Down go song by song. Holding OK opens a song's options.
                    // Albums name each song's artist only when they differ (a sampler, a guest).
                    val withArtist = playlist || tracks.any { it.artist != null && it.artist != item.parentTitle }
                    tracks.forEachIndexed { index, track ->
                        val disc = track.disc
                        if (index in discStarts && disc != null) {
                            item(key = "disc-$disc-$index") {
                                Text(
                                    stringResource(R.string.music_disc, disc),
                                    style = GlacierText.body(17, FontWeight.SemiBold),
                                    color = GlacierColors.Mist,
                                    modifier = Modifier.padding(
                                        start = PAGE_EDGE.dp + songIndent + 24.dp,
                                        top = if (index == 0) 0.dp else 18.dp,
                                        bottom = 10.dp,
                                    ),
                                )
                            }
                        }
                        item(key = rowKeys[index]) {
                            val focus = remember(track.id) { FocusRequester() }.also { trackFocus[track.id] = it }
                            SongRow(
                                title = track.title,
                                durationMs = track.durationMs,
                                number = if (playlist) index + 1 else track.number,
                                artist = if (playlist) {
                                    track.artist
                                } else {
                                    track.artist?.takeIf {
                                        it != item.parentTitle
                                    }
                                },
                                album = track.album,
                                showArtist = withArtist,
                                // The cover beside the list names the album of the focused song.
                                showAlbum = playlist && coverUrl == null,
                                onClick = { viewModel.playMusic(track) },
                                onOptions = { viewModel.trackOptions(track) },
                                video = track.isVideo,
                                modifier = Modifier
                                    .padding(
                                        start = PAGE_EDGE.dp + songIndent,
                                        end = PAGE_EDGE.dp,
                                        bottom = SONG_ROW_GAP.dp,
                                    )
                                    .focusRequester(focus)
                                    .onFocusChanged {
                                        val key = track.id.toString()
                                        if (it.isFocused) {
                                            focusKey = key
                                            pageFocus.entry = key
                                        } else if (pageFocus.entry == key) {
                                            pageFocus.entry = null
                                        }
                                    },
                            )
                        }
                    }
                    item(key = "tracks-end") {
                        // A short album still leaves room for the whole cover before the next row.
                        val coverRest = if (coverUrl != null) {
                            (coverHeight - tracks.size * (SONG_ROW_HEIGHT + SONG_ROW_GAP)).coerceAtLeast(0)
                        } else {
                            0
                        }
                        Box(Modifier.height(coverRest.dp + if (state.similar.isEmpty()) 98.dp else 20.dp))
                    }
                }
                // An artist's music videos, a playlist's videos: each plays with the rest following.
                val videos = if (item.kind == ItemKind.Artist) state.artistVideos else state.playlistVideos
                // Only the page's last row keeps room below it; between rows the usual gap.
                if (state.artistAlbums.isNotEmpty()) {
                    item(key = "albums") {
                        MediaRow(
                            title = stringResource(R.string.music_albums),
                            bottomPadding = LAST_ROW_BOTTOM.takeIf { videos.isEmpty() && state.similar.isEmpty() },
                            // Right below the buttons on an artist's page.
                            modifier = Modifier.padding(top = if (tracks.isEmpty()) FIRST_ROW_TOP.dp else 20.dp),
                        ) {
                            items(state.artistAlbums, key = { it.id }) { album ->
                                GridCard(
                                    imageUrl = album.posterUrl,
                                    title = album.title,
                                    caption = listOfNotNull(
                                        album.year?.toString(),
                                        album.childCount?.let { pluralStringResource(R.plurals.count_titles, it, it) },
                                    ).joinToString(" · "),
                                    onClick = { viewModel.openItem(album) },
                                    shape = CardShape.Square,
                                )
                            }
                        }
                    }
                }
                if (videos.isNotEmpty()) {
                    item(key = "videos") {
                        MediaRow(
                            // A playlist lists its music videos with its songs; this row holds its other videos.
                            title = stringResource(
                                if (item.kind == ItemKind.Artist) {
                                    R.string.library_music_videos
                                } else {
                                    R.string.music_videos
                                },
                            ),
                            bottomPadding = LAST_ROW_BOTTOM.takeIf { state.similar.isEmpty() },
                            modifier = Modifier.padding(
                                top = if (tracks.isEmpty() && state.artistAlbums.isEmpty()) FIRST_ROW_TOP.dp else 0.dp,
                            ),
                        ) {
                            // A playlist may hold a video twice; both play the same, so the row shows it once.
                            items(videos.distinctBy { it.id }, key = { it.id }) { video ->
                                ContinueCard(
                                    title = video.title,
                                    subtitle = listOfNotNull(
                                        video.parentTitle.takeIf { item.kind != ItemKind.Artist },
                                        video.year?.toString(),
                                        video.runtimeMinutes?.takeIf { it > 0 }?.let { runtimeText(it) },
                                    )
                                        .joinToString(" · "),
                                    imageUrl = video.thumbUrl ?: video.posterUrl,
                                    progress = video.progress,
                                    onClick = { viewModel.playVideo(video) },
                                    onLongClick = { viewModel.videoOptions(video) },
                                    locked = video.showsLock(),
                                    // Back from its options, the focus lands on it again.
                                    modifier = Modifier
                                        .focusRequester(
                                            remember(video.id) { FocusRequester() }.also { trackFocus[video.id] = it },
                                        )
                                        .onFocusChanged {
                                            val key = video.id.toString()
                                            if (it.isFocused) {
                                                focusKey = key
                                                pageFocus.entry = key
                                            } else if (pageFocus.entry == key) {
                                                pageFocus.entry = null
                                            }
                                        },
                                )
                            }
                        }
                    }
                }
                if (state.similar.isNotEmpty()) {
                    item(key = "similar") {
                        MediaRow(
                            title = stringResource(R.string.detail_similar),
                            bottomPadding = LAST_ROW_BOTTOM,
                            modifier = Modifier.padding(
                                top = if (tracks.isEmpty() && state.artistAlbums.isEmpty() &&
                                    videos.isEmpty()
                                ) {
                                    FIRST_ROW_TOP.dp
                                } else {
                                    0.dp
                                },
                            ),
                        ) {
                            items(state.similar, key = { it.id }) { similar ->
                                GridCard(
                                    imageUrl = similar.posterUrl,
                                    title = similar.title,
                                    caption = similar.parentTitle,
                                    onClick = { viewModel.openSimilar(similar) },
                                    shape = CardShape.Square,
                                )
                            }
                        }
                    }
                }
            }
        }
        // Items: header, tracks title, then the songs with their disc headings, then the end spacer.
        if (coverUrl != null) {
            StickyCover(listState, firstIndex = 2, endIndex = 2 + tracks.size + discStarts.size, height = coverHeight) {
                Cover(coverUrl)
                if (playlist) focusedTrack?.let { TrackCaption(it) }
            }
        }
        MusicActionsSheet(viewModel.musicActions)
    }
}

/**
 * The cover beside the songs: it starts level with the first song, stops at [ROW_PIVOT]
 * (where a focused song settles) and leaves with the last song. [firstIndex] is the list item
 * that starts the songs, [endIndex] the spacer after them.
 */
@Composable
private fun StickyCover(
    listState: LazyListState,
    firstIndex: Int,
    endIndex: Int,
    height: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .padding(start = PAGE_EDGE.dp)
            .size(COVER_SIZE.dp, height.dp)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    val info = listState.layoutInfo
                    val visible = info.visibleItemsInfo
                    val first = visible.firstOrNull { it.index == firstIndex }
                    val end = visible.firstOrNull { it.index == endIndex }
                    val firstVisible = visible.firstOrNull()?.index ?: 0
                    val lastVisible = visible.lastOrNull()?.index ?: 0
                    val viewport = info.viewportEndOffset
                    // Where the songs begin and end on screen, beyond either edge when scrolled away.
                    val top = first?.offset ?: if (firstIndex < firstVisible) Int.MIN_VALUE / 2 else viewport
                    val bottom =
                        (end?.offset ?: if (endIndex > lastVisible) Int.MAX_VALUE / 2 else Int.MIN_VALUE / 2) -
                            SONG_ROW_GAP.dp.roundToPx()
                    val y = maxOf(ROW_PIVOT.dp.roundToPx(), top)
                        .coerceAtMost(maxOf(top, bottom - placeable.height))
                        .coerceIn(-placeable.height, viewport)
                    placeable.placeRelative(0, y)
                }
            },
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/** A square cover that fades over to the next one. */
@Composable
private fun Cover(url: String?) {
    Crossfade(url, label = "cover", modifier = Modifier.size(COVER_SIZE.dp)) { shown ->
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(GlacierShapes.RadiusLg)).background(GlacierColors.GlassFill),
        ) {
            if (shown != null) {
                AsyncImage(
                    model = shown,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** The focused song's album, then artist and year, below a playlist's cover. */
@Composable
private fun TrackCaption(track: MusicTrack) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        track.album?.let {
            Text(
                it,
                style = GlacierText.body(20, FontWeight.SemiBold),
                color = GlacierColors.Ice,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        listOfNotNull(track.artist, track.year?.toString()).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
            Text(
                it,
                style = GlacierText.body(18),
                color = GlacierColors.Mist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Album: year · titles and length · genre. Artist: newest year · albums, titles, length · genres. Playlist: titles and length. */
@Composable
private fun musicFacts(state: DetailState, item: MediaItem): List<String> {
    val tracks = state.musicTracks
    return when (item.kind) {
        ItemKind.Artist -> {
            val albums = state.artistAlbums
            val titles = albums.sumOf { it.childCount ?: 0 }
            val minutes = albums.sumOf { it.runtimeMinutes ?: 0 }
            listOfNotNull(
                albums.mapNotNull { it.year }.maxOrNull()?.toString(),
                listOfNotNull(
                    albums.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.count_albums, it, it) },
                    titles.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.count_titles, it, it) },
                    minutes.takeIf { it > 0 }?.let { runtimeText(it) },
                ).joinToString(" · ").ifEmpty { null },
                (item.genres.ifEmpty { albums.flatMap { it.genres } })
                    .distinct()
                    .take(2)
                    .joinToString(" · ")
                    .ifEmpty { null },
            )
        }

        else -> {
            val minutes = (tracks.sumOf { it.durationMs } / 60_000).toInt().takeIf { it > 0 } ?: item.runtimeMinutes
            listOfNotNull(
                item.year?.toString(),
                listOfNotNull(
                    (tracks.size + state.playlistVideos.size).takeIf { it > 0 }?.let {
                        pluralStringResource(R.plurals.count_titles, it, it)
                    },
                    minutes?.takeIf { it > 0 }?.let { runtimeText(it) },
                ).joinToString(" · ").ifEmpty { null },
                item.genres.firstOrNull(),
            )
        }
    }
}

/** The format badge when all songs share a codec; mixed lists get none. */
@Composable
private fun musicTech(tracks: List<MusicTrack>): String? {
    val formats = tracks.mapNotNull { it.format }
    if (formats.isEmpty() || formats.map { it.codec?.lowercase() }.distinct().size > 1) return null
    return audioFormatText(formats.first())
}
