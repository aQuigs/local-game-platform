package com.sqftware.gamenight.games.rummy

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Scores
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.cards.adding
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.cards.facts
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.nextHand
import com.sqftware.gamenight.cards.outcome
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.platform.Choice
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.platform.seats
import com.sqftware.gamenight.platform.then
import kotlin.random.Random

data class RummyState(
    val table: Table,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    val handsDealt: Int,
    /** Null once the hand is over. */
    val turn: Seat?,
    /** Whether the seat in turn has drawn its card yet. */
    val drawn: Boolean,
    /** The card it drew, if that was from the discard pile and it still holds it. */
    val taken: Card?,
    /** The seats that have laid cards this hand. */
    val melded: Set<Seat>,
    /** Whether the discards have been turned over to be the deck. */
    val restocked: Boolean,
    /** What the last move was, or how the hand ended. */
    val notice: Notice?,
    val scores: Scores,
)

/** Rummy: be rid of every card, by laying sets and runs on the table and adding to those that lie there. */
object Rummy : CardGame<RummyState> {
    val acesHighOption = RuleOption.Switch("rummy.acesHigh", "Aces high or low", default = false)
    val jokersOption = RuleOption.Switch("rummy.jokers", "Jokers are wild", default = false)
    val twoPacksOption = RuleOption.Switch("rummy.twoPacks", "Two packs", default = false)
    val meldFirst = RuleOption.Switch("rummy.meldFirst", "Lay a meld before adding to others", default = false)
    val discardLast = RuleOption.Switch("rummy.discardLast", "Go out on a discard", default = false)
    val targetOption = RuleOption.Pick("rummy.target", "Points that win the game", choices = listOf(50, 100, 200), default = 100)

    override val name = "Rummy"
    override val players = 2..5
    override val options = listOf(acesHighOption, jokersOption, twoPacksOption, meldFirst, discardLast, targetOption)
    override val hasHands = true

    /** The fewest cards that make a meld, and the fewest of those that are no jokers. */
    private const val MELD = 3
    private const val REAL = 2

    private const val JOKER_POINTS = 15

    override fun howToPlay(rules: Rules) = listOfNotNull(
        "Be the first to reach ${rules[targetOption]} points. Get rid of your whole hand, and you score for every card the others still hold: " +
            "10 for a king, queen or jack, 1 for an ace, and its number for any other.",
        "You get rid of cards by laying melds on the table. A meld is a set, three or four cards of one rank, or a run, three or more in a row of one suit, " +
            "like the 5, 6 and 7 of hearts. " +
            if (rules[acesHighOption]) "Aces are low or high: A-2-3 is a run and so is Q-K-A, but K-A-2 isn't." else "Aces are low: A-2-3 is a run, but Q-K-A isn't.",
        "Jokers are wild: one stands for any card in a meld, as long as two of the cards there are real. At the end of a run it goes on the high end if it can. A joker left in a hand counts $JOKER_POINTS."
            .takeIf { rules[jokersOption] },
        "There are two of every card, but a set can't have the same card twice.".takeIf { rules[twoPacksOption] },
        "Start your turn by drawing from the deck or taking the top discard. Then lay any melds you have, and add cards one at a time to any meld on the table, yours or not." +
            if (rules[meldFirst]) " You can't add to any until you've laid one of your own this hand." else "",
        "End your turn by discarding a card, though not the one you just took from the discards if you have another. " +
            if (rules[discardLast]) "You need a card left to discard, even to go out." else "If a meld uses up your last card, there's no need to discard.",
        "If the deck runs out, the discards are turned over to make a new one. If that runs out too, nobody scores for the hand.",
    )

    val deck = PileId("deck")
    val discard = PileId("discard")

    /** As many as there can ever be. A hand never grows, so at most five seats lay two melds each: only the ten cards two players get are enough for three. */
    val melds = (1..10).map { PileId("meld$it") }

    fun hand(seat: Seat) = PileId("hand", seat)

    override fun start(players: Int, rules: Rules, seed: Long): RummyState =
        deal(List(players) { emptyList() }, deck = pack(decks = if (rules[twoPacksOption]) 2 else 1, jokers = rules[jokersOption]), rules = rules, seed = seed).dealtAgain()

