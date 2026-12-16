package com.sqftware.gamenight.table

/** The table as a move leaves it at once, before the host answers, with the places of the pieces it moved, which the host has yet to confirm. */
data class AtOnce(val view: TableView, val unsure: Set<PiecePlace>)

/**
 * What its seat's screen shows at once on making [move]: the pieces that the gesture moves lie where it puts them, and nothing else has
 * changed. Null where only the rules can tell what it does, as for a piece whose face its seat does not see, a roll or a word. The page
 * works out the same in `atonce.js`.
 */
fun TableView.atOnce(move: Move): AtOnce? = when (move) {
    is Move.Play -> moved(move.from, move.positions, move.to)
    is Move.Take -> unhidden(move.from)?.let { moved(move.from, it.pieces.indices.toList(), move.to) }
    is Move.Swap -> swapped(move)
    // Made as one of its plays
    is Move.Arrange -> null
    is Move.Flip, is Move.Say, is Move.Roll, is Move.Flick, is Move.Score, is Move.Point, is Move.Write -> null
}

private fun TableView.unhidden(id: PileId): PileView? = pile(id)?.takeIf { it.secret.isEmpty() }

private fun TableView.moved(from: PileId, positions: List<Int>, to: PileId): AtOnce? {
    val source = unhidden(from) ?: return null
    val target = unhidden(to) ?: return null
    // As the view says each would lie there, where that is not as it is held
    val moving = positions.map { source.pieces.getOrNull(it)?.let { piece -> target.turned[it] ?: piece } ?: return null }
    // How many of those alike go, only the rules can tell
    if (from == to || moving.isEmpty() || positions.any { source.counts.getOrElse(it) { 1 } > 1 }) return null

    val left = if (source.layout == PileLayout.SUPPLY) source else source.without(positions)
    val bets = moving.filterIsInstance<CasinoChip>()
    val landed = if (target.isToBetOn && bets.size == moving.size) {
        target.copy(chips = chips(target.chips.sum() + bets.sumOf { it.worth }))
    } else {
        target.copy(
            pieces = target.pieces + moving,
            rolls = if (target.rolls.isEmpty()) target.rolls else target.rolls + positions.map { source.rolls.getOrElse(it) { 0 } },
            counts = if (target.counts.isEmpty()) target.counts else target.counts + moving.map { 1 },
        )
    }
    val unsure = (target.pieces.size until landed.pieces.size).mapTo(mutableSetOf()) { PiecePlace(to, it) }

    return AtOnce(copy(piles = piles.map { if (it.id == from) left else if (it.id == to) landed else it }), unsure)
}

/** Without the pieces at [positions], of which a row with places left empty leaves those places empty too. */
private fun PileView.without(positions: List<Int>): PileView {
    fun <T> List<T>.kept() = filterIndexed { at, _ -> at !in positions }

    return copy(
        pieces = pieces.kept(),
        gaps = if (gaps.isEmpty()) gaps else gaps + positions.map { places[it] },
        faded = (faded - positions.toSet()).mapTo(mutableSetOf()) { at -> at - positions.count { it < at } },
        rolls = rolls.kept(),
        counts = counts.kept(),
        glow = emptyMap(),
        turned = emptyMap(),
    )
}

private fun TableView.swapped(move: Move.Swap): AtOnce? {
    val one = unhidden(move.from)?.pieces?.getOrNull(move.position) ?: return null
    val other = unhidden(move.with)?.pieces?.getOrNull(move.other) ?: return null

    fun PileView.put(at: Int, piece: Piece) = copy(pieces = pieces.toMutableList().also { it[at] = piece })

    val view = copy(piles = piles.map { if (it.id == move.from) it.put(move.position, other) else it }.map { if (it.id == move.with) it.put(move.other, one) else it })

    return AtOnce(view, move.pieces)
}
