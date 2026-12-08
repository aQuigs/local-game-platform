package com.sqftware.gamenight.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val TILE = 256
private const val LENGTH = 9f
private const val APART = 3.3f

private val Lit = Color.White.copy(alpha = 0.05f)
private val Shaded = Color.Black.copy(alpha = 0.12f)

/** The fibers that felt is matted from, to lay over a cloth of any color. */
val Nap: Brush by lazy {
    val tile = ImageBitmap(TILE, TILE)
    val canvas = Canvas(tile)
    val paint = Paint().apply { strokeWidth = 1.5f }
    val random = Random(seed = 1)

    // Some start past an edge and reach back over it, or the tile would be thin there
    val across = ((TILE + 2 * LENGTH) / APART).toInt()

    // In rows, since a thicker patch would show how often the tile repeats
    for (row in 0..across) {
        for (column in 0..across) {
            val start = Offset(column + random.nextFloat(), row + random.nextFloat()) * APART - Offset(LENGTH, LENGTH)
            val angle = random.nextFloat() * 2 * PI.toFloat()

            paint.color = if ((row + column) % 2 == 0) Lit else Shaded
            canvas.drawLine(start, start + Offset(cos(angle), sin(angle)) * LENGTH, paint)
        }
    }

    // Mirrored, so that the tiles meet without a seam
    ShaderBrush(ImageShader(tile, TileMode.Mirror, TileMode.Mirror))
}
