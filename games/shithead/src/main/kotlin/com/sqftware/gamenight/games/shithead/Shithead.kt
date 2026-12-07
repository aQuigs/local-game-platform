package com.sqftware.gamenight.games.shithead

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
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

/** The cards one seat is dealt. */
internal data class Dealt(val blind: List<Card>, val faceUp: List<Card>, val hand: List<Card>)

data class ShitheadState(
    val table: Table,
    val players: Int,
    val rules: Rules,
    /** Whose turn it is, or null while the seats are still choosing their face-up cards. */
    val turn: Seat?,
    /** The seats with no card left, first out first. */
    val out: List<Seat>,
    /** What the table is told about where the last move left the game, if anything. */
    val notice: Notice?,
)

/**
 * Shithead: be rid of every card, and above all do not be the last seat holding any. A seat plays from its hand, then
 * from the cards lying face up before it, then blind from the cards lying face down. A play matches or beats the top of
 * the pile, and a seat that can play nothing takes the pile into its hand.
 */
object Shithead : CardGame<ShitheadState> {
    private val onOrOff = listOf(false, true)

    val chooseFaceUp = RuleOption("shithead.chooseFaceUp", "Choose your face-up cards", onOrOff, default = true)
    val twoResets = RuleOption("shithead.twoResets", "A 2 goes on anything", onOrOff, default = true)
    val tenBurns = RuleOption("shithead.tenBurns", "A 10 burns the pile", onOrOff, default = true)
    val fourOfAKindBurns = RuleOption("shithead.fourOfAKindBurns", "Four of a kind burns the pile", onOrOff, default = true)
    val sevenOrLower = RuleOption("shithead.sevenOrLower", "After a 7, play 7 or lower", onOrOff, default = false)
    val eightSkips = RuleOption("shithead.eightSkips", "An 8 skips the next player", onOrOff, default = false)

    override val name = "Shithead"
    override val players = 2..5
    override val options = listOf(chooseFaceUp, twoResets, tenBurns, fourOfAKindBurns, sevenOrLower, eightSkips)

    /** How many cards a seat is dealt blind, face up and in hand, and what a hand is drawn back up to. */
    private const val ROW = 3

    override fun howToPlay(rules: Rules) = listOfNotNull(
        "Get rid of all your cards. The last player still holding any is the Shithead.",
        if (rules[chooseFaceUp]) {
            "You start with three cards face down that nobody has seen, and six in your hand. " +
                "Pick three of the six to lay face up. You'll play those near the end, so choose good ones."
        } else {
            "You start with three cards face down that nobody has seen, three face up, and three in your hand."
        },
        "On your turn, play a card that matches or beats the top of the pile. Aces are high. " +
            "You can play several cards of the same rank together. Until the deck runs out, you draw back up to three. " +
            "If you can't play, you take the whole pile into your hand.",
        specialCards(rules),
        "When your hand is empty and the deck is gone, play your face-up cards. After those, play your face-down cards " +
            "one at a time, without looking. If one can't go on the pile, you take it and the pile.",
    )

    /** What the special cards do, or null at a table that has none. */
    private fun specialCards(rules: Rules): String? {
        val burning = "those cards are out of the game, and you go again."
        val fourBurn = if (rules[tenBurns]) "Four of a kind on top of the pile burns it too." else "Four of a kind on top of the pile burns it: $burning"

        return listOfNotNull(
            "A 2 can go on anything, and anything can go on a 2.".takeIf { rules[twoResets] },
            "A 10 can go on anything and burns the pile: $burning".takeIf { rules[tenBurns] },
            fourBurn.takeIf { rules[fourOfAKindBurns] },
            "After a 7, the next play must be 7 or lower.".takeIf { rules[sevenOrLower] },
            "An 8 skips the next player. With two players left, you play again if you can.".takeIf { rules[eightSkips] },
        ).joinToString(" ").ifEmpty { null }
    }

    fun hand(seat: Seat) = PileId("hand", seat)

    fun faceUp(seat: Seat) = PileId("faceUp", seat)

    /** The cards a seat plays last, which nobody has seen. */
    fun blind(seat: Seat) = PileId("blind", seat)

    val deck = PileId("deck")

    /** The cards played, whose top the next play must match or beat. */
    val pile = PileId("pile")

    /** Cards out of the game. */
    val burned = PileId("burned")

