package com.sqftware.gamenight.cards

import com.sqftware.gamenight.cards.SlapGame.Companion.deck
import com.sqftware.gamenight.cards.SlapGame.Companion.pile
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** For the rule tests of a slap game. Decks are written bottom card first, so a seat turns the last card written. */
abstract class SlapGameTests<S>(private val game: SlapGame<S>) {
    protected val a = Seat(0)
    protected val b = Seat(1)
    protected val c = Seat(2)

    protected fun flip(seat: Seat) = Move.Flip(deck(seat), pile)

    protected fun slap(seat: Seat) = Move.Take(pile, deck(seat), "Slap")

    protected fun S.flipping(seat: Seat) = making(seat, flip(seat))

    protected fun S.slapping(seat: Seat) = making(seat, slap(seat))

    protected fun S.assertDeck(expected: String, seat: Seat) = assertEquals(cards(expected), game.table(this)[deck(seat)])

    protected fun S.assertPile(expected: String) = assertEquals(cards(expected), game.table(this)[pile])

    protected fun S.waitingOn() = game.waitingOn(this, seats(game.players.last).filterTo(mutableSetOf()) { game.legalMoves(this, it).isNotEmpty() })

    private fun S.making(seat: Seat, move: Move) = game.making(this, seat, move)

    /** The contract's players mostly slap wrong, which soon ends any game. */
    @Test
    fun playersWhoOnlySlapWhatTheyShouldFinishTheGame() {
        for (players in game.players) {
            for (seed in 1L..20L) {
                assertTrue("$players players, seed $seed", finishes(players, Random(seed)))
            }
        }
    }

    private fun finishes(players: Int, random: Random): Boolean {
        var state = game.start(players, Rules.DEFAULT, random.nextLong())

        repeat(20_000) {
            if (game.outcome(state) != null) {
                return true
            }

            val slap = seats(players).shuffled(random).firstOrNull { winsThePile(state, it) }
            val flip = seats(players).firstOrNull { flip(it) in game.legalMoves(state, it) }
            val slapped = slap != null && (flip == null || random.nextInt(4) > 0)
            state = if (slapped) state.slapping(checkNotNull(slap)) else state.flipping(checkNotNull(flip))
        }

        return false
    }

    private fun winsThePile(state: S, seat: Seat) =
        slap(seat) in game.legalMoves(state, seat) && game.table(state)[pile].isNotEmpty() && game.table(state.slapping(seat))[pile].isEmpty()
}
