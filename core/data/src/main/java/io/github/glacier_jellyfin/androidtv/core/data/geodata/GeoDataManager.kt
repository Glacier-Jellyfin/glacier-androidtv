package io.github.glacier_jellyfin.androidtv.core.data.geodata

import android.annotation.SuppressLint
import io.github.glacier_jellyfin.androidtv.core.log.Log
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Why a place pack is not there. */
enum class GeoFailure {
    /** The download could not be reached or broke off. */
    Network,

    /** The file does not match the pinned SHA-256. */
    Checksum,

    /** The device has too little free space, or could not write or unpack the file. */
    Storage,

    /** Anything else, for example a pack that is not of format v1, v2 or v3. */
    Other,
}

/** What the "Place names" setting is doing. */
sealed interface GeoDataState {
    /** The setting is off; nothing is stored. */
    object Off : GeoDataState

    /**
     * The pack of [level] is being fetched: [bytes] of [total] so far ([total] is the size the table promises). For a
     * finer level than the bundled one, [fallbackActive] says that lookups meanwhile use another pack: the pack of the
     * previous language, else the bundled one.
     */
    data class Downloading(
        val level: Int,
        val bytes: Long,
        val total: Long,
        val fallbackActive: Boolean = false,
    ) : GeoDataState {
        /** 0..1 */
        val progress: Float get() = if (total <= 0) 0f else (bytes.toFloat() / total).coerceIn(0f, 1f)
    }

    /** The pack of [level] in the UI language is on the device and lookups work; [bytesOnDisk] is its unpacked size. */
    data class Ready(val level: Int, val bytesOnDisk: Long) : GeoDataState

    /**
     * The pack of [level] could not be fetched; [GeoDataManager.ensure] tries again. [usingFallback]: lookups use
     * another pack meanwhile, see [Downloading.fallbackActive].
     */
    data class Failed(
        val level: Int,
        val reason: GeoFailure,
        val usingFallback: Boolean = false,
    ) : GeoDataState
}

/** Where the chosen level is kept: device-wide, see `AccountState.placeNamesLevel`. */
interface GeoDataSettings {
    /** The minimum number of inhabitants of the chosen pack (0: all places); null while the setting is off. */
    val level: Flow<Int?>

    suspend fun currentLevel(): Int?

    suspend fun setLevel(level: Int?)
}

/**
 * Offline place names for photos: owns the "Place names" setting, the pack files in `filesDir/geodata` and the
 * lookup. A pack `places-<level>-<language>.bin.gz` is fetched from a [PackSource], its SHA-256 is checked before
 * anything is unpacked, then it is unpacked to a temporary file and moved to
 * `places-<level>-<language>-<sha prefix>.bin` in one step, so a file with that name is always complete, and a changed
 * pinned checksum makes the pack be unpacked or fetched again.
 *
 * The pack of [GeoPacks.BUNDLED_LEVEL] is an asset of the APK, holds all languages and is only unpacked, never
 * downloaded: no network is touched for it. A finer level exists once per language and only the pack of the UI
 * language ([language], by default the default locale) is downloaded. Until it is ready (or when it failed) lookups use
 * a fallback: the downloaded pack of the same level in the previous language if there is one, else the bundled pack.
 * Once the pack is ready the fallback file is deleted, so at most one downloaded pack is kept. A changed UI language is
 * noticed by [ensure]. Off deletes all unpacked and downloaded files.
 *
 * At most one fetch runs. [ensure] (call it at app start and when the photo viewer opens) starts it again when the
 * setting is on and the pack is missing, for example after a failure or when the app was killed meanwhile.
 */
