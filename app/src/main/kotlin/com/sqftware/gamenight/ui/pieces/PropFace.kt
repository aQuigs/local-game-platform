package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.roundToIntSize
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.ChipDrop
import com.sqftware.gamenight.table.Climb
import com.sqftware.gamenight.table.HorseRace
import com.sqftware.gamenight.table.LONGEST_SAID
import com.sqftware.gamenight.table.LitSum
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.PopDie
import com.sqftware.gamenight.table.PrizeWheel
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.RouletteWheel
import com.sqftware.gamenight.table.Sleeper
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.dollars
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

// All of this is in `props.js` too. Lengths are in cells, as tools/props.html draws them, of which all of a set is so many wide
private const val WIDE = 84f

/** How far down a chip is held, hits the first peg, and lies in the end, and how far it is to the next row of pegs. */
private const val HELD = 4.5f
private const val HIT = 10.4f
private const val LAID = 61.4f
private const val ROW = 3.94f

/** How fast a chip comes up off a peg, and is pulled down again, so as to hit the next one as long after that as it did this. */
private const val OFF = ROW * 2
private const val PULL = ROW * 3

/** How far a chip rolls, in degrees, for each cell that it goes aside. */
private const val ROLL = 20f

private val ChipSize = Size(6.3f, 6.3f)
private val ClimberSize = Size(8f, 12f)

private val Pegs = PictureSheet(R.drawable.plinko)
private val Cliff = PictureSheet(R.drawable.cliff)
private val Climber = PictureSheet(R.drawable.climber)
internal val PlinkoChip = PictureSheet(R.drawable.plinkochip, room = ChipSize.width / 9)

/** Where the middle of something is, and how far it is turned, in degrees. */
private class Pose(val x: Float, val y: Float, val turn: Float)

/** Once it has had the [time] to hit so many pegs, less the first. */
private fun ChipDrop.pose(time: Float): Pose {
    fun across(step: Int) = 1 + 4.5f * (path[step] + 1)

    val hit = time.toInt().coerceAtMost(path.lastIndex)
    val since = time - hit
    if (hit == 0) return Pose(across(0), HELD + (HIT - HELD) * since * since, 0f)

    // From the last peg it is further down, where it bounces once
    val from = HIT + ROW * (hit - 1)
    val lasts = if (hit == path.lastIndex) (OFF + sqrt(OFF * OFF + 4 * PULL * (LAID - from))) / (2 * PULL) else 1f
    val y = if (since < lasts) from + since * (PULL * since - OFF) else LAID - PULL * (since - lasts) * (2 - since)
    val x = across(hit - 1) + (across(hit) - across(hit - 1)) * (since / lasts).coerceAtMost(1f)

    return Pose(x, y, (x - across(0)) * ROLL)
}

/** After so many [millis]. */
private fun Climb.pose(millis: Float): Pose {
    val walk = (to - from) * Climb.STEP
    val at = from + millis.coerceAtMost(walk.toFloat()) / Climb.STEP
    val stride = sin(at * PI).toFloat()
    val fall = if (to > Climb.STEPS) (millis - walk).coerceAtLeast(0f) / Climb.FALL else 0f

    return Pose(
        7 + 2.4f * at + 8 * fall,
        32.4f - 0.68f * at - ClimberSize.height / 2 - 0.7f * abs(stride) + fall * (50 * fall - 10),
        5 * stride + 220 * fall,
    )
}

private fun Prop.spoken() = when (this) {
    is ChipDrop -> if (path.isEmpty()) "no chip" else "chip in slot ${path.last() / 2 + 1}"
    is Climb -> if (to > Climb.STEPS) "over the edge" else "at step $to"
    is Sleeper -> if (isOut) "awake" else "asleep"
    is RouletteWheel -> "ball in $pocket"
    is HorseRace -> listOf("1st", "2nd", "3rd").zip(order) { place, horse -> "$place ${horses[horse]}" }.ifEmpty { listOf("at the gate") }.joinToString()
    is PopDie -> "$face up"
    is PrizeWheel -> wedges[stop].run { "wheel at $words${if (token.isEmpty()) "" else " with $token"}" }
    is Tower -> "${picture?.word ?: "Dark"} $digits".trim()
    is LitSum -> dollars.dollars
    is SlideBoard -> if (isRunning) "running" else "stopped"
    is SlotScreen -> bonus?.let { "${it.games} free games, ${it.picks - it.popped.size} to pick" }
        ?: listOfNotNull(free?.let { "free game ${it.played} of ${it.of}" }, if (isStill) "${wilds.size} wild" else "$pays won").joinToString()
    is MoneyReels -> free?.takeIf { it.played == 0 }?.let { "${it.of} free games won" } ?: listOfNotNull(
        free?.takeUnless { it.isOver }?.let { "free game ${it.played} of ${it.of} at ${it.times}x" },
        if (spins.isNotEmpty() || free?.isOver == true) "$pays won" else "ready".takeIf { free == null },
    ).joinToString()
}

/** A [prop] with so much of the time [left], from 1 to 0, that what moves in it takes. */
@Composable
internal fun PropFace(prop: Prop, left: () -> Float, modifier: Modifier) {
    val said = modifier.clearAndSetSemantics { contentDescription = prop.spoken().shown(LONGEST_SAID) }
    val millis = { prop.millis * (1 - left()) }

    when (prop) {
        is ChipDrop -> SetFace(Pegs, PlinkoChip, ChipSize, said) { if (prop.path.isEmpty()) null else prop.pose(millis() / ChipDrop.HIT) }
        is Climb -> SetFace(Cliff, Climber, ClimberSize, said) { prop.pose(millis()) }
        is Sleeper -> SleeperFace(prop, left, said)
        is RouletteWheel -> RouletteFace(prop, left, said)
        is HorseRace -> RacingFace(prop, left, said)
        is PopDie -> PopDieFace(prop, left, said)
        is Tower -> TowerFace(prop, left, said)
        is LitSum -> LitSumFace(prop, millis, said)
        is SlideBoard -> SlideBoardFace(prop, { prop.after ?: 0 }, hasButton = false, said)
        is SlotScreen -> SlotFace(prop, left, said)
        is MoneyReels -> MoneyFace(prop, left, said)
        is PrizeWheel -> {
            val ahead = { left() * left() }

            if (prop.isOnEdge) WheelOnEdge(prop, ahead, said) else PrizeWheelFace(prop, ahead, said)
        }
    }
}

/** What a ring goes around, or with none all of it. */
internal val Prop.outline: Shape? get() = when (this) {
    is Sleeper -> BedOutline
    is PopDie -> CircleShape
    else -> null
}

/** With what moves before it, of this [size], wherever it has come to. */
@Composable
private fun SetFace(set: PictureSheet, mover: PictureSheet, size: Size, modifier: Modifier, pose: () -> Pose?) {
    val (ground, picture) = listOf(set, mover).map { it.read(LocalResources.current) }

    Canvas(modifier.clipToBounds()) {
        with(set) { draw(ground, 0) }
        pose()?.let { draw(picture, size, it) }
    }
}

private fun DrawScope.draw(picture: ImageBitmap, cells: Size, pose: Pose) {
    val cell = size.width / WIDE
    val middle = Offset(pose.x, pose.y) * cell

    rotate(pose.turn, middle) {
        drawImage(picture, dstOffset = (middle - Offset(cells.width, cells.height) * cell / 2f).round(), dstSize = (cells * cell).roundToIntSize(), filterQuality = FilterQuality.Medium)
    }
}
