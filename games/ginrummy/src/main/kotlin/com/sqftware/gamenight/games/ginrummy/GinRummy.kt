package com.sqftware.gamenight.games.ginrummy

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Melds
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** What a hand waits on the seat in turn for. */
sealed interface Stage {
    /** To take the first card turned up or pass, which the other seat may have [passed]. */
    data class Upcard(val passed: Boolean = false) : Stage

    /** To draw a card, which is from the deck if both seats have [refused] the first discard. */
    data class Drawing(val refused: Boolean = false) : Stage

    /** To discard, but not the card it has [taken] from the discards, or to knock. */
    data class Discarding(val taken: Card? = null) : Stage

    /** To lay its melds, having knocked. */
    data object Knocked : Stage

    /** To lay its melds, and to lay off on the other seat's, which has knocked. */
    data object Answering : Stage

    data object Over : Stage
}

data class GinRummyState(
    val table: Table,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    val scores: Scores,
    val dealer: Seat,
    val turn: Seat,
    val stage: Stage,
    /** The most that the cards in no meld may come to for a seat to knock. */
    val limit: Int,
    /** What points are multiplied by in this hand. */
    val worth: Int,
    val notice: Notice?,
)

/** Gin Rummy: make melds of nearly a whole hand, and knock while the rest comes to less than the other seat's. */
object GinRummy : CardGame<GinRummyState> {
    val targetOption = RuleOption.Pick("ginRummy.target", "Points that win the game", choices = listOf(50, 100, 200), default = 100)
    val knockOption = RuleOption.Pick("ginRummy.knock", "Knock with", choices = listOf(TEN, UPCARD, GIN), default = TEN, words = mapOf(TEN to "10 or less", UPCARD to "The upcard or less", GIN to "Gin only"))

    override val name = "Gin Rummy"
    override val players = 2..2
    override val options = listOf(targetOption, knockOption)
    override val hasHands = true

    // The choices of what to knock with
    internal const val TEN = 10
    internal const val UPCARD = 1
    internal const val GIN = 0

    private const val DEALT = 10
    private const val BONUS = 25

    /** A hand that comes to this many cards in the deck is nobody's. */
    private const val LAST = 2

    private val kinds = Melds()

    val deck = PileId("deck")
    val discard = PileId("discard")
    val knock = PileId("knock")

    internal val pass = Move.Say("Pass")
    internal val done = Move.Say("Done")

    fun hand(seat: Seat) = PileId("hand", seat)

    /** As many as ten cards make. */
    fun melds(seat: Seat) = (1..3).map { PileId("meld$it", seat) }

    override fun howToPlay(rules: Rules): List<String> {
        val limit = when (rules[knockOption]) {
            TEN -> "10 points or less"
            UPCARD -> "no more points than the first card turned up"
            else -> null
        }

        return listOfNotNull(
            "Be the first to ${rules[targetOption]} points.",
            "Collect melds. A meld is a set, three or four cards of one rank, or a run, three or more in a row of one suit. Aces are low. Cards in no meld count against you: " +
                "10 for a king, queen or jack, 1 for an ace, and its number for any other.",
            "Draw from the deck or take the top discard, then discard another card. The first card turned up is offered to each player before anyone draws.",
            if (limit == null) {
                "Once your whole hand but one card is in melds, you have gin: lay that card face down on Knock."
            } else {
                "Once the cards in none of your melds come to $limit, you can knock: lay your discard face down on Knock. If they come to nothing, you have gin."
            },
            "Then lay your melds. The other player lays theirs" + if (limit == null) "." else ", and can lay off their other cards by adding them to your melds, unless you have gin.",
            "The knocker scores the difference between what is left in the two hands. If the other player has as little left or less, that's an undercut, and they score the difference plus $BONUS.".takeIf { limit != null },
            "Gin scores $BONUS plus everything left in the other hand.",
            "If the first card turned up is a spade, the hand counts double.".takeIf { rules[knockOption] == UPCARD },
            "If only $LAST cards are left in the deck, nobody scores for the hand. The winner of a hand deals the next, and the other player goes first.",
        )
    }

