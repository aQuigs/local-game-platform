package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.pieces.look

private const val FLIGHT_MILLIS = 200

fun flightTag(to: PiecePlace) = "flight:${pieceTag(to.pile, to.position)}"

/** Where a card lies on screen: its [middle], how [high] it is from bottom to top, and how far it is turned clockwise, in degrees. */
data class Lie(val middle: Offset, val high: Float, val turn: Float = 0f) {
    /** Part of the way [to] another, turning no farther than it has to. */
    fun toward(to: Lie, part: Float) = Lie(lerp(middle, to.middle, part), lerp(high, to.high, part), turn + part * ((to.turn - turn + 180).mod(360f) - 180))
}

/** The table as it was last drawn, if it has been: what it showed, and how a card would lie in the middle of each pile and each drawn one by one does. */
class Drawn(var view: TableView? = null) {
    val piles = mutableMapOf<PileId, Lie>()
    val cards = mutableMapOf<PiecePlace, Lie>()

    /** A card that is not drawn one by one is in the middle of its pile. One with no room left for it is nowhere. */
    operator fun get(place: PiecePlace): Lie? = (cards[place] ?: piles[place.pile])?.takeIf { it.high > 0 }
}

/** A [piece] on its way [from] where it was on screen, if it was, as it is seen at either end. */
class Leg(val piece: Piece?, val from: Lie?, val to: PiecePlace)

/**
 * The cards on their way since the table last changed, and the dice [rolled]. It is only a drawing: each card
 * lies already where it is going, and can be touched there, but is not seen there until it lands.
 */
class Flight(val drawn: Drawn, val legs: List<Leg>, val rolled: Set<PiecePlace> = emptySet()) {
    private val arriving = legs.associateBy { it.to }
    val tumbles = mutableMapOf<PiecePlace, Tumble>()
    val progress = Animatable(0f)
    val isUnderWay: Boolean by derivedStateOf { legs.isNotEmpty() && progress.value < 1f }

    fun isArriving(place: PiecePlace): Boolean = isUnderWay && place in arriving

    /** One that was nowhere on screen fades in. */
    fun alphaAt(place: PiecePlace): Float = if (arriving[place]?.from == null) progress.value else 0f
}

val LocalFlight = compositionLocalOf { Flight(Drawn(), emptyList()) }

@Composable
fun rememberFlight(view: TableView, animated: Boolean): Flight {
    val drawn = remember { Drawn() }
    val flight = remember(view) {
        val before = drawn.view

        if (animated && before != null) {
            Flight(drawn, travels(before, view).map { (to, from) -> Leg(view[to] ?: before[from], drawn[from], to) }, rolled(before, view))
        } else {
            Flight(drawn, emptyList())
        }
    }

    SideEffect { drawn.view = view }
    LaunchedEffect(flight) { flight.progress.animateTo(1f, tween(FLIGHT_MILLIS)) }

    return flight
}

/** Draws the cards on their way, over the whole table. */
@Composable
fun Flying(flight: Flight, view: TableView) {
    var corner by remember { mutableStateOf(Offset.Zero) }
    val squaredUp = view.piles.filter { it.layout == PileLayout.STACK || it.layout == PileLayout.ASIDE }.map { it.id }

    // From the left in any language, as where a card was on screen is measured
    Box(Modifier.fillMaxSize().onGloballyPositioned { corner = it.positionInRoot() }, AbsoluteAlignment.TopLeft) {
        if (flight.isUnderWay) {
            // Cards that go from one place to one other go as one
            for (leg in flight.legs.associateBy { it.from to if (it.to.pile in squaredUp) it.to.pile else it.to }.values) {
                val from = leg.from ?: continue
                val look = view.piles.first { it.id == leg.to.pile }.kind.look

                look.Face(
                    leg.piece,
                    with(LocalDensity.current) { (from.high / look.aspect).toDp() },
                    Modifier
                        .graphicsLayer {
                            val to = flight.drawn[leg.to]
                            val at = from.toward(to ?: from, flight.progress.value)

                            translationX = at.middle.x - corner.x - size.width / 2
                            translationY = at.middle.y - corner.y - size.height / 2
                            scaleX = at.high / from.high
                            scaleY = scaleX
                            rotationZ = at.turn
                            // One that leaves the screen fades out
                            alpha = if (to == null) 1 - flight.progress.value else 1f
                        }
                        .testTag(flightTag(leg.to)),
                    speaks = false,
                    dimmed = false,
                    step = 0,
                )
            }
        }
    }
}

@Composable
fun Modifier.drawnAs(pile: PileId): Modifier = drawnIn(LocalFlight.current.drawn.piles, pile)

/** A card that is on its way here is not seen here yet. */
@Composable
fun Modifier.drawnAs(card: PiecePlace): Modifier {
    val flight = LocalFlight.current
    val unseen = if (flight.isArriving(card)) graphicsLayer { alpha = flight.alphaAt(card) } else this

    return unseen.drawnIn(flight.drawn.cards, card)
}

@Composable
private fun <T> Modifier.drawnIn(places: MutableMap<T, Lie>, place: T): Modifier {
    DisposableEffect(places, place) { onDispose { places.remove(place) } }

    return onGloballyPositioned { places[place] = it.lie() }
}

/** All of it, even where a hand that scrolls cuts it off. */
private fun LayoutCoordinates.lie(): Lie {
    val middle = localToRoot(size.center.toOffset())
    val up = localToRoot(Offset(size.width / 2f, 0f)) - middle

    return Lie(middle, up.getDistance() * 2, up.clockwise)
}
