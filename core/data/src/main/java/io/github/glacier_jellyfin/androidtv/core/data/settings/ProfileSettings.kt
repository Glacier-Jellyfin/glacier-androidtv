package io.github.glacier_jellyfin.androidtv.core.data.settings

import io.github.glacier_jellyfin.androidtv.core.data.media.LibrarySort
import io.github.glacier_jellyfin.androidtv.core.data.media.VersionKey
import io.github.glacier_jellyfin.androidtv.core.data.playback.SegmentAction
import io.github.glacier_jellyfin.androidtv.core.data.playback.SegmentKind
import io.github.glacier_jellyfin.androidtv.core.data.playback.SegmentPolicy
import io.github.glacier_jellyfin.androidtv.core.data.playback.UpNextMode
import io.github.glacier_jellyfin.androidtv.core.jellyfin.playback.SubtitleBurnIn
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * What one profile set on this device (Settings screen). Audio and subtitle
 * language preferences are not here: they live in the user's Jellyfin
 * configuration, see [ServerPreferences].
 */
@Serializable
data class ProfileSettings(
    val playback: PlaybackSettings = PlaybackSettings(),
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    val appearance: AppearanceSettings = AppearanceSettings(),
    val home: HomeSettings = HomeSettings(),
    val uiLanguage: UiLanguage = UiLanguage.System,
    /** Top navigation and the favorites page. */
    val navigation: NavigationSettings = NavigationSettings(),
    /**
     * Tracks last played, for "use the tracks of the last title": keyed by the show's id,
     * so each show keeps its own, or by a movie's own id.
     */
    val showTracks: Map<String, LastTracks> = emptyMap(),
    /** The music player's switches, kept from one time to the next. */
    val music: MusicSettings = MusicSettings(),
    /** The library sort last picked, keyed by library kind name (Movies, Shows, ...). */
    val librarySorts: Map<String, LibrarySortChoice> = emptyMap(),
    /** The heart and "Unwatched" toggles last set, keyed by library kind name. */
    val libraryFilters: Map<String, LibraryFilterChoice> = emptyMap(),
    val liveTv: LiveTvSettings = LiveTvSettings(),
    /** The version picked for a movie, or for all episodes of a show, keyed by the movie's or show's id. */
    val versions: Map<String, VersionKey> = emptyMap(),
    /** How home video folders show their videos and photos. */
    val folders: FolderSettings = FolderSettings(),
    /** How the music videos tab lists them; null until picked, when their metadata decides. */
    val musicVideoView: MusicVideoView? = null,
    /** Settings › Activity: what the activity of other users shows. */
    val activity: ActivitySettings = ActivitySettings(),
    /** The user's own Seerr requests waiting for approval as a row in the search. */
    val requestsInSearch: Boolean = false,
) {
    /** These settings with the stored values of earlier versions brought up to date. */
    fun migrated(): ProfileSettings = copy(appearance = appearance.migrated())
}

@Serializable
enum class MusicVideoView {
    /** Every music video in one grid, sorted and grouped like a library. */
    All,

    /** The folders of the music video libraries, browsed one by one. */
    Folders,
}

/** The toolbar of a home video folder, kept from one time to the next; the slideshow (Settings › Playback) and the card shape (Settings › Appearance). */
@Serializable
data class FolderSettings(
    val view: FolderView = FolderView.Grid,
    /** Only videos, only photos, or both in one list; a folder with one kind shows it whatever this says. */
    val show: FolderShow = FolderShow.All,
    val sort: FolderSort = FolderSort.Date,
    /** Newest or Z first. */
    val descending: Boolean = false,
    /** How long a slideshow shows each photo; videos play to their end. */
    val slideSeconds: Int = 5,
    /** The shape of video and photo cards (Settings › Appearance); previews show the whole picture anyway. */
    val aspect: FolderAspect = FolderAspect.Wide,
    /** Fills the black bars around photos and portrait videos with a blurred, dimmed copy of the picture. */
    val blurredBackground: Boolean = false,
) {
    companion object {
        /** The times Settings offers. */
        val SlideSeconds = listOf(3, 5, 8, 12, 20)
    }
}

@Serializable
enum class FolderView {
    /** Cards with the name below, as large as "Continue watching". */
    Grid,

    /** Small pictures without names; the focused one is named at the bottom. */
    Gallery,
}

@Serializable
enum class FolderShow { All, Videos, Photos }

