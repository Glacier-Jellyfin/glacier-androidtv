package io.github.glacier_jellyfin.androidtv.requests

import io.github.glacier_jellyfin.androidtv.core.data.ParentalControl
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequest
import io.github.glacier_jellyfin.androidtv.core.data.media.SeerrRequestsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Whether the app shows anything about the user's Seerr requests: Seerr answers for them and the profile
 * has no age limit. Every place that shows requests reads them through here.
 */
@Singleton
class RequestsGate @Inject constructor(
    private val repository: SeerrRequestsRepository,
    private val parental: ParentalControl,
) {
    /** Settled by [list], so it has to be called once per profile. */
    val open: Flow<Boolean> = combine(repository.available, parental.lock) { available, lock ->
        available && !lock.protection.restricts
    }.distinctUntilChanged()

    val isOpen: Boolean get() = repository.available.value && !parental.lock.value.protection.restricts

    /** Counts up when the requests changed: call [list] again then. */
    val changes: StateFlow<Int> get() = repository.changes

    /**
     * The user's requests, newest first. Empty for a profile with an age limit, so nothing read before stays
     * on screen; null when they cannot be read.
     */
    suspend fun list(force: Boolean = false): List<SeerrRequest>? {
        if (parental.lock.value.protection.restricts) return emptyList()
        return repository.mine(force)
    }
}
