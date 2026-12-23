package io.github.glacier_jellyfin.androidtv.player

import android.os.SystemClock
import io.github.glacier_jellyfin.androidtv.core.data.playback.PlaybackSource
import io.github.glacier_jellyfin.androidtv.core.log.DebugOptions
import io.github.glacier_jellyfin.androidtv.core.log.Log
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/** The segment probe (debug): when it runs after the first picture. */
internal const val PROBE_DELAY_MS = 25_000L

/** How long a segment is, how many the probe asks for and, for old ones, how far back. */
private const val PROBE_SEGMENT_MS = 10_000L
private const val PROBE_COUNT = 6
private const val PROBE_OLD_BEHIND = 6

/**
 * Debug: asks the server for the next segments of the playing tier all at once and logs when each answers. If they answer
 * together, the wait is a fixed delay per request and loading ahead in parallel would fill the buffer; if one after the
 * other, the server hands them out at its own pace.
 *
 * [current] is the playing stream, buffered up to [bufferedToMs] of the title, [bufferedMs] ahead of the playback; both are
 * read from the player by the caller, on the main thread. The requests run on another.
 */
internal suspend fun probeSegments(
    current: PlaybackSource,
    bufferedToMs: Long,
    bufferedMs: Long,
) {
    val variant = current.ladder?.lines()?.firstOrNull { it.isNotBlank() && !it.startsWith("#") } ?: return
    val ahead = (bufferedToMs / PROBE_SEGMENT_MS).toInt()
    // Old segments exist already: how fast they are handed out tells the server's own delay per request.
    val next = if (DebugOptions.probeOld) maxOf(0, ahead - PROBE_OLD_BEHIND) else ahead
    try {
        withContext(Dispatchers.IO) {
            fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
                current.headers.forEach { (name, value) -> setRequestProperty(name, value) }
                connectTimeout = 15_000
                readTimeout = 60_000
            }
            val segments = open(variant).run { inputStream.bufferedReader().use { it.readLines() } }
                .filter { it.isNotBlank() && !it.startsWith("#") }
            val base = URI(variant)
            val t0 = SystemClock.elapsedRealtime()
            Log.i(
                "Probe",
                "asking for ${if (DebugOptions.probeOld) "old " else ""}segments $next to ${next + PROBE_COUNT - 1} at once, buffered $bufferedMs ms",
            )
            coroutineScope {
                (0 until PROBE_COUNT).map { k ->
                    async {
                        val connection = open(base.resolve(segments[next + k]).toString())
                        val code = connection.responseCode
                        val answered = SystemClock.elapsedRealtime() - t0
                        val bytes = connection.inputStream.use { it.readBytes().size }
                        Log.i(
                            "Probe",
                            "segment ${next + k}: answered after $answered ms, ${bytes / 1024} KiB, done after ${SystemClock.elapsedRealtime() - t0} ms (code $code)",
                        )
                    }
                }.awaitAll()
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // A debug aid: whatever goes wrong with it must not end the playback.
        Log.w("Probe", "failed: ${e.javaClass.simpleName} ${e.message}")
    }
}
