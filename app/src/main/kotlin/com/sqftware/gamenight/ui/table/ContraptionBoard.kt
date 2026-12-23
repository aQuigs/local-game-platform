package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.rubbed
import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Placement
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.ui.pieces.LocalInLesson
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** How often at most the host is told what becomes of the trap. */
private const val SAYS_MILLIS = 100L

/** How long a piece let go is seen where it is before the next comes in sight, and then until what the host shows stands, whatever that is. */
private const val STAYS_MILLIS = 500L

/** How much of the pace of a finger on the crank is in what that evens out to after a sixtieth of a second. */
private const val EVENS = 0.2f

/** A [pace] in turns a second evened out with so much of a turn [around] in so many [seconds], which comes to the same however often a screen is drawn. */
internal fun evened(pace: Float, around: Float, seconds: Float) = pace + (around / seconds - pace) * (1 - (1 - EVENS).pow(seconds * 60))

/** How many turns a second jolt nothing, how much each more than that does, and how near its axle no finger turns the crank. */
private const val STEADY = 1.2f
private const val JOLTS = 500
private const val NEAREST = 1.2f

/** How fast a marble rolls down the gutter, in centimeters a second, to be heard as loud and as quick as recorded. */
private const val ROLLS = 30f

/** How high the row under what is in sight is. */
private val RowHigh = 48.dp

/** What there is to turn to. */
private val Turnable = LoosePiece.entries.map { it.name } + CRANK

/** A [Contraption] while it is set, cranked and goes off, over the row of its pieces and its crank. */
internal val ContraptionBoard = Whole(aspect = 1.35f, isAsWide = true) { pile, ui, touches, modifier -> Handled(pile, ui, touches, modifier) }

private sealed interface Grip {
    /** One that drags a [piece] from where it [starts], and itself came down [from], by its two [ways]. While that is in no place, it is [afloat]. */
    data class OnPiece(val piece: LoosePiece, val from: Offset, val starts: Offset, val ways: Pair<Offset, Offset>, val isNew: Boolean, val afloat: Offset?) : Grip

    /** One that goes around the axle of the crank, from which it is so far [at] a time and before that. */
    data class OnCrank(val was: Offset, val at: Offset) : Grip
}

/**
 * The trap in the hands of whoever has it, as they have moved it on this screen, from what its host [shown] last. That is told of it, and says whether a piece stays.
 */
private class Hands(shown: Contraption) {
    var trap by mutableStateOf(shown)
        private set

    var grip by mutableStateOf<Grip?>(null)
        private set

    /** The piece or the crank that its player has turned to, unless they go on to whatever is missing. */
    var turnedTo by mutableStateOf<String?>(null)

    private var told = shown

    /** Whether the piece last let go of was put in place, and had not been before. */
    private var isNew = false

    /** How many times a second the crank goes around. */
    var pace = 0f
        private set

    /** How much further than its whole degrees the crank has turned. */
    private var over = 0f

    /** Goes on from what its host shows, once that has all it was told or [at once][isAtOnce], but for what is in hand. */
    fun take(shown: Contraption, isAtOnce: Boolean = false) {
        val isUntold = grip == null && trap != told
        if (!isAtOnce && (shown.told < trap.told || isUntold)) return

        val mine = trap
        told = shown
        trap = when (val grip = grip) {
            null -> shown
            is Grip.OnPiece -> shown.copy(held = mine.held, lies = shown.lies - grip.piece + mine.lies.filterKeys { it == grip.piece })
            is Grip.OnCrank -> shown.copy(turned = mine.turned, jolt = mine.jolt)
        }
    }

    /** What to tell the host, if there is anything new. */
    fun news(): Contraption? {
        if (trap == told) return null

        trap = trap.copy(told = trap.told + 1)
        told = trap
        return trap
    }

    fun grab(called: String, sight: TrapSight, at: Offset) {
        if (called == CRANK) {
            grip = sight.fromAxle(at).let { Grip.OnCrank(it, it) }
            pace = 0f
            return
        }

        val piece = LoosePiece.valueOf(called)
        val ways = sight.ways(piece)
        val lies = trap.lies[piece]?.offset ?: ContraptionPlan.drawn.loose.getValue(piece).waits?.let { Offset(it, 0f) }
        val starts = lies?.let { sight.start(piece) + ways.first * it.x + ways.second * it.y } ?: sight.tray(piece).second

        turnedTo = called
        grip = Grip.OnPiece(piece, at, starts, ways, isNew = piece !in trap.lies, afloat = starts.takeIf { lies == null })
    }

    fun move(sight: TrapSight, at: Offset) = when (val grip = grip) {
        null -> Unit
        is Grip.OnPiece -> drag(grip, sight, at)
        is Grip.OnCrank -> this.grip = grip.copy(at = sight.fromAxle(at))
    }

