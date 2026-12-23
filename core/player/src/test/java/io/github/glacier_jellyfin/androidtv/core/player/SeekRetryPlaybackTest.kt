package io.github.glacier_jellyfin.androidtv.core.player

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A seek whose request fails once, as with the network gone, on a real player reading a small MKV (90 s). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SeekRetryPlaybackTest {

    private val opens = java.util.Collections.synchronizedList(mutableListOf<Long>())

    @Volatile
    private var failNextOpen = false

    @Test
    fun `a seek whose first request fails plays from where it was asked to`() {
        val file = sample()
        val player = player()
        try {
            player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            player.prepare()
            awaitReady(player)

            failNextOpen = true
            val before = opens.size
            player.seekTo(60_000)
            TestPlayerRunHelper.runUntilPendingCommandsAreFullyHandled(player)
            TestPlayerRunHelper.advance(player)
                .withTimeoutMs(WAIT_LIMIT_MS)
                .ignoringNonFatalErrors()
                .untilBackgroundThreadCondition { player.playerError != null || playsAgain(player, before) }

            assertNull(player.playerError)
            val afterSeek = opens.toList().drop(before)
            assertEquals("ends where the failed request was for: $afterSeek", afterSeek.first(), afterSeek.last())
        } finally {
            player.release()
        }
    }

    private fun sample(): File {
        val resource = checkNotNull(javaClass.classLoader?.getResourceAsStream("handover-sample.mkv"))
        val file = File.createTempFile("seek-retry", ".mkv").apply { deleteOnExit() }
        file.writeBytes(resource.use { it.readBytes() })
        return file
    }

    /** Whether a request after the failed one (the first after [before] requests) has brought data. */
    private fun playsAgain(player: ExoPlayer, before: Int) =
        opens.size > before + 1 && player.playbackState == Player.STATE_READY

    private fun awaitReady(player: ExoPlayer) = TestPlayerRunHelper.advance(player)
        .withTimeoutMs(WAIT_LIMIT_MS)
        .untilBackgroundThreadCondition { player.playbackState == Player.STATE_READY }

    private fun player(): ExoPlayer {
        val data = DataSource.Factory {
            val file = FileDataSource()
            object : DataSource by file {
                override fun open(dataSpec: DataSpec): Long {
                    opens += dataSpec.position
                    if (failNextOpen) {
                        failNextOpen = false
                        throw IOException("The network is gone")
                    }
                    return file.open(dataSpec)
                }

                override fun getResponseHeaders(): Map<String, List<String>> = emptyMap()
            }
        }
        val extractors = ExtractorsFactory { arrayOf<Extractor>(MatroskaExtractor(SubtitleParser.Factory.UNSUPPORTED)) }
            .withSeekRetryFix()
        // A small buffer: the position that is sought is not in it.
        val loadControl = DefaultLoadControl.Builder().setBufferDurationsMs(5_000, 5_000, 1_000, 1_000).build()
        return TestExoPlayerBuilder(ApplicationProvider.getApplicationContext())
            .setMediaSourceFactory(
                ProgressiveMediaSource.Factory(data, extractors).setContinueLoadingCheckIntervalBytes(16 * 1024),
            )
            .setLoadControl(loadControl)
            .build()
    }

    private companion object {
        const val WAIT_LIMIT_MS = 120_000L
    }
}
