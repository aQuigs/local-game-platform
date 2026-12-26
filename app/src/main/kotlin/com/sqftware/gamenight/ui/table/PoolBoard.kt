package com.sqftware.gamenight.ui.table

import android.graphics.RuntimeShader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Pocket
import com.sqftware.gamenight.table.PoolView
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.spinBetween
import com.sqftware.gamenight.table.spunBetween
import com.sqftware.gamenight.ui.theme.LocalTableColors

// All as in the page's pool.js

internal val PoolBoard = Whole(aspect = 1.9f, isAsWide = true) { pile, ui, touches, modifier -> Shooting(pile, PoolLook, ui, touches, modifier) }

/** The whole table, without its balls, in the look of the table. */
@Composable
internal fun PoolSwatch(modifier: Modifier) = Swatch(PoolTable(emptyList()), PoolLook, modifier)

private val Ivory = listOf(Color(0xFFFFFDF4), Color(0xFFE4DDC8), Color(0xFFA9A28E))

private object PoolLook : CueLook<PoolTable> {
    override val shader: String @Composable get() = LocalTableColors.current.pool.shader
    override val radius = RADIUS

    override fun of(piece: Piece) = piece as? PoolTable

    /** One that is gone is so at once, as it is out of sight by then. */
    override fun between(from: PoolTable, to: PoolTable, by: Float): PoolTable {
        if (from.tick > to.tick || by >= 1f) return to

        return to.copy(
            balls = to.balls.map { now ->
                val was = from.balls.firstOrNull { it.number == now.number } ?: return@map now
                val (x, y) = between(PoolTable.Bend(0, was.x, was.y), now.bends, PoolTable.Bend(0, now.x, now.y), by)

                now.copy(x = x, y = y, z = lerp(was.z, now.z, by), turned = spunBetween(was, now, by), spin = spinBetween(was, now, by), bends = emptyList())
            },
        )
    }

    override fun aiming(table: PoolTable, cue: PoolCue) = PoolView.AIMING.along(cue)

    override fun watching(table: PoolTable, cue: PoolCue) = PoolView.WATCHING.along(cue)

    override fun above(size: Size, beside: Float, heading: Float) = lookedDownOn(PoolView.HALF_WIDE, PoolView.HALF_LONG, PoolView.ABOVE, size, beside, heading)

    /** What is called, or has to be hit first, is ringed, the ball only until the cue strikes. */
    override fun RuntimeShader.show(table: PoolTable, cue: PoolCue, hasAim: Boolean) {
        val balls = if (table.isInHand) table.balls + PoolTable.Ball(0, cue.x, cue.y) else table.balls
        val call = if (cue.isStruck) null else table.called(cue)
        val ball = if (cue.isStruck) null else table.marked(call)?.at
        val pocket = if (cue.isStruck) cue.pocket?.let(Pocket.entries::get) else call?.pocket

        setFloatUniform("at", List(PoolTable.BALLS) { balls.getOrNull(it)?.run { middle.let { (x, y, z) -> listOf(x, y, z, number.toFloat()) } } ?: listOf(0f, 0f, -9f, -1f) }.flatten().toFloatArray())
        setFloatUniform("turn", List(PoolTable.BALLS) { balls.getOrNull(it)?.turn?.run { listOf(i, j, k, w) } ?: listOf(0f, 0f, 0f, 1f) }.flatten().toFloatArray())
        setFloatUniform("lines", if (hasAim) 1f else 0f, if (table.inHand == PoolTable.Reach.BEHIND_LINE) 1f else 0f)
        setFloatUniform("ringed", (ringed(ball, RADIUS * 1.4f) + ringed(pocket?.at, (pocket?.radius?.toFloat() ?: 0f) + 0.007f)).toFloatArray())
    }

    private fun ringed(at: Vector?, radius: Float) = at?.seen?.let { listOf(it.x, it.y, radius) } ?: listOf(0f, 0f, 0f)

    /** With a ball called that may be, or a pocket. */
    override fun named(table: PoolTable, cue: PoolCue, camera: CourtCamera, finger: Offset, near: Float): PoolCue {
        val ball = table.balls.filter { it.number in table.calls }.minByOrNull { camera.off(it.middle, RADIUS, finger) }?.takeIf { camera.off(it.middle, RADIUS, finger) < near }
        fun off(pocket: Pocket) = camera.off(Aloft(pocket.at.x.toFloat(), pocket.at.y.toFloat(), 0f), pocket.radius.toFloat(), finger)
        val pocket = Pocket.entries.minBy(::off).takeIf { off(it) < near }

        return when {
            ball != null -> cue.copy(ball = ball.number, pocket = null)
            pocket != null -> table.called(cue)?.let { cue.copy(ball = it.ball, pocket = pocket.ordinal) } ?: cue
            else -> cue
        }
    }

    @Composable
    override fun struck(): DrawScope.(Offset, Float) -> Unit = { middle, radius -> drawCircle(Brush.radialGradient(Ivory, center = middle - Offset(radius, radius) * 0.3f, radius = radius * 1.5f), radius, middle) }

    @Composable
    override fun Handles(hands: Hands) {
        val isCentered by remember { derivedStateOf { hands.cue.tip == Vector.NONE } }

        BallFace(hands)
        SmallButton(R.string.pool_center, Modifier.fillMaxWidth(), isEnabled = !isCentered) { hands.hold(hands.cue.tipped(Vector.NONE), isDone = true) }
    }
}

private val PoolTable.Ball.middle get() = Aloft(x / FINE, y / FINE, z / FINE + RADIUS)

private const val FINE = PoolTable.FINE.toFloat()
private const val RADIUS = PoolTable.BALL.toFloat()

/** The cue ball as it is seen along the cue, on which a finger that is dragged moves the tip from where it was, within the circle where it does not slip off. */
@Composable
private fun BallFace(hands: Hands) {
    val told = stringResource(R.string.pool_spin)

    Canvas(
        Modifier.size(HandWidth - 8.dp).testTag("pool spin").semantics { contentDescription = told }.systemGestureExclusion().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val reach = size.width / 2 * PoolView.FACE
                var tip = hands.cue.tip

                down.consume()
                drag(down.id) { change ->
                    val gone = change.positionChange()

                    change.consume()
                    tip = PoolView.slid(tip, Vector(gone.x / reach, -gone.y / reach))
                    hands.hold(hands.cue.tipped(tip))
                }
                hands.hold(hands.cue, isDone = true)
            }
        },
    ) {
        val radius = size.minDimension / 2
        val reach = radius * PoolView.FACE.toFloat()
        val cue = hands.cue

        drawCircle(Brush.radialGradient(0f to Ivory[0], 0.7f to Ivory[1], 1f to Ivory[2], center = center - Offset(radius, radius) * 0.3f, radius = radius * 1.5f), radius)
        drawCircle(Color(0x40000000), reach, style = Stroke(1.dp.toPx()))
        drawLine(Color(0x30000000), center - Offset(reach, 0f), center + Offset(reach, 0f), 1.dp.toPx())
        drawLine(Color(0x30000000), center - Offset(0f, reach), center + Offset(0f, reach), 1.dp.toPx())
        drawCircle(Chalk, 6.dp.toPx(), center + Offset(cue.tip.x.toFloat(), -cue.tip.y.toFloat()) * reach)
    }
}
