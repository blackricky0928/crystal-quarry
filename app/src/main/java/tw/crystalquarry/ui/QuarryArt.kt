package tw.crystalquarry.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.*

val Ink = Color(0xFF07141F)
val Panel = Color(0xFF102936)
val Mint = Color(0xFF8EE8CF)
val Gold = Color(0xFFDDBF82)
val Mist = Color(0xFF92ABB5)
val Paper = Color(0xFFECF4ED)

private val crystalColors = listOf(
    Color(0xFF69CBBE), Color(0xFF6ABDE2), Color(0xFFA28CE1),
    Color(0xFFE3A3C7), Color(0xFFE6BD76), Color(0xFF86DCA9),
    Color(0xFFF08F7A), Color(0xFFBADFF6)
)

private fun DrawScope.polygon(points: List<Offset>, color: Color, stroke: Float = 0f) {
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
    if (stroke > 0) drawPath(path, color, style = Stroke(stroke)) else drawPath(path, color)
}

/** Editable procedural crystal artwork, shared by the board and hero illustration. */
fun DrawScope.drawCrystal(center: Offset, radius: Float, level: Int, label: Boolean = true, alpha: Float = 1f) {
    val base = crystalColors[(maxOf(1, level) - 1) % crystalColors.size]
    val bright = lerp(base, Color.White, .56f)
    val dark = lerp(base, Color(0xFF0B3347), .56f)
    drawCircle(Brush.radialGradient(listOf(base.copy(alpha = .16f * alpha), Color.Transparent), center, radius * 1.45f), radius * 1.45f, center)
    fun point(x: Float, y: Float) = center + Offset(x * radius, y * radius)
    val top = point(0f, -1f)
    val tl = point(-.70f, -.50f)
    val tr = point(.70f, -.50f)
    val bl = point(-.78f, .35f)
    val br = point(.78f, .35f)
    val bottom = point(0f, 1f)
    val innerL = point(-.29f, -.18f)
    val innerR = point(.29f, -.18f)
    val innerB = point(0f, .58f)
    polygon(listOf(top, tl, bl, bottom, br, tr), dark.copy(alpha = alpha))
    polygon(listOf(top, tl, innerL), bright.copy(alpha = alpha))
    polygon(listOf(top, innerL, innerR, tr), base.copy(alpha = alpha))
    polygon(listOf(tl, bl, innerB, innerL), base.copy(alpha = alpha))
    polygon(listOf(innerL, innerR, innerB), lerp(base, Color.White, .18f).copy(alpha = alpha))
    polygon(listOf(innerR, tr, br, innerB), dark.copy(alpha = alpha))
    polygon(listOf(bl, bottom, innerB), dark.copy(alpha = alpha))
    polygon(listOf(innerB, br, bottom), base.copy(alpha = alpha))
    polygon(listOf(top, tl, bl, bottom, br, tr), bright.copy(alpha = .65f * alpha), radius * .025f)
    drawLine(bright.copy(alpha = .55f * alpha), top, innerL, radius * .025f)
    drawLine(bright.copy(alpha = .45f * alpha), innerL, innerB, radius * .018f)
    if (level > 8) {
        drawCircle(Gold.copy(alpha = .7f * alpha), radius * 1.12f, center, style = Stroke(radius * .035f))
    }
    if (label) {
        val text = level.toString()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb((255 * alpha).toInt(), 246, 255, 250)
            textSize = radius * if (text.length < 3) .76f else (1.55f / text.length)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(radius * .10f, 0f, radius * .04f, android.graphics.Color.rgb(7, 34, 45))
        }
        drawContext.canvas.nativeCanvas.drawText(text, center.x, center.y - (paint.ascent() + paint.descent()) / 2, paint)
    }
}

fun DrawScope.drawStone(center: Offset, radius: Float, hits: Int, alpha: Float = 1f) {
    fun point(x: Float, y: Float) = center + Offset(x * radius, y * radius)
    val outline = listOf(point(-.66f, -.70f), point(.23f, -.87f), point(.86f, -.20f),
        point(.73f, .64f), point(-.14f, .82f), point(-.83f, .24f))
    polygon(outline, Color(0xFF45545D).copy(alpha = alpha))
    polygon(listOf(outline[0], outline[1], outline[2], center), Color(0xFF65747A).copy(alpha = alpha))
    polygon(listOf(outline[2], outline[3], outline[4], center), Color(0xFF303F4B).copy(alpha = alpha))
    polygon(outline, Color(0xFF819093).copy(alpha = .65f * alpha), radius * .025f)
    val path = Path().apply {
        moveTo(center.x - radius * .18f, center.y - radius * .73f)
        lineTo(center.x + radius * .14f, center.y - radius * .24f)
        lineTo(center.x - radius * .12f, center.y + radius * .16f)
        lineTo(center.x + radius * .20f, center.y + radius * .71f)
    }
    drawPath(path, if (hits == 1) Gold.copy(alpha = alpha) else Ink.copy(alpha = alpha), style = Stroke(radius * if (hits == 1) .065f else .035f))
    if (hits == 1) {
        drawLine(Gold.copy(alpha = .7f * alpha), point(-.1f, .12f), point(-.68f, .26f), radius * .035f)
    }
    repeat(hits.coerceIn(1, 2)) { dot ->
        drawCircle(if (hits == 1) Gold.copy(alpha = alpha) else Mist.copy(alpha = alpha), radius * .055f,
            point((dot - (hits - 1) / 2f) * .24f, .50f))
    }
}

fun DrawScope.drawSpark(center: Offset, radius: Float, color: Color) {
    drawLine(color, center - Offset(radius, 0f), center + Offset(radius, 0f), radius * .12f)
    drawLine(color, center - Offset(0f, radius), center + Offset(0f, radius), radius * .12f)
}
