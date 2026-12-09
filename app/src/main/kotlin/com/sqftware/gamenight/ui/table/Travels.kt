package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.Piece
import com.sqftware.gamenight.cards.PieceKind
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView

/** A card by where it lies. */
data class CardPlace(val pile: PileId, val position: Int)

/** Only cards move from pile to pile: dice are rolled where they lie. */
internal val TableView.cardPiles: List<PileView> get() = piles.filter { it.kind == PieceKind.CARD }

/** The dice that have been rolled since [before], or with nothing seen before it, in a deal. */
fun rolled(before: TableView?, now: TableView, isDeal: Boolean): Set<CardPlace> {
    if (before == null && !isDeal) return emptySet()

    val were = before?.piles.orEmpty().associate { it.id to it.rolls }

    return now.piles.flatMapTo(mutableSetOf()) { pile ->
        pile.rolls.indices.filter { pile.rolls[it] != (were[pile.id]?.getOrNull(it) ?: 0) }.map { CardPlace(pile.id, it) }
    }
}

/**
 * Where each card that has come to another pile lay before, by where it lies now. One seen both times is known by its
 * face. Of the rest there is only how many each pile has lost, from where there is now a gap or else off its top, and
 * gained onto it.
 */
fun travels(before: TableView, now: TableView): Map<CardPlace, CardPlace> {
    // In each pile, where there is a gap now comes last, so that cards which may have stayed are found elsewhere first
    val lay = before.cardPiles.flatMap { pile ->
        val gaps = now.piles.firstOrNull { it.id == pile.id }?.gaps.orEmpty()
        val places = pile.places

        pile.cards.indices.sortedBy { places[it] in gaps }.map { CardPlace(pile.id, it) }
    }
    val were = before.seen(lay)
    val are = now.seen(now.places())
    val known = are.flatMap { (card, places) -> paired(places, were[card].orEmpty()) }

    val left = (lay - known.map { it.second }.toSet()).groupBy { it.pile }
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

operator fun TableView.get(place: CardPlace): Piece? = piles.firstOrNull { it.id == place.pile }?.cards?.getOrNull(place.position)

private fun TableView.seen(places: List<CardPlace>): Map<Piece?, List<CardPlace>> = places.filter { this[it] != null }.groupBy { this[it] }

private fun TableView.places(): List<CardPlace> = cardPiles.flatMap { pile -> pile.cards.indices.map { CardPlace(pile.id, it) } }
