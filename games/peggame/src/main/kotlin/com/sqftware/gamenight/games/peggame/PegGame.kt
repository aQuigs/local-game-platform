package com.sqftware.gamenight.games.peggame

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Race
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.looks
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.theLessTheBetter
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.watchedApart
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable

/** One player's board, and whose they look at in place of it, if anyone's. */
@Serializable
data class Hand(val pegs: Pegs = Pegs(), val watched: Seat? = null)

@Serializable
data class PegGameState(val hands: List<Hand>)

/** The peg game on the tables of Cracker Barrel: each player jumps the tees off a board of their own, and whoever leaves the fewest wins. */
object PegGame : Game<PegGameState> {
    override val name = "Cracker Barrel Peg Game"
    override val overview = "The wooden triangle of golf tees from the restaurant's tables. Jump them off one by one, and try to leave only one."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = PegGameState.serializer()
    override val wire = 290
    override val players = 1..MOST_SEATED
    override val usualMost = 6
    override val options = listOf(showMoves)
    override val category = GameCategory.BOARD
    override val inPlay get() = recorded
    // Each has a board that only they see, or they could copy one another
    override val hasHands = true
    override val takesTurns = false
    override val isReplayed = false

    internal val back = Move.Say("Back to your board")

    internal fun hole(seat: Seat, hole: Int) = PileId(HOLES[hole].name, seat)

    internal fun emptying(seat: Seat, hole: Int) = hole(seat, hole).let { Move.Flip(it, it) }

    internal fun jumping(seat: Seat, from: Int, to: Int) = Move.Play(hole(seat, from), listOf(0), hole(seat, to))

    override fun howToPlay(rules: Rules) = lessons

    override fun start(players: Int, rules: Rules, seed: Long) = PegGameState(List(players) { Hand() })

    override fun choices(state: PegGameState, seat: Seat): List<Choice<PegGameState>> {
        val (pegs, watched) = state.hands[seat.index]
        fun Move.leadsTo(next: Pegs) = then { state.with(seat) { copy(pegs = next) } }

        return when {
            !pegs.isSet -> HOLES.indices.map { emptying(seat, it).leadsTo(pegs.setBut(it)) }
            pegs.isOver -> looks(state.hands.size, seat, watched, back) { state.with(seat) { copy(watched = it) } }
            else -> pegs.jumps.map { jumping(seat, it.from, it.to).leadsTo(pegs.after(it)) }
        }
    }

    override fun tries(state: PegGameState, seat: Seat): List<Try> {
        val pegs = state.hands[seat.index].pegs
        if (pegs.isOver) return emptyList()

        val (empty, full) = HOLES.indices.partition { pegs.holes[it] == null }

        return full.flatMap { from -> empty.map { to -> Try(jumping(seat, from, to)) { "A tee jumps over the one beside it, into the hole just past that" } } }
    }

    /** Nobody is kept waiting by those who are done, though they may still look at the others' boards. */
    override fun waitingOn(state: PegGameState, able: Set<Seat>): Set<Seat> = able.filterTo(mutableSetOf()) { !state.hands[it.index].pegs.isOver }

    override fun outcome(state: PegGameState): Outcome? =
        if (state.hands.all { it.pegs.isOver }) placedByLowest(state.hands.size) { state.hands[it.index].pegs.left } else null

    override fun meritOf(score: String) = theLessTheBetter(score)

    override val stats: Stats<PegGameState> = Stats(
        atTheEnd("Tees left") { seat -> hands[seat.index].pegs.left },
        count("Jumps that cost a tee") { seat -> moveOf(seat) is Move.Play && after.hands[seat.index].pegs.prospect > before.hands[seat.index].pegs.prospect },
        race = Race("Tees left", points = { state -> seats(state.hands.size).associate { setOf(it) to state.hands[it.index].pegs.left } }) { state -> state.hands.all { it.pegs.isSet } },
    )

    override fun view(state: PegGameState, seat: Seat) = state.shownTo(seat)

    override fun watched(state: PegGameState, alike: TableView) = watchedApart(alike, said = outcome(state)?.lastWord())

    private fun PegGameState.with(seat: Seat, change: Hand.() -> Hand) = copy(hands = hands.with(seat, hands[seat.index].change()))
}
