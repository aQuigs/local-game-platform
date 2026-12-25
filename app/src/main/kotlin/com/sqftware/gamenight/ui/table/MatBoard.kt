package com.sqftware.gamenight.ui.table

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.ui.LocalPopUps
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.left
import com.sqftware.gamenight.ui.pieces.pictured
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// All as in the page's mat.js, and the pictures as tools/twister.html draws them

/** The vinyl, its dots as on the real mat and the spinner, and the marks on the dots each seat holds, in seat order. */
private val Vinyl = Color(0xFFFBFBF8)
private val Paints = mapOf(Dye.RED to Color(0xFFD9252B), Dye.BLUE to Color(0xFF1F62C9), Dye.YELLOW to Color(0xFFF6CF12), Dye.GREEN to Color(0xFF1F9A48))
private val Marks = listOf(Color(0xFF1B1B1B), Color(0xFF7A3FB5), Color(0xFFF26FB4), Color(0xFF28C3D4))

/** The mark of [seat] on this mat, whose own player alone has fingers on it where it is one's own. */
private fun PileId.mark(of: Seat) = if (seat == null) Marks[of.index] else Marks.first()

/** How much of its cell a dot fills across, how much further a finger may roll before it has left the dot, and how much of a dot the mark of a finger that is not on this screen covers. */
private const val DOT = 0.8f
private const val SLACK = 1.35f
private const val MARK = 0.55f

/** Tags where the dots are that fingers are put on. */
internal const val DOTS = "dots"

/** How tall each end of the mat is, with the logo and the call. */
internal val MatEnd = 96.dp

/** How wide the mats of the others are at most over one's own, and those of more than three. */
private val Small = 48.dp
private val Smaller = 36.dp

/** How plain the mat and the name of someone who is out are, which stay where they were: were one's own mat to move, every finger on it would be off its dot. */
private const val OUT = 0.3f

/** How long a dot that someone else has takes to light up once, for as long as a finger was last put there. */
private const val GLOW_MILLIS = 700

private val hands = PictureSheet(R.drawable.twisterhands, columns = 4)
private val spinners = PictureSheet(R.raw.twisterspinner)
private val logos = PictureSheet(R.drawable.twisterlogo)
private val arrows = PictureSheet(R.drawable.twisterarrow)

private val PileView.mat get() = pieces.first() as Mat

/** Whether [seat] plays on this mat at a phone of its own, where it has everyone's name on it. */
internal fun PileView.isMatOf(seat: Seat): Boolean = (pieces.firstOrNull() as? Mat)?.let { it.isApart && (id.seat ?: seat) == seat && it.isPlayedBy(seat) } == true

/**
 * The mats of a game, one for all or one for each seat. On a phone whose players still play on one, it is that mat itself, whose dots their fingers are put
 * on as their moves: lying between them all, or in front of the one player here. On any other it is the spinner, to read the call from.
 */
internal val MatBoard = Whole(aspect = 2.2f, isAsWide = true) { _, ui, touches, modifier -> Mats(ui, touches, modifier) }

@Composable
private fun Mats(ui: TableUi, touches: Touches, modifier: Modifier) {
    val piles = ui.ofEach(PieceKind.MAT).filter { it.pieces.firstOrNull() is Mat }
    val here = ui.seats.filter { it.here }.mapTo(mutableSetOf()) { it.seat }
    val own = piles.firstOrNull { pile -> here.any(pile::isMatOf) || !pile.mat.isApart && here.isNotEmpty() && here.size == ui.seats.size }
    val pile = own ?: piles.firstOrNull() ?: return
    val mat = pile.mat

    val whose = when {
        // Nobody's among the rules
        ui.seats.isEmpty() -> ""
        mat.isApart -> stringResource(R.string.table_spin_for_all)
        else -> ui.seats.firstOrNull { it.seat == mat.turn }?.let { stringResource(R.string.table_spin, it.name.shown()) }.orEmpty()
    }
    val spin = Spin(mat, whose, rememberTumble(pile, 0), ui.timer)
    val all = modifier.testTag(pileTag(pile.id)).semantics { contentDescription = pile.label.shown() }

    // The vinyl is as light on any felt
    if (own != null) CompositionLocalProvider(LocalContentColor provides Color.Black) { Held(own, piles - own, spin, here, ui, touches, all) } else Spun(piles, spin, ui.seats, all)
}

