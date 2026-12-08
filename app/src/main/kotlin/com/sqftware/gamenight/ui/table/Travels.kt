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
    val known = are.flatMap { (card, places) -> paired(places, were[card].orEmpty()) }

    val left = (before.places() - known.map { it.second }.toSet()).groupBy { it.pile }
    val come = (now.places() - known.map { it.first }.toSet()).groupBy { it.pile }
    // As many as a pile has of both have only stayed there, some of them turned over where they lie
    val gone = left.flatMap { (pile, places) -> places.drop(come[pile].orEmpty().size).asReversed() }
    val arrived = come.flatMap { (pile, places) -> places.drop(left[pile].orEmpty().size) }

    // A face seen for the first time can only have come from where none was seen
    return (known + arrived.sortedBy { now[it] == null }.zip(gone.sortedBy { before[it] != null })).filter { (to, from) -> to.pile != from.pile }.toMap()
}

/** Cards alike, each with where it lay: first as many as may have stayed in their piles, then the rest in the order they lie. */
private fun paired(now: List<CardPlace>, before: List<CardPlace>): List<Pair<CardPlace, CardPlace>> {
    val stayed = now.groupBy { it.pile }.flatMap { (pile, places) -> places.zip(before.filter { it.pile == pile }) }

    return stayed + (now - stayed.map { it.first }.toSet()).zip(before - stayed.map { it.second }.toSet())
}

operator fun TableView.get(place: CardPlace): Card? = piles.firstOrNull { it.id == place.pile }?.cards?.getOrNull(place.position)

private fun TableView.seen(): Map<Card?, List<CardPlace>> = places().filter { this[it] != null }.groupBy { this[it] }

private fun TableView.places(): List<CardPlace> = piles.flatMap { pile -> pile.cards.indices.map { CardPlace(pile.id, it) } }
