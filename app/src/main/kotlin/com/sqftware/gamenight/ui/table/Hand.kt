package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** At each side of a hand, for the ring of a picked card, which a hand that scrolls would cut off. */
internal val HandMargin = Ring * 2

/** The cards a seat holds. At the start of its turn, one that can be played is brought to where they are spread. One that is handled here is touched to [onLift] a card, or put it down. */
@Composable
fun Hand(spot: Spot, owner: SeatUi?, touch: Touch?, card: Dp, width: Dp, onLift: ((position: Int) -> Unit)? = null) {
    val margin = spot.margin
    val density = LocalDensity.current
    val spread = with(density) { spreadOf(spot, card, width) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val drawn = LocalFlight.current.drawn

    if (touch != null) SideEffect { drawn.scrolling = spot.pile.id.takeIf { spread.maxScroll > 0 } }

    // Against the scroll, which would otherwise carry the card along
    fun x(index: Int) = spread.x(index, scroll.value.toFloat()) + scroll.value

    fun isSpread(index: Int) = spread.isSpread(index, scroll.value.toFloat())

    fun bringOut(index: Int) {
        if (!isSpread(index)) {
            scope.launch { scroll.animateScrollTo(spread.scrollTo(index).roundToInt()) }
        }
    }

    val playable = (touch as? Touch.Pieces)?.let { pieces -> spot.shown.indices.filter { pieces.offer.canPlay(spot.pile.id, spot.shown[it]) } }.orEmpty()

    // Only as these change, so that a player who then scrolls them away is left to
    LaunchedEffect(spot.pile.pieces, playable) {
        if (playable.none(::isSpread) && !scroll.isScrollInProgress) {
            playable.firstOrNull()?.let(::bringOut)
        }
    }

    // Too little of a packed card shows to be sure it is the one meant, so a touch only brings it out. The last has none over it
    val picking = (touch as? Touch.Pieces)?.let { pieces ->
        Touch.Pieces(pieces.offer) { position -> spot.shown.indexOf(position).let { if (isSpread(it) || it == spot.shown.lastIndex) pieces.onTouch(position) else bringOut(it) } }
    }
    val bringing = Modifier.pointerInput(spread) { detectTapGestures { at -> spot.shown.indices.lastOrNull { x(it) <= at.x }?.let(::bringOut) } }
    val scrolls = if (spread.maxScroll > 0) Modifier.horizontalScroll(scroll) else Modifier
    val length = width - margin * 2 + with(density) { spread.maxScroll.toDp() }
    val place = Modifier.width(width).then(scrolls).padding(horizontal = margin).size(length, card * spot.look.aspect)

    Box {
        PilePieces(spot.pile, spot.shown, owner, picking ?: touch, card, place.then(bringing), countedIn = width.takeIf { spot.fanned }, handling = spot.handling, onLift = onLift, at = { Offset(x(it), 0f) })

        // On the last card, which stays where it is as the others scroll
        if (spot.pile.tellsSize && spot.shown.size > 1) Count(spot.shown.size, Modifier.width(margin + with(density) { spread.x(spot.shown.lastIndex, 0f).toDp() } + card).readOutWithItsPile())
    }
}

private val Spot.margin get() = if (fanned) 0.dp else HandMargin

/** How a hand's cards lie in so much [width], within its margins. */
fun Density.spreadOf(spot: Spot, card: Dp, width: Dp) =
    HandSpread(spot.shown.size, card.toPx(), (width - spot.margin * 2).toPx(), if (spot.fanned) FANNED else if (spot.isAllFace) SIDE_BY_SIDE else if (spot.handling != null || spot.isKept) HANDLED else OVERLAP)