/** The spinner's [mat], which [whose] spin it is, the arrow's [tumble] to rest, while it has one, and the [timer] of its call, once it stands. */
private class Spin(val mat: Mat, val whose: String, val tumble: Tumble?, val timer: Timer?) {
    // Only then may its finger be put down, which is when a pointer that comes down counts for it
    val isCalled get() = timer != null
}

/**
 * The mat that those [here] play on. Lying between them, it has the logo and the call at each end, facing the seat at that end: the first at the foot, and the
 * other upside down at the head. In front of one player it has them at the head alone, clear of their hand, over the mats of the [others], if they have
 * their own, and who has which mark on it, if they share it.
 */
@Composable
private fun Held(pile: PileView, others: List<PileView>, spin: Spin, here: Set<Seat>, ui: TableUi, touches: Touches, modifier: Modifier) {
    if (!ui.isExample) StaysTurned()

    var size by remember { mutableStateOf(Size.Zero) }
    val slop = LocalViewConfiguration.current.touchSlop
    val dots = remember { DotsOf { size } }
    val grips = remember { Grips(pile.id, here, dots, slop) }
    var due by remember { mutableStateOf<Long?>(null) }
    var taken by remember { mutableStateOf<Int?>(null) }
    val spins = pile.rolls.firstOrNull() ?: 0
    val isHolding = ui.newest?.value?.hold != null
    val settle by rememberUpdatedState {
        for ((seat, move) in grips.moves(spin.mat, spins, ui.live, now(), isHolding)) touches.onMove(seat, move)
        due = grips.due
        taken = grips.taken
    }
    LaunchedEffect(spin.mat, ui.live, isHolding) { settle() }
    // A finger given time to come back has it only so long, and one that slid has landed once it stops
    OnceDue(due, settle)
    val left by spin.timer.left()
    val popUps = LocalPopUps.current

    Column(modifier.background(Vinyl)) {
        if (spin.mat.isApart) {
            End(spin, left, Modifier)
            if (others.isNotEmpty()) SmallMats(others, ui.seats, if (others.size > 3) Smaller else Small, Modifier.padding(bottom = 4.dp))
        } else {
            End(spin, left, Modifier.rotate(180f))
        }
        Box(Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal))) {
            Canvas(
                Modifier
                    .testTag(DOTS)
                    .fillMaxSize()
                    .onSizeChanged { size = it.toSize() }
                    .pointerInput(grips) {
                        awaitPointerEventScope {
                            while (true) {
                                val changes = awaitPointerEvent().changes
                                val time = now()
                                val lifted = mutableListOf<Long>()
                                for (change in changes) {
                                    when {
                                        change.changedToDown() -> {
                                            grips.down(change.id.value, change.position, time)
                                            // It would cover the call, and a hand on the mat has no finger free to put it away
                                            popUps?.currentSnackbarData?.dismiss()
                                        }
                                        change.changedToUp() -> lifted += change.id.value
                                        else -> grips.moved(change.id.value, change.position, time)
                                    }
                                    change.consume()
                                }
                                grips.up(lifted, time)
                                settle()
                            }
                        }
                    },
            ) {
                drawMat(spin.mat) { seat, center, radius -> pile.id.mark(seat).let { if (seat in here) drawCircle(it, radius * 1.12f, center, style = Stroke(radius * 0.12f)) else drawMark(it, center, radius) } }
            }
            taken?.let { spot ->
                spin.mat.held[spot]?.seat?.let { seat -> Taken(ui.seats.firstOrNull { it.seat == seat }?.name.orEmpty(), pile.id.mark(seat), dots.center(spot), dots.radius) }
            }
        }
        if (!spin.mat.isApart) End(spin, left, Modifier) else if (pile.id.seat == null) Players(spin.mat, ui.seats, Modifier.fillMaxWidth().padding(vertical = 6.dp))
    }
}

/** Keeps the screen turned as it is: lying flat, a bump would turn the mat out from under every finger. */
@Composable
private fun StaysTurned() {
    val activity = LocalActivity.current

    DisposableEffect(activity) {
        val was = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { if (was != null) activity.requestedOrientation = was }
    }
}

