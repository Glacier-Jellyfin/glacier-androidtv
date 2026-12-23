package io.github.glacier_jellyfin.androidtv.core.data.media

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Audio and subtitle stream picked on a detail page; subtitle null means off.
 * [versionId]: the file they belong to, for a title with several (media source id).
 */
data class TrackSelection(
    val audio: Int?,
    val subtitle: Int?,
    val versionId: String? = null,
)

/**
 * Tracks picked on detail pages "for the next playback" (design). Kept for
 * the running app only: the lasting defaults are the user's Jellyfin
 * preferences, which the server already applies.
 */
@Singleton
class TrackSelections @Inject constructor() {
    private val selections = ConcurrentHashMap<UUID, TrackSelection>()

    fun set(itemId: UUID, selection: TrackSelection) {
        selections[itemId] = selection
    }

    fun get(itemId: UUID): TrackSelection? = selections[itemId]
}
