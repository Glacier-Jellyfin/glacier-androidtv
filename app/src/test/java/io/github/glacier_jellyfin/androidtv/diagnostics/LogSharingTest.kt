package io.github.glacier_jellyfin.androidtv.diagnostics

import java.io.IOException
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LogSharingTest {

    private val failures = mutableListOf<Exception>()
    private val servers = mutableListOf<LogServer>()

    @After
    fun closeServers() {
        servers.forEach(LogServer::close)
    }

    private fun server() = LogServer("127.0.0.1", "glacier-log.txt", "a line\n".encodeToByteArray()).also(servers::add)

    private fun sharing(open: suspend () -> LogServer? = { server() }) = LogSharing(open) { failures += it }

    /** Whether something still listens at [url]. Connects without a request, which the server ignores. */
    private fun listens(url: String): Boolean = try {
        val address = URI(url)
        Socket().use { it.connect(InetSocketAddress(address.host, address.port), TIMEOUT_MS) }
        true
    } catch (_: ConnectException) {
        false
    }

    /** A socket closed under a waiting accept can take a moment to go. */
    private fun stopsListening(url: String): Boolean {
        repeat(ATTEMPTS) {
            if (!listens(url)) return true
            Thread.sleep(WAIT_MS)
        }
        return false
    }

    @Test
    fun `an offer tells where the log is, and keeps the server open`() = runBlocking {
        val sharing = sharing()

        val share = sharing.start()

        val server = servers.single()
        assertEquals(LogShare(server.url, "glacier-log.txt", 7), share)
        assertTrue(sharing.isOpen)
        assertTrue(listens(server.url))
        assertEquals(emptyList<Exception>(), failures)
    }

    @Test
    fun `the time of the crash goes on to the offer`() = runBlocking {
        assertEquals(1_000L, sharing().start(crashedAt = 1_000L)?.crashedAt)
    }

    @Test
    fun `without a network there is no offer`() = runBlocking {
        val sharing = sharing { null }

        assertNull(sharing.start())
        assertFalse(sharing.isOpen)
        assertEquals(emptyList<Exception>(), failures)
    }

    @Test
    fun `a failure to open counts as no network and is logged`() = runBlocking {
        val failure = IOException("no socket")
        val sharing = sharing { throw failure }

        assertNull(sharing.start())
        assertFalse(sharing.isOpen)
        assertSame(failure, failures.single())
    }

    @Test
    fun `a cancellation is passed on and not logged`() {
        val sharing = sharing { throw CancellationException("closed") }

        assertThrows(CancellationException::class.java) { runBlocking { sharing.start() } }
        assertEquals(emptyList<Exception>(), failures)
    }

    @Test
    fun `closing closes the server, and closing again does nothing`() = runBlocking {
        val sharing = sharing()
        sharing.start()

        sharing.close()
        sharing.close()

        assertFalse(sharing.isOpen)
        assertTrue(stopsListening(servers.single().url))
    }

    @Test
    fun `a new offer can start after closing`() = runBlocking {
        val sharing = sharing()
        sharing.start()
        sharing.close()

        val share = sharing.start()

        assertEquals(servers.last().url, share?.url)
        assertTrue(sharing.isOpen)
        assertTrue(listens(servers.last().url))
    }

    private companion object {
        const val TIMEOUT_MS = 1_000
        const val ATTEMPTS = 100
        const val WAIT_MS = 10L
    }
}
