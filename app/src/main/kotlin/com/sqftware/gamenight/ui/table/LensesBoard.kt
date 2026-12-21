package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.LensTone
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Lenses
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.pictured
import com.sqftware.gamenight.ui.pieces.put
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// All as in the page's lenses.js, in widths of simon.webp from its middle, to the right and down

/**
 * How far from the middle a lens is pressed, by the quarter it is in, and how near START's cap a finger presses it, which is too small to hit. Each lens
 * of simonlit.webp lights its quarter of simon.webp, as numbered in [Lenses.DYES].
 */
private const val INNER = 0.187f
private const val OUTER = 0.5f
private val StartAt = Offset(0f, 0.079f)
private const val NEAR_START = 0.06f

/** The least a press is lit and heard, in milliseconds, as on the toy. */
private const val HELD = 90L

private val toys = PictureSheet(R.drawable.simon)
private val tiles = PictureSheet(R.drawable.simonlit, columns = Lenses.DYES.size)

internal val LensesBoard = Whole(aspect = 1f) { pile, ui, touches, modifier ->
    // Each button as the seat here that it is offered to presses it
    val offered = touches.offers.flatMap { (seat, offer) -> offer.presses.filter(offer::isLive).map { press -> press.button to { touches.onMove(seat, press) } } }.toMap()

    // Nobody pressed what is pressed in an example, so that all of it lights as it is shown
    val here = ui.seats.filter { it.here && !ui.isExample }.mapTo(mutableSetOf()) { it.seat }

    Lighted(pile, ui.newest, here, offered, ui.isExample, modifier)
}

/** Which button a finger at [at] presses, in widths of the picture from its corner, if any. */
private fun buttonAt(at: Offset): Int? {
    val off = at - Offset(0.5f, 0.5f)

    return when {
        (off - StartAt).getDistance() <= NEAR_START -> Lenses.START
        off.getDistance() in INNER..OUTER -> (if (off.x > 0) 1 else 0) + if (off.y > 0) 2 else 0
        else -> null
    }
}

/** A lens lit from [from] until [until], in frame times, and heard while it is the last lit, where it [isHeard]. */
internal class LensLight(val lens: Int, val from: Long, var until: Long, val isHeard: Boolean = true) {
    // Which of all those lit it is, from the first: the last is heard
    var order = 0

    val tone get() = LensTone.entries[lens]
}

/**
 * Lights [lit] from [now] after these, which are in the order they light, one at a time, as on the toy: the last goes dark to let it in, though only
 * once it has been lit [HELD], and it waits for a gap of [off] after that. A buzz that [starts] cuts in at once, in place of all that is yet to light.
 * As `light` in the page's lenses.js.
 */
internal fun MutableList<LensLight>.light(lit: List<Lenses.Lit>, now: Long, off: Int, starts: Boolean, isHeard: Boolean = true) {
    if (lit.isEmpty() && !starts) return
    val cut = if (starts) now else lastOrNull()?.let { last -> if (last.until > now) maxOf(now, last.from + HELD) else last.until }

    if (cut != null) {
        removeAll { it.from > cut }
        forEach { it.until = minOf(it.until, cut) }
    }
    val first = lit.firstOrNull() ?: return
    val start = maxOf(now + first.from, if (starts || cut == null) now else cut + off)
    lit.mapTo(this) { LensLight(it.lens, start + it.from - first.from, start + it.until - first.from, isHeard) }
}

/** What lenses light, each view's from the frame it is first drawn on, and those held down here, each heard with [keep] while it is the last lit. A picture has one lit from the [start]. */
private class Lights(start: Int?, private val keep: (Heard, Float, Float) -> Unit) {
    private var shown: Lenses? = null
    private var due = emptyList<Pair<Lenses, Lenses?>>()
    private val lights = listOfNotNull(start).mapTo(mutableStateListOf<LensLight>()) { LensLight(it, 0, Long.MAX_VALUE, isHeard = false) }
    private val held = mutableStateMapOf<Deferred<Unit>, LensLight>()
    private var now by mutableLongStateOf(0L)
    private var order = 0
    private var buzzed = 0
    private var heard: LensLight? = null
    private var isHushed = false

    val lit: Set<Int> get() = (lights.filter { now >= it.from && now < it.until } + held.values).mapTo(mutableSetOf()) { it.lens }

