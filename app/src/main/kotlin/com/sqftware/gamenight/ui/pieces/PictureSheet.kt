package com.sqftware.gamenight.ui.pieces

import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.roundToIntSize

/** Pictures of a piece, so many [columns] and [rows] of them in one image, each with [room] in it for a shadow: so many times larger than the piece. */
internal class PictureSheet(@param:DrawableRes private val id: Int, private val columns: Int, private val rows: Int, private val room: Float) {
    private var image: ImageBitmap? = null

    /** Read only once, since a piece on its way would stop for it. */
    fun read(resources: Resources): ImageBitmap = image ?: ImageBitmap.imageResource(resources, id).also { image = it }

    /** Draws one picture of [sheet], so much of its width [aside]. */
    fun DrawScope.draw(sheet: ImageBitmap, column: Int, row: Int, aside: Float = 0f) {
        val picture = IntSize(sheet.width / columns, sheet.height / rows)
        val whole = size * room
        val at = size.center - whole.center + Offset(size.width * aside, 0f)

        drawImage(sheet, IntOffset(column * picture.width, row * picture.height), picture, at.round(), whole.roundToIntSize(), filterQuality = FilterQuality.Medium)
    }
}