@Serializable
enum class FolderAspect(val width: Int, val height: Int) {
    /** 16:9, like videos and the TV. */
    Wide(16, 9),

    /** 4:3, like most camera photos and old camcorder videos. */
    Standard(4, 3),
}

@Serializable
enum class FolderSort {
    /** When a photo or video was taken, else the file's date. */
    Date,
    Name,
}

/**
 * Which Live TV channels are radio, and the order of the channels. Jellyfin's own
 * tuners (M3U, HDHomeRun) call every channel TV, so the app keeps what it found out itself.
 */
@Serializable
data class LiveTvSettings(
    /** Channel ids that played without a picture, or were moved to radio by hand. */
    val radio: Set<String> = emptySet(),
    /** Channel ids moved to TV by hand: they stay TV, whatever the server or a playback says. */
    val tv: Set<String> = emptySet(),
    /** The order of the channel list, the guide and switching channels in the player. */
    val sort: ChannelSort = ChannelSort.Number,
    /** Highest number or Z first. */
    val descending: Boolean = false,
    /** The heart filter: only favorite channels. Kept for good, like the library's filters. */
    val favoritesOnly: Boolean = false,
) {
    /** Radio or TV: the user's choice first, then what a playback found, then what the server says. */
    fun isRadio(channelId: String, serverSaysRadio: Boolean): Boolean = when (channelId) {
        in tv -> false
        in radio -> true
        else -> serverSaysRadio
    }

    /** Moved by hand to radio, or to TV. */
    fun moved(channelId: String, toRadio: Boolean): LiveTvSettings = if (toRadio) {
        copy(
            radio = radio + channelId,
            tv = tv - channelId,
        )
    } else {
        copy(radio = radio - channelId, tv = tv + channelId)
    }

    /** A playback found no picture: radio, unless the user said TV. */
    fun heardAsRadio(channelId: String): LiveTvSettings = if (channelId in tv) this else copy(radio = radio + channelId)
}

/** How Live TV orders its channels. */
@Serializable
enum class ChannelSort {
    /** By channel number. Channels without a number follow, by name. */
    Number,

    /** By name, whatever the numbers. */
    Name,
}

/** One library kind's sort, kept from one time to the next. */
@Serializable
data class LibrarySortChoice(val sort: LibrarySort = LibrarySort.Title, val descending: Boolean = false)

/** One library kind's toggles, kept from one time to the next. */
@Serializable
data class LibraryFilterChoice(val favoritesOnly: Boolean = false, val unwatchedOnly: Boolean = false)

/** Shuffle (music pages and player share it) and lyrics in the player. */
@Serializable
data class MusicSettings(val shuffle: Boolean = false, val lyrics: Boolean = false)

/** Language of Glacier's own texts (Settings › Account); [System] follows Android. */
@Serializable
enum class UiLanguage(val tag: String?) {
    System(null),
    German("de"),
    English("en"),
    Spanish("es"),
    French("fr"),
    Dutch("nl"),
    PortugueseBrazil("pt-BR"),
    PortuguesePortugal("pt-PT"),
    Italian("it"),
    Polish("pl"),
    ChineseSimplified("zh-CN"),
    Hungarian("hu"),
    Romanian("ro"),
    ;

    companion object {
        fun of(tag: String?): UiLanguage = entries.firstOrNull { it.tag == tag } ?: System
    }
}

/** Settings › Appearance. */
@Serializable
data class AppearanceSettings(
    val accent: AccentColor = AccentColor.Crevasse,
    /** Row density "Compact": smaller cards, more of them per row. */
    val compact: Boolean = false,
    /** Focus without scaling, no Ken Burns and no animated scrolling. */
    val reduceMotion: Boolean = false,
    /** Movies of a collection show up in the library as one collection card. */
    val groupCollections: Boolean = true,
    /** A to Z files "The Matrix" under M; off sorts by the full title. */
    val ignoreArticles: Boolean = true,
    /** The article setting of earlier versions ("off", "auto" or a language code); only read, see [migrated]. */
    @SerialName("titleArticles") val legacyTitleArticles: String? = null,
    /** A collection page lists its movies and shows in one row instead of one row each. */
    val collectionMoviesWithShows: Boolean = false,
) {
    /** Turns the "off" that earlier versions stored in [legacyTitleArticles] into [ignoreArticles] = false. */
    fun migrated(): AppearanceSettings = if (legacyTitleArticles == null) {
        this
    } else {
        copy(ignoreArticles = ignoreArticles && legacyTitleArticles != "off", legacyTitleArticles = null)
    }
}

