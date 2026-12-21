package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Test

/** Plays a [MissionGame] on from known positions, a whole team, vote or mission at a time, for the tests of its rules. */
abstract class MissionTable<S : MissionState>(protected val game: MissionGame<S>, private val success: Print, private val fail: Print) {
    protected fun S.moves(seat: Int) = game.legalMoves(this, Seat(seat))

    protected fun S.making(seat: Int, move: Move) = game.making(this, Seat(seat), move)

    protected fun S.pile(id: PileId, by: Int = 1) = game.view(this, Seat(by)).piles.single { it.id == id }

    protected fun S.picking(vararg team: Int) = team.fold(this) { state, seat -> state.making(leader.index, Move.Point(Seat(seat))) }

    /** With the first so many seats in favor. */
    protected fun S.voting(ayes: Int) = roles.indices.fold(making(leader.index, game.callVote)) { state, seat -> state.making(seat, if (seat < ayes) game.approve else game.reject) }

    /** What [seat] may play on a mission, by the card that does it. */
    protected fun S.playable(seat: Int): Map<Piece?, Move> {
        val cards = pile(game.cards(Seat(seat)), by = seat).secret

        return moves(seat).associateBy { cards[(it as Move.Play).positions.single()] }
    }

    protected fun S.playing(seat: Int, card: Print) = making(seat, playable(seat).getValue(PrintedCard(card)))

    /** Sends a team, of whom the [failing] play Fail. */
    protected fun S.sent(vararg team: Int, failing: Set<Int> = emptySet()) =
        team.fold(picking(*team).voting(roles.size)) { state, seat -> state.playing(seat, if (seat in failing) fail else success) }

    /** What someone without a seat has seen once each of these was shown. */
    protected fun List<S>.watched(): TableView = map { state -> seats(state.roles.size).map { game.view(state, it) } }.fold(null as TableView?) { before, views -> watched(views, before) }!!

    @Test
    fun onceEveryoneIsSeenAWatcherSeesTheirCardsAloneBeforeThem() {
        val refused = generateSequence(game.start(5, Rules.DEFAULT, seed = 1)) { it.picking(0, 1).voting(ayes = 0) }.take(6).toList()

        assertEquals(seats(5).map(game::role), refused.watched().piles.map { it.id }.filter { it.seat != null }.sortedBy { it.seat!!.index })
    }
}
