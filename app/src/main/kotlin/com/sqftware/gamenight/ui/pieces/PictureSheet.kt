package com.sqftware.gamenight.ui.pieces

import android.content.res.Resources
import androidx.annotation.AnyRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.roundToIntSize
import com.sqftware.gamenight.ui.imageOf
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Pictures of a piece, so many [columns] and [rows] of them in one image or raw SVG, each with [room] in it for a shadow: so many times larger than the piece. */
internal class PictureSheet(@param:AnyRes private val id: Int, private val columns: Int = 1, private val rows: Int = 1, private val room: Float = 1f) {
    private var image: ImageBitmap? = null

    /** Read only once, since a piece on its way would stop for it. */
    fun read(resources: Resources): ImageBitmap = image ?: load(resources).also { image = it }

    private fun load(resources: Resources) =
        if (resources.getResourceTypeName(id) == "raw") imageOf(resources.openRawResource(id).bufferedReader().use { it.readText() }) else ImageBitmap.imageResource(resources, id)

    /** The column and row of the [picture] that comes so far along its rows, over and over. */
    fun cell(picture: Int): Pair<Int, Int> = picture.mod(columns * rows).let { it % columns to it / columns }

    fun DrawScope.draw(sheet: ImageBitmap, picture: Int, colorFilter: ColorFilter? = null) = cell(picture).let { (column, row) -> draw(sheet, column, row, colorFilter = colorFilter) }

    /** Draws one picture of [sheet], so much of its width [aside]. */
    fun DrawScope.draw(sheet: ImageBitmap, column: Int, row: Int, aside: Float = 0f, alpha: Float = 1f, blendMode: BlendMode = DrawScope.DefaultBlendMode, colorFilter: ColorFilter? = null) {
        val picture = IntSize(sheet.width / columns, sheet.height / rows)
        val whole = size * room
        val at = size.center - whole.center + Offset(size.width * aside, 0f)

        drawImage(sheet, IntOffset(column * picture.width, row * picture.height), picture, at.round(), whole.roundToIntSize(), alpha, colorFilter = colorFilter, blendMode = blendMode, filterQuality = FilterQuality.Medium)
    }
}

/** Draws one picture of [sheet], read as [image], into a part of this alone. */
internal fun DrawScope.put(sheet: PictureSheet, image: ImageBitmap, at: Rect, column: Int = 0, row: Int = 0, alpha: Float = 1f, blendMode: BlendMode = DrawScope.DefaultBlendMode, colorFilter: ColorFilter? = null) =
    inset(at.left, at.top, size.width - at.right, size.height - at.bottom) { with(sheet) { draw(image, column, row, alpha = alpha, blendMode = blendMode, colorFilter = colorFilter) } }

/** Likewise in a drawing whose units are so many pixels each, which are what a picture is placed and sized in: in whole units, a piece 1.4 inches wide would be drawn 1 inch wide. */
internal fun DrawScope.putIn(unit: Float, sheet: PictureSheet, image: ImageBitmap, at: Rect, column: Int = 0, row: Int = 0, alpha: Float = 1f, blendMode: BlendMode = DrawScope.DefaultBlendMode, colorFilter: ColorFilter? = null) =
    withTransform({
        translate(at.left, at.top)
        scale(1 / unit, 1 / unit, Offset.Zero)
    }) { put(sheet, image, Rect(Offset.Zero, at.size * unit), column, row, alpha, blendMode, colorFilter) }

/** Eased in and out, from 0 to 1 as [done] goes from 0 to 1, as `eased` in `live.js`. */
internal fun eased(done: Float) = done.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** As good as random from 0 to 1, but always the same for one [seed], as `uneven` in `live.js`. */
internal fun uneven(seed: Double) = (abs(sin(seed) * 43_758.5453) % 1).toFloat()

/** Shows one picture of [sheet], counted along its rows. */
@Composable
internal fun Modifier.pictured(sheet: PictureSheet, picture: Int = 0, colorFilter: ColorFilter? = null): Modifier {
    val pictures = sheet.read(LocalResources.current)

    return drawBehind { with(sheet) { draw(pictures, picture, colorFilter) } }
}

/** The shape with these corners, in order. */
internal fun outline(points: List<Offset>) = Path().apply {
    moveTo(points[0].x, points[0].y)
    for (point in points.drop(1)) lineTo(point.x, point.y)
    close()
}

/** Likewise, with each corner cut [round] from so far away from it. */
internal fun outline(points: List<Offset>, round: Float) = Path().apply {
    points.forEachIndexed { index, corner ->
        fun toward(other: Offset) = corner + (other - corner) * (round / (other - corner).getDistance())
        val (start, end) = toward(points[(index + points.size - 1) % points.size]) to toward(points[(index + 1) % points.size])

        if (index == 0) moveTo(start.x, start.y) else lineTo(start.x, start.y)
        quadraticTo(corner.x, corner.y, end.x, end.y)
    }
    close()
}

/** So far from the [middle], so many [degrees] clockwise from its right. */
internal fun around(middle: Offset, radius: Float, degrees: Float) = (degrees * PI / 180).let { middle + Offset(cos(it).toFloat(), sin(it).toFloat()) * radius }
