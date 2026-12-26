package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlinx.serialization.Serializable

/**
 * The smallest card game, for testing the contract without a real game's rules: seats take turns turning the top card of
 * their two-card hand onto a shared pile, and once every hand is empty the game ends with everyone tied. The rest of the
 * pack sits in a stock nobody touches.
 */
object Turnover : CardGame<Turnover.State> {
    @Serializable
    data class State(val table: Table, val turn: Seat, val players: Int)

    val pile = PileId("pile")
    val stock = PileId("stock")

    fun hand(seat: Seat) = PileId("hand", seat)

    override val name = "Turnover"
    override val overview = "Turn over your cards one by one. Nothing comes of it."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = State.serializer()
    override val players = 2..3
    override val options = emptyList<RuleOption<*>>()
    override val hasHands = true

    override fun howToPlay(rules: Rules) = paragraphs("Turn the top card of your hand onto the pile.")

    override fun start(players: Int, rules: Rules, seed: Long): State {
        val cards = standardDeck().shuffled(Random(seed))
        val hands = seats(players).associate { hand(it) to Pile(cards.subList(it.index * 2, it.index * 2 + 2), Faces.OWNER, "Hand") }
        val shared = mapOf(pile to Pile(emptyList(), Faces.UP, "Pile"), stock to Pile(cards.drop(players * 2), Faces.DOWN, "Stock"))

        return State(Table(hands + shared), Seat(0), players)
    }

    override fun table(state: State) = state.table

    override fun choices(state: State, seat: Seat): List<Choice<State>> =
        if (seat == state.turn && state.table[hand(seat)].isNotEmpty()) listOf(Move.Flip(hand(seat), pile).then { state.turning(seat) }) else emptyList()

    private fun State.turning(seat: Seat) = copy(table = table.moveTop(hand(seat), 1, pile), turn = Seat((seat.index + 1) % players))

    override fun outcome(state: State): Outcome? {
        val everyone = seats(state.players)

        return if (everyone.all { state.table[hand(it)].isEmpty() }) drawn(state.players) else null
    }

    override val inPlay = MidGame(2)

    override val stats: Stats<State> = Stats(count("Cards turned") { seat -> this.seat == seat })
}
