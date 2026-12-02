package io.github.glacier_jellyfin.androidtv.core.data.settings

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** One subtitle track of one file: the server's media source id and the subtitle's stream index. */
data class SubtitleOffsetKey(val mediaSourceId: String, val streamIndex: Int) {
    internal val stored: String get() = "$mediaSourceId/$streamIndex"
}

/** One remembered timing. [key] is the [SubtitleOffsetKey] as text. */
@Serializable
data class SubtitleOffsetEntry(val key: String, val offsetMs: Long)

/** The remembered timings, least recently set first and most recently set last. */
@Serializable
data class SubtitleOffsetState(val entries: List<SubtitleOffsetEntry> = emptyList())

internal const val MAX_SUBTITLE_OFFSET_MS = 30_000L
internal const val MAX_SUBTITLE_OFFSET_ENTRIES = 500

internal fun SubtitleOffsetState.offsetOf(key: String): Long = entries.lastOrNull { it.key == key }?.offsetMs ?: 0L

/**
 * Remembers [offsetMs] for [key] as the most recent entry. The value is clamped to 30 seconds either way.
 * 0 removes the entry. The oldest entries go once there are more than 500.
 */
internal fun SubtitleOffsetState.withOffset(key: String, offsetMs: Long): SubtitleOffsetState {
    val rest = entries.filterNot { it.key == key }
    val clamped = offsetMs.coerceIn(-MAX_SUBTITLE_OFFSET_MS, MAX_SUBTITLE_OFFSET_MS)
    if (clamped == 0L) return copy(entries = rest)
    return copy(entries = (rest + SubtitleOffsetEntry(key, clamped)).takeLast(MAX_SUBTITLE_OFFSET_ENTRIES))
}

/** Plain JSON: a timing is not secret. */
object SubtitleOffsetSerializer : Serializer<SubtitleOffsetState> {

    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = SubtitleOffsetState()

    override suspend fun readFrom(input: InputStream): SubtitleOffsetState {
        val text = input.readBytes().decodeToString()
        if (text.isBlank()) return defaultValue
        return try {
            json.decodeFromString(SubtitleOffsetState.serializer(), text)
        } catch (e: SerializationException) {
            throw CorruptionException("Cannot parse subtitle offsets", e)
        }
    }

    override suspend fun writeTo(t: SubtitleOffsetState, output: OutputStream) {
        output.write(json.encodeToString(SubtitleOffsetState.serializer(), t).encodeToByteArray())
    }
}

/**
 * The subtitle timing the viewer set for a subtitle track of a file, so the next playback starts with it.
 *
 * It stays on this device and is shared by all profiles, because the timing belongs to the file and not to a
 * person. It is kept apart from the settings on purpose, so it is neither synced to the server nor part of the
 * settings backup. Only the 500 most recently set timings are kept, so the file stays small.
 */
@Singleton
class SubtitleOffsets @Inject constructor(private val store: DataStore<SubtitleOffsetState>) {

    /** The remembered offset in ms, 0 when none. A pure read, it does not count as use. */
    suspend fun get(key: SubtitleOffsetKey): Long = store.data.first().offsetOf(key.stored)

    /** Remembers [offsetMs] for [key]. 0 removes the entry. Keeps the 500 most recently used entries. */
    suspend fun set(key: SubtitleOffsetKey, offsetMs: Long) {
        store.updateData { it.withOffset(key.stored, offsetMs) }
    }
}