/**
 * The accents in spectrum order; the colours themselves live in the design system.
 * Stored by name, so the order may change.
 */
@Serializable
enum class AccentColor { Alpenglow, Dawn, MidnightSun, Aurora, Crevasse, BlueIce, PolarNight, Twilight, Firn }

/** Settings › Home: what the spotlight at the top of the home screen shows, and which rows appear. */
@Serializable
data class HomeSettings(
    /** The single source of earlier versions; only read, as the default of [spotlightSources]. */
    @SerialName("spotlightSource") val legacySpotlightSource: SpotlightSource? = null,
    /** Mixed into one spotlight; none switches the spotlight off. */
    @Serializable(with = SpotlightSourcesSerializer::class)
    val spotlightSources: Set<SpotlightSource> =
        setOf(legacySpotlightSource ?: SpotlightSource.ContinueWatching),
    val spotlightType: SpotlightType = SpotlightType.All,
    val spotlightCount: SpotlightCount = SpotlightCount.N5,
    val spotlightRotation: SpotlightRotation = SpotlightRotation.S9,
    /** Leaves out watched titles; "Continue watching" holds no watched ones anyway. */
    val spotlightUnwatched: Boolean = false,
    /** "Continue watching" shows an episode's own image instead of the series art. */
    val episodeImages: Boolean = false,
    /** The home rows in the order picked; read through [homeRows], which also holds rows newer than this list. */
    val rows: List<HomeRowChoice> = DefaultHomeRows,
    /** The "My media" cards (library ids) in the order picked; read through [arranged]. */
    val libraryCards: List<Choice> = emptyList(),
) {
    /**
     * Every row once, in the order picked, with "New in" once per library of
     * [libraries] (ids, in the server's order). Libraries without an entry of
     * their own take the place of the general "New in" entry; rows the saved
     * list does not know yet come last.
     */
    fun homeRows(libraries: List<String>): List<HomeRowChoice> = arranged(libraries).filterNot { it.isLatestSlot }

    fun withRowShown(
        id: String,
        shown: Boolean,
        libraries: List<String>,
    ): HomeSettings = copy(rows = arranged(libraries).map { if (it.id == id) it.copy(shown = shown) else it })

    /**
     * The row [id] swapped with its neighbour [by] steps away (-1 up, 1 down),
     * skipping rows not [visible] in the settings, e.g. the music rows on a
     * server without music.
     */
    fun withRowMoved(
        id: String,
        by: Int,
        libraries: List<String>,
        visible: (HomeRowChoice) -> Boolean = {
            true
        },
    ): HomeSettings = copy(rows = arranged(libraries).swapped(by, { it.id == id }) { !it.isLatestSlot && visible(it) })

    /** [homeRows] with the general "New in" entry kept, so libraries added later have their place. */
    private fun arranged(libraries: List<String>): List<HomeRowChoice> {
        val saved = (rows.filter { it.row != null } + DefaultHomeRows)
            .distinctBy { it.id }
            .filter { it.row != HomeRow.Latest || it.library == null || it.library in libraries }
        val own = saved.mapNotNullTo(HashSet()) { it.library }
        val fresh = libraries.filter { it !in own }.map { HomeRowChoice(HomeRow.Latest, library = it) }
        return saved.flatMap { if (it.isLatestSlot) fresh + it else listOf(it) }
    }
}

/** One entry of a list the profile orders and switches on and off, e.g. a "My media" card. */
@Serializable
data class Choice(val id: String = "", val shown: Boolean = true)

/** The entries of [available] (ids, in their default order): the order picked, entries not in it last. */
fun List<Choice>.arranged(available: List<String>): List<Choice> =
    (filter { it.id in available } + available.map { Choice(it) }).distinctBy { it.id }

fun List<Choice>.withShown(
    id: String,
    shown: Boolean,
    available: List<String>,
): List<Choice> = arranged(available).map { if (it.id == id) it.copy(shown = shown) else it }

/** The entry [id] swapped with its neighbour [by] steps away (-1 up, 1 down). */
fun List<Choice>.withMoved(
    id: String,
    by: Int,
    available: List<String>,
    /** The entries the list shows; a swap skips the others, e.g. recordings on a server without Live TV. */
    visible: (Choice) -> Boolean = { true },
): List<Choice> = arranged(available).swapped(by, { it.id == id }, visible)