    /** A hand from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(
        hands: List<List<Card>>,
        deck: List<Card> = emptyList(),
        discard: List<Card> = emptyList(),
        laid: List<List<Card>> = emptyList(),
        rules: Rules = Rules.DEFAULT,
        seed: Long = 0,
    ): RummyState {
        val everyone = seats(hands.size)
        val piles = buildMap {
            everyone.forEach { put(hand(it), Pile(hands[it.index], Faces.OWNER, "Hand", PileLayout.SPREAD)) }
            put(Rummy.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(Rummy.discard, Pile(discard, Faces.UP, "Discard"))
            melds.forEachIndexed { index, id -> put(id, Pile(laid.getOrElse(index) { emptyList() }, Faces.UP, "Meld ${index + 1}", PileLayout.ROW)) }
        }

        return RummyState(
            Table(piles),
            rules,
            seed,
            handsDealt = 0,
            turn = everyone.first(),
            drawn = false,
            taken = null,
            melded = emptySet(),
            restocked = false,
            notice = null,
            scores = everyone.associate { setOf(it) to 0 },
        )
    }

    override fun table(state: RummyState) = state.table

    override fun notice(state: RummyState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: RummyState, seat: Seat) = state.scores.facts()

    /** Of the places for a meld that are empty, only the next is shown. */
    override fun view(state: RummyState, seat: Seat): TableView {
        val spare = melds.filter { state.table[it].isEmpty() }.drop(1)
        val whole = super.view(state, seat)

        return whole.copy(piles = whole.piles.filter { it.id !in spare })
    }

    override fun choices(state: RummyState, seat: Seat): List<Choice<RummyState>> = when {
        state.turn == null -> listOf(nextHand.then { state.dealtAgain() })
        seat != state.turn -> emptyList()
        !state.drawn -> listOf(deck, discard).map { from -> CardMove.Flip(from, hand(seat)).then { state.drawing(seat, from) } }
        else -> state.newMelds(seat) + state.layOffs(seat) + state.discards(seat)
    }

    override fun outcome(state: RummyState): Outcome? = if (state.scores.values.any { it >= state.rules[targetOption] }) state.scores.outcome() else null

    private val RummyState.everyone get() = seats(scores.size)

    private fun RummyState.dealtAgain(): RummyState {
        val each = when (scores.size) {
            2 -> 10
            3, 4 -> 7
            else -> 6
        }
        val random = Random(seed)
        val dealt = table.gathered(deck).shuffle(deck, random).dealt(deck, everyone.map(::hand), each).moveTop(deck, 1, discard)

        // Another seat starts each hand
        return copy(table = dealt, seed = random.nextLong(), handsDealt = handsDealt + 1, melded = emptySet(), restocked = false, notice = null).turnTo(everyone[handsDealt % scores.size])
    }

    /** Whether cards that lie in this order, from low to high, are a set or a run. */
    private fun RummyState.isMeld(laid: List<Card>): Boolean {
        val real = laid.filterNot { it.isJoker }
        val isSet = laid.size <= Suit.entries.size && real.distinctBy { it.rank }.size == 1 && real.distinctBy { it.suit }.size == real.size

        return laid.size >= MELD && real.size >= REAL && (isSet || real.distinctBy { it.suit }.size == 1 && heights.any { isSequence(laid, it) })
    }

    private fun isSequence(laid: List<Card>, height: (Rank) -> Int): Boolean {
        val starts = laid.withIndex().filterNot { it.value.isJoker }.map { (at, card) -> height(card.rank) - at }.distinct()

        // A joker at either end stands for a card too, so there has to be one
        return starts.size == 1 && starts.single() in 0..Rank.inSuit.size - laid.size
    }

    /** The ways to count how high a card stands in a run, from 0. */
    private val RummyState.heights: List<(Rank) -> Int> get() = listOfNotNull(Rank::ordinal.takeIf { rules[acesHighOption] }, { it.aceLow - 1 })

    /** [positions] of [held] in the order they lie in as a meld, or null if they are none. */
    private fun RummyState.asMeld(held: List<Card>, positions: List<Int>): List<Int>? {
        val (jokers, real) = positions.partition { held[it].isJoker }
        val ways = sequenceOf(real + jokers) + heights.asSequence().mapNotNull { height -> inSequence(real.associateBy { height(held[it].rank) }, jokers) }

        // Two cards of one rank stand at one height, where a run would leave one of them out
        return ways.firstOrNull { laid -> laid.size == positions.size && isMeld(laid.map(held::get)) }
    }

    /** Cards by their heights, with [jokers] in the gaps between them and then as far up as a run goes, or null if there are too few. */
    private fun inSequence(real: Map<Int, Int>, jokers: List<Int>): List<Int>? {
        val size = real.size + jokers.size
        val low = minOf(real.keys.min(), Rank.inSuit.size - size)
        val spare = jokers.iterator()

        return (low until low + size).map { real[it] ?: if (spare.hasNext()) spare.next() else return null }
    }

