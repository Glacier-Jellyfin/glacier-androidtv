package io.github.glacier_jellyfin.androidtv.player

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.glacier_jellyfin.androidtv.core.data.media.Trickplay
import kotlin.math.roundToInt

/** The thumbnail index for [positionMs], kept within the available thumbnails. */
internal fun Trickplay.thumbIndex(positionMs: Long): Int = (positionMs / intervalMs.coerceAtLeast(1))
    .toInt()
    .coerceIn(0, (count - 1).coerceAtLeast(0))

private fun Trickplay.perTile(): Int = (columns * rows).coerceAtLeast(1)

/** The index of the tile image (sheet) holding the thumbnail for [positionMs]. */
internal fun Trickplay.tileIndex(positionMs: Long): Int = thumbIndex(positionMs) / perTile()

/**
 * The source rectangle of the thumbnail for [positionMs] inside its decoded tile, in bitmap pixels.
 *
 * The decoded sheet may be smaller than the server's original (Coil caps bitmap sizes), so the scale is
 * derived from the bitmap width against the full padded sheet and applied to both axes.
 */
internal fun Trickplay.sourceRect(
    positionMs: Long,
    bitmapWidth: Int,
    bitmapHeight: Int,
): Pair<IntOffset, IntSize> {
    val cell = thumbIndex(positionMs) % perTile()
    val cellX = cell % columns.coerceAtLeast(1)
    val cellY = cell / columns.coerceAtLeast(1)
    val scale = bitmapWidth.toFloat() / (columns.coerceAtLeast(1) * width).coerceAtLeast(1)
    val w = (width * scale).roundToInt().coerceIn(1, bitmapWidth.coerceAtLeast(1))
    val h = (height * scale).roundToInt().coerceIn(1, bitmapHeight.coerceAtLeast(1))
    val x = (cellX * width * scale).roundToInt().coerceIn(0, (bitmapWidth - w).coerceAtLeast(0))
    val y = (cellY * height * scale).roundToInt().coerceIn(0, (bitmapHeight - h).coerceAtLeast(0))
    return IntOffset(x, y) to IntSize(w, h)
}