/** Top navigation and the favorites page (Settings › Appearance). */
@Serializable
data class NavigationSettings(
    /** The entries between search and settings: "Home", a library kind's name or "Favorites". */
    val entries: List<Choice> = emptyList(),
    /** The rows of the favorites page: [FavoriteRow] names. */
    val favoriteRows: List<Choice> = emptyList(),
)

/** The rows of the favorites page, in their default order. */
@Serializable
enum class FavoriteRow { Movies, Shows, Episodes, Albums, Artists, Songs, Recordings }

/**
 * The entry matching [which] swapped with the nearest entry [by] steps away
 * (-1 before, 1 after) that is a [target]; unchanged at either end.
 */
private fun <T> List<T>.swapped(
    by: Int,
    which: (T) -> Boolean,
    target: (T) -> Boolean,
): List<T> {
    val from = indexOfFirst(which)
    if (from < 0 || by == 0) return this
    val step = if (by < 0) -1 else 1
    var to = from + step
    while (to in indices && !target(this[to])) to += step
    if (to !in indices) return this
    return toMutableList().apply { this[from] = this[to].also { this[to] = this[from] } }
}

/** The rows of the home screen below the spotlight; each shows only when it has something in it. */
@Serializable
enum class HomeRow {
    ContinueWatching,
    Favorites,
    Activity,

    /** The user's own Seerr requests; switched off until picked. */
    Requests,
    Latest,
    RecentAlbums,
    FavoriteSongs,
    Libraries,
    LiveTvOnNow,
    LiveTvChannels,
    Recordings,
}

/** One home row, switched on or off. */
@Serializable
data class HomeRowChoice(
    /** Null for a row of a later version, read back after a downgrade; such rows are dropped. */
    val row: HomeRow? = null,
    val shown: Boolean = true,
    /** "New in" of this library (id). Without one it marks where libraries without an entry of their own go. */
    val library: String? = null,
) {
    /** Names the row in the settings, e.g. "Latest:<library id>". */
    val id: String get() = row?.name.orEmpty() + library?.let { ":$it" }.orEmpty()

    internal val isLatestSlot: Boolean get() = row == HomeRow.Latest && library == null
}

private val DefaultHomeRows = HomeRow.entries.map { HomeRowChoice(it, shown = it != HomeRow.Requests) }

@Serializable
enum class SpotlightSource { ContinueWatching, RecentlyAdded, Favorites, Random, Recordings }

/**
 * The chosen spotlight sources, stored by name. A name this version does not know
 * (from a newer one) is left out instead of failing the whole settings file.
 */
internal object SpotlightSourcesSerializer : KSerializer<Set<SpotlightSource>> {
    private val names = SetSerializer(String.serializer())

    override val descriptor: SerialDescriptor = names.descriptor

    override fun serialize(encoder: Encoder, value: Set<SpotlightSource>) =
        encoder.encodeSerializableValue(names, value.mapTo(LinkedHashSet()) { it.name })

    override fun deserialize(decoder: Decoder): Set<SpotlightSource> {
        val known = SpotlightSource.entries.associateBy { it.name }
        return decoder.decodeSerializableValue(names).mapNotNullTo(LinkedHashSet()) { known[it] }
    }
}

@Serializable
enum class SpotlightType { All, Movies, Shows }

@Serializable
enum class SpotlightCount(val count: Int) { N3(3), N5(5), N7(7), N10(10) }

/** Time until the spotlight moves on; [Off] stays on the first title. */
@Serializable
enum class SpotlightRotation(val seconds: Int) { Off(0), S6(6), S9(9), S15(15) }