    /** With no more jokers than each meld needs, since any more can be added to it afterwards. */
    private fun RummyState.newMelds(seat: Seat): List<Choice<RummyState>> {
        val held = table[hand(seat)]
        val place = melds.first { table[it].isEmpty() }
        val (jokers, real) = held.indices.partition { held[it].isJoker }

        fun jokersFor(cards: List<Int>) = (0..jokers.size).firstOrNull { asMeld(held, cards + jokers.take(it)) != null }
        fun List<List<Int>>.melding() = mapNotNull { cards -> jokersFor(cards)?.let { cards to it } }.toMap()

        // Any longer meld is a shorter one with a card added
        val longer = generateSequence(real.choose(MELD).melding()) { shorter ->
            shorter.keys.flatMap { cards -> (real - cards.toSet()).map { (cards + it).sorted() } }.distinct().melding()
        }
        val found = sequenceOf(real.choose(REAL).melding()) + longer.takeWhile { it.isNotEmpty() }

        val positions = found.flatMap { it.entries }.flatMap { (cards, needed) -> jokers.choose(needed).map { (cards + it).sorted() } }

        return positions.filter { mayLay(seat, it.size) }.map { cards -> CardMove.Play(hand(seat), cards, place).then { laying(seat, cards, place) } }.toList()
    }

    /** Whether [seat] may be rid of so many cards without a discard. */
    private fun RummyState.mayLay(seat: Seat, count: Int) = !rules[discardLast] || count < table[hand(seat)].size

    private fun RummyState.layOffs(seat: Seat): List<Choice<RummyState>> {
        if (!mayLay(seat, 1) || rules[meldFirst] && seat !in melded) {
            return emptyList()
        }

        return table[hand(seat)].flatMapIndexed { position, card ->
            melds.filter { goesOnTop(it, card) || isMeld(listOf(card) + table[it]) }.map { meld -> CardMove.Play(hand(seat), listOf(position), meld).then { adding(seat, position, meld) } }
        }
    }

    private fun RummyState.goesOnTop(meld: PileId, card: Card) = isMeld(table[meld] + card)

    /** The card it took is not put straight back, unless it is all a seat has left: it would be stuck with it. */
    private fun RummyState.discards(seat: Seat): List<Choice<RummyState>> {
        val held = table[hand(seat)]

        return held.indices.filter { held[it] != taken }.ifEmpty { held.indices.toList() }.map { at -> CardMove.Play(hand(seat), listOf(at), discard).then { discarding(seat, at) } }
    }

    private fun RummyState.drawing(seat: Seat, from: PileId): RummyState {
        val card = table[from].last().takeIf { from == discard }

        return copy(table = table.moveTop(from, 1, hand(seat)), drawn = true, taken = card, notice = Notice(card?.let { "takes the $it" } ?: "draws a card", seat))
    }

    private fun RummyState.laying(seat: Seat, positions: List<Int>, place: PileId): RummyState {
        val laid = table.move(hand(seat), checkNotNull(asMeld(table[hand(seat)], positions)), place)

        return copy(melded = melded + seat).played(seat, positions, laid, "lays ${laid[place].joinToString()}")
    }

    private fun RummyState.adding(seat: Seat, position: Int, meld: PileId): RummyState {
        val card = table[hand(seat)][position]
        val added = listOf(position)
        val laid = if (goesOnTop(meld, card)) table.move(hand(seat), added, meld) else table.moveUnder(hand(seat), added, meld)

        return copy(melded = melded + seat).played(seat, added, laid, "adds the $card to a meld")
    }

    private fun RummyState.discarding(seat: Seat, position: Int): RummyState {
        val laid = table.move(hand(seat), listOf(position), discard)
        val played = played(seat, listOf(position), laid, "discards the ${laid[discard].last()}")

        return if (played.turn == null) played else played.turnPassed(seat)
    }

    /** [seat] has played the cards at [positions] in its hand, which leaves the table as [laid]. */
    private fun RummyState.played(seat: Seat, positions: List<Int>, laid: Table, did: String): RummyState {
        // Once it is laid, another just like it is free to go
        val kept = taken.takeIf { positions.none { at -> table[hand(seat)][at] == it } }
        val played = copy(table = laid, taken = kept, notice = Notice(did, seat))

        return if (laid[hand(seat)].isEmpty()) played.wonBy(seat) else played
    }

    private fun RummyState.wonBy(seat: Seat): RummyState {
        val points = everyone.sumOf { other -> table[hand(other)].sumOf { if (it.isJoker) JOKER_POINTS else it.rank.aceLow.coerceAtMost(10) } }

        return copy(turn = null, notice = Notice("goes out and scores $points", seat), scores = scores.adding { if (seat in it) points else 0 })
    }

    private fun RummyState.turnPassed(seat: Seat): RummyState {
        val next = everyone.inTurnAfter(seat).first()

        return when {
            table[deck].isNotEmpty() -> turnTo(next)
            restocked -> copy(turn = null, notice = Notice("The deck ran out again: nobody scores"))
            else -> copy(table = table.moveUnder(discard, table[discard].indices.toList().dropLast(1), deck), restocked = true).turnTo(next)
        }
    }

    private fun RummyState.turnTo(seat: Seat) = copy(turn = seat, drawn = false, taken = null)
}
