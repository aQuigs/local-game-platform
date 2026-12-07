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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.ui.cards.CARD_ASPECT
import com.sqftware.gamenight.ui.cards.PlayingCard

private const val FLIGHT_MILLIS = 200

fun flightTag(to: CardPlace) = "flight:${cardTag(to.pile, to.position)}"

/** The table as it was last drawn: what it showed, and where each pile was and each card drawn one by one. */
class Drawn(var view: TableView) {
    val piles = mutableMapOf<PileId, Rect>()
    val cards = mutableMapOf<CardPlace, Rect>()

    /** A card that is not drawn one by one is in the middle of its pile. One with no room left for it is nowhere. */
    operator fun get(place: CardPlace): Rect? =
        (cards[place] ?: piles[place.pile]?.run { (height / CARD_ASPECT / 2).let { Rect(center.x - it, top, center.x + it, bottom) } })?.takeUnless { it.isEmpty }
}

/** A card on its way [from] where it was on screen, if it was, with the [face] it has at either end. */
class Leg(val face: Card?, val from: Rect?, val to: CardPlace)

/**
 * The cards on their way since the table last changed. It is only a drawing: each lies already where it is going, and can
 * be touched there, but is not seen there until it lands.
 */
class Flight(val drawn: Drawn, val legs: List<Leg>) {
    private val arriving = legs.associateBy { it.to }
    val progress = Animatable(0f)
    val isUnderWay: Boolean by derivedStateOf { legs.isNotEmpty() && progress.value < 1f }

    fun isArriving(place: CardPlace): Boolean = isUnderWay && place in arriving

    /** One that was nowhere on screen fades in. */
    fun alphaAt(place: CardPlace): Float = if (arriving[place]?.from == null) progress.value else 0f
}

val LocalFlight = compositionLocalOf { Flight(Drawn(TableView(emptyList())), emptyList()) }

@Composable
fun rememberFlight(view: TableView, animated: Boolean): Flight {
    val drawn = remember { Drawn(view) }
    val flight = remember(view) {
        val travels = if (animated) travels(drawn.view, view) else emptyMap()

        Flight(drawn, travels.map { (to, from) -> Leg(view[to] ?: drawn.view[from], drawn[from], to) })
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

                PlayingCard(
                    leg.face,
                    with(LocalDensity.current) { from.width.toDp() },
                    Modifier
                        .graphicsLayer {
                            val to = flight.drawn[leg.to]
                            val at = lerp(from, to ?: from, flight.progress.value)

                            transformOrigin = TransformOrigin(0f, 0f)
                            translationX = at.left - corner.x
                            translationY = at.top - corner.y
                            scaleX = at.width / from.width
                            scaleY = scaleX
                            // One that leaves the screen fades out
                            alpha = if (to == null) 1 - flight.progress.value else 1f
                        }
                        .testTag(flightTag(leg.to)),
                    said = null,
                )
            }
        }
    }
}

@Composable
fun Modifier.drawnAs(pile: PileId): Modifier = drawnIn(LocalFlight.current.drawn.piles, pile)

/** A card that is on its way here is not seen here yet. */
@Composable
fun Modifier.drawnAs(card: CardPlace): Modifier {
    val flight = LocalFlight.current
    val unseen = if (flight.isArriving(card)) graphicsLayer { alpha = flight.alphaAt(card) } else this

    return unseen.drawnIn(flight.drawn.cards, card)
}

@Composable
private fun <T> Modifier.drawnIn(places: MutableMap<T, Rect>, place: T): Modifier {
    DisposableEffect(places, place) { onDispose { places.remove(place) } }

    // All of it, even where a hand that scrolls cuts it off
    return onGloballyPositioned { places[place] = it.findRootCoordinates().localBoundingBoxOf(it, clipBounds = false) }
}
