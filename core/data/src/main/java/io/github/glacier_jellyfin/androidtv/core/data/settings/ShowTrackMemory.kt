package io.github.glacier_jellyfin.androidtv.core.data.settings

import io.github.glacier_jellyfin.androidtv.core.data.media.ItemDetails
import javax.inject.Inject

/**
 * The tracks a show's episodes start with ("use the tracks of the last title"), read and written for the
 * detail page and the player alike.
 */
class ShowTrackMemory @Inject constructor(
    private val settings: SettingsRepository,
    private val serverPreferences: ServerPreferencesRepository,
) {

    /**
     * What [details] takes over from the last title of its show (see [rememberedTracks]), null when the server's
     * preferences cannot be had; they are loaded if they are not there yet.
     */
    suspend fun recall(details: ItemDetails): RememberedTracks? {
        val preferences = serverPreferences.preferences.value ?: serverPreferences.refresh()
        return preferences?.let {
            rememberedTracks(
                settings.current().showTracks[details.showKey()],
                it,
                details.tracks,
            )
        }
    }

    /** Keeps [last], a pick of the viewer, for the show of [showKey] (see [ItemDetails.showKey]). */
    suspend fun record(showKey: String, last: LastTracks) {
        settings.update { it.copy(showTracks = it.showTracks + (showKey to last)) }
    }
}
