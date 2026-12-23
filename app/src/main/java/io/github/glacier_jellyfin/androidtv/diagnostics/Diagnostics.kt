package io.github.glacier_jellyfin.androidtv.diagnostics

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecList
import android.net.ConnectivityManager
import android.os.Build
import android.view.Display
import androidx.core.view.DisplayCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.glacier_jellyfin.androidtv.BuildConfig
import io.github.glacier_jellyfin.androidtv.core.data.AccountRepository
import io.github.glacier_jellyfin.androidtv.core.data.SessionManager
import io.github.glacier_jellyfin.androidtv.core.data.serverVersion
import io.github.glacier_jellyfin.androidtv.core.data.uploadLog
import io.github.glacier_jellyfin.androidtv.core.jellyfin.playback.MediaCapabilityDetector
import io.github.glacier_jellyfin.androidtv.core.log.Log
import io.github.glacier_jellyfin.androidtv.core.player.FfmpegAudio
import io.github.glacier_jellyfin.androidtv.ui.TvPlatform
import java.net.Inet4Address
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The app log for bug reports, a device summary on top: sent to the Jellyfin
 * server, or offered for download on the local network.
 */
@Singleton
class Diagnostics @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessions: SessionManager,
    private val accounts: AccountRepository,
    private val capabilities: MediaCapabilityDetector,
) {

    /**
     * Uploads the log to the signed-in profile's server, where admins find it
     * in the dashboard under Logs. Returns the file name the server gave it.
     */
    suspend fun sendToServer(): String = withContext(Dispatchers.IO) {
        val session = checkNotNull(sessions.session.value) { "No one is signed in" }
        val fileName = session.uploadLog(report(MAX_UPLOAD_BYTES))
        Log.crashReported()
        fileName
    }

    /**
     * Offers the log at a URL on the local network until the returned server
     * is closed; null when the device has no IPv4 address on a network.
     */
    suspend fun shareOnNetwork(): LogServer? = withContext(Dispatchers.IO) {
        val address = localAddress() ?: return@withContext null
        val time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        LogServer(address, "glacier-log-$time.txt", report(Int.MAX_VALUE).encodeToByteArray()).also {
            Log.crashReported()
        }
    }

    /** The summary and as much of the log as fits into [maxBytes]. */
    private suspend fun report(maxBytes: Int): String {
        val session = sessions.session.value
        val version = session?.let {
            try {
                it.serverVersion()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Asking the server for its version failed", e)
                null
            } ?: it.server.version
        }
        val header = header(version)
        val budget = maxBytes - header.encodeToByteArray().size - 1
        // Placeholders can be longer than what they replace, so cut again afterwards.
        val log = Anonymizer.of(accounts.current()).apply(Log.read(budget))
        return header + "\n" + newestPart(log, budget)
    }

    /** The end of [text] within [maxBytes], starting at a whole line. */
    private fun newestPart(text: String, maxBytes: Int): String {
        val bytes = text.encodeToByteArray()
        if (bytes.size <= maxBytes) return text
        val cut = bytes.size - maxBytes
        val start = (cut until bytes.size).firstOrNull { bytes[it] == '\n'.code.toByte() }?.plus(1) ?: bytes.size
        return bytes.copyOfRange(start, bytes.size).decodeToString()
    }

    /** The device's IPv4 address on its current network, e.g. "192.168.178.20". */
    private fun localAddress(): String? {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val link = connectivity.getLinkProperties(connectivity.activeNetwork) ?: return null
        return link.linkAddresses.map { it.address }
            .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress
    }

    private fun header(serverVersion: String?): String = buildString {
        appendLine("Glacier ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE})")
        appendLine("Created: ${ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)}")
        val platform = TvPlatform.of(context).name
        appendLine(
            "Device: ${Build.MANUFACTURER} ${Build.MODEL}, $platform, " +
                "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        )
        appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("Display: ${display()}")
        appendLine("Video decoders: ${videoDecoders()}")
        appendLine("Video decoder profiles:")
        DeviceReport.videoDecoderProfiles().forEach(::appendLine)
        appendLine("Audio outputs:")
        DeviceReport.audioOutputs(context).forEach(::appendLine)
        appendLine("Media3 audio: ${DeviceReport.media3Audio(context)}")
        appendLine("Device profile built from:")
        DeviceReport.capabilities(capabilities.capabilities, capabilities.iec61937()).forEach(::appendLine)
        appendLine("FFmpeg: ${FfmpegAudio.version() ?: "not included"}")
        appendLine("Server: Jellyfin ${serverVersion ?: "unknown"}")
        appendLine("Detailed logging: ${if (Log.verbose) "on" else "off"}")
        appendLine("Anonymised: server addresses and names, user names, access tokens")
    }

    private fun display(): String {
        val display = context.getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY) ?: return "unknown"
        val mode = display.mode
        val hdr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            mode.supportedHdrTypes
        } else {
            @Suppress("DEPRECATION")
            display.hdrCapabilities?.supportedHdrTypes ?: IntArray(0)
        }
        val hdrNames = hdr.map { HDR_TYPES[it] ?: "type $it" }.ifEmpty { listOf("none") }
        val panel = DisplayCompat.getMode(context, display)
        return "${panel.physicalWidth}x${panel.physicalHeight} @ ${mode.refreshRate.roundToInt()} Hz, HDR: ${hdrNames.joinToString()}"
    }

    /** Video formats the device decodes, e.g. "video/avc, video/hevc, video/dolby-vision". */
    private fun videoDecoders(): String = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        .filter { !it.isEncoder }
        .flatMap { it.supportedTypes.asList() }
        .filter { it.startsWith("video/") }
        .distinct()
        .sorted()
        .joinToString()

    private companion object {
        const val TAG = "Diagnostics"

        /** Jellyfin refuses client logs above 1 MB; a little room to spare. */
        const val MAX_UPLOAD_BYTES = 990_000

        // The constants are compiled in, so the API 29 one is fine on API 28.
        @SuppressLint("InlinedApi")
        val HDR_TYPES = mapOf(
            Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION to "Dolby Vision",
            Display.HdrCapabilities.HDR_TYPE_HDR10 to "HDR10",
            Display.HdrCapabilities.HDR_TYPE_HLG to "HLG",
            Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS to "HDR10+",
        )
    }
}
