package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.counted
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What holds in every [DrawGame], and the words for the tests of each. */
abstract class DrawGameContract(private val game: DrawGame) : GameContract<DominoesState>(game) {
    protected val ann = Seat(0)
    protected val bob = Seat(1)
    protected val cat = Seat(2)

    protected fun DominoesState.moves(seat: Seat) = game.legalMoves(this, seat)

    protected fun DominoesState.make(seat: Seat, move: Move) = game.making(this, seat, move)

    protected fun DominoesState.play(seat: Seat, position: Int, to: PileId) = make(seat, playing(seat, position, to))

    protected fun DominoesState.score(seat: Seat) = scores.entries.first { seat in it.key }.value

    protected fun playing(seat: Seat, position: Int, to: PileId, word: String? = null) = Move.Play(game.hand(seat), listOf(position), to, word = word)

    protected fun goingOut(seat: Seat, to: PileId) = playing(seat, 0, to, word = "Domino!")

    protected fun drawing(seat: Seat) = Move.Flip(game.boneyard, game.hand(seat), "Draw a tile")

    @Test
    fun theTableAlwaysHoldsExactlyTheSet() = everyMatch { match, told ->
        assertEquals(told, Domino.set(6).counted(), match.state.run { hands.values.flatten() + boneyard + line.tiles }.counted())
    }

    @Test
    fun theHalvesThatTouchAlwaysMatch() = everyMatch { match, told ->
        val line = match.state.line
        val first = line.first ?: return@everyMatch

        for ((half, side) in listOf(first.first to line.left, first.second to line.right, first.first to line.up, first.first to line.down)) {
            val touching = side.fold(listOf(half)) { halves, tile -> halves + tile.first + tile.second }.chunked(2).filter { it.size == 2 }
            assertTrue("$told: $touching", touching.all { (one, other) -> one == other })
        }
    }
}
