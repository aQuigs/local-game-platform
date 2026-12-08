package com.sqftware.gamenight.games.speed

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

data class SpeedState(
    val table: Table,
    /** Feeds each shuffle of a new reserve and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** The seats that have asked for new middle cards, while neither can do anything else. */
    val asked: Set<Seat> = emptySet(),
)

/**
 * Speed: two seats play at once, each card one rank above or below either of the two in the middle, and draw back up to
 * five. The first seat with no cards wins.
 */
object Speed : CardGame<SpeedState> {
    override val name = "Speed"
    override val players = 2..2
    override val options = emptyList<RuleOption<*>>()
    override val hasHands = true
    override val takesTurns = false

    private const val HAND = 5
    private const val STOCK = 15
    private const val RESERVE = 5

    private val everyone = seats(2)

    val ask = CardMove.Say("Flip")

    override fun howToPlay(rules: Rules) = listOf(
        "Get rid of all your cards first. There are no turns: you both play as fast as you can.",
        "Play a card from your hand onto either pile in the middle if it's one higher or one lower than the card on top. " +
            "Aces go next to both kings and twos. A card that doesn't fit, or no longer does, stays in your hand.",
        "Touch your deck to draw whenever you have fewer than five cards in your hand.",
        "When neither of you can play or draw, you both press Flip to turn a new card onto each middle pile.",
    )

    fun hand(seat: Seat) = PileId("hand", seat)

    fun stock(seat: Seat) = PileId("stock", seat)

    val left = PileId("left")
    val right = PileId("right")
    val leftReserve = PileId("leftReserve")
    val rightReserve = PileId("rightReserve")

    private val reserves = mapOf(left to leftReserve, right to rightReserve)

    override fun start(players: Int, rules: Rules, seed: Long): SpeedState {
        val random = Random(seed)
        val cards = standardDeck().shuffled(random).iterator()
        fun take(count: Int) = List(count) { cards.next() }

        return deal(
            hands = everyone.map { take(HAND) },
            stocks = everyone.map { take(STOCK) },
            middle = listOf(take(1), take(1)),
            reserves = listOf(take(RESERVE), take(RESERVE)),
            seed = random.nextLong(),
        )
    }

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, stocks: List<List<Card>>, middle: List<List<Card>>, reserves: List<List<Card>>, seed: Long = 0): SpeedState {
        val piles = buildMap {
            for (seat in everyone) {
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(stock(seat), Pile(stocks[seat.index], Faces.DOWN, "Deck"))
            }
            put(leftReserve, Pile(reserves[0], Faces.DOWN, "Reserve"))
            put(left, Pile(middle[0], Faces.UP, "Left"))
            put(right, Pile(middle[1], Faces.UP, "Right"))
            put(rightReserve, Pile(reserves[1], Faces.DOWN, "Reserve"))
        }

        return SpeedState(Table(piles), seed)
    }

    override fun table(state: SpeedState) = state.table

    override fun notice(state: SpeedState, seat: Seat) = outcome(state)?.lastWord() ?: if (state.isStuck) Notice("Nobody can play") else null

    override fun outcome(state: SpeedState): Outcome? = state.winner?.let { winner -> Outcome(listOf(setOf(winner), everyone.toSet() - winner)) }

    override fun legalMoves(state: SpeedState, seat: Seat): List<CardMove> = when {
        state.winner != null -> emptyList()
        state.isStuck -> if (seat in state.asked) emptyList() else listOf(ask)
        else -> state.offered(seat)
    }

    /** A card is played on the one that lies where it goes, whatever goes on beside it. */
    override fun prompt(state: SpeedState, move: CardMove): Any? = if (move is CardMove.Play) state.table[move.to].last() else null

    override fun play(state: SpeedState, seat: Seat, move: CardMove): SpeedState = when (move) {
        is CardMove.Play -> if (state.fits(move)) state.copy(table = state.table.move(move.from, move.positions, move.to)) else state
        is CardMove.Flip -> state.copy(table = state.table.moveTop(move.from, 1, move.to))
        is CardMove.Say -> if (state.asked.isEmpty()) state.copy(asked = setOf(seat)) else state.withNewMiddleCards()
        is CardMove.Take, is CardMove.Swap -> throw IllegalArgumentException("Speed has no $move")
    }

    private val SpeedState.winner: Seat? get() = everyone.firstOrNull { table[hand(it)].isEmpty() && table[stock(it)].isEmpty() }

    private val SpeedState.isStuck get() = everyone.none { seat -> offered(seat).any { it !is CardMove.Play || fits(it) } }

    /**
     * Any card may be tried on either pile. Were only those that fit offered, every card one seat played would change what
     * the other is offered, and so refuse a play already on its way.
     */
    private fun SpeedState.offered(seat: Seat): List<CardMove> {
        val hand = table[hand(seat)]
        val plays = hand.indices.flatMap { position -> reserves.keys.map { CardMove.Play(hand(seat), listOf(position), it) } }
        val mayDraw = hand.size < HAND && table[stock(seat)].isNotEmpty()

        return if (mayDraw) plays + CardMove.Flip(stock(seat), hand(seat)) else plays
    }

    private fun SpeedState.fits(play: CardMove.Play) = areNeighbors(table[play.from][play.positions.single()].rank, table[play.to].last().rank)

    private fun areNeighbors(one: Rank, other: Rank) = (one.ordinal - other.ordinal).mod(Rank.inSuit.size) in setOf(1, Rank.inSuit.size - 1)

    /** A reserve that has run out is first made again from the middle pile beside it. */
    private fun SpeedState.withNewMiddleCards(): SpeedState {
        val random = Random(seed)
        val turned = reserves.toList().fold(table) { table, (middle, reserve) ->
            val stocked = if (table[reserve].isEmpty()) table.shuffle(middle, random).moveAll(middle, reserve) else table

            stocked.moveTop(reserve, 1, middle)
        }

        return copy(table = turned, seed = random.nextLong(), asked = emptySet())
    }
}
