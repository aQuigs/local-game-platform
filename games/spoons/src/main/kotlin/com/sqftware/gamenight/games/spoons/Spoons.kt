package com.sqftware.gamenight.games.spoons

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Contenders
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PilePlace
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

data class SpoonsState(
    val table: Table,
    val contenders: Contenders,
    /** Feeds each round's shuffle and moves on with every use, so a replay deals the same cards. */
    val seed: Long,
    /** The seat that draws from the deck. */
    val dealer: Seat,
    /** The seats with a spoon this round, quickest first. */
    val spooned: List<Seat>,
) {
    val stillIn: Set<Seat> get() = contenders.stillIn

    val roundOver: Boolean get() = spooned.size == stillIn.size
}

/**
 * Spoons: cards go around the table, everyone drawing and passing at once, until a seat has four of a kind and grabs a
 * spoon. Then everyone grabs for one, and as there is one too few, a seat goes out each round.
 */
object Spoons : CardGame<SpoonsState> {
    override val name = "Spoons"
    override val players = 3..5
    override val options = emptyList<RuleOption<*>>()
    override val hasHands = true
    override val takesTurns = false

    internal val grab = CardMove.Say("Grab a spoon")
    internal val nextRound = CardMove.Say("Next round")

    private const val HAND = 4

    override fun howToPlay(rules: Rules) = listOf(
        "Don't be the one without a spoon. There is always one spoon fewer than there are players.",
        "You hold four cards. There are no turns: as fast as you like, draw a card, then pass one on to the next player. " +
            "The dealer draws from the deck, and everyone else draws what is passed to them.",
        "Get four of a kind and you grab a spoon. As soon as anyone does, everyone else can grab one too, so be quick!",
        "The player left without a spoon is out, and the rest play another round. The last player in wins.",
    )

    fun hand(seat: Seat) = PileId("hand", seat)

    /** The cards passed to a seat that it has yet to draw. */
    fun passed(seat: Seat) = PileId("passed", seat)

    val deck = PileId("deck")

    /** The cards that have been all the way around. */
    val discards = PileId("discards")

    override fun start(players: Int, rules: Rules, seed: Long) = deal(List(players) { emptyList() }, standardDeck(), seed).withNextRoundDealt()

    /** A round under way from cards as given, for tests that need to know every card. The last seat deals, and cards are drawn in the order given. */
    internal fun deal(hands: List<List<Card>>, deck: List<Card>, seed: Long = 0): SpoonsState {
        val contenders = Contenders(hands.size)
        val piles = buildMap {
            for (seat in contenders.seats) {
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(passed(seat), Pile(emptyList(), Faces.DOWN, "Passed", place = PilePlace.InMiddle))
            }
            put(Spoons.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(discards, Pile(emptyList(), Faces.DOWN, "Discards"))
        }

        return SpoonsState(Table(piles), contenders, seed, dealer = contenders.seats.last(), spooned = emptyList())
    }

    override fun table(state: SpoonsState) = state.table

    override fun notice(state: SpoonsState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.roundOver -> Notice("has no spoon and is out", state.contenders.out.last().single())
        else -> state.spooned.lastOrNull()?.let { Notice("grabs a spoon!", it) }
    }

    override fun facts(state: SpoonsState, seat: Seat): List<Fact> {
        val left = if (state.roundOver) 0 else state.stillIn.size - 1 - state.spooned.size

        return listOf(Fact("Spoons left", left.toString()), Fact("Dealer", seats = setOf(state.dealer))) + state.spooned.map { Fact("Spoon", seats = setOf(it)) }
    }

    override fun legalMoves(state: SpoonsState, seat: Seat): List<CardMove> = when {
        outcome(state) != null || seat !in state.stillIn -> emptyList()
        state.roundOver -> listOf(nextRound)
        seat in state.spooned -> emptyList()
        // And nothing else, so that whatever other seats do meanwhile, its grab is never stale
        state.spooned.isNotEmpty() || state.hasFourOfAKind(seat) -> listOf(grab)
        else -> state.cardMoves(seat)
    }

    override fun prompt(state: SpoonsState, move: CardMove): Any? = move.takeIf { it == grab }

    override fun play(state: SpoonsState, seat: Seat, move: CardMove): SpoonsState = when (move) {
        is CardMove.Say -> if (move == grab) state.withSpoonGrabbedBy(seat) else state.withNextRoundDealt()
        // The bottom card is the one passed first, so no card lies under newer ones for good
        is CardMove.Flip -> state.copy(table = state.table.move(move.from, listOf(0), move.to)).restocked()
        is CardMove.Play -> state.copy(table = state.table.move(move.from, move.positions, move.to)).restocked()
        is CardMove.Take, is CardMove.Swap -> throw IllegalArgumentException("Spoons has no $move")
    }

    override fun outcome(state: SpoonsState): Outcome? = state.contenders.outcome

    private fun SpoonsState.hasFourOfAKind(seat: Seat) = table[hand(seat)].groupBy { it.rank }.values.any { it.size == 4 }

    /** Other seats' moves change these only for a seat that had none, so they never make its tap stale. */
    private fun SpoonsState.cardMoves(seat: Seat): List<CardMove> {
        val cards = table[hand(seat)]
        val source = if (seat == dealer) deck else passed(seat)

        return when {
            cards.size > HAND -> cards.indices.map { CardMove.Play(hand(seat), listOf(it), passesTo(seat)) }
            table[source].isNotEmpty() -> listOf(CardMove.Flip(source, hand(seat)))
            else -> emptyList()
        }
    }

    private fun SpoonsState.following(seat: Seat) = stillIn.inTurnAfter(seat).first()

    private fun SpoonsState.passesTo(seat: Seat): PileId = following(seat).let { if (it == dealer) discards else passed(it) }

    private fun SpoonsState.restocked() = if (table[deck].isEmpty()) copy(table = table.moveAll(discards, deck)) else this

    private fun SpoonsState.withSpoonGrabbedBy(seat: Seat): SpoonsState {
        val holding = spooned + seat
        val without = stillIn - holding.toSet()

        return copy(spooned = holding, contenders = if (without.size == 1) contenders.without(without) else contenders)
    }

    private fun SpoonsState.withNextRoundDealt(): SpoonsState {
        val random = Random(seed)
        val dealt = table.gathered(deck).shuffle(deck, random).dealt(deck, stillIn.map(::hand), HAND)

        return copy(table = dealt, seed = random.nextLong(), dealer = following(dealer), spooned = emptyList())
    }
}