    override fun start(players: Int, rules: Rules, seed: Long): GinRummyState {
        val random = Random(seed)
        val dealer = seats(players).random(random)

        return deal(List(players) { emptyList() }, standardDeck(), rules = rules, seed = random.nextLong(), turn = dealer).dealtBy(dealer)
    }

    /** A hand from cards as given, bottom card first, with [turn] to draw, for [start] and for tests that need to know every card. */
    internal fun deal(
        hands: List<List<Card>>,
        deck: List<Card> = emptyList(),
        discard: List<Card> = emptyList(),
        rules: Rules = Rules.DEFAULT,
        seed: Long = 0,
        turn: Seat = Seat(0),
    ): GinRummyState {
        val everyone = seats(hands.size)
        val piles = buildMap {
            put(GinRummy.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(GinRummy.discard, Pile(discard, Faces.UP, "Discard"))
            put(knock, Pile(emptyList(), Faces.DOWN, "Knock"))
            for (seat in everyone) {
                melds(seat).forEach { put(it, Pile(emptyList(), Faces.UP, "Meld", PileLayout.ROW)) }
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
            }
        }

        return GinRummyState(Table(piles), rules, seed, everyone.associate { setOf(it) to 0 }, turn.other, turn, Stage.Drawing(), limit = TEN, worth = 1, notice = null)
    }

    override fun table(state: GinRummyState) = state.table

    override fun notice(state: GinRummyState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: GinRummyState, seat: Seat): List<Fact> {
        val limit = if (state.limit == GIN) Fact("Gin only") else Fact("Knock with", "${state.limit} or less")
        val double = Fact("Counts double").takeIf { state.worth > 1 }
        val unmatched = Fact("Unmatched", "${state.unmatched(seat)}", setOf(seat)).takeIf { state.stage !is Stage.Over && state.table.faces(hand(seat)) != Faces.UP }

        return state.scores.facts() + listOfNotNull(unmatched, limit, double)
    }

    /** Of the places for a meld that are empty, only the next of a seat that is laying is shown. */
    override fun view(state: GinRummyState, seat: Seat): TableView {
        val spare = seats(2).flatMap { owner -> melds(owner).filter { state.table[it].isEmpty() } } - setOfNotNull(state.place)
        val whole = super.view(state, seat)

        return whole.copy(piles = whole.piles.filter { it.id !in spare })
    }

    override fun choices(state: GinRummyState, seat: Seat): List<Choice<GinRummyState>> {
        fun drawing(from: PileId) = Move.Flip(from, hand(seat)).then { state.drawing(from) }

        return when (val stage = state.stage) {
            Stage.Over -> listOf(nextHand.then { state.dealtBy(state.dealer) })
            else if seat != state.turn -> emptyList()
            is Stage.Upcard -> listOf(drawing(discard), pass.then { state.passing(stage) })
            is Stage.Drawing -> if (stage.refused) listOf(drawing(deck)) else listOf(drawing(deck), drawing(discard))
            is Stage.Discarding -> state.discards(stage)
            Stage.Knocked, Stage.Answering -> state.lays() + listOfNotNull(done.then { state.laid() }.takeIf { state.isEnough })
        }
    }

    /** A seat with nothing left to lay has no need to say so. */
    override fun onward(state: GinRummyState): GinRummyState? = if (state.isLaying && state.lays().isEmpty()) state.laid() else null

    override fun outcome(state: GinRummyState): Outcome? = if (state.scores.values.any { it >= state.rules[targetOption] }) state.scores.outcome() else null

    private val Seat.other get() = Seat(1 - index)

    private val Card.points get() = rank.aceLow.coerceAtMost(10)

    private val GinRummyState.isLaying get() = stage == Stage.Knocked || stage == Stage.Answering

    /** Where the seat in turn lays its next meld, if it is to. */
    private val GinRummyState.place get() = if (isLaying) melds(turn).firstOrNull { table[it].isEmpty() } else null

    private fun GinRummyState.left(seat: Seat) = table[hand(seat)].sumOf { it.points }

    private fun GinRummyState.dealtBy(dealer: Seat): GinRummyState {
        val random = Random(seed)
        val hands = listOf(dealer.other, dealer).map(::hand)
        val squared = hands.fold(table.gathered(deck)) { table, hand -> table.turned(hand, Faces.OWNER) }
        val dealt = squared.shuffle(deck, random).dealt(deck, hands, DEALT).moveTop(deck, 1, discard)
        val upcard = dealt[discard].single()
        val byUpcard = rules[knockOption] == UPCARD

        return copy(
            table = dealt,
            seed = random.nextLong(),
            dealer = dealer,
            turn = dealer.other,
            stage = Stage.Upcard(),
            limit = if (byUpcard) upcard.points else rules[knockOption],
            worth = if (byUpcard && upcard.suit == Suit.SPADES) 2 else 1,
            notice = offering(upcard, dealer.other),
        )
    }

    private fun offering(upcard: Card, seat: Seat) = Notice("can take the $upcard or pass", seat)

    private fun GinRummyState.passing(upcard: Stage.Upcard): GinRummyState = copy(
        turn = turn.other,
        stage = if (upcard.passed) Stage.Drawing(refused = true) else Stage.Upcard(passed = true),
        notice = if (upcard.passed) Notice("passes too", turn) else offering(table[discard].last(), turn.other),
    )

    private fun GinRummyState.drawing(from: PileId): GinRummyState {
        val card = table[from].last().takeIf { from == discard }

        return copy(table = table.moveTop(from, 1, hand(turn)), stage = Stage.Discarding(card), notice = Notice(card?.let { "takes the $it" } ?: "draws a card", turn))
    }

    private fun GinRummyState.discards(stage: Stage.Discarding): List<Choice<GinRummyState>> {
        val held = Held(table[hand(turn)])

        return held.positions.filter { held.cards[it] != stage.taken }.flatMap { at ->
            val play = Move.Play(hand(turn), listOf(at), discard)
            val knocking = play.copy(to = knock, word = "Knock").takeIf { held.least(held.positions - at) <= limit }

            listOfNotNull(play.then { discarding(at) }, knocking?.then { knocking(at) })
        }
    }

    private fun GinRummyState.discarding(position: Int): GinRummyState {
        val discarded = table.move(hand(turn), listOf(position), discard)

        return if (discarded[deck].size <= LAST) {
            copy(table = discarded, stage = Stage.Over, notice = Notice("The deck ran out: nobody scores"))
        } else {
            copy(table = discarded, turn = turn.other, stage = Stage.Drawing(), notice = Notice("discards the ${discarded[discard].last()}", turn))
        }
    }

    private fun GinRummyState.knocking(position: Int): GinRummyState {
        val knocked = copy(table = table.move(hand(turn), listOf(position), knock), stage = Stage.Knocked)

        return knocked.copy(notice = Notice(if (knocked.unmatched(turn) == 0) "has gin!" else "knocks!", turn, Sound.KNOCK))
    }

    /** What [seat]'s hand comes to with all the melds it can, and one card too many discarded. */
    private fun GinRummyState.unmatched(seat: Seat): Int {
        val held = Held(table[hand(seat)])

        return if (stage is Stage.Discarding && seat == turn) held.positions.minOf { held.least(held.positions - it) } else held.least()
    }

    /** What a seat that has knocked must lay all but: nothing at all if it can. */
    private val GinRummyState.goal get() = if (unmatched(turn) == 0) 0 else limit

    /** Whether the seat in turn may be done laying. */
    private val GinRummyState.isEnough get() = stage == Stage.Answering || left(turn) <= goal

    /** Every meld the seat in turn may lay, and every card it may add to one. Having knocked, it may lay none that would keep it from its goal. */
    private fun GinRummyState.lays(): List<Choice<GinRummyState>> {
        val held = Held(table[hand(turn)])
        val most = if (stage == Stage.Answering) Int.MAX_VALUE else goal
        val hasGin = table[hand(turn.other)].isEmpty()
        val onto = melds(turn) + if (stage == Stage.Answering && !hasGin) melds(turn.other) else emptyList()

        fun mayLay(cards: List<Int>) = held.least(held.positions - cards.toSet()) <= most

        val fresh = place?.let { place -> held.melds.filter(::mayLay).map { cards -> Move.Play(hand(turn), cards, place).then { laying(cards, place) } } }.orEmpty()
        val added = held.positions.filter { mayLay(listOf(it)) }.flatMap { at ->
            onto.filter { goesOn(it, held.cards[at]) }.map { meld -> Move.Play(hand(turn), listOf(at), meld, word = if (meld.seat == turn) "Add" else "Lay off").then { adding(at, meld) } }
        }

        return fresh + added
    }

    private fun GinRummyState.goesOn(meld: PileId, card: Card) = goesOnTop(meld, card) || kinds.isMeld(listOf(card) + table[meld])

    private fun GinRummyState.goesOnTop(meld: PileId, card: Card) = kinds.isMeld(table[meld] + card)

    private fun GinRummyState.laying(positions: List<Int>, place: PileId): GinRummyState {
        val laid = table.move(hand(turn), checkNotNull(kinds.inOrder(table[hand(turn)], positions)), place)

        return copy(table = laid, notice = Notice("lays ${laid[place].joinToString()}", turn))
    }

    private fun GinRummyState.adding(position: Int, meld: PileId): GinRummyState {
        val card = table[hand(turn)][position]
        val from = listOf(position)
        val laid = if (goesOnTop(meld, card)) table.move(hand(turn), from, meld) else table.moveUnder(hand(turn), from, meld)

        return copy(table = laid, notice = Notice(if (meld.seat == turn) "adds the $card" else "lays off the $card", turn))
    }

    /** The seat in turn has laid all it will, so the rest of its hand is shown. */
    private fun GinRummyState.laid(): GinRummyState {
        val shown = copy(table = table.turned(hand(turn), Faces.UP))
        val left = left(turn)

        return if (stage == Stage.Answering) shown.scored() else shown.copy(turn = turn.other, stage = Stage.Answering, notice = Notice(if (left == 0) "has gin!" else "has $left left", turn))
    }

    private fun GinRummyState.scored(): GinRummyState {
        val knocker = turn.other
        val (knockers, others) = left(knocker) to left(turn)

        return when {
            table[hand(knocker)].isEmpty() -> wonBy(knocker, others + BONUS, "has gin")
            knockers < others -> wonBy(knocker, others - knockers, "wins $knockers to $others")
            else -> wonBy(turn, knockers - others + BONUS, "undercuts $others to $knockers")
        }
    }

    private fun GinRummyState.wonBy(seat: Seat, points: Int, how: String): GinRummyState {
        val scored = points * worth

        return copy(stage = Stage.Over, dealer = seat, scores = scores.adding { if (seat in it) scored else 0 }, notice = Notice("$how, and scores $scored", seat))
    }

    /** A hand of [cards] with all the [melds] in it. */
    private class Held(val cards: List<Card>) {
        val positions = cards.indices.toSet()
        val melds = kinds.among(cards)

        /** The least that those at [left] can come to, once the melds among them that suit best are laid. */
        fun least(left: Set<Int> = positions): Int =
            melds.filter(left::containsAll).minOfOrNull { least(left - it.toSet()) } ?: left.sumOf { cards[it].points }
    }
}
