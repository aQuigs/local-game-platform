package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.ui.LocalTouches
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Tip
import com.sqftware.gamenight.ui.showAWhile
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch


/** How long a piece shakes at a touch that can do nothing, how far it goes, and how many swings it makes, either way in turn. */
private const val SHAKE_MILLIS = 300
private val Shake = 4.dp
private const val SWINGS = 6

/** How long why a try came back is said at its pile. The page has the same. */
private const val REFUSED_MILLIS = 3_000L

/** Lets this phone's player alone hear a cue, as their settings have it. Nothing is heard where the app has not said how. */
val LocalHeard = staticCompositionLocalOf<(Heard) -> Unit> { {} }

/** Lets this phone's player alone hear something on and on, so much of as loud as it was recorded and so many times as quick, until that is 0, as their settings have it. */
val LocalKept = staticCompositionLocalOf<(Heard, Float, Float) -> Unit> { { _, _, _ -> } }

/** How far aside, of the farthest, is something that makes so many [swings], either way in turn, at so much [part] of the way through, as it dies down to still. */
internal fun shook(part: Float, swings: Int): Float = sin(part * swings * PI.toFloat()) * (1 - part)

/**
 * Shakes the piece at [place] at a tap, which does nothing else, with a knock heard here alone, and sends nothing. It is only drawn aside, so it ends exactly
 * where it was and nothing else moves. One that is [secret] makes no sound, or whoever sits near would hear that it cannot be played. The page's `shake` does the same.
 */
@Composable
internal fun Modifier.refusing(place: PiecePlace, secret: Boolean): Modifier {
    val heard = LocalHeard.current
    val drawn = LocalFlight.current.drawn
    val shaken = drawn.shaken
    val aside = if (drawn.shaking == place && shaken.isRunning) Modifier.offset { IntOffset((shook(shaken.value, SWINGS) * Shake.toPx()).roundToInt(), 0) } else Modifier

    return pointerInput(place, secret, heard) {
        coroutineScope {
            awaitEachGesture {
                awaitFirstDown()
                // Not taken from a hand, which still brings out a card packed among others
                if (waitForUpOrCancellation() == null) return@awaitEachGesture

                if (!secret) heard(Cue.KNOCK)
                launch {
                    drawn.shaking = place
                    shaken.snapTo(0f)
                    shaken.animateTo(1f, tween(SHAKE_MILLIS, easing = LinearEasing))
                }
            }
        }
    }.then(aside)
}

/** A try made at the pile [at] on the table as [on] showed it, which the host has yet to answer. */
internal class Tried(val at: PileId, val on: Snapshot) {
    companion object {
        fun of(move: Move, on: Snapshot?): Tried? = on?.let { snapshot -> move.triedAt?.let { Tried(it, snapshot) } }
    }
}

/** Why the host refused a try, said over the [box] on screen of the pile it was made at, each time anew. */
private class Refused(val box: Rect, val words: String)

/** Says why the host refused the try last made here, if it did, for a while at the pile it was made at. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun BoxScope.RefusalTip(tried: Tried?, newest: State<Snapshot?>?, drawn: Drawn) {
    val wording = LocalWording.current
    val touches = LocalTouches.current
    val tip = rememberTooltipState(isPersistent = true)
    var refused by remember { mutableStateOf<Refused?>(null) }

    LaunchedEffect(tried) {
        val made = tried ?: return@LaunchedEffect
        val answer = snapshotFlow { newest?.value }.filterNotNull().first { it.answers(made.on) }
        val why = answer.view.notice?.takeIf { answer.view.isRefused(made.on.view) } ?: return@LaunchedEffect

        drawn.piles[made.at]?.let { refused = Refused(it.box, why.about(null, wording)) }
    }

    LaunchedEffect(refused) {
        if (refused == null) return@LaunchedEffect

        tip.showAWhile(touches, REFUSED_MILLIS)
        refused = null
    }

    refused?.let { Tip(it.words, tip, over(it.box, drawn), isHeld = false) {} }
}
