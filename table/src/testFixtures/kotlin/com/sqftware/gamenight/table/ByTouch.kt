package com.sqftware.gamenight.table

/** A player who is shown [view] and offered [moves], and can only touch and press what a table screen lets them. */
internal class ByTouch(private val view: TableView, private val moves: List<Move>) {
    private val offers = mutableMapOf<Pick?, Offer>()
    private val untouched = offer(null)
    private val picks = mutableMapOf<Pair<PileId, List<Int>>, Offer?>()
    private val plays by lazy { moves.filterIsInstance<Move.Play>().mapTo(mutableSetOf()) { it.copy(word = null) } }

    /** Of the moves offered, and of those that they stand for, what the player cannot make. */
    fun beyondReach(): List<Move> = moves.flatMap(::choices).filterNot(::canMake)

    /** With as few and as many as a move that stands for many may be made with. */
    private fun choices(move: Move): List<Move> = when (move) {
        // One card that also has a play of its own goes by that, whatever its word, and whatever a try covers by what is legal, which comes after it
        is Move.Play if move.most != null -> listOf(move.fewest, move.most).map { move.copy(positions = move.positions.take(it)) }.distinct().filter { few -> few.copy(most = null, word = null) !in plays && moves.drop(moves.indexOf(move) + 1).none { it.covers(few) } }
        // Every piece is as good as another, and all of them would be too many
        is Move.Arrange -> listOf(move.pieces.first(), move.pieces.last()).distinct().flatMap { move.copy(pieces = listOf(it)).plays }
        is Move.Write -> listOf(move.least, move.most).distinct().map { move.copy(text = "${Move.Write.keys(move.signs).first(move::takes)}".repeat(it)) }
        is Move.Roll -> listOf(emptyList(), move.kept.drop(1)).map { move.copy(kept = it) }.distinct()
        is Move.Flick -> listOf(move.copy(ahead = Move.Flick.SLOWEST), move.copy(aside = -Move.Flick.FASTEST, ahead = Move.Flick.FASTEST))
        is Move.Press -> listOf(move, move.copy(isHard = !move.isHard))
        is Move.Shoot -> listOf(move.copy(fast = Move.Flick.SLOWEST), move.copy(toward = Move.Shoot.AROUND - 1, fast = Move.Flick.FASTEST, from = move.from?.let { Move.Shoot.ALONG - 1 }, twist = -Move.Shoot.MOST_TWIST))
        is Move.Tilt -> listOf(move, move.copy(aside = -Move.Tilt.MOST, ahead = Move.Tilt.MOST))
        is Move.Strike -> listOf(move.copy(fast = Move.Flick.SLOWEST), move.copy(x = Move.Strike.FARTHEST, y = Move.Strike.FARTHEST, fast = Move.Flick.FASTEST))
        is Move.Hold -> listOf(move, move.copy(held = view.pile(move.pile)?.pieces?.firstOrNull()))
        is Move.Pull -> listOf(move.copy(turn = -Move.Pull.HALF_TURN, far = 1), move.copy(turn = Move.Pull.HALF_TURN, far = Move.Pull.ALL))
        // Where nothing says what room there is, anywhere will do to try
        is Move.Lay -> listOf(move.shapes.first(), move.shapes.last()).map { move.with(if (move.room.isEmpty()) Laid(move.set, it) else it.placed(move.set, move.room).first()) }
        is Move.Fill -> listOf(move, move.copy(line = move.lines - 1, text = "A".repeat(move.most)))
        else -> listOf(move)
    }

    private fun canMake(move: Move): Boolean = when (move) {
        is Move.Flip -> move == untouched.touches[move.from] || move == untouched.onlyTurn || view.piles.firstOrNull { it.id == move.from }?.pieces.orEmpty().indices.any { picking(move.from, listOf(it))?.turn == move }
        is Move.Play -> move == move.positions.singleOrNull()?.let { untouched.playing(move.from, it) } || picking(move.from, move.positions)?.let { turned(it, move) }?.let { move == it.played || move in it.counted.values || move.turn == null && move == it.touches[move.to] } == true
        is Move.Arrange -> false
        is Move.Take -> move == untouched.touches[move.from] || move == untouched.pressed.singleOrNull { it.from == move.from && it.word == move.word } || move == lifting(move.from)?.touches?.get(move.to)
        is Move.Swap -> move == picking(move.from, listOf(move.position))?.takeIf { move.with in it.picking }?.swap(move.with, move.other)
        is Move.Say -> if (move.bid == null) move == (untouched.says + listOfNotNull(untouched.resign) + untouched.keys.values + untouched.touches.values.filterIsInstance<Move.Say>()).distinct().singleOrNull { it.word == move.word } else move == untouched.bids[move.bid] && canChoose(move.bid)
        is Move.Roll -> move == picking(move.pile, move.kept)?.rolling
        is Move.Score -> move == untouched.scores[move.line]
        is Move.Point -> move == untouched.points[move.seat]
        is Move.PointAt -> move == untouched.playing(move.pile, move.position) || move in picking(move.pile, listOf(move.position))?.let { if (it.pick?.isTouched == false) offer(it.touch(move.pile, move.position)) else it }?.wanted.orEmpty()
        // Using the table's feature makes it, which no touch does
        is Move.Use -> true
        is Move.Flick -> untouched.flick?.covers(move) == true
        is Move.Press -> untouched.presses.any { it.covers(move) }
        is Move.Shoot -> untouched.shoot?.covers(move) == true
        is Move.Tilt -> untouched.tilt?.covers(move) == true
        is Move.Strike -> untouched.strikes.any { it.covers(move) }
        is Move.Like -> untouched.likes.any { it.covers(move) }
        is Move.Touch -> move in untouched.spots
        is Move.Hold -> untouched.hold?.covers(move) == true
        is Move.Pull -> untouched.pull?.covers(move) == true
        is Move.Lay -> Offer(view, moves, chosen = move).held == move && untouched.isLive(move)
        is Move.Write -> move == Offer(view, moves, chosen = move).written
        is Move.Fill -> untouched.fill?.covers(move) == true
    }

    private fun offer(pick: Pick?) = offers.getOrPut(pick) { Offer(view, moves, pick) }

    /** Once the player has touched the pieces at [positions] one by one, and any others that start out picked, where each is not yet as it should be, if they all can be. */
    private fun picking(pile: PileId, positions: List<Int>): Offer? = picks.getOrPut(pile to positions) {
        (positions + untouched.pick?.takeIf { it.from == pile }?.positions.orEmpty()).distinct().fold<Int, Offer?>(untouched) { now, position ->
            if (now?.isPicked(pile, position) == position in positions) now
            else now?.takeIf { pile in it.picking && it.swap(pile, position) == null && it.playing(pile, position) == null && it.canTouch(pile, position) }?.let { offer(it.touch(pile, position)) }
        }
    }

    /** Once touches on what is picked have turned it as [move] lays it, if they can. */
    private fun turned(picked: Offer, move: Move.Play): Offer? =
        generateSequence(picked) { offer(it.touch(move.from, move.positions.first())) }.take(moves.size).firstOrNull { it.pick?.turn == move.turn }

    private fun lifting(pile: PileId): Offer? = if (pile in untouched.lifting) offer(untouched.lift(pile)) else null

    /** A bid is come to from the one like it below, if there is one, by going one higher. */
    private fun canChoose(bid: Bid): Boolean {
        val below = untouched.bids.keys.filter { it.isLike(bid) && it.count < bid.count }.maxByOrNull { it.count } ?: return true

        return Offer(view, moves, chosen = untouched.bids[below]).nextBid(higher = true) == bid
    }
}
