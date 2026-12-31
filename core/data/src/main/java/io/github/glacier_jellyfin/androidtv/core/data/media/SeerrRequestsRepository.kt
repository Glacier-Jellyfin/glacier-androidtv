package io.github.glacier_jellyfin.androidtv.core.data.media

import io.github.glacier_jellyfin.androidtv.core.data.Session
import io.github.glacier_jellyfin.androidtv.core.data.SessionManager
import io.github.glacier_jellyfin.androidtv.core.jellyfin.runSuspendCatching
import io.github.glacier_jellyfin.androidtv.core.log.Log
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.api.client.HttpMethod
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.model.api.ItemFields

/** Where an own request stands, as the user cares about it. */
enum class SeerrRequestState { Pending, Processing, PartlyAvailable, Failed, Declined, Available }

enum class SeerrWithdrawResult { Success, NotAllowed, Failed }

/** One of the signed-in user's Seerr requests. */
data class SeerrRequest(
    val id: Int,
    val tmdbId: Int,
    val type: SeerrMediaType,
    val title: String,
    val year: Int?,
    val posterUrl: String?,
    val createdAt: Instant?,
    val state: SeerrRequestState,
    val canRemove: Boolean,
    /** Season numbers asked for; empty for movies, closed requests and when they could not be read. */
    val seasons: List<Int> = emptyList(),
    val jellyfinId: UUID? = null,
    val libraryItem: MediaItem? = null,
)

private val OpenStates = setOf(
    SeerrRequestState.Pending,
    SeerrRequestState.Processing,
    SeerrRequestState.PartlyAvailable,
    SeerrRequestState.Failed,
)

/** The requests still waiting for something. */
fun List<SeerrRequest>.openRequests(): List<SeerrRequest> = filter { it.state in OpenStates }

/** The requests still waiting for approval, for the rows on the home screen and in the search. */
fun List<SeerrRequest>.pendingRequests(): List<SeerrRequest> = filter { it.state == SeerrRequestState.Pending }

/**
 * The signed-in user's own Seerr requests through the Jellyfin Enhanced plugin. Fails soft like
 * [ActivityRepository].
 *
 * Profiles with an age limit must not get requests. As with the Seerr search, the caller checks
 * `ParentalControl.lock.value.protection.restricts`; this class does not.
 */