    /** Where the piece goes in place it lies as it is held there, and anywhere else it is only in the hand. */
    private fun drag(grip: Grip.OnPiece, sight: TrapSight, at: Offset) {
        val piece = grip.piece
        val loose = ContraptionPlan.drawn.loose.getValue(piece)
        val to = grip.starts + at - grip.from
        val (first, second) = solved(grip.ways.first, grip.ways.second, to - sight.start(piece))
        val (along, aside) = loose.reach.map { (least, most) -> least..most }
        val isIn = loose.waits != null || (loose.swings || first in along) && second in aside

        this.grip = grip.copy(afloat = to.takeUnless { isIn })
        trap = if (isIn) {
            trap.copy(held = piece, lies = trap.lies + (piece to Placement((first.coerceIn(along) * Placement.FINE).roundToInt(), if (loose.aside == null) 0 else (second * Placement.FINE).roundToInt())))
        } else {
            trap.copy(held = null, lies = trap.lies - piece)
        }
    }

    /** Turns the crank by as much as a finger has gone around its axle in so many [seconds], forward alone. Too fast, and that jolts the board. It is out of hand once it snaps. */
    fun crank(seconds: Float) {
        val grip = grip as? Grip.OnCrank ?: return
        val (was, at) = grip
        val around = if (minOf(was.getDistance(), at.getDistance()) < NEAREST) 0f else atan2(at.x * was.y - was.x * at.y, was.x * at.x + was.y * at.y).coerceAtLeast(0f) / (2 * PI.toFloat())
        val turned = trap.turned + over + around * 360

        pace = evened(pace, around, seconds)
        over = turned % 1
        trap = trap.copy(turned = turned.toInt().coerceAtMost(Contraption.SNAPS), jolt = maxOf(trap.jolt, ((pace - STEADY) * JOLTS).roundToInt().coerceAtMost(Contraption.WORST)))
        this.grip = grip.copy(was = at).takeUnless { trap.hasSnapped }
    }

    /** A piece that is in no place goes back to its tray. Says whether one was put in place. */
    fun letGo(): Boolean {
        val left = grip as? Grip.OnPiece
        val isIn = left?.piece in trap.lies
        isNew = isIn && left?.isNew == true
        grip = null
        trap = trap.copy(held = null)

        return isIn
    }

    /** On to whatever is missing, once a new piece that was turned to is in place. */
    fun goOn() {
        if (isNew && turnedTo in trap.lies.keys.map { it.name }) turnedTo = null
    }
}

/**
 * The trap as the newest snapshot has it: how it goes off, if it does, from when that comes, or else once it has. While a seat here may hold it, this screen moves its
 * pieces and its crank by itself, and tells the host. The row of those keeps its place while it is not, for the trap to stay where it is.
 */