// The free space only has to say whether a download fits; clearable cache is no help here.
@SuppressLint("UsableSpace")
class GeoDataManager internal constructor(
    private val dir: File,
    private val settings: GeoDataSettings,
    /** Where finer packs are downloaded from. */
    private val source: PackSource,
    /** Where the pack of [GeoPacks.BUNDLED_LEVEL] comes from: the APK assets. */
    private val bundled: PackSource,
    private val packs: List<GeoPack>,
    /** The language tag of the UI language (`de`, `pt-BR`, `zh-Hans-CN`), asked at every [ensure]. */
    private val language: () -> String = { Locale.getDefault().toLanguageTag() },
    /** True while a debug test server is set: the SHA-256 then comes from `<file>.sha256` of that server. */
    private val checksumFromSource: () -> Boolean,
    private val scope: CoroutineScope,
    /** Bytes the device can still store in a directory. */
    private val freeSpace: (File) -> Long = { it.usableSpace },
) {
    private val _state = MutableStateFlow<GeoDataState>(GeoDataState.Off)

    val state: StateFlow<GeoDataState> = _state.asStateFlow()

    /** The chosen level, null while off. */
    val level: Flow<Int?> get() = settings.level

    private val lock = Mutex()
    private var job: Job? = null
    private var jobPack: GeoPack? = null

    /** The pack whose file answers lookups now, null if none does. Written together with [_state]. */
    @Volatile
    private var usable: GeoPack? = null

    private val readerLock = Any()

    /** The file name of the pack that is mapped and the mapped pack. */
    private var reader: Pair<String, PlacePack>? = null
    private val cache = object : LinkedHashMap<String, Place?>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Place?>) = size > CACHE_SIZE
    }

    private val bundledPack get() = packs.firstOrNull { it.level == GeoPacks.BUNDLED_LEVEL }

    /** Changes the setting ([level] null: off): deletes the other packs and starts the download when needed. */
    suspend fun setLevel(level: Int?) {
        require(level == null || packs.any { it.level == level }) { "No pack for level $level" }
        settings.setLevel(level)
        reconcile()
    }

    /** Brings the files in line with the setting; fetches in the background when the pack is missing. */
    suspend fun ensure() {
        reconcile()
    }

    /** [ensure] from a place without a coroutine, such as `Application.onCreate`. */
    fun start() {
        scope.launch { reconcile() }
    }

    /**
     * The place nearest to the photo, in [language] where the pack has names in it. Null when the setting is off, no
     * pack is usable yet, or nothing is within 50 km. Runs on the I/O dispatcher.
     */
    suspend fun lookup(
        lat: Double,
        lon: Double,
        language: String = Locale.getDefault().toLanguageTag(),
    ): Place? = withContext(Dispatchers.IO) {
        val used = usable ?: return@withContext null
        val cell = "${(lat * CACHE_SCALE).roundToLong()}/${(lon * CACHE_SCALE).roundToLong()}"
        val key = "${fileOf(used).name}/$language/$cell"
        synchronized(cache) { if (cache.containsKey(key)) return@withContext cache[key] }
        val pack = openReader(used) ?: return@withContext null
        val started = System.nanoTime()
        val place = try {
            pack.nearest(lat, lon, language)
        } catch (e: BrokenPackException) {
            broken(used, e)
            return@withContext null
        }
        synchronized(cache) { cache[key] = place }
        // Lets the lookup time be measured on a device: adb logcat -s GeoData
        ignoreErrors { Log.d(TAG, "Lookup in ${used.file} took ${(System.nanoTime() - started) / 1000} us") }
        place
    }

    /** Publishes [state] and the pack that answers lookups with it: the chosen one when ready, else a fallback. */
    private fun publish(state: GeoDataState, usablePack: GeoPack?) {
        usable = usablePack
        _state.value = state
    }

    /** Test hook: waits for a running fetch to end. */
    internal suspend fun awaitIdle() {
        job?.join()
    }

    private fun openReader(pack: GeoPack): PlacePack? = synchronized(readerLock) {
        val file = fileOf(pack)
        reader?.takeIf { it.first == file.name }?.let { return it.second }
        try {
            PlacePack.open(file).also { reader = file.name to it }
        } catch (e: BrokenPackException) {
            broken(pack, e)
            null
        } catch (e: IOException) {
            warn("Cannot open the place pack", e)
            null
        }
    }

    /** The file is no pack: drop it and fetch it again. */
    private fun broken(pack: GeoPack, error: Exception) {
        warn("Place pack ${pack.file} is broken, fetching it again", error)
        dropReader()
        fileOf(pack).delete()
        scope.launch { reconcile() }
    }

    private fun dropReader() {
        synchronized(readerLock) { reader = null }
        synchronized(cache) { cache.clear() }
    }

    private suspend fun reconcile() = withContext(Dispatchers.IO) {
        lock.withLock {
            val level = settings.currentLevel()
            val pack = level?.let { GeoPacks.packFor(it, language(), packs) }
            val running = job
            if (running?.isActive == true && jobPack == pack) return@withLock
            running?.cancelAndJoin()
            job = null
            jobPack = null
            if (level == null || pack == null) {
                dropReader()
                clean(keep = emptySet())
                publish(if (level == null) GeoDataState.Off else GeoDataState.Failed(level, GeoFailure.Other), null)
                return@withLock
            }
            val target = fileOf(pack)
            if (isComplete(target)) {
                // The pack of the UI language replaces the bundled one and the pack of a previous language for good.
                if (reader?.first != target.name) dropReader()
                clean(keep = setOf(target))
                publish(GeoDataState.Ready(level, target.length()), pack)
                return@withLock
            }
            target.delete()
            val fallback = fallbackOf(pack)
            val fallbackFile = fallback?.let(::fileOf)
            clean(keep = setOfNotNull(target, fallbackFile))
            if (reader?.first != fallbackFile?.name) dropReader()
            val fallbackReady = fallbackFile?.let(::isComplete) == true
            publish(
                GeoDataState.Downloading(level, 0, pack.size, fallbackReady),
                fallback.takeIf { fallbackReady },
            )
            jobPack = pack
            job = scope.launch { fetch(pack, target, fallback) }
        }
    }

    /**
     * The pack that answers lookups while [pack] is fetched: the complete pack of the same level in another language
     * that is on the device (the UI language changed), else the bundled pack. None for the bundled pack itself.
     */
    private fun fallbackOf(pack: GeoPack): GeoPack? {
        if (pack.level == GeoPacks.BUNDLED_LEVEL) return null
        val sibling = packs.firstOrNull {
            it.level == pack.level && it.language != null && it.language != pack.language && isComplete(fileOf(it))
        }
        return sibling ?: bundledPack
    }

    private fun isComplete(file: File): Boolean {
        if (!file.isFile) return false
        return try {
            PlacePack.check(file)
            true
        } catch (e: IOException) {
            warn("Place pack on disk is unusable", e)
            false
        }
    }

    /** Deletes everything in the geodata directory except [keep]: other packs and leftovers of interrupted fetches. */
    private fun clean(keep: Set<File>) {
        dir.listFiles()?.forEach { if (it !in keep) it.deleteRecursively() }
    }

    private fun fileOf(pack: GeoPack): File {
        val language = pack.language?.let { "-$it" }.orEmpty()
        return File(dir, "places-${pack.level}$language-${pack.sha256.take(SHA_PREFIX)}.bin")
    }

    private suspend fun fetch(
        pack: GeoPack,
        target: File,
        fallback: GeoPack?,
    ) {
        if (pack.level == GeoPacks.BUNDLED_LEVEL) {
            val failure = install(pack, target, bundled) { done ->
                _state.value = GeoDataState.Downloading(pack.level, done, pack.size)
            }
            if (failure != null) {
                publish(GeoDataState.Failed(pack.level, failure), null)
            } else {
                publish(GeoDataState.Ready(pack.level, target.length()), pack)
            }
            return
        }
        // Lookups use the fallback while the pack of the UI language comes in.
        val fallbackFile = fallback?.let(::fileOf)
        if (fallback != null && fallbackFile != null) {
            val needsUnpacking = fallback.level == GeoPacks.BUNDLED_LEVEL && !isComplete(fallbackFile)
            if (needsUnpacking) install(fallback, fallbackFile, bundled) {}
        }
        val fallbackReady = fallbackFile != null && isComplete(fallbackFile)
        val usableFallback = fallback.takeIf { fallbackReady }
        publish(GeoDataState.Downloading(pack.level, 0, pack.size, fallbackReady), usableFallback)
        val failure = install(pack, target, source) { done ->
            _state.value = GeoDataState.Downloading(pack.level, done, pack.size, fallbackReady)
        }
        if (failure != null) {
            publish(GeoDataState.Failed(pack.level, failure, fallbackReady), usableFallback)
            return
        }
        // Lookups switch to the new file first, then the old one goes.
        publish(GeoDataState.Ready(pack.level, target.length()), pack)
        dropReader()
        fallbackFile?.delete()
    }

    /**
     * Fetches [pack] from [from], checks it, unpacks it and moves it to [target]; null on success, else why not.
     * Temporary files are gone afterwards, whatever happens.
     */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun install(
        pack: GeoPack,
        target: File,
        from: PackSource,
        onProgress: (Long) -> Unit,
    ): GeoFailure? {
        dir.mkdirs()
        // The download and the unpacked file exist side by side for a moment.
        if (freeSpace(dir) < pack.size + pack.rawSize + SPACE_MARGIN) {
            warn("Not enough storage for ${pack.file}", null)
            return GeoFailure.Storage
        }
        val partial = File(dir, pack.file + PART)
        val unpacked = File(dir, target.name + TMP)
        return try {
            val expected = if (from === source && checksumFromSource()) readChecksum(from, pack) else pack.sha256
            if (download(from, pack, partial, onProgress) != expected.lowercase()) {
                throw GeoException(GeoFailure.Checksum, "SHA-256 of ${pack.file} does not match")
            }
            unpack(partial, unpacked)
            partial.delete()
            move(pack, unpacked, target)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: GeoException) {
            warn("Place pack ${pack.file} failed: ${e.message}", e.cause)
            e.reason
        } catch (e: Exception) {
            warn("Place pack ${pack.file} failed", e)
            GeoFailure.Other
        } finally {
            partial.delete()
            unpacked.delete()
        }
    }

    private fun move(
        pack: GeoPack,
        unpacked: File,
        target: File,
    ) {
        try {
            PlacePack.check(unpacked)
        } catch (e: BrokenPackException) {
            throw GeoException(GeoFailure.Other, "${pack.file} is not a place pack", e)
        }
        try {
            Files.move(unpacked.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (e: IOException) {
            throw GeoException(GeoFailure.Storage, "Cannot store ${target.name}", e)
        }
    }

    private fun readChecksum(from: PackSource, pack: GeoPack): String = try {
        from.open(pack.file + ".sha256").use { it.readBytes().toString(Charsets.US_ASCII) }
            .trim().substringBefore(' ').lowercase()
    } catch (e: IOException) {
        throw GeoException(GeoFailure.Network, "Cannot read the checksum of ${pack.file}", e)
    }

    /** Writes the asset to [partial] and returns its SHA-256 as lower-case hex. */
    @Suppress("ThrowsCount") // each step maps its failure to a reason
    private suspend fun download(
        from: PackSource,
        pack: GeoPack,
        partial: File,
        onProgress: (Long) -> Unit,
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val context = currentCoroutineContext()
        val input = try {
            from.open(pack.file)
        } catch (e: IOException) {
            throw GeoException(GeoFailure.Network, "Cannot fetch ${pack.file}", e)
        }
        input.use {
            val output = try {
                partial.outputStream()
            } catch (e: IOException) {
                throw GeoException(GeoFailure.Storage, "Cannot write ${partial.name}", e)
            }
            output.use {
                val buffer = ByteArray(BUFFER)
                var done = 0L
                var reported = 0L
                while (true) {
                    context.ensureActive()
                    val read = readChunk(input, buffer, pack.file)
                    if (read < 0) break
                    try {
                        output.write(buffer, 0, read)
                    } catch (e: IOException) {
                        throw GeoException(GeoFailure.Storage, "Cannot write ${partial.name}", e)
                    }
                    digest.update(buffer, 0, read)
                    done += read
                    if (done - reported >= PROGRESS_STEP) {
                        reported = done
                        onProgress(done)
                    }
                }
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Fills [buffer] from [input], looping over short reads. Returns the number of bytes read, which is less than
     * the buffer size only at the end of the stream, or -1 if the stream was already at its end.
     */
    private fun readChunk(
        input: InputStream,
        buffer: ByteArray,
        file: String,
    ): Int = try {
        var filled = 0
        while (filled < buffer.size) {
            val n = input.read(buffer, filled, buffer.size - filled)
            if (n < 0) break
            filled += n
        }
        if (filled == 0) -1 else filled
    } catch (e: IOException) {
        throw GeoException(GeoFailure.Network, "Download of $file interrupted", e)
    }

    @Suppress("NestedBlockDepth")
    private suspend fun unpack(gz: File, out: File) {
        val context = currentCoroutineContext()
        try {
            GZIPInputStream(gz.inputStream().buffered(BUFFER)).use { input ->
                out.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER)
                    while (true) {
                        context.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                }
            }
        } catch (e: IOException) {
            throw GeoException(GeoFailure.Storage, "Cannot unpack ${gz.name}", e)
        }
    }

    private class GeoException(
        val reason: GeoFailure,
        message: String,
        cause: Throwable? = null,
    ) : IOException(message, cause)

    // android.util.Log is not available in plain unit tests.
    private fun warn(message: String, error: Throwable?) {
        ignoreErrors { Log.w(TAG, message, error) }
    }

    private companion object {
        const val TAG = "GeoData"
        const val PART = ".part"
        const val TMP = ".tmp"
        const val BUFFER = 64 * 1024
        const val PROGRESS_STEP = 256 * 1024L
        const val CACHE_SIZE = 64
        const val SPACE_MARGIN = 50L * 1024 * 1024
        const val CACHE_SCALE = 1000.0
        const val SHA_PREFIX = 8
    }
}
