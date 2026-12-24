package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.table.LetterDie
import com.sqftware.gamenight.words.LetterGrid
import kotlin.random.Random

/** The measures of a tray of so many dice a side, in how far apart they are. The page's tray.js has the same. */
private const val SIDE = LetterGrid.SIDE
private const val RIM = 0.3f
private const val TRAY = SIDE + RIM * 2
private const val DIE = 0.86f

/** Beside it, for the sand timer. */
private const val TIMER = 0.8f
private const val TUBE = 0.5f
private const val TUBE_HEIGHT = 2.2f

/** How near the middle of a die a finger that is dragged comes to take it in, so that it can pass between two on its way to a third. */
private const val NEAR = 0.4f

/** How long the tray is shaken, which is as long as it is heard, and how often it goes to the other side. As in the page's `roll.js`. */
private const val SHAKE_MILLIS = 1_430
private const val SHAKES = 20

private const val LIFT_MILLIS = 450

private val Blue = Color(0xFF0A6FB5)
private val Deep = Color(0xFF00305F)
private val Plastic = Color(0xFFEFECE2)
private val Edge = Color(0xFFC3BFB2)
private val Letter = Color(0xFF24307A)
private val Spelled = Color(0xFFFFD65C)
private val Trail = Color(0x80E8961E)

/** Those that could be taken for another if they lay the other way around. */
private val Barred = setOf("M", "W", "Z")

/** A tray of letter dice, under a lid until they are seen, with a sand timer beside it. Words are spelled by dragging across the dice, or touching them one by one, and one that the table shows is seen among them. */
internal val LetterTray = Whole(TRAY / (TRAY + TIMER), share = 0.7f) { pile, ui, touches, modifier ->
    val seat = ui.here
    val typed = touches.offers[seat]?.typed
    val grid = remember(pile.pieces) { LetterGrid(pile.pieces) }
    var path by remember(pile.pieces) { mutableStateOf(emptyList<Int>()) }

    val text = typed?.text ?: pile.tally

    LaunchedEffect(grid, text) {
        if (grid.spelled(path) != text) path = grid.path(text).orEmpty()
    }

    fun spell(die: Int, from: Int? = null) {
        if (seat == null || typed == null) return

        path = if (from == null) grid.touched(path, die) else listOf(from, die)
        touches.onChoose(seat, typed.copy(text = grid.spelled(path)))
    }

    fun write() {
        val word = typed?.copy(text = grid.spelled(path)) ?: return

        touches.onChoose(checkNotNull(seat), null)
        if (typed.covers(word)) touches.onMove(seat, word)
    }

    BoxWithConstraints(modifier) {
        val pitch = maxWidth / (TRAY + TIMER)
        val lifted by animateFloatAsState(if (pile.pieces.any { it == null }) 0f else 1f, tween(LIFT_MILLIS))
        val flight = LocalFlight.current
        val shake = remember(flight) { Animatable(if (flight.rolled.any { it.pile == pile.id }) 0f else 1f) }
        LaunchedEffect(shake) { shake.animateTo(1f, tween(SHAKE_MILLIS, easing = LinearEasing)) }

        Box(Modifier.size(pitch * TRAY).graphicsLayer { translationX = shook(shake.value, SHAKES) * size.width * 0.04f }.tray().spelling(typed != null, grid, { die, from -> spell(die, from) }, { write() }).testTag(pileTag(pile.id)).drawWithContent {
            drawContent()
            trail(path)
            if (lifted < 1) lid(lifted)
        }) {
            pile.pieces.forEachIndexed { index, piece ->
                val die = piece as? LetterDie
                val askew = if (die == null) Random(pile.rolls.sum() * SIDE + index).nextFloat() * 90 else die.turns * 90f
                val (x, y) = middle(index) - Offset(DIE / 2, DIE / 2)

                DieTop(
                    die,
                    pitch * DIE,
                    isSpelled = index in path,
                    Modifier
                        .offset(pitch * x, pitch * y)
                        .testTag(pieceTag(pile.id, index))
                        .clearAndSetSemantics {
                            die?.let { contentDescription = it.letters }
                            selected = index in path
                            if (typed != null) {
                                role = Role.Button
                                onClick { spell(index).let { true } }
                            }
                        }
                        .graphicsLayer { rotationZ = askew },
                )
            }
        }
        SandTimer(ui.timer, Blue, Modifier.align(Alignment.BottomEnd).size(pitch * TUBE, pitch * TUBE_HEIGHT))
    }
}

/** Where that of a die is, in how far apart they are. */
private fun middle(die: Int) = Offset(RIM + die % SIDE + 0.5f, RIM + die / SIDE + 0.5f)

