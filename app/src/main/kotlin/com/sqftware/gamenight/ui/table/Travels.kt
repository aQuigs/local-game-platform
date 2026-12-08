package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.TableView

/** A card by where it lies. */
data class CardPlace(val pile: PileId, val position: Int)

/**
 * Where each card that has come to another pile lay before, by where it lies now. One seen both times is known by its
 * face. Of the rest there is only how many each pile has lost off its top and gained onto it.
 */
fun travels(before: TableView, now: TableView): Map<CardPlace, CardPlace> {
    val were = before.seen()
    val are = now.seen()
    val known = are.mapNotNull { (card, place) -> were[card]?.takeIf { it.pile != place.pile }?.let { place to it } }

    val left = before.places { it !in are }.groupBy { it.pile }
    val come = now.places { it !in were }.groupBy { it.pile }
    // As many as a pile has of both have only stayed there, some of them turned over where they lie
    val gone = left.flatMap { (pile, places) -> places.drop(come[pile].orEmpty().size).asReversed() }
    val arrived = come.flatMap { (pile, places) -> places.drop(left[pile].orEmpty().size) }

    // A face seen for the first time can only have come from where none was seen
    return (known + arrived.sortedBy { now[it] == null }.zip(gone.sortedBy { before[it] != null })).toMap()
}

operator fun TableView.get(place: CardPlace): Card? = piles.firstOrNull { it.id == place.pile }?.cards?.getOrNull(place.position)

private fun TableView.seen(): Map<Card?, CardPlace> = places { it != null }.associateBy { this[it] }

private fun TableView.places(of: (Card?) -> Boolean): List<CardPlace> =
    piles.flatMap { pile -> pile.cards.indices.filter { of(pile.cards[it]) }.map { CardPlace(pile.id, it) } }