/** Lights up the dot at [center] that [name] was first to, past the finger that hides it, again and again, with whose it is over it and a knock heard here alone. */
@Composable
private fun Taken(name: String, mark: Color, center: Offset, radius: Float) {
    val glow by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(GLOW_MILLIS, easing = LinearOutSlowInEasing)))
    val heard = LocalHeard.current
    LaunchedEffect(center) { heard(Cue.KNOCK) }

    // A layer of its own, so that the mat is not drawn again as it glows
    Canvas(Modifier.fillMaxSize().graphicsLayer {}) {
        drawCircle(mark.copy(alpha = 0.7f * (1 - glow)), radius * (1.1f + glow), center)
        drawCircle(Color.White, radius * 1.3f, center, style = Stroke(radius * 0.4f))
        drawCircle(mark, radius * 1.3f, center, style = Stroke(radius * 0.24f))
    }
    Text(
        stringResource(R.string.table_taken, name.shown()),
        Modifier
            .layout { measurable, constraints ->
                val words = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))

                layout(constraints.maxWidth, constraints.maxHeight) {
                    // Over the finger, or under it where that would be off the mat
                    val over = (center.y - radius * 1.8f).roundToInt() - words.height
                    val under = (center.y + radius * 1.8f).roundToInt()
                    words.place((center.x.roundToInt() - words.width / 2).coerceIn(0, maxOf(constraints.maxWidth - words.width, 0)), if (over >= 0) over else under)
                }
            }
            .background(Color.Black, RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        color = Color.White,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Black,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Each player by the mark of their fingers on the [mat] they share. */
@Composable
private fun Players(mat: Mat, seats: List<SeatUi>, modifier: Modifier) = Row(modifier, Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
    for ((seat, name) in seats) {
        Row(Modifier.weight(1f, fill = false).alpha(if (mat.isPlayedBy(seat)) 1f else OUT), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Box(Modifier.size(14.dp).background(Marks[seat.index], CircleShape))
            Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The mats that some of the [seats] have for themselves, each over whose it is. */
@Composable
private fun SmallMats(piles: List<PileView>, seats: List<SeatUi>, wide: Dp, modifier: Modifier = Modifier) =
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        for (pile in piles) {
            val isOut = pile.id.seat?.let(pile.mat::isPlayedBy) == false

            Column(Modifier.weight(1f, fill = false).width(wide).alpha(if (isOut) OUT else 1f), horizontalAlignment = Alignment.CenterHorizontally) {
                SmallMat(pile, Modifier.fillMaxWidth())
                Text(seats.firstOrNull { it.seat == pile.id.seat }?.name.orEmpty(), style = MaterialTheme.typography.pileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

@Composable
private fun SmallMat(pile: PileView, modifier: Modifier) = Canvas(modifier.aspectRatio(Mat.ACROSS / Mat.ROWS.toFloat()).background(Vinyl, RoundedCornerShape(4.dp))) {
    drawMat(pile.mat) { seat, center, radius -> drawMark(pile.id.mark(seat), center, radius) }
}

/** With lines close enough for the three of a call to fit beside the spinner at the largest that text among the cards may be. */
private val TextStyle.tight get() = copy(lineHeight = fontSize * 1.1f)

/** The logo, and what the spinner says: whose spin it is, until its call can be answered, and then the call, with how much of its time is [left]. */
@Composable
private fun End(spin: Spin, left: Float, modifier: Modifier) {
    Row(modifier.fillMaxWidth().height(MatEnd).padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        // The call first: the logo takes what room is left
        Image(painterResource(R.drawable.twisterlogo), contentDescription = null, Modifier.weight(1f, fill = false).widthIn(max = 132.dp).padding(end = 8.dp))
        Row(Modifier.height(80.dp).background(Color.White, RoundedCornerShape(14.dp)).padding(horizontal = 8.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            SpinnerFace(spin, Modifier.size(56.dp))
            if (spin.isCalled) {
                Box(Modifier.size(44.dp, 53.dp).pictured(hands, spin.mat.call.finger.ordinal))
                Column {
                    Text(spin.whose, color = Color.DarkGray, style = MaterialTheme.typography.labelMedium.tight)
                    Text(spin.mat.call.finger.name, style = MaterialTheme.typography.titleLarge.tight, fontWeight = FontWeight.Black)
                    DyeWord(spin.mat.call.dye, 14.dp, MaterialTheme.typography.titleMedium.tight)
                }
                Canvas(Modifier.size(28.dp)) {
                    drawCircle(Color.LightGray, style = Stroke(size.minDimension * 0.14f))
                    drawArc(Color.Black, -90f, 360f * left, useCenter = false, style = Stroke(size.minDimension * 0.14f))
                }
            } else {
                Text(spin.whose, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** The color called, as a dot of it beside its name. */
@Composable
private fun DyeWord(dye: Dye, dot: Dp, style: TextStyle) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.padding(end = dot / 2).size(dot).background(Paints.getValue(dye), CircleShape))
    Text(dye.name, style = style, fontWeight = FontWeight.Black)
}

private val LogoPlace = BiasAlignment(0f, -0.174f)

/** The spinner with its arrow where the newest spin left it, turning there as any spinner does. */
@Composable
private fun SpinnerFace(spin: Spin, modifier: Modifier) = Box(modifier.pictured(spinners)) {
    Box(Modifier.align(LogoPlace).fillMaxWidth(0.42f).aspectRatio(388f / 93).pictured(logos))
    Box(Modifier.fillMaxSize().rotate(spin.mat.degrees.toFloat()).then(spin.tumble?.motion ?: Modifier).pictured(arrows))
}

/** The spinner as large as there is room for, whose spin it is and then its call, and the mats small below, for who holds which dot. */
@Composable
private fun Spun(piles: List<PileView>, spin: Spin, seats: List<SeatUi>, modifier: Modifier) = BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val side = minOf(maxWidth, maxHeight * 0.5f)

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (spin.whose.isNotEmpty()) Text(spin.whose, style = MaterialTheme.typography.titleMedium)
        SpinnerFace(spin, Modifier.size(side))
        Row(Modifier.height(48.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            if (spin.isCalled) {
                Text(spin.mat.call.finger.name, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                DyeWord(spin.mat.call.dye, 28.dp, MaterialTheme.typography.headlineLarge)
            }
        }
        if (piles.first().id.seat != null) {
            for (row in piles.chunked(4)) SmallMats(row, seats, if (piles.size > 4) side * 0.2f else side * 0.3f)
        } else {
            SmallMat(piles.first(), Modifier.width(side * 0.45f))
            if (spin.mat.isApart && seats.isNotEmpty()) Players(spin.mat, seats, Modifier)
        }
    }
}

/** The dots of [mat], each one held with the [mark] of the seat whose finger is on it. */
private fun DrawScope.drawMat(mat: Mat, mark: DrawScope.(Seat, Offset, Float) -> Unit) {
    val dots = DotsOf { size }
    for (spot in 0 until Mat.DOTS) {
        drawCircle(Paints.getValue(Mat.colorOf(spot)), dots.radius, dots.center(spot))
        mat.held[spot]?.let { mark(it.seat, dots.center(spot), dots.radius) }
    }
}

/** The [mark] of a finger that is on another screen, rimmed to stand out on a dot of any color. */
private fun DrawScope.drawMark(mark: Color, center: Offset, radius: Float) {
    drawCircle(Vinyl, radius * (MARK + 0.08f), center)
    drawCircle(mark, radius * MARK, center)
}

/** The dots of a mat drawn as large as [size] says, in its rows from the first seat's end at the foot. */
internal class DotsOf(private val size: () -> Size) : Dots {
    private val cell get() = size().let { Size(it.width / Mat.ACROSS, it.height / Mat.ROWS) }
    val radius get() = cell.minDimension * DOT / 2

    fun center(spot: Int) = cell.let { Offset(it.width * (spot % Mat.ACROSS + 0.5f), size().height - it.height * (spot / Mat.ACROSS + 0.5f)) }

    override fun under(at: Offset) = (0 until Mat.DOTS).firstOrNull { (at - center(it)).getDistance() <= radius }

    override fun isOn(at: Offset, spot: Int) = (at - center(spot)).getDistance() <= radius * SLACK
}

internal fun now() = System.nanoTime() / 1_000_000

/** Asks [again] once it is [due], if it is ever. */
@Composable
internal fun OnceDue(due: Long?, again: () -> Unit) {
    LaunchedEffect(due) {
        val until = due ?: return@LaunchedEffect
        while (now() < until) delay(until - now())
        again()
    }
}