@Serializable
data class PlaybackSettings(
    /** Theme song quietly behind the detail page of movies and shows. */
    val themeSongs: Boolean = true,
    val upNext: UpNextChoice = UpNextChoice.WithCredits,
    val trailerAutoNext: Boolean = true,
    /** Subtitle language for trailers, "" for off (default: they show only when picked). Set in the trailer's subtitle menu. */
    val trailerSubtitles: String = "",
    /** The TV switches to the video's frame rate while it plays, so 24p films do not judder on 60 Hz. */
    val matchFrameRate: Boolean = true,
    val seekBack: SeekStep = SeekStep.S10,
    val seekForward: SeekStep = SeekStep.S30,
    val maxBitrate: MaxBitrate = MaxBitrate.Auto,
    val segments: Map<SegmentKind, SegmentAction> = SegmentPolicy.DefaultActions,
    val skipButtonHide: SkipButtonHide = SkipButtonHide.S10,
    val upNextCollapse: UpNextCollapse = UpNextCollapse.Off,
    val stillWatching: StillWatchingLimit = StillWatchingLimit.E3,
    val audioChannels: AudioChannels = AudioChannels.Auto,
    val hdAudio: HdAudioOutput = HdAudioOutput.Glacier,
    val dolbyVisionProfile7: DolbyVisionProfile7Choice = DolbyVisionProfile7Choice.DolbyVision,
    val subtitleBurnIn: SubtitleBurnIn = SubtitleBurnIn.Auto,
) {
    val segmentPolicy: SegmentPolicy get() = SegmentPolicy(SegmentPolicy.DefaultActions + segments, upNext.mode)
}

/** When the "Up next" card appears (design options). */
@Serializable
enum class UpNextChoice(val mode: UpNextMode) {
    Off(UpNextMode.Off),
    WithCredits(UpNextMode.WithCredits),
    S10(UpNextMode.Before(10_000)),
    S15(UpNextMode.Before(15_000)),
    S20(UpNextMode.Before(20_000)),
    S30(UpNextMode.Before(30_000)),
    S40(UpNextMode.Before(40_000)),
    S50(UpNextMode.Before(50_000)),
    M1(UpNextMode.Before(60_000)),
}

/** Time the skip button stays over the bare picture before it fades away; [Off] keeps it. */
@Serializable
enum class SkipButtonHide(val ms: Long) { Off(0), S5(5_000), S10(10_000), S15(15_000), S30(30_000) }

/** Time the "Up next" card stays over the bare picture before it shrinks to its countdown; [Off] keeps it. */
@Serializable
enum class UpNextCollapse(val ms: Long) { Off(0), S5(5_000), S10(10_000), S15(15_000), S30(30_000) }

/**
 * When the player asks "Are you still watching?" at the end of an episode: after [episodes] finished episodes
 * without a key press, or after [minutes] without one and at least two finished episodes. [Off] never asks.
 */
@Serializable
enum class StillWatchingLimit(val episodes: Int, val minutes: Int) { Off(0, 0), E3(3, 90), E5(5, 150), E8(8, 240) }

/** Remote Left/Right, the OSD skip buttons and the music player's seek. */
@Serializable
enum class SeekStep(val ms: Long) {
    S5(5_000),
    S10(10_000),
    S15(15_000),
    S30(30_000),
    S60(60_000),
    ;

    companion object {
        val Back = listOf(S5, S10, S15, S30)
        val Forward = listOf(S10, S15, S30, S60)
    }
}

/** Cap for transcoded streams; direct play is not limited by it. */
@Serializable
enum class MaxBitrate(val bitsPerSecond: Int?) {
    Auto(null),
    M120(120_000_000),
    M80(80_000_000),
    M60(60_000_000),
    M40(40_000_000),
    M20(20_000_000),
    M10(10_000_000),
    M4(4_000_000),
    M1_5(1_500_000),
}

/** Most audio channels the server may send; more are downmixed. */
@Serializable
enum class AudioChannels(val max: Int?) {
    Auto(null),
    Stereo(2),
    Surround51(6),
    Surround71(8),
}

/**
 * How Dolby Vision profile 7 (UHD Blu-ray) plays where the decoder takes
 * profile 8 but not 7; with neither it always plays as HDR10.
 */
@Serializable
enum class DolbyVisionProfile7Choice {
    /** Rewritten as profile 8.1: Dolby Vision without the enhancement layer. */
    DolbyVision,

    /** The HDR10 base layer. */
    Hdr10,
}

/** How TrueHD and DTS-HD reach the receiver. */
@Serializable
enum class HdAudioOutput {
    /**
     * Glacier packs IEC 61937 bursts itself, where HDMI takes them: the whole
     * stream, also where Android sends only the DTS core. Elsewhere as [Android].
     */
    Glacier,

    /** Android passes the bitstream on, or the device decodes it. */
    Android,

    /**
     * As [Glacier], and the server converts to E-AC-3 (or what the receiver
     * takes) each of the two that neither Android nor Glacier can send as a
     * bitstream: no Atmos, but surround where the device sends PCM in stereo only.
     */
    ServerEac3,
}

