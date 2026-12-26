package com.sqftware.gamenight.games.flip7

import com.sqftware.gamenight.games.flip7.Flip7.above
import com.sqftware.gamenight.games.flip7.Flip7.acting
import com.sqftware.gamenight.games.flip7.Flip7.flip
import com.sqftware.gamenight.games.flip7.Flip7.hit
import com.sqftware.gamenight.games.flip7.Flip7.line
import com.sqftware.gamenight.games.flip7.Flip7.stay
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

private val cards = (packFor(Rules.DEFAULT) + packFor(Rules.DEFAULT.with(Flip7.vengeance, true))).associateBy { "$it".replace(" ", "") }

/** As they are said, but for the spaces. */
internal fun cards(text: String) = text.split(" ").filter { it.isNotEmpty() }.map(cards::getValue)

/** Seat a is in turn. The deck's cards are written in the order they come up. */
abstract class Flip7Tests(private val rules: Rules) {
    protected val a = Seat(0)
    protected val b = Seat(1)
    protected val c = Seat(2)

    protected fun game(vararg lines: String, next: String = "12 11 10", rules: Rules = this.rules) = Flip7.inPlay(lines.map(::cards), cards(next).reversed(), rules)

    protected fun dealing(next: String) = game("", "", "", next = next).run { copy(tasks = seats(3).map { Flips(it, isDealt = true) }) }

    protected val Flip7State.onward get() = checkNotNull(Flip7.onward(this))

    protected fun Flip7State.making(seat: Seat, move: Move) = Flip7.making(this, seat, move)

    protected fun Flip7State.hits(seat: Seat) = making(seat, hit)

    protected fun Flip7State.stays(seat: Seat) = making(seat, stay)

    protected fun Flip7State.flips(seat: Seat, vararg left: Int) = left.fold(this) { state, each -> state.making(seat, flip(each)) }

    protected fun giving(to: Seat, at: Int = 0, pile: PileId = line(to)) = Move.Play(acting, listOf(at), pile)

    protected fun Flip7State.gives(seat: Seat, to: Seat, at: Int = 0) = making(seat, giving(to, at))

    protected fun Flip7State.moves(seat: Seat) = Flip7.legalMoves(this, seat)

    /** What each seat may set aside. */
    protected val Flip7State.setAside get() = listOf(a, b, c).map { seat -> Flip7.premoves(this, seat).map { it.first } }

    protected fun Flip7State.scoring(vararg points: Int) = copy(scores = seats(points.size).associate { setOf(it) to points[it.index] })

    protected fun Flip7State.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    protected fun Flip7State.assertCards(expected: String, seat: Seat) = assertEquals(cards(expected).partition { it.isNumber }, table[line(seat)] to table[above(seat)])

    protected fun Flip7State.assertTold(text: String, seat: Seat?, by: Seat = a) = Flip7.notice(this, by).let { assertEquals(text to seat, it?.text to it?.seat) }

    protected fun Flip7State.assertScores(vararg points: Int) {
        assertTrue(won != null)
        assertEquals(points.toList(), scores.values.toList())
    }
}