@Singleton
class SeerrRequestsRepository @Inject constructor(
    private val sessions: SessionManager,
    private val seerr: SeerrRepository,
    private val ageFilter: AgeFilter,
) {
    private val mutex = Mutex()
    private val availability = FeedAvailability { System.currentTimeMillis() }
    private var userKey: String? = null
    private var cached: List<SeerrRequest>? = null
    private var cachedAt = 0L
    private var cachedRevision = 0

    /** Season numbers by request id; only successful lookups. */
    private val seasonsById = HashMap<Int, List<Int>>()

    private val _available = MutableStateFlow(false)

    /** What the last [mine] found for the current profile: false until known. */
    val available: StateFlow<Boolean> = _available.asStateFlow()

    /**
     * Counts up after a request was sent or withdrawn, and on [invalidate]: call [mine] again then.
     * As a StateFlow it also hands its current value to a new collector.
     */
    val changes: StateFlow<Int> get() = seerr.requestChanges

    /** Drops the cached requests. */
    fun invalidate() {
        seerr.requestsChanged()
    }

    /**
     * The newest 100 requests, newest first. Null when they cannot be read (not [available], or the
     * server or Seerr not reached), an empty list when there are none.
     */
    suspend fun mine(force: Boolean = false): List<SeerrRequest>? = withContext(Dispatchers.IO) {
        val session = sessions.session.value
        if (session == null) {
            _available.value = false
            return@withContext null
        }
        mutex.withLock {
            val key = "${session.server.id}/${session.user.userId}"
            if (key != userKey) {
                userKey = key
                cached = null
                seasonsById.clear()
                _available.value = false
            }
            val revision = changes.value
            val fresh = cachedRevision == revision && System.currentTimeMillis() - cachedAt < CACHE_MS
            cached?.takeIf { fresh && !force } ?: load(session, key, force)?.also {
                cached = it
                cachedAt = System.currentTimeMillis()
                // Read before loading: a change meanwhile makes this stale at once.
                cachedRevision = revision
            }
        }
    }

    /** Removes the request [id] in Seerr. */
    suspend fun withdraw(id: Int): SeerrWithdrawResult = withContext(Dispatchers.IO) {
        val session = sessions.session.value ?: return@withContext SeerrWithdrawResult.Failed
        val failure = runSuspendCatching { session.pluginRequest(HttpMethod.DELETE, "$PATH/$id") }
            .exceptionOrNull()
        if (failure != null) {
            Log.w(TAG, "Withdrawing request $id failed", failure)
            // A 404 means "user not linked" here, not "already gone".
            if ((failure as? InvalidStatusException)?.status != FORBIDDEN) {
                return@withContext SeerrWithdrawResult.Failed
            }
            // The plugin also answers 403 for a request that no longer exists, so the list is read again.
            invalidate()
            return@withContext SeerrWithdrawResult.NotAllowed
        }
        mutex.withLock {
            val current = cachedRevision == changes.value
            cached = cached?.filterNot { it.id == id }
            val revision = seerr.requestsChanged()
            if (current) cachedRevision = revision
        }
        SeerrWithdrawResult.Success
    }

    /** Call with [mutex] held. */
    private suspend fun load(
        session: Session,
        key: String,
        force: Boolean,
    ): List<SeerrRequest>? {
        if (!force && !availability.shouldAsk(key)) return null
        val linked = seerr.linked()
        if (linked != true) {
            if (linked == false) _available.value = false
            return null
        }
        val requests = fetch(session, key) ?: return null
        return hydrate(session, withSeasons(session, requests))
    }

    /** The rows as the plugin sends them; also settles [available]. */
    private suspend fun fetch(session: Session, key: String): List<SeerrRequest>? {
        val response = runSuspendCatching {
            session.pluginRequest(HttpMethod.GET, PATH, mapOf("take" to TAKE, "skip" to 0, "userOnly" to true))
        }
        val failure = response.exceptionOrNull()
        if (failure != null) {
            if (failure is InvalidStatusException && failure.status in Unavailable) {
                setAvailable(key, false)
            } else {
                Log.w(TAG, "Requests not loaded", failure)
            }
            return null
        }
        val requests = runSuspendCatching { parseRequests(response.getOrThrow()) }
            .onFailure { Log.w(TAG, "Requests unreadable", it) }
            .getOrNull() ?: return null
        setAvailable(key, true)
        return requests
    }

    private fun setAvailable(key: String, value: Boolean) {
        availability.record(key, value)
        _available.value = value
    }

    private suspend fun withSeasons(session: Session, requests: List<SeerrRequest>): List<SeerrRequest> =
        coroutineScope {
            val permits = Semaphore(LOOKUPS)
            val found = requests.filter { it.wantsSeasons && it.id !in seasonsById }
                .map { it.tmdbId }
                .distinct()
                .map { tmdbId ->
                    async {
                        permits.withPermit {
                            runSuspendCatching { seerr.requests(session, SeerrMediaType.Tv, tmdbId) }
                                .onFailure { Log.w(TAG, "Seasons of show $tmdbId not loaded", it) }
                                .getOrDefault(emptyList())
                        }
                    }
                }
                .awaitAll()
            found.flatten().forEach { if (it.seasons.isNotEmpty()) seasonsById[it.id] = it.seasons }
            requests.map { if (it.wantsSeasons) it.copy(seasons = seasonsById[it.id].orEmpty()) else it }
        }

    private val SeerrRequest.wantsSeasons: Boolean
        get() = type == SeerrMediaType.Tv &&
            state != SeerrRequestState.Declined && state != SeerrRequestState.Available

    /** Adds the library items; without them the list still shows. */
    private suspend fun hydrate(session: Session, requests: List<SeerrRequest>): List<SeerrRequest> {
        val ids = requests.mapNotNull { it.jellyfinId }.distinct()
        if (ids.isEmpty()) return requests
        return runSuspendCatching {
            val dtos = session.api.libraryApi.getItems(
                userId = UUID.fromString(session.user.userId),
                ids = ids,
                fields = FIELDS,
                enableUserData = true,
            ).content.items
            val mapper = MediaMapper(session.api)
            val items = dtos.map(mapper::item)
            val visible = ageFilter.screen(items).associateBy { it.id }
            val screenedOut = items.mapTo(HashSet()) { it.id } - visible.keys
            requests.filterNot { it.jellyfinId in screenedOut }
                .map { it.copy(libraryItem = visible[it.jellyfinId]) }
        }
            .onFailure { Log.w(TAG, "Requested items not loaded", it) }
            .getOrDefault(requests)
    }

    private companion object {
        const val TAG = "SeerrRequests"
        const val PATH = "/arr/requests"
        const val TAKE = 100
        const val CACHE_MS = 30_000L
        const val LOOKUPS = 4
        const val FORBIDDEN = 403
        val Unavailable = setOf(401, 404)
        val FIELDS = listOf(
            ItemFields.OVERVIEW,
            ItemFields.GENRES,
            ItemFields.MEDIA_STREAMS,
        )
    }
}

