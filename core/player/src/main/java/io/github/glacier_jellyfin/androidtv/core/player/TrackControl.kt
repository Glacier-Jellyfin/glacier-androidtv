package io.github.glacier_jellyfin.androidtv.core.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.TrackGroupArray

/**
 * Switches Media3's audio and text tracks. Tracks inside the file are
 * addressed by their position among tracks of the same kind (the order the
 * server's stream indices have too); side-loaded subtitles by their id.
 */
@OptIn(UnstableApi::class)
object TrackControl {

    private const val EXTERNAL_PREFIX = "jellyfin-subtitle:"

    fun externalId(index: Int) = "$EXTERNAL_PREFIX$index"

    /**
     * The [externalId] in a track's format [id], null for a track inside the file. Media3 may put its own prefix in front
     * of a side-loaded track's id.
     */
    internal fun externalIdIn(id: String?): String? {
        val start = id?.indexOf(EXTERNAL_PREFIX) ?: return null
        return if (start < 0) null else id.substring(start)
    }

    /** False while the tracks are not known yet (before the player is prepared). */
    fun selectAudio(player: ExoPlayer, ordinal: Int): Boolean {
        val group = embeddedTrack(player.currentTracks, player.currentTrackGroups, C.TRACK_TYPE_AUDIO, ordinal)
            ?: return false
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
        return true
    }

    fun selectEmbeddedText(player: ExoPlayer, ordinal: Int): Boolean =
        selectText(player, embeddedTrack(player.currentTracks, player.currentTrackGroups, C.TRACK_TYPE_TEXT, ordinal))

    /**
     * The track of [type] at [ordinal] among those inside the file, or null.
     * [tracks] lists them renderer by renderer, so a film whose tracks go to
     * different decoders is out of order there; [fileOrder] is the order the
     * media was read in. The player only offers that as currentTrackGroups,
     * deprecated as it is.
     */
    internal fun embeddedTrack(
        tracks: Tracks,
        fileOrder: TrackGroupArray,
        type: @C.TrackType Int,
        ordinal: Int,
    ): Tracks.Group? = tracks.groups
        .filter { it.type == type && !it.isExternal() }
        .sortedBy { fileOrder.indexOf(it.mediaTrackGroup) }
        .getOrNull(ordinal)

    fun selectExternalText(player: Player, index: Int): Boolean = selectText(
        player,
        textGroups(player).firstOrNull { it.getTrackFormat(0).id?.endsWith(externalId(index)) == true },
    )

    /** No subtitles, also when the file marks one as default or forced. */
    fun disableText(player: Player) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    private fun selectText(player: Player, group: Tracks.Group?): Boolean {
        group ?: return false
        val before = player.trackSelectionParameters
        val alreadySelected = !before.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) &&
            before.overrides[group.mediaTrackGroup] != null
        player.trackSelectionParameters = before.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
        // libass only keeps events of the track it renders; the ones read ahead
        // before the switch are gone. Reading again from here brings them back.
        if (!alreadySelected && group.getTrackFormat(0).isSsa()) player.seekTo(player.currentPosition)
        return true
    }

    private fun Format.isSsa() = sampleMimeType == MimeTypes.TEXT_SSA || codecs == MimeTypes.TEXT_SSA

    private fun textGroups(player: Player) = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }

    // Media3 may put its own prefix in front of a side-loaded track's id, so match the end.
    private fun Tracks.Group.isExternal() = getTrackFormat(0).id?.contains(EXTERNAL_PREFIX) == true
}