    override fun start(players: Int, rules: Rules, seed: Long): ShitheadState {
        val cards = standardDeck().shuffled(Random(seed))
        // A seat that chooses its face-up cards is dealt them into its hand
        val up = if (rules[chooseFaceUp]) 0 else ROW
        val dealt = cards.chunked(3 * ROW).take(players).map { Dealt(it.take(ROW), it.subList(ROW, ROW + up), it.drop(ROW + up)) }

        return deal(dealt, deck = cards.drop(players * 3 * ROW), rules = rules)
    }

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(seats: List<Dealt>, deck: List<Card> = emptyList(), pile: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT): ShitheadState {
        val piles = buildMap {
            seats.forEachIndexed { index, cards ->
                // In the order a seat plays them, so that a table lays its hand nearest it
                put(hand(Seat(index)), Pile(cards.hand, Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(faceUp(Seat(index)), Pile(cards.faceUp, Faces.UP, "Face up", PileLayout.SPREAD))
                put(blind(Seat(index)), Pile(cards.blind, Faces.DOWN, "Face down", PileLayout.SPREAD))
            }
            put(Shithead.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(Shithead.pile, Pile(pile, Faces.UP, "Pile"))
            put(burned, Pile(emptyList(), Faces.DOWN, "Burned", PileLayout.ASIDE))
        }
        val dealt = ShitheadState(Table(piles), seats.size, rules, turn = null, out = emptyList(), notice = null)

        return if (rules[chooseFaceUp]) dealt else dealt.started()
    }

    override fun table(state: ShitheadState) = state.table

    override fun notice(state: ShitheadState) = state.notice

    override fun notice(state: ShitheadState, seat: Seat) = if (state.hasToChoose(seat)) Notice("Pick $ROW cards to lay face up") else notice(state)

    override fun legalMoves(state: ShitheadState, seat: Seat): List<CardMove> = when {
        outcome(state) != null -> emptyList()
        state.turn == null -> state.choices(seat)
        seat == state.turn -> state.plays(seat)
        else -> emptyList()
    }

    override fun play(state: ShitheadState, seat: Seat, move: CardMove): ShitheadState = when (move) {
        is CardMove.Play -> if (state.turn == null) state.chosen(move) else state.played(seat, move)
        is CardMove.Take -> state.withThePileTakenBy(seat, "takes the pile")
        is CardMove.Flip -> throw IllegalArgumentException("Shithead has no $move")
    }

    override fun outcome(state: ShitheadState): Outcome? {
        val holding = seats(state.players) - state.out

        return if (holding.size > 1) null else Outcome((state.out + holding).map { setOf(it) })
    }

    /** The ranks that go on anything. */
    private val ShitheadState.wild get() = setOfNotNull(Rank.TWO.takeIf { rules[twoResets] }, Rank.TEN.takeIf { rules[tenBurns] })

    /** The ranks a house rule gives a power. */
    private val ShitheadState.powers get() = wild + setOfNotNull(Rank.SEVEN.takeIf { rules[sevenOrLower] }, Rank.EIGHT.takeIf { rules[eightSkips] })

    /** Whether a card of [rank] may be played on the pile as it lies. */
    private fun ShitheadState.accepts(rank: Rank): Boolean {
        val top = table[pile].lastOrNull()?.rank

        return when {
            top == null || rank in wild -> true
            top == Rank.SEVEN && rules[sevenOrLower] -> rank <= Rank.SEVEN
            else -> rank >= top
        }
    }

    /** Where a seat plays from: its hand while it has one, then its face-up cards, then its blind ones. Null once it holds nothing. */
    private fun ShitheadState.source(seat: Seat): PileId? = listOf(hand(seat), faceUp(seat), blind(seat)).firstOrNull { table[it].isNotEmpty() }

    /** The next seat after [seat] that still holds cards. */
    private fun ShitheadState.following(seat: Seat): Seat = (1..players).map { Seat((seat.index + it) % players) }.first { it !in out }

    private fun ShitheadState.hasToChoose(seat: Seat) = turn == null && table[faceUp(seat)].isEmpty()

    /** Every three cards of its hand that a seat still to choose may lay face up. */
    private fun ShitheadState.choices(seat: Seat): List<CardMove> {
        if (!hasToChoose(seat)) {
            return emptyList()
        }

        return picks(table[hand(seat)].indices.toList()).filter { it.size == ROW }.map { CardMove.Play(hand(seat), it, faceUp(seat)) }
    }

    /** Every play the seat whose turn it is may make, or failing any, taking the pile. A blind card is played whatever it is. */
    private fun ShitheadState.plays(seat: Seat): List<CardMove> {
        val from = source(seat) ?: return emptyList()
        val cards = table[from]

        if (from == blind(seat)) {
            return cards.indices.map { CardMove.Play(from, listOf(it), pile) }
        }

        val ofOneRank = cards.indices.groupBy { cards[it].rank }.filterKeys { accepts(it) }.values
        val plays: List<CardMove> = ofOneRank.flatMap(::picks).map { CardMove.Play(from, it, pile) }

        return plays.ifEmpty { listOf(CardMove.Take(pile, hand(seat))) }
    }

    /** Every way to pick one or more of [positions], each pick in the order they were given. */
    private fun picks(positions: List<Int>): List<List<Int>> =
        positions.fold(listOf(emptyList<Int>())) { picks, position -> picks + picks.map { it + position } }.drop(1)

    private fun ShitheadState.chosen(move: CardMove.Play): ShitheadState {
        val laid = copy(table = table.move(move.from, move.positions, move.to))

        return if (seats(players).all { laid.table[faceUp(it)].isNotEmpty() }) laid.started() else laid
    }

    /** The seat with the lowest card in hand starts. A rank with a power is no low card, and the earliest seat wins a tie. */
    private fun ShitheadState.started(): ShitheadState {
        val starter = seats(players).minBy { seat -> table[hand(seat)].filter { it.rank !in powers }.minOfOrNull { it.rank.ordinal } ?: Int.MAX_VALUE }

        return copy(turn = starter, notice = null)
    }

    private fun ShitheadState.withThePileTakenBy(seat: Seat, said: String) =
        copy(table = table.moveAll(pile, hand(seat)), turn = following(seat), notice = Notice(said, seat))

    private fun ShitheadState.played(seat: Seat, move: CardMove.Play): ShitheadState {
        val rank = table[move.from][move.positions.first()].rank
        val unseen = move.from == blind(seat)
        // A card nobody had seen is named in full, since one that is taken or burned is seen only now
        val cards = if (unseen) table[move.from][move.positions.single()].toString() else counted(rank, move.positions.size)
        val did = if (unseen) "turns over $cards" else "plays $cards"

        if (unseen && !accepts(rank)) {
            return copy(table = table.move(move.from, move.positions, hand(seat))).withThePileTakenBy(seat, "$did and takes the pile")
        }

        val laid = table.move(move.from, move.positions, pile)
        val refilled = laid.moveTop(deck, (ROW - laid[hand(seat)].size).coerceIn(0, laid[deck].size), hand(seat))
        val burns = (rank == Rank.TEN && rules[tenBurns]) || (rules[fourOfAKindBurns] && refilled[pile].takeLast(4).count { it.rank == rank } == 4)
        val cleared = copy(table = if (burns) refilled.moveAll(pile, burned) else refilled)
        val after = if (cleared.source(seat) == null) cleared.copy(out = out + seat) else cleared

        val next = after.following(seat)
        val pastNext = after.following(next)
        // Skipping the only other seat is another turn: a seat that cannot follow its own 8 would only take it back, and two such seats forever
        val skips = rank == Rank.EIGHT && rules[eightSkips] && (pastNext != seat || after.plays(seat).any { it is CardMove.Play })

        return after.copy(
            turn = when {
                // Before the skip, since 8s that burn the pile go with it and pass over nobody
                burns -> if (seat in after.out) next else seat
                skips -> pastNext
                else -> next
            },
            notice = when {
                outcome(after) != null -> Notice("is the Shithead", next)
                burns -> Notice("burns the pile with $cards", seat)
                // About the seat passed over, which nothing else on the table shows
                skips -> Notice("is skipped by $cards", next)
                rank == Rank.SEVEN && rules[sevenOrLower] -> Notice("$did: next must be 7 or lower", seat)
                else -> Notice(did, seat)
            },
        )
    }

    /** [count] cards of [rank] as a player says it: "an 8", "a king", "two aces". */
    private fun counted(rank: Rank, count: Int): String {
        val name = if (rank > Rank.TEN) rank.name.lowercase() else rank.symbol

        return when (count) {
            1 -> if (rank == Rank.EIGHT || rank == Rank.ACE) "an $name" else "a $name"
            else -> "${listOf("two", "three", "four")[count - 2]} ${name}s"
        }
    }
}