/**
 * [requestStatus] is Seerr's (1 to 5), [mediaStatus] the plugin's word for the title. A title
 * deleted from the library or blocklisted will not arrive for an already handled request, so such a
 * request counts as closed ([SeerrRequestState.Declined]) rather than waiting forever.
 */
internal fun requestState(requestStatus: Int?, mediaStatus: String?): SeerrRequestState {
    val status = requestStatus(requestStatus)
    return when {
        isClosed(status, mediaStatus) -> SeerrRequestState.Declined
        mediaStatus in ArrivedMedia || status == SeerrRequestStatus.Completed -> SeerrRequestState.Available
        status == SeerrRequestStatus.Failed || mediaStatus == "Failed" -> SeerrRequestState.Failed
        mediaStatus == "Partially Available" -> SeerrRequestState.PartlyAvailable
        status == SeerrRequestStatus.Approved || mediaStatus in ApprovedMedia -> SeerrRequestState.Processing
        else -> SeerrRequestState.Pending
    }
}

private val ArrivedMedia = setOf("Available", "Completed")
private val ApprovedMedia = setOf("Approved", "Processing")
private val GoneMedia = setOf("Deleted", "Blocklisted")

private fun isClosed(status: SeerrRequestStatus, mediaStatus: String?): Boolean =
    status == SeerrRequestStatus.Declined ||
        mediaStatus == "Declined" ||
        (mediaStatus in GoneMedia && status != SeerrRequestStatus.Pending)

/** The plugin's answer, newest first. Rows that name no title are left out. */
internal fun parseRequests(body: String): List<SeerrRequest> =
    seerrJson.decodeFromString<RequestsDto>(body).requests.mapNotNull { dto ->
        SeerrRequest(
            id = dto.id ?: return@mapNotNull null,
            tmdbId = dto.tmdbId ?: return@mapNotNull null,
            type = SeerrMediaType.entries.firstOrNull { it.path == dto.type } ?: return@mapNotNull null,
            title = dto.title ?: return@mapNotNull null,
            year = dto.year,
            posterUrl = dto.posterUrl?.takeIf { it.isNotBlank() },
            createdAt = dto.createdAt?.let(::parseServerTime),
            state = requestState(dto.requestStatus, dto.mediaStatus),
            canRemove = dto.canRemove,
            jellyfinId = dto.jellyfinMediaId?.let(::parseJellyfinId),
        )
    }
        .uniqueBy("Seerr requests") { it.id }
        .sortedWith(compareByDescending<SeerrRequest> { it.createdAt ?: Instant.MIN }.thenByDescending { it.id })

@Serializable
private data class RequestsDto(val requests: List<OwnRequestDto> = emptyList())

@Serializable
private data class OwnRequestDto(
    val id: Int? = null,
    val type: String? = null,
    val title: String? = null,
    val year: Int? = null,
    val posterUrl: String? = null,
    val tmdbId: Int? = null,
    val mediaStatus: String? = null,
    val requestStatus: Int? = null,
    val createdAt: String? = null,
    val jellyfinMediaId: String? = null,
    /** Older plugin versions do not send it. */
    val canRemove: Boolean = false,
)