/** Look of text subtitles (not ASS, which brings its own styles). */
@Serializable
data class SubtitleStyle(
    val mode: SubtitleStyleMode = SubtitleStyleMode.Auto,
    val size: SubtitleSize = SubtitleSize.Small,
    /** The bold switch of earlier versions; only read, as the default of [weight]. */
    @SerialName("bold") val legacyBold: Boolean = false,
    val weight: SubtitleWeight = if (legacyBold) SubtitleWeight.Bold else SubtitleWeight.Regular,
    val font: SubtitleFont = SubtitleFont.Default,
    val color: SubtitleColor = SubtitleColor.White,
    val background: SubtitleBackground = SubtitleBackground.None,
    val edge: SubtitleEdge = SubtitleEdge.None,
    val position: SubtitlePosition = SubtitlePosition.Bottom1,
)

@Serializable
enum class SubtitleStyleMode {
    /** Native when the Android caption settings are switched on, else custom. */
    Auto,
    Custom,
    Native,
}

/** Text height as a share of the picture height. */
@Serializable
enum class SubtitleSize(val fraction: Float) {
    XSmall(0.035f),
    Small(0.043f),
    Normal(0.0533f),
    Large(0.065f),
    XLarge(0.08f),
}

/** Variable weights of the Glacier font; system fonts use their nearest cut. */
@Serializable
enum class SubtitleWeight(val value: Int) { Regular(400), Medium(500), SemiBold(600), Bold(700) }

/**
 * [Default] is the Glacier font; the others are the system families Android's
 * own caption settings offer; a device without one draws sans-serif instead.
 */
@Serializable
enum class SubtitleFont(val family: String?) {
    Default(null),
    Sans("sans-serif"),
    Condensed("sans-serif-condensed"),
    Serif("serif"),
    Monospace("monospace"),
    SerifMonospace("serif-monospace"),
    Casual("casual"),
    Cursive("cursive"),
    SmallCaps("sans-serif-smallcaps"),
}

@Serializable
enum class SubtitleColor(val argb: Long) {
    White(0xFFFFFFFF),
    Grey(0xFFBFC6CE),
    Yellow(0xFFFFE66D),
    Amber(0xFFFFB74D),
    Green(0xFF9BE89B),
    Cyan(0xFF7FE3F0),
    IceBlue(0xFFCFE8FF),
    Pink(0xFFF7A8D8),
}

/** Box behind each line, for pictures too bright for an outline. */
@Serializable
enum class SubtitleBackground(val argb: Long) { None(0x00000000), Translucent(0x99000000), Solid(0xFF000000) }

@Serializable
enum class SubtitleEdge { None, Raised, Depressed, Outline, Shadow }

/** Text line for subtitles without a position of their own: negative lines count from the bottom. */
@Serializable
enum class SubtitlePosition(val line: Int) {
    Bottom1(-1),
    Bottom2(-2),
    Bottom3(-3),
    Bottom5(-5),
    Top1(1),
}

/** What identifies a track across titles: language and kind, not the index. */
@Serializable
data class TrackKey(
    val language: String?,
    val forced: Boolean = false,
    val hearingImpaired: Boolean = false,
    val title: String? = null,
)

@Serializable
data class LastTracks(
    val audio: TrackKey? = null,
    val subtitle: TrackKey? = null,
    /** Subtitles were switched off; [subtitle] is null then. */
    val subtitlesOff: Boolean = false,
)

/**
 * Settings › Activity. [avatars] shows who watched a title on its card, [detail] on its detail page and in the player's
 * info. [hiddenUsers] holds the excluded user ids, so people who join later show by default. [hiddenUserNames] keeps
 * the name of each hidden person (id to name), so they can be listed and switched on again once they left the feed.
 */
@Serializable
data class ActivitySettings(
    val avatars: Boolean = true,
    val detail: Boolean = true,
    val hiddenUsers: Set<String> = emptySet(),
    val hiddenUserNames: Map<String, String> = emptyMap(),
) {
    /** Hides the person [id] and remembers their [name]. */
    fun hide(id: String, name: String) =
        copy(hiddenUsers = hiddenUsers + id, hiddenUserNames = hiddenUserNames + (id to name))

    /** Shows the person [id] again and forgets their name. */
    fun show(id: String) = copy(hiddenUsers = hiddenUsers - id, hiddenUserNames = hiddenUserNames - id)
}