@Composable
private fun DieTop(die: LetterDie?, width: Dp, isSpelled: Boolean, modifier: Modifier) {
    val letters = die?.letters.orEmpty()
    val font = with(LocalDensity.current) { (width * if (letters.length > 1) 0.5f else 0.62f).toSp() }

    Box(
        modifier.size(width).drawBehind {
            val corner = CornerRadius(size.width * 0.22f)
            val top = if (isSpelled) Spelled else Plastic

            drawRoundRect(Deep.copy(alpha = 0.6f), Offset(0f, size.height * 0.04f), cornerRadius = corner)
            drawRoundRect(if (isSpelled) Spelled.copy(red = 0.85f, green = 0.65f) else Edge, cornerRadius = corner)
            drawCircle(Brush.radialGradient(listOf(Color.White, top), radius = size.width * 0.9f, center = center - Offset(size.width, size.width) * 0.3f), radius = size.width * 0.48f)
            if (letters in Barred) drawLine(Letter, Offset(size.width * 0.3f, size.height * 0.8f), Offset(size.width * 0.7f, size.height * 0.8f), size.width * 0.05f)
        },
        Alignment.Center,
    ) {
        Text(letters.take(1) + letters.drop(1).lowercase(), style = TextStyle(Letter, font, FontWeight.Bold, lineHeight = font, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)), maxLines = 1, softWrap = false)
    }
}

private fun Modifier.tray() = drawBehind {
    val pitch = size.width / TRAY
    val corner = CornerRadius(size.width / 12)

    drawRoundRect(Deep, Offset(0f, pitch * 0.06f), cornerRadius = corner)
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF2A8DD0), Blue)), cornerRadius = corner)
    drawRoundRect(Deep.copy(alpha = 0.55f), Offset(pitch * RIM, pitch * RIM), Size(pitch * SIDE, pitch * SIDE), CornerRadius(pitch * 0.15f))
    for (wall in 1 until SIDE) {
        val at = pitch * (RIM + wall)

        drawLine(Blue, Offset(at, pitch * RIM), Offset(at, pitch * (RIM + SIDE)), pitch * 0.06f)
        drawLine(Blue, Offset(pitch * RIM, at), Offset(pitch * (RIM + SIDE), at), pitch * 0.06f)
    }
    for (post in 0 until (SIDE - 1) * (SIDE - 1)) {
        drawCircle(Color(0xFF2A8DD0), pitch * 0.07f, Offset(pitch * (RIM + 1 + post % (SIDE - 1)), pitch * (RIM + 1 + post / (SIDE - 1))))
    }
}

/** Of clear plastic, and [lifted] so far away. */
private fun DrawScope.lid(lifted: Float) = withTransform({
    translate(top = -size.height * 0.25f * lifted)
    scale(1 + 0.1f * lifted)
}) {
    val corner = CornerRadius(size.width / 9)
    val alpha = 1 - lifted

    inset(size.width * 0.03f) {
        drawRoundRect(Color(0x66DDF1F8), cornerRadius = corner, alpha = alpha)
        drawRoundRect(Color(0xCCFFFFFF), cornerRadius = corner, style = Stroke(size.width * 0.012f), alpha = alpha)
    }
    drawLine(Color(0x80FFFFFF), Offset(size.width * 0.14f, size.height * 0.45f), Offset(size.width * 0.45f, size.height * 0.14f), size.width * 0.035f, StrokeCap.Round, alpha = alpha)
}

private fun DrawScope.trail(path: List<Int>) {
    val pitch = size.width / TRAY
    val line = Path()

    path.forEachIndexed { index, die ->
        val (x, y) = middle(die) * pitch

        if (index == 0) line.moveTo(x, y) else line.lineTo(x, y)
    }
    drawPath(line, Trail, style = Stroke(pitch * 0.12f, cap = StrokeCap.Round))
}

/** Has [spell] told of each die that is touched, or dragged to, the first of those with where the drag is from, and [write] of its end. */
@Composable
private fun Modifier.spelling(isLive: Boolean, grid: LetterGrid, spell: (die: Int, from: Int?) -> Unit, write: () -> Unit): Modifier {
    val onDie by rememberUpdatedState(spell)
    val onWord by rememberUpdatedState(write)

    if (!isLive) return this

    return pointerInput(grid) {
        fun dieAt(at: Offset, near: Float): Int? {
            fun far(die: Int) = (at / (size.width / TRAY) - middle(die)).getDistance()

            return (0 until grid.size).minByOrNull(::far)?.takeIf { far(it) < near }
        }

        awaitEachGesture {
            val down = awaitFirstDown()
            var last = dieAt(down.position, near = 0.7f) ?: return@awaitEachGesture
            var isDragged = false
            onDie(last, null)

            do {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                val die = dieAt(change.position, NEAR)

                // Dragged too fast, it may not have been over the one between
                if (die != null && die != last && grid.touch(die, last)) {
                    // Whatever was touched before it is no part of its word
                    onDie(die, last.takeUnless { isDragged })
                    isDragged = true
                    last = die
                }
                change.consume()
            } while (change.pressed)

            if (isDragged) onWord()
        }
    }
}