@Composable
private fun Handled(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val shows = pile.pieces.firstNotNullOfOrNull { it as? Contraption } ?: return
    val going = pile.pieces.firstNotNullOfOrNull { it as? ChainReaction }
    val mice = pile.pieces.filterIsInstance<Token>().map { it.picture % TokenSheet.ROOM }
    val held = touches.live { it.hold }
    val onHold by rememberUpdatedState { trap: Contraption -> held?.let { (seat, hold) -> touches.onMove(seat, hold.copy(held = trap)) } }
    val latest by rememberUpdatedState(shows)
    val hands = remember(held?.first) { held?.let { Hands(shows) } }
    val trap = { hands?.trap ?: shows }
    // What is in the hand is right under the finger, and never on its way there
    val told = gliding(Stance(shows), between = ::between)
    val resources = LocalResources.current
    val hear by rememberUpdatedState(LocalHeard.current)
    val kept by rememberUpdatedState(LocalKept.current)
    fun keep(cue: Cue, part: Float) = kept(cue, part, rubbed(part.toDouble()).toFloat())
    val pictures by produceState(TrapPictures.shown) { value = TrapPictures.read(resources) }

    // Seen from its start only by those who saw the trap before it
    val hasWaited = remember { booleanArrayOf(false) }.also { if (going == null) it[0] = true }[0]
    var frame by remember(going) { mutableFloatStateOf(if (hasWaited) 0f else Float.MAX_VALUE) }
    val frames = going?.run { millis * ChainReaction.FRAMES / 1000f } ?: 0f
    val scene by remember(hands, shows, going, mice) { derivedStateOf { TrapScene(hands?.trap?.let(::Stance) ?: told(), going, frame, mice) } }
    val called by remember(hands, shows, going, mice) {
        derivedStateOf { if (going != null) scene.stage else trap().let { of -> of.held?.name ?: hands?.turnedTo ?: LoosePiece.entries.firstOrNull { it !in of.lies }?.name ?: CRANK } }
    }
    var last by remember { mutableStateOf<TrapSight?>(null) }
    val goal = { scene.sight(called) }
    val sight = { goal().let { goal -> last?.takeIf { it.look == goal.look } ?: goal } }

    LaunchedEffect(going) {
        val from = withFrameNanos { it }
        try {
            while (frame < frames) {
                withFrameNanos { frame = (it - from) * ChainReaction.FRAMES / 1e9f }
                going?.let { keep(Cue.GUTTER_ROLLING, (it.rolling(frame) / ROLLS).coerceAtMost(1f)) }
            }
        } finally {
            keep(Cue.GUTTER_ROLLING, 0f)
        }
    }
    LaunchedEffect(called, going) {
        var before = withFrameNanos { it }
        do {
            withFrameNanos {
                last = sight().toward(goal(), (it - before) / 1e9f)
                before = it
            }
        } while (frame < frames || last?.isAt(goal()) == false)
    }

    if (hands != null) {
        val isCranking by remember(hands) { derivedStateOf { hands.grip is Grip.OnCrank } }
        val isLetGo by remember(hands) { derivedStateOf { hands.grip == null } }

        LaunchedEffect(hands, shows) { hands.take(shows) }
        LaunchedEffect(hands) {
            snapshotFlow { hands.trap }.collect {
                hands.news()?.let(onHold)
                delay(SAYS_MILLIS)
            }
        }
        LaunchedEffect(hands, isCranking) {
            if (!isCranking) return@LaunchedEffect
            try {
                var before = withFrameNanos { it }
                while (true) {
                    withFrameNanos {
                        hands.crank((it - before) / 1e9f)
                        before = it
                    }
                    keep(Cue.CRANK_TURNING, hands.pace.coerceAtMost(1f))
                }
            } finally {
                keep(Cue.CRANK_TURNING, 0f)
            }
        }
        LaunchedEffect(hands, isLetGo) {
            if (!isLetGo) return@LaunchedEffect
            delay(STAYS_MILLIS)
            hands.goOn()
            delay(STAYS_MILLIS)
            hands.take(latest, isAtOnce = true)
        }
    }

    val seen by rememberUpdatedState { called to sight() }
    val handling = if (hands == null) Modifier else Modifier.pointerInput(hands) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val (piece, from) = seen()
            if (piece == CRANK && !hands.trap.isSet) return@awaitEachGesture

            fun at(finger: Offset) = seen().second.pointed(finger, size.width.toFloat())
            down.consume()
            // Until it is dragged, a piece stays where it is
            val moved = if (piece == CRANK) down else awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture

            // Lifted, or taken away by the system, as when the app goes out of sight
            try {
                hands.grab(piece, from, at(down.position))
                hands.move(from, at(moved.position))
                val isLifted = drag(down.id) {
                    it.consume()
                    hands.move(seen().second, at(it.position))
                }

                // The last of its way may come only as it lifts
                if (isLifted) currentEvent.changes.firstOrNull { it.id == down.id }?.let { hands.move(seen().second, at(it.position)) }
            } finally {
                if (hands.letGo()) hear(Cue.PART_SET)
            }
        }
    }

    Column(modifier, Arrangement.Center, Alignment.CenterHorizontally) {
        Box(
            Modifier
                .weight(1f, fill = false)
                .aspectRatio(1 / SIGHT_ASPECT, matchHeightConstraintsFirst = true)
                .testTag(pileTag(pile.id))
                .semantics { contentDescription = pile.label.shown() }
                .systemGestureExclusion()
                .then(handling)
                .drawBehind {
                    val read = pictures ?: return@drawBehind
                    val loose = LoosePiece.entries.firstOrNull { going == null && it.name == called && it !in trap().lies && ContraptionPlan.drawn.loose.getValue(it).waits == null }

                    trap(scene, sight(), read, loose, (hands?.grip as? Grip.OnPiece)?.afloat, isAsked = hands != null && called == CRANK && trap().turned < 90)
                },
        )

        val isSet by remember(hands) { derivedStateOf { hands?.trap?.isSet == true } }
        if (hands != null) PieceTabs(called, isSet) { hands.turnedTo = it } else if (!LocalInLesson.current) Spacer(Modifier.height(RowHigh))
    }
}

/** Every loose piece and the crank, which waits for all of those, with the one that is in sight marked. */
@Composable
private fun PieceTabs(called: String, isSet: Boolean, onTurn: (String) -> Unit) = PrimaryTabRow(Turnable.indexOf(called), Modifier.height(RowHigh), containerColor = Color.Transparent) {
    for (tab in Turnable) {
        val isOpen = tab != CRANK || isSet

        Tab(tab == called, { onTurn(tab) }, Modifier.height(RowHigh).alpha(if (isOpen) 1f else 0.38f), isOpen, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
            Text(capitalized(tab), Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, MaterialTheme.typography.titleSmall.fontSize))
        }
    }
}
