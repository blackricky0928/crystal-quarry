package tw.crystalquarry.ui

import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/** Bounded raster cache avoids constructing gradients, paths and shadow text each frame. */
internal class TileSprites {
    private val cache = object : LruCache<String, ImageBitmap>(6 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = maxOf(1, value.width * value.height * 4 / 1024)
    }
    fun DrawScope.tile(center: Offset, baseRadius: Float, value: Int, scale: Float = 1f, alpha: Float = 1f) {
        if (value == 0 || scale <= 0 || alpha <= 0) return
        val radius = baseRadius.roundToInt().coerceAtLeast(1)
        val key = "$value/$radius/$density"
        val image = cache.get(key) ?: run {
            val edge = (radius * 3.2f).roundToInt().coerceAtLeast(2)
            ImageBitmap(edge, edge).also { bitmap ->
                CanvasDrawScope().draw(this, layoutDirection, Canvas(bitmap), Size(edge.toFloat(), edge.toFloat())) {
                    val c = Offset(edge / 2f, edge / 2f)
                    if (value > 0) drawCrystal(c, radius.toFloat(), value) else drawStone(c, radius.toFloat(), -value)
                }
                cache.put(key, bitmap)
            }
        }
        val edge = (image.width * scale).roundToInt().coerceAtLeast(1)
        drawImage(image, dstOffset = IntOffset((center.x - edge / 2f).roundToInt(), (center.y - edge / 2f).roundToInt()),
            dstSize = IntSize(edge, edge), alpha = alpha.coerceIn(0f, 1f))
    }
}
