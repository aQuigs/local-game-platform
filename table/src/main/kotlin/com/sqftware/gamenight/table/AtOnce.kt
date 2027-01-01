package com.sqftware.gamenight.table

/** The table as a move leaves it at once, before the host answers, with the places of the pieces it moved, which the host has yet to confirm. */
data class AtOnce(val view: TableView, val unsure: Set<PiecePlace>)

/**
 * What its seat's screen shows at once on making [move]: the pieces that the gesture moves lie where it puts them, and nothing else has
 * changed. Null where only the rules can tell what it does, as for a piece whose face its seat does not see, a roll or a word. The page
 * works out the same in `atonce.js`.
 */
fun TableView.atOnce(move: Move): AtOnce? = when (move) {
    is Move.Play -> moved(move.from, move.positions, move.to, move.turn)
    is Move.Take -> unhidden(move.from)?.let { moved(move.from, it.pieces.indices.toList(), move.to) }
    is Move.Swap -> swapped(move)
    // Made as one of its plays
    is Move.Arrange -> null
    is Move.Flip, is Move.Say, is Move.Roll, is Move.Flick, is Move.Shoot, is Move.Strike, is Move.Pull, is Move.Score, is Move.PointAt, is Move.Write, is Move.Use -> null
    // Its seat's own screen has it already, as that typed it
    is Move.Fill -> null
    is Move.Point -> handed(move.seat)
    is Move.Press -> stopped(move)
    is Move.Lay -> laid(move)
    is Move.Like -> liking(move)
    // Its board leans by its player's own hand alone, which would only lag the host's answer if it were shown ahead of that
    is Move.Tilt -> null
    // The finger on the glass is where it went already
    is Move.Touch -> null
    // Its holder's own screen moves what is held, and shows that by itself
    is Move.Hold -> null
}

private fun TableView.liking(like: Move.Like): AtOnce? {
    val liked = pile(like.pile)?.liked ?: return null
    val after = like.after(liked).takeIf { it != liked } ?: return null

    return AtOnce(copy(piles = piles.map { if (it.id == like.pile) it.copy(liked = after) else it }), emptySet())
}

/** Tweezers go to whoever they are passed to, as one hand gives them to another. Pointing at a seat does nothing else that a gesture shows. */
private fun TableView.handed(seat: Seat): AtOnce? {
    val pile = piles.firstOrNull { it.pieces.firstOrNull() is Tweezers } ?: return null
    val held = pile.pieces.first() as Tweezers

    return AtOnce(copy(piles = piles.map { if (it == pile) it.copy(pieces = listOf(held.laidDown(seat)) + it.pieces.drop(1)) else it }), emptySet())
}

/** Only what runs stops at once: any other button does what its rules say. */
private fun TableView.stopped(press: Move.Press): AtOnce? {
    val board = (pile(press.pile)?.pieces?.singleOrNull() as? SlideBoard)?.takeIf { it.isRunning } ?: return null

    return AtOnce(copy(piles = piles.map { if (it.id == press.pile) it.copy(pieces = listOf(board.stopped(press.after))) else it }), emptySet())
}

private fun TableView.laid(lay: Move.Lay): AtOnce? {
    val board = pile(lay.pile)?.pieces?.singleOrNull() as? LayingBoard ?: return null
    val laid = lay.laid ?: return null

    return AtOnce(copy(piles = piles.map { if (it.id == lay.pile) it.copy(pieces = listOf(board.laying(laid))) else it }), emptySet())
}

private fun TableView.unhidden(id: PileId): PileView? = pile(id)?.takeIf { it.secret.isEmpty() }

