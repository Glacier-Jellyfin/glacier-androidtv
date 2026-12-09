package io.github.glacier_jellyfin.androidtv.player

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.glacier_jellyfin.androidtv.core.data.media.Trickplay
import org.junit.Assert.assertEquals
import org.junit.Test

class TrickplayCropTest {

    private val sheet = Trickplay(
        width = 480,
        height = 270,
        columns = 10,
        rows = 10,
        count = 250,
        intervalMs = 10_000,
        tileUrls = listOf("a", "b", "c"),
    )

    @Test
    fun fullSizeBitmapGivesTheOriginalCell() {
        // Thumbnail 23 is column 3, row 2 of the first tile.
        val (offset, size) = sheet.sourceRect(230_000, 4800, 2700)
        assertEquals(IntOffset(1440, 540), offset)
        assertEquals(IntSize(480, 270), size)
    }

    @Test
    fun downsampledBitmapGivesAScaledCellInsideOneThumbnail() {
        // 4800 px decoded at 4096 px wide: scale 0.8533, height 2304.
        val (offset, size) = sheet.sourceRect(110_000, 4096, 2304)
        assertEquals(IntOffset(410, 230), offset)
        assertEquals(IntSize(410, 230), size)
    }

    @Test
    fun lastCellStaysInsideTheBitmap() {
        val (offset, size) = sheet.sourceRect(990_000, 4096, 2304)
        assertEquals(IntSize(410, 230), size)
        assertEquals(IntOffset(4096 - 410, 2304 - 230), offset)
    }

    @Test
    fun positionBeyondTheEndClampsToTheLastThumbnail() {
        assertEquals(249, sheet.thumbIndex(99_999_000))
        assertEquals(2, sheet.tileIndex(99_999_000))
        // Thumbnail 249 is cell 49: column 9, row 4.
        val (offset, _) = sheet.sourceRect(99_999_000, 4800, 2700)
        assertEquals(IntOffset(4320, 1080), offset)
    }

    @Test
    fun secondTileStartsAtThumbnail100() {
        assertEquals(0, sheet.tileIndex(999_999))
        assertEquals(1, sheet.tileIndex(1_000_000))
        val (offset, _) = sheet.sourceRect(1_000_000, 4800, 2700)
        assertEquals(IntOffset(0, 0), offset)
    }

    @Test
    fun negativePositionClampsToTheFirstThumbnail() {
        assertEquals(0, sheet.thumbIndex(-5_000))
    }
}
