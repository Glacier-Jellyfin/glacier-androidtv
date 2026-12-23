package io.github.glacier_jellyfin.androidtv.core.data.playback

import io.github.glacier_jellyfin.androidtv.core.log.Log
import java.net.URI

private const val TAG = "Playback"

private val SUBTITLES_GROUP = Regex(""",SUBTITLES="[^"]*"""")
private val BANDWIDTH = Regex("[:,]BANDWIDTH=(\\d+)")
private val RESOLUTION = Regex("RESOLUTION=([0-9x]+)")
private val PLAY_SESSION = Regex("[?&]PlaySessionId=([^&]+)", RegexOption.IGNORE_CASE)
private val CODECS = Regex("""CODECS="([^"]*)"""")

internal class Tier(
    val info: String,
    val url: String,
    val bandwidth: Long,
    val codec: String?,
    val main: Boolean,
    val height: Int?,
    /** From the variant's address; the server's job of this tier is named by it. */
    val playSessionId: String?,
    /** The tier as it was asked for: the size the server delivers (see [height]) can differ from it. */
    val resolution: StreamBudget.Resolution?,
)

/** [sessions] and [resolutions] are keyed by the tier's BANDWIDTH in [playlist], which is how the player knows a tier. */
internal class BuiltLadder(
    val playlist: String,
    val sessions: Map<Int, String>,
    val resolutions: Map<Int, StreamBudget.Resolution>,
    /** The height the server delivered for each tier asked for (null when its playlist does not say). */
    val deliveredHeights: Map<StreamBudget.Resolution, Int?>,
)

/** The one variant in [lines] of the server's master playlist at [masterUrl], with its address made absolute. */
internal fun parseTier(
    masterUrl: String,
    lines: List<String>,
    main: Boolean,
    label: String,
    resolution: StreamBudget.Resolution?,
): Tier? {
    val at = lines.indexOfFirst { it.startsWith("#EXT-X-STREAM-INF:") }
    val uri = lines.drop(at + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") }
    if (at < 0 || uri == null) {
        Log.w(
            TAG,
            "Tier of $label dropped: master playlist without a variant, first lines: " +
                lines.take(6).joinToString(" | ").take(400),
        )
        return null
    }
    // The subtitle group the line names is not part of the joined playlist.
    val info = lines[at].replace(SUBTITLES_GROUP, "")
    return Tier(
        info = info,
        url = URI(masterUrl).resolve(uri).toString(),
        bandwidth = BANDWIDTH.find(info)?.groupValues?.get(1)?.toLongOrNull() ?: 0,
        codec = CODECS.find(info)?.groupValues?.get(1)?.substringBefore(',')?.substringBefore('.'),
        main = main,
        height = RESOLUTION.find(info)?.groupValues?.get(1)?.substringAfter('x')?.toIntOrNull(),
        playSessionId = PLAY_SESSION.find(uri)?.groupValues?.get(1),
        resolution = resolution,
    )
}

/** The master playlist of the [tiers] that answered; null when fewer than two have the codec of the main one. */
internal fun joinTiers(tiers: List<Tier>): BuiltLadder? {
    val codec = tiers.firstOrNull { it.main }?.codec ?: tiers.firstOrNull()?.codec
    val fitting = tiers.filter { it.codec == codec }
    if (fitting.size < 2) {
        Log.i(TAG, "No tiers for this stream: ${tiers.size} answered, ${fitting.size} with the main codec")
        return null
    }
    Log.i(
        TAG,
        "Tiers: " + fitting.joinToString {
            "${RESOLUTION.find(it.info)?.groupValues?.get(1) ?: "?"} (${StreamBudget.describe(it.bandwidth)}, " +
                "asked ${it.resolution?.let { r -> "${r.width ?: "?"}x${r.height}" }})"
        },
    )
    // Segments start on a keyframe (the server forces one at every segment), which Media3 only assumes with this tag:
    // without it the first segment of a new tier overlaps the last of the old one and is loaded twice.
    val playlist = "#EXTM3U\n#EXT-X-INDEPENDENT-SEGMENTS\n" + fitting.joinToString("") { "${it.info}\n${it.url}\n" }
    return BuiltLadder(
        playlist,
        fitting.mapNotNull { tier -> tier.playSessionId?.let { tier.bandwidth.toInt() to it } }.toMap(),
        fitting.mapNotNull { tier -> tier.resolution?.let { tier.bandwidth.toInt() to it } }.toMap(),
        fitting.mapNotNull { tier -> tier.resolution?.let { it to tier.height } }.toMap(),
    )
}
