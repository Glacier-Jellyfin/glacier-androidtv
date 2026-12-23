package io.github.glacier_jellyfin.androidtv.diagnostics

import java.io.Closeable
import kotlinx.coroutines.CancellationException

/**
 * One offer of the log on the local network: opens the server and keeps it until [close].
 * Whether another offer may start, and whether a running one is cancelled, is up to the caller.
 */
class LogSharing(
    private val open: suspend () -> LogServer?,
    /** For the log: each place says what it was offering the log for. */
    private val onFailure: (Exception) -> Unit,
) : Closeable {

    private var server: LogServer? = null

    val isOpen: Boolean get() = server != null

    /** Where the log can be downloaded now; null without a network. [crashedAt] goes on to [LogShare]. */
    suspend fun start(crashedAt: Long? = null): LogShare? {
        val opened = try {
            open()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onFailure(e)
            null
        } ?: return null
        server = opened
        return LogShare(opened.url, opened.fileName, opened.sizeBytes, crashedAt)
    }

    override fun close() {
        server?.close()
        server = null
    }
}
