package com.sqftware.gamenight.ui.table

import android.graphics.RuntimeShader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PocketView
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.PI

// All as in the page's pocketed.js

internal val PocketedBoard = Whole(aspect = 1.9f, isAsWide = true, pictured = 1.2f) { pile, ui, touches, modifier -> Shooting(pile, PocketLook, ui, touches, modifier) }

/** A board with a ring of each team and the cue ring on it, in the look of the table. */
@Composable
internal fun PocketSwatch(modifier: Modifier) = Swatch(PocketBoard(Swatched, sides = emptyList(), teams = emptyList()), PocketLook, modifier)

private val Swatched = listOf(PocketBoard.Ring(0, null, 0, -900), PocketBoard.Ring(1, 0, -900, 700), PocketBoard.Ring(2, 1, 900, 700))

private val Plate = Color(0xB3101214)

private object PocketLook : CueLook<PocketBoard> {
    override val shader: String @Composable get() = LocalTableColors.current.pockets.shader
    override val radius = PocketBoard.CUE_RING.toFloat()
    override val isPicturedFromAbove = true

    override fun of(piece: Piece) = piece as? PocketBoard

    override fun between(from: PocketBoard, to: PocketBoard, by: Float): PocketBoard {
        if (from.tick > to.tick || by >= 1f) return to

        return to.copy(
            rings = to.rings.map { now ->
                val was = from.rings.firstOrNull { it.number == now.number } ?: return@map now
                val (x, y) = between(PoolTable.Bend(0, was.x, was.y), now.bends, PoolTable.Bend(0, now.x, now.y), by)

                now.copy(x = x, y = y, z = lerp(was.z, now.z, by), bends = emptyList())
            },
        )
    }

    override fun aiming(table: PocketBoard, cue: PoolCue) = PocketView.AIMING.along(cue)

    override fun watching(table: PocketBoard, cue: PoolCue) = PocketView.WATCHING.toward(Vector.NONE, PocketBoard.ahead(table.side(cue.at)))

    override fun above(size: Size, beside: Float, heading: Float) = lookedDownOn(PocketView.HALF, PocketView.HALF, PocketView.ABOVE, size, beside, heading)

    /** From their own side of the board, or of those they shoot from by turns, the one they do now. */
    override fun heading(table: PocketBoard, cue: PoolCue, seat: Seat?): Float = (if (seat == cue.seat) table.side(cue.at) else seat?.let(table.sides::indexOf)?.coerceAtLeast(0) ?: 0) * PI.toFloat() / 2

    override fun RuntimeShader.show(table: PocketBoard, cue: PoolCue, hasAim: Boolean) {
        val rings = if (table.isInHand) table.rings + PocketBoard.Ring(0, null, cue.x, cue.y) else table.rings

        setFloatUniform("at", List(PocketBoard.RINGS) { rings.getOrNull(it)?.run { listOf(x / FINE, y / FINE, z / FINE, team?.let { of -> of + 1f } ?: 0f) } ?: listOf(0f, 0f, -9f, -1f) }.flatten().toFloatArray())
        setFloatUniform("hasAim", if (hasAim) 1f else 0f)
    }

    @Composable
    override fun struck(): DrawScope.(Offset, Float) -> Unit = LocalTableColors.current.pockets.cueColor.let { color -> { middle, radius -> drawRing(color, middle, radius) } }

    /** How many rings each team has left, by one of them. */
    @Composable
    override fun Told(table: PocketBoard, ui: TableUi) {
        val make = LocalTableColors.current.pockets

        Column(Modifier.fillMaxWidth().background(Plate, RoundedCornerShape(10.dp)).padding(horizontal = 6.dp, vertical = 4.dp), Arrangement.spacedBy(4.dp)) {
            table.teams.forEachIndexed { team, seats ->
                Column(Modifier.testTag("rings left")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Canvas(Modifier.size(18.dp)) { drawRing(make.colorOf(team), center, size.minDimension / 2) }
                        Text("${table.left(team)}", color = Color.White, maxLines = 1, style = MaterialTheme.typography.titleMedium)
                    }
                    for (seat in seats) Text(ui.seats.firstOrNull { it.seat == seat }?.name?.shown().orEmpty(), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

private const val FINE = PocketBoard.FINE.toFloat()

/** A ring as it is seen from above, painted a [color]. */
private fun DrawScope.drawRing(color: Int, middle: Offset, radius: Float) {
    val hole = (PocketBoard.HOLLOW / PocketBoard.RING).toFloat()
    val paint = Color(0xFF000000 or color.toLong())
    val dark = lerp(paint, Color.Black, 0.45f)

    drawCircle(
        Brush.radialGradient(hole to dark, (1 + hole) / 2 to lerp(paint, Color.White, 0.25f), 1f to dark, center = middle, radius = radius),
        radius * (1 + hole) / 2, middle, style = Stroke(radius * (1 - hole)),
    )
}
