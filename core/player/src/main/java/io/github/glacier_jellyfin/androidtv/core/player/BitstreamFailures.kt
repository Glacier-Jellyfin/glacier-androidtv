package io.github.glacier_jellyfin.androidtv.core.player

import android.content.Context
import android.media.AudioManager
import java.util.concurrent.ConcurrentHashMap

/**
 * The bitstream formats whose output stood still although it was opened again (see [BitstreamGuard]), so the next player
 * decodes them at once. Another receiver or another IEC 61937 setting tries the bitstream again. Kept in memory only, for
 * as long as the app runs.
 */
internal class BitstreamFailures {

    private data class Key(
        val mime: String,
        val iec61937: Boolean,
        val outputs: List<Int>,
    )

    private val failed: MutableSet<Key> = ConcurrentHashMap.newKeySet()

    /** Nothing has failed: the outputs need not be asked for. */
    val isEmpty: Boolean get() = failed.isEmpty()

    /** [outputs]: the ids of the audio output devices, in any order. */
    fun add(
        mime: String,
        iec61937: Boolean,
        outputs: List<Int>,
    ) {
        failed.add(Key(mime, iec61937, outputs.sorted()))
    }

    fun clear() = failed.clear()

    fun contains(
        mime: String,
        iec61937: Boolean,
        outputs: List<Int>,
    ): Boolean = Key(mime, iec61937, outputs.sorted()) in failed

    companion object {
        val shared = BitstreamFailures()

        fun outputsOf(context: Context): List<Int> = context.getSystemService(AudioManager::class.java)
            ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            ?.map { it.id }
            .orEmpty()
    }
}