    /** Lights what [lenses] light in place of those shown before, but for presses of seats [here], which lit as they were made, until all is dark. */
    suspend fun show(lenses: Lenses, here: Set<Seat>) {
        due += lenses to shown
        shown = lenses

        // From frame to frame only where a lens lights or goes dark
        while (true) {
            now = withFrameMillis { it }
            for ((view, before) in due) {
                val buzzes = view.isBuzzing && before?.isBuzzing == false

                // A buzz takes the speaker from any tone
                if (buzzes) buzzed = ++order
                lights.light(view.lit(before, here), now, view.off, buzzes, isHeard = !view.isBuzzing)
            }
            due = emptyList()
            // The last stays, for the next to keep a gap after it
            val last = lights.lastOrNull()
            lights.removeAll { it.until <= now && it !== last }
            lights.filter { it.order == 0 && it.from <= now }.forEach { it.order = ++order }
            speak()
            val next = lights.filter { it.until > now }.minOfOrNull { if (it.from > now) it.from else it.until } ?: break
            delay(next - now)
        }
    }

    /** Lights [lens] until it is [lifted], and at least [HELD]. */
    fun hold(lens: Int, lifted: Deferred<Unit>, scope: CoroutineScope) {
        held[lifted] = LensLight(lens, now, Long.MAX_VALUE).also { it.order = ++order }
        speak()
        scope.launch {
            try {
                delay(HELD)
                lifted.await()
            } finally {
                held -= lifted
                speak()
            }
        }
    }

    /** Has the tone heard of the lens lit last, if any is lit since the buzz. */
    private fun speak() {
        if (isHushed) return
        val last = (lights.filter { it.isHeard && it.order > 0 && now < it.until } + held.values).filter { it.order > buzzed }.maxByOrNull { it.order }
        if (last === heard) return

        heard?.let { keep(it.tone, 0f, 1f) }
        last?.let { keep(it.tone, 1f, 1f) }
        heard = last
    }

    /** Has nothing heard any more, as the lenses are gone. */
    fun hush() {
        heard?.let { keep(it.tone, 0f, 1f) }
        isHushed = true
    }
}

/**
 * Lenses as the [newest] snapshot has them, lit as each view says, but for the presses of seats [here], which lit as they were made: a finger coming
 * down on a button that is [offered] presses it, and its lens is lit and heard from then until the finger is up. For TalkBack, each is an action.
 */
@Composable
private fun Lighted(table: PileView, newest: State<Snapshot?>?, here: Set<Seat>, offered: Map<Int, () -> Unit>, isExample: Boolean, modifier: Modifier) {
    val pile = table.latest(newest)
    val lenses = pile.pieces.firstOrNull() as? Lenses ?: return
    val keep = LocalKept.current
    // An example opens on the lens lit last, as nothing in a picture of one ever changes
    val lights = remember { Lights(lenses.lit(Lenses()).lastOrNull()?.lens.takeIf { isExample }, keep) }
    val lit = remember { derivedStateOf { lights.lit } }.value
    val scope = rememberCoroutineScope()
    val start = stringResource(R.string.start)
    val sheet = tiles.read(LocalResources.current)

    LaunchedEffect(lenses) { lights.show(lenses, here) }
    DisposableEffect(lights) { onDispose(lights::hush) }

    val press by rememberUpdatedState { button: Int, lifted: Deferred<Unit> ->
        offered[button]?.let { make ->
            make()
            if (button != Lenses.START) lights.hold(button, lifted, scope)
        }
    }

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics {
                contentDescription = pile.label.shown()
                if (lit.isNotEmpty()) stateDescription = lit.sorted().joinToString { Lenses.DYES[it].title }
                customActions = offered.keys.sorted().map { button ->
                    CustomAccessibilityAction(Lenses.DYES.getOrNull(button)?.title ?: start) {
                        press(button, CompletableDeferred(Unit))
                        true
                    }
                }
            }
            .systemGestureExclusion()
            .pointerInput(Unit) {
                val lifts = mutableMapOf<PointerId, Pair<Int, CompletableDeferred<Unit>>>()

                try {
                    awaitPointerEventScope {
                        while (true) {
                            val changes = awaitPointerEvent().changes
                            // Up, or taken away, as by the system
                            lifts.keys.filter { id -> changes.none { it.id == id && it.pressed } }.forEach { lifts.remove(it)?.second?.complete(Unit) }
                            for (down in changes.filter { it.changedToDown() }) {
                                val button = buttonAt(down.position / size.width.toFloat()) ?: continue
                                // A button that is down comes back up before it can be pressed again
                                if (lifts.values.none { it.first == button }) press(button, CompletableDeferred<Unit>().also { lifts[down.id] = button to it })
                            }
                        }
                    }
                } finally {
                    lifts.values.forEach { it.second.complete(Unit) }
                }
            }
            .pictured(toys)
            .drawBehind {
                for (lens in lit) {
                    put(tiles, sheet, Rect(Offset(lens % 2 * size.width / 2, lens / 2 * size.height / 2), size / 2f), column = lens)
                }
            },
    )
}