private fun TableView.moved(from: PileId, named: List<Int>, to: PileId, turn: Int? = null): AtOnce? {
    val source = unhidden(from) ?: return null
    val target = unhidden(to) ?: return null
    val positions = source.carried(named)
    // As the view says each would lie there, where that is not as it is held
    val moving = positions.map { source.pieces.getOrNull(it)?.let { piece -> (target.turned[it] ?: piece).turned(turn) } ?: return null }
    // How many of those alike go, only the rules can tell, but for a touch, which sends one, and a supply, which gives one of each
    if (from == to || moving.isEmpty() || !source.playsAtTouch && source.layout != PileLayout.SUPPLY && positions.any { source.counts.getOrElse(it) { 1 } > 1 }) return null

    val left = if (source.layout == PileLayout.SUPPLY) source.copy(counts = source.counts.mapIndexed { at, count -> if (at in positions) count - 1 else count }) else source.without(positions)
    val bets = moving.filterIsInstance<CasinoChip>()
    val landed = if (target.isToBetOn && bets.size == moving.size) {
        target.copy(chips = chips(target.chips.sum() + bets.sumOf { it.worth }))
    } else {
        target.copy(
            pieces = target.pieces + moving,
            // Into a rack's empty places first
            gaps = target.gaps - (target.pieces.size + target.gaps.size - target.padding).let { it until it + moving.size },
            rolls = if (target.rolls.isEmpty()) target.rolls else target.rolls + positions.map { source.rolls.getOrElse(it) { 0 } },
            counts = if (target.counts.isEmpty()) target.counts else target.counts + moving.map { 1 },
        )
    }
    val unsure = (target.pieces.size until landed.pieces.size).mapTo(mutableSetOf()) { PiecePlace(to, it) }

    return AtOnce(copy(piles = piles.map { if (it.id == from) left else if (it.id == to) landed else it }), unsure)
}

/** How many places are left empty at its end, as on a rack that keeps its width. */
private val PileView.padding: Int get() = (pieces.size + gaps.size - 1 downTo 0).takeWhile { it in gaps }.count()

/**
 * Without one of the pieces at each of [named], which leaves its place empty where it was the only one. A row on another leaves those empty,
 * as each lies on its own, a rack closes up as wide as it was, and any other closes up with no empty place at either end or beside another, as between suits.
 */
private fun PileView.without(named: List<Int>): PileView {
    val positions = named.filter { counts.getOrElse(it) { 1 } == 1 }
    fun <T> List<T>.kept() = filterIndexed { at, _ -> at !in positions }
    fun List<Boolean>.empty() = indices.filterTo(mutableSetOf()) { this[it] }
    val left = pieces.kept()
    val emptied = positions.map(places::get)
    // Whether each place still there is empty, in turn
    val row = (0 until pieces.size + gaps.size).filter { it !in emptied }.map { it in gaps }
    val tidy = row.filterIndexed { at, isEmpty -> !isEmpty || at > 0 && !row[at - 1] && false in row.drop(at + 1) }

    return copy(
        pieces = left,
        gaps = when {
            place is PilePlace.Over -> if (left.isEmpty()) emptySet() else gaps + emptied
            padding > 0 -> row.empty() + (row.size until row.size + emptied.size)
            else -> tidy.empty()
        },
        faded = (faded - positions.toSet()).mapTo(mutableSetOf()) { at -> at - positions.count { it < at } },
        rolls = rolls.kept(),
        counts = counts.mapIndexed { at, count -> if (at in named) count - 1 else count }.kept(),
        glow = emptyMap(),
        turned = emptyMap(),
    )
}

private fun TableView.swapped(move: Move.Swap): AtOnce? {
    val one = unhidden(move.from)?.pieces?.getOrNull(move.position) ?: return null
    val other = unhidden(move.with)?.pieces?.getOrNull(move.other) ?: return null

    // What has been told of a piece goes along with it
    val tag = pile(move.from)?.tags?.get(move.position)
    val otherTag = pile(move.with)?.tags?.get(move.other)

    fun PileView.put(at: Int, piece: Piece, tag: Tag?) = copy(pieces = pieces.with(at, piece), tags = if (tag == null) tags - at else tags + (at to tag))

    val view = copy(piles = piles.map { if (it.id == move.from) it.put(move.position, other, otherTag) else it }.map { if (it.id == move.with) it.put(move.other, one, tag) else it })

    return AtOnce(view, move.pieces)
}
