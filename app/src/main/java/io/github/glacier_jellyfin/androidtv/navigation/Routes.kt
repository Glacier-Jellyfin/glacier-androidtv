package io.github.glacier_jellyfin.androidtv.navigation

import kotlinx.serialization.Serializable

/** Server discovery and saved servers (design: "Einrichtung"). */
@Serializable
data object ServerListRoute

/** Manual server address entry. */
@Serializable
data object ServerAddressRoute

/** Username/password sign-in, with a way to Quick Connect when the server allows it. */
@Serializable
data class SignInRoute(val serverId: String, val username: String? = null)

/** Sign-in by approving a code on another device. */
@Serializable
data class QuickConnectRoute(val serverId: String)

/**
 * "Who's watching?"; [appStart] lets the start profile setting open a profile by itself,
 * or [userId] (the profile of a title picked on the Android TV home screen) instead.
 */
@Serializable
data class ProfilesRoute(
    val serverId: String,
    val appStart: Boolean = false,
    val userId: String? = null,
)

@Serializable
data object HomeRoute

/**
 * Saved state key of a screen under title pages: the id of the title opened last
 * through "More like this", to focus when Back returns to the screen.
 */
const val RETURN_FOCUS = "returnFocus"

/** Saved state key of a show page reached again through a breadcrumb: the season to show and the episode to focus in it. */
const val FOCUS_EPISODE = "focusEpisode"

/** Set on the home screen's entry when it was opened through the navigation: the focus stays on the bar. */
const val FOCUS_NAV = "focusNav"

/** Movies, shows or music across all libraries of that kind, or one library when [libraryId] is set. */
@Serializable
data class LibraryRoute(
    val kind: String,
    val libraryId: String? = null,
    /** Library or genre name shown as the title; the kind name when null. */
    val title: String? = null,
    val genreId: String? = null,
    /** A title to focus when the library opens, such as the one a breadcrumb came from. */
    val focusId: String? = null,
    /** The tab to open (a LibraryScope name) instead of the one the library was left on; only music has several. */
    val scope: String? = null,
)

/**
 * A folder of a home video library ([folderId], named [title]). Without one, the top:
 * the home video libraries, or the content of the only one. [focus] is the entry to focus first,
 * for a screen rebuilt on the back stack from what the user left.
 */
@Serializable
data class FolderRoute(
    val folderId: String? = null,
    val title: String? = null,
    val focus: String? = null,
)

/** The photos of a home video folder ([folderId]) full screen, starting with [photoId]; [slideshow] starts it running. */
@Serializable
data class PhotoRoute(
    val folderId: String,
    val photoId: String,
    val slideshow: Boolean = false,
)

/**
 * [themeArea] is the show of an episode opened from its show, known before the page loads (theme song).
 * [seasonId] opens a show on that season instead of the first one with something unwatched;
 * [focusEpisodeId] puts the focus on that episode of the season.
 */
@Serializable
data class DetailRoute(
    val itemId: String,
    val themeArea: String? = null,
    val seasonId: String? = null,
    val focusEpisodeId: String? = null,
)

/** Where a title opens: a music video plays in the music player (it has no page of its own), anything else opens its page. */
fun routeFor(item: io.github.glacier_jellyfin.androidtv.core.data.media.MediaItem): Any =
    if (item.kind == io.github.glacier_jellyfin.androidtv.core.data.media.ItemKind.MusicVideo) {
        MusicRoute(item.id.toString())
    } else {
        DetailRoute(item.id.toString())
    }

/**
 * The video player; with [queueOf] (a playlist, or an artist for its music videos) the next video follows.
 * With a [shuffleSeed] too, [queueOf] is a show and its episodes follow in the order that seed shuffles them to.
 * [startMs] starts there instead of the resume point, such as where a slideshow's video had come to.
 */
@Serializable
data class PlayerRoute(
    val itemId: String,
    val fromStart: Boolean = false,
    val queueOf: String? = null,
    val startMs: Long? = null,
    val shuffleSeed: Long? = null,
)

/** Trailers of a library title ([itemId]), or of a Seerr title ([seerrType] and [tmdbId]) not in the library yet. */
@Serializable
data class TrailerRoute(
    val itemId: String? = null,
    val seerrType: String? = null,
    val tmdbId: Int? = null,
)

/**
 * The music player, queueing every song of an album, artist or playlist
 * ([sourceId]); [startTrackId] plays first, else the first song (a random
 * one with shuffle on). Without [sourceId] it shows what plays (mini player).
 */
@Serializable
data class MusicRoute(
    val sourceId: String? = null,
    val startTrackId: String? = null,
    val shuffle: Boolean = false,
)

/**
 * A cast member; [fromTitle] and [role] feed the breadcrumb ("Dracula · Count Dracula").
 * Without [personId], the person is a TMDB cast member ([tmdbId], [name]) from a
 * Seerr title: the library's page when the library knows them, else TMDB's.
 */
@Serializable
data class PersonRoute(
    val personId: String? = null,
    val fromTitle: String? = null,
    val role: String? = null,
    val tmdbId: Int? = null,
    val name: String? = null,
)

@Serializable
data class SearchRoute(val query: String? = null)

/** A movie or show to request through Seerr; [type] is a SeerrMediaType name. */
@Serializable
data class SeerrRoute(val type: String, val tmdbId: Int)

/** Everything marked with the heart. */
@Serializable
data object FavoritesRoute

/** The channels of the server's Live TV. */
@Serializable
data object LiveTvRoute

/**
 * A Live TV channel, full screen; channel up and down switch to its neighbours.
 * Started from the favorites ([favoritesOnly]), they stay among the favorites.
 * With [handBack], Back gives the stream to the channel list as its preview;
 * started from elsewhere (the home screen) nothing takes it, so it stops.
 */
@Serializable
data class LiveTvPlayerRoute(
    val channelId: String,
    val favoritesOnly: Boolean = false,
    val handBack: Boolean = true,
)

@Serializable
data object SettingsRoute

/** What others on the server watched and favorited, opened from the home row. */
@Serializable
data object ActivityRoute

/** The user's own Seerr requests. */
@Serializable
data object RequestsRoute

/** What one person of the activity feed watched and favorited, opened from the People row. */
@Serializable
data class ActivityPersonRoute(val userId: String)
