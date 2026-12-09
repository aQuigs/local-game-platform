package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.TableView

/** Only cards move from pile to pile: dice are rolled where they lie. */
internal val TableView.cardPiles: List<PileView> get() = piles.filter { it.kind == PieceKind.CARD }

/** The dice that have been rolled since [before], or with nothing seen before it, in a deal. */
fun rolled(before: TableView?, now: TableView, isDeal: Boolean): Set<PiecePlace> {
    if (before == null && !isDeal) return emptySet()

    val were = before?.piles.orEmpty().associate { it.id to it.rolls }

    return now.piles.flatMapTo(mutableSetOf()) { pile ->
        pile.rolls.indices.filter { pile.rolls[it] != (were[pile.id]?.getOrNull(it) ?: 0) }.map { PiecePlace(pile.id, it) }
    }
}

/**
 * Where each card that has come to another pile lay before, by where it lies now. One seen both times is known by its
 * face. Of the rest there is only how many each pile has lost, from where there is now a gap or else off its top, and
 * gained onto it.
 */
fun travels(before: TableView, now: TableView): Map<PiecePlace, PiecePlace> {
    // In each pile, where there is a gap now comes last, so that cards which may have stayed are found elsewhere first
    val lay = before.cardPiles.flatMap { pile ->
        val gaps = now.piles.firstOrNull { it.id == pile.id }?.gaps.orEmpty()
        val places = pile.places

        pile.pieces.indices.sortedBy { places[it] in gaps }.map { PiecePlace(pile.id, it) }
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
private fun paired(now: List<PiecePlace>, before: List<PiecePlace>): List<Pair<PiecePlace, PiecePlace>> {
    val stayed = now.groupBy { it.pile }.flatMap { (pile, places) -> places.zip(before.filter { it.pile == pile }) }

    return stayed + (now - stayed.map { it.first }.toSet()).zip(before - stayed.map { it.second }.toSet())
}

operator fun TableView.get(place: PiecePlace): Piece? = piles.firstOrNull { it.id == place.pile }?.pieces?.getOrNull(place.position)

private fun TableView.seen(places: List<PiecePlace>): Map<Piece?, List<PiecePlace>> = places.filter { this[it] != null }.groupBy { this[it] }

private fun TableView.places(): List<PiecePlace> = cardPiles.flatMap { pile -> pile.pieces.indices.map { PiecePlace(pile.id, it) } }
