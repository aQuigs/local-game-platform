package com.sqftware.gamenight.games.shithead

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PilePlace
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

internal data class Dealt(val blind: List<Card>, val faceUp: List<Card>, val hand: List<Card>)

/** What happens by itself once the table has seen the last move. */
enum class Due { BURN, BLIND_CARD }

data class ShitheadState(
    val table: Table,
    val players: Int,
    val rules: Rules,
    /** Whose turn it is, or null until a seat has started the game. */
    val turn: Seat?,
    /** The seats with no card left, first out first. */
    val out: List<Seat>,
    /** What the table is told about where the last move left the game, if anything. */
    val notice: Notice?,
    /** The seats that are done swapping cards. Once all are, the game starts. */
    val ready: Set<Seat> = emptySet(),
    /** Where seats cannot race to start, the first of these with the lowest card does. */
    val starters: List<Seat>? = null,
    val due: Due? = null,
)

/**
 * Shithead: be rid of every card, and above all do not be the last seat holding any. A seat plays from its hand, then
 * from the cards lying face up before it, then blind from the cards lying face down. A play matches or beats the top of
 * the pile, or else the seat takes the pile into its hand.
 */
object Shithead : CardGame<ShitheadState> {
    val chooseFaceUp = RuleOption.Switch("shithead.chooseFaceUp", "Swap cards before play", default = true)
    val twoResets = RuleOption.Switch("shithead.twoResets", "A 2 goes on anything", default = true)
    val tenBurns = RuleOption.Switch("shithead.tenBurns", "A 10 burns the pile", default = true)
    val fourOfAKindBurns = RuleOption.Switch("shithead.fourOfAKindBurns", "Four of a kind burns the pile", default = true)
    val playUnder = RuleOption.Pick("shithead.playUnder", "Play-under card", choices = listOf(0, 5, 7), default = 0, words = mapOf(0 to "None"))
    val underOnAnything = RuleOption.Switch("shithead.underOnAnything", "The play-under card goes on anything", default = false)
    val eightSkips = RuleOption.Switch("shithead.eightSkips", "An 8 skips the next player", default = false)
    val jokers = RuleOption.Switch("shithead.jokers", "Jokers", default = false)
    val decks = RuleOption.Pick("shithead.decks", "Decks", choices = listOf(1, 2), default = 1)

    override val name = "Shithead"
    override val players = 2..8
    override val options = listOf(chooseFaceUp, twoResets, tenBurns, fourOfAKindBurns, playUnder, underOnAnything, eightSkips, jokers, decks)
    override val hasHands = true

    /** How many cards a seat is dealt blind, face up and in hand, and what a hand is drawn back up to. */
    private const val ROW = 3

    /** As many as one deck deals to. */
    private const val MOST_AT_ONE_DECK = 5

    private val ready = CardMove.Say("Ready")

    override fun howToPlay(rules: Rules) = listOfNotNull(
        "Get rid of all your cards. The last player still holding any is the Shithead.",
        "You start with three cards face down that nobody has seen, three face up, and three in your hand." +
            if (rules[chooseFaceUp]) " Before play, you can swap cards between your hand and your face-up cards. You'll play those near the end, so keep good ones there." else "",
        "The lowest card in anyone's hand, usually a 3, starts. If several players have one, it's a race to play it, or on one phone, one of them is picked at random.",
        "On your turn, play a card that matches or beats the top of the pile. Aces are high. " +
            "You can play several cards of the same rank from your hand together. Until the deck runs out, you draw back up to three. " +
            "If you can't play, or don't want to, take the whole pile into your hand.",
        specialCards(rules),
        "When your hand is empty and the deck is gone, play your face-up cards, one at a time. After those, play your " +
            "face-down cards one at a time, without looking. If one can't go on the pile, you take it and the pile.",
        if (rules[decks] == 1) "With more than $MOST_AT_ONE_DECK players, two decks are used." else "Two decks are used.",
    )

    /** What the special cards do, or null at a table that has none. */
    private fun specialCards(rules: Rules): String? {
        val burning = "those cards are out of the game, and you go again."
        val fourBurn = if (rules[tenBurns]) "Four of a kind on top of the pile burns it too." else "Four of a kind on top of the pile burns it: $burning"

        return listOfNotNull(
            "A 2 can go on anything, and anything can go on a 2.".takeIf { rules[twoResets] },
            "A 10 can go on anything and burns the pile: $burning".takeIf { rules[tenBurns] },
            fourBurn.takeIf { rules[fourOfAKindBurns] },
            rules.under?.symbol?.let { "After a $it, the next play must be $it or lower." + if (rules[underOnAnything]) " A $it can go on anything." else "" },
            "An 8 skips the next player. With two players left, you play again if you can.".takeIf { rules[eightSkips] },
            "A joker can go on anything and changes nothing: the next player plays on the card under it.".takeIf { rules[jokers] },
        ).joinToString(" ").ifEmpty { null }
    }

    fun hand(seat: Seat) = PileId("hand", seat)

    fun faceUp(seat: Seat) = PileId("faceUp", seat)

    /** The cards a seat plays last, which nobody has seen. */
    fun blind(seat: Seat) = PileId("blind", seat)

    val deck = PileId("deck")

    /** The cards played, whose top the next play must match or beat. */
    val pile = PileId("pile")

    val burned = PileId("burned")

    override fun start(players: Int, rules: Rules, seed: Long): ShitheadState {
        val random = Random(seed)
        val cards = packFor(players, rules).shuffled(random)
        val dealt = cards.chunked(3 * ROW).take(players).map { Dealt(it.take(ROW), it.subList(ROW, 2 * ROW), it.drop(2 * ROW)) }

        return deal(dealt, deck = cards.drop(players * 3 * ROW), rules = rules, starters = seats(players).shuffled(random).takeUnless { rules.races })
    }

    internal fun packFor(players: Int, rules: Rules): List<Card> = pack(if (players > MOST_AT_ONE_DECK) 2 else rules[decks], rules[jokers])

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(
        seats: List<Dealt>,
        deck: List<Card> = emptyList(),
        pile: List<Card> = emptyList(),
        rules: Rules = Rules.DEFAULT,
        starters: List<Seat>? = null,
    ): ShitheadState {
        val piles = buildMap {
            seats.forEachIndexed { index, cards ->
                // In the order a seat plays them, so that a table lays its hand nearest it
                put(hand(Seat(index)), Pile(cards.hand, Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(faceUp(Seat(index)), Pile(cards.faceUp, Faces.UP, "Face up", PileLayout.ROW, PilePlace.Over(blind(Seat(index)))))
                put(blind(Seat(index)), Pile(cards.blind, Faces.DOWN, "Face down", PileLayout.ROW))
            }
            put(Shithead.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(Shithead.pile, Pile(pile, Faces.UP, "Pile", PileLayout.HEAP))
            put(burned, Pile(emptyList(), Faces.DOWN, "Burned", PileLayout.ASIDE))
        }
        val dealt = ShitheadState(Table(piles), seats.size, rules, turn = null, out = emptyList(), notice = null, starters = starters)

        return if (rules[chooseFaceUp]) dealt else dealt.started()
    }

    override fun table(state: ShitheadState) = state.table

    override fun notice(state: ShitheadState, seat: Seat) = if (state.isSwapping(seat)) Notice("Swap cards, then tap Ready") else state.notice

    override fun legalMoves(state: ShitheadState, seat: Seat): List<CardMove> = when {
        outcome(state) != null -> emptyList()
        state.isSwapping(seat) -> state.swaps(seat) + ready
        state.isStarting -> state.starts(seat)
        seat == state.turn -> state.plays(seat)
        else -> emptyList()
    }

    /** To start the game. */
    override fun prompt(state: ShitheadState, move: CardMove): Any? = state.ready.takeIf { state.isStarting && state.starters == null }

    override fun play(state: ShitheadState, seat: Seat, move: CardMove): ShitheadState = when (move) {
        is CardMove.Swap -> state.copy(table = state.table.swap(move))
        is CardMove.Say -> state.copy(ready = state.ready + seat).let { if (it.ready.size == it.players) it.started() else it }
        is CardMove.Play -> if (move.from == blind(seat)) state.turnedOver(seat, move) else state.played(seat, move)
        is CardMove.Take -> state.withThePileTakenBy(seat, "takes the pile")
        is CardMove.Flip -> throw IllegalArgumentException("Shithead has no $move")
    }

    override fun onward(state: ShitheadState): ShitheadState? = when (state.due) {
        null -> null
        Due.BURN -> state.copy(table = state.table.moveAll(pile, burned), due = null)
        Due.BLIND_CARD -> state.copy(due = null).withTheBlindCardPlayedBy(checkNotNull(state.turn))
    }

    override fun outcome(state: ShitheadState): Outcome? {
        val holding = seats(state.players) - state.out

        return if (holding.size > 1) null else Outcome((state.out + holding).map { setOf(it) })
    }

    /** The rank that the next play must not beat, if any. */
    private val Rules.under: Rank? get() = when (this[playUnder]) {
        5 -> Rank.FIVE
        7 -> Rank.SEVEN
        else -> null
    }

    private val ShitheadState.wild get() = setOfNotNull(Rank.JOKER, Rank.TWO.takeIf { rules[twoResets] }, Rank.TEN.takeIf { rules[tenBurns] }, rules.under.takeIf { rules[underOnAnything] })

    private val ShitheadState.powers get() = wild + setOfNotNull(rules.under, Rank.EIGHT.takeIf { rules[eightSkips] })

    /** What a play on these cards goes on, which no joker changes. */
    private val List<Card>.top: Rank? get() = lastOrNull { !it.isJoker }?.rank

    private fun ShitheadState.accepts(rank: Rank, on: List<Card> = table[pile]): Boolean {
        val top = on.top

        return when {
            top == null || rank in wild -> true
            top == rules.under -> rank <= top
            else -> rank >= top
        }
    }

    /** Where a seat plays from: its hand while it has one, then its face-up cards, then its blind ones. Null once it holds nothing. */
    private fun ShitheadState.source(seat: Seat): PileId? = listOf(hand(seat), faceUp(seat), blind(seat)).firstOrNull { table[it].isNotEmpty() }

    private fun ShitheadState.following(seat: Seat): Seat = (seats(players) - out).inTurnAfter(seat).first()

    private fun ShitheadState.isSwapping(seat: Seat) = turn == null && seat !in ready

    private val ShitheadState.isStarting get() = turn == null && ready.size == players

    private fun ShitheadState.swaps(seat: Seat): List<CardMove> =
        table[hand(seat)].indices.flatMap { held -> table[faceUp(seat)].indices.map { CardMove.Swap(hand(seat), held, faceUp(seat), it) } }

    /**
     * Every play the seat whose turn it is may make, and taking the pile, which may be the better choice. Cards before it
     * go one at a time, a blind one whatever it is.
     */
    private fun ShitheadState.plays(seat: Seat): List<CardMove> {
        val from = source(seat) ?: return emptyList()
        val plays = when (from) {
            hand(seat) -> playsFromHand(seat) { accepts(it) }
            else -> table[from].indices.filter { from == blind(seat) || accepts(table[from][it].rank) }.map { CardMove.Play(from, listOf(it), pile) }
        }

        return plays + listOfNotNull(CardMove.Take(pile, hand(seat)).takeIf { table[pile].isNotEmpty() })
    }

    /** One or more cards of one rank. */
    private fun ShitheadState.playsFromHand(seat: Seat, allowed: (Rank) -> Boolean): List<CardMove> {
        val held = table[hand(seat)]

        return held.indices.groupBy { held[it].rank }.filterKeys(allowed).values.flatMap(::picks).map { CardMove.Play(hand(seat), it, pile) }
    }

    /** Every way to pick one or more of [positions], each pick in the order they were given. */
    private fun picks(positions: List<Int>): List<List<Int>> =
        positions.fold(listOf(emptyList<Int>())) { picks, position -> picks + picks.map { it + position } }.drop(1)

    /** The lowest rank in any hand, which starts the game. A rank with a power is no low card. */
    private val ShitheadState.lowest: Rank? get() = (seats(players).flatMap { table[hand(it)] }.map { it.rank } - powers).minOrNull()

    /** The one seat that may start the game, or null where every seat with the lowest card races to. */
    private val ShitheadState.starter: Seat? get() {
        val lowest = lowest

        return starters?.firstOrNull { seat -> table[hand(seat)].any { it.rank == lowest } }
    }

    /** The plays that start the game. */
    private fun ShitheadState.starts(seat: Seat): List<CardMove> {
        val lowest = lowest
        val starter = starter

        return if (starter == null || starter == seat) playsFromHand(seat) { it == lowest } else emptyList()
    }

    /** Every seat is ready. With no low card to start with, the first seat plays anything. */
    private fun ShitheadState.started(): ShitheadState {
        val card = lowest?.counted(1)
        val starter = starter

        return copy(
            ready = seats(players).toSet(),
            turn = Seat(0).takeIf { card == null },
            notice = when {
                card == null -> null
                starter == null -> Notice("First to play $card starts")
                else -> Notice("starts with $card", starter)
            },
        )
    }

    private fun ShitheadState.withThePileTakenBy(seat: Seat, said: String) =
        copy(table = table.moveAll(pile, hand(seat)), turn = following(seat), notice = Notice(said, seat))

    /** A blind card lies on the pile for all to see before anything comes of it. */
    private fun ShitheadState.turnedOver(seat: Seat, move: CardMove.Play): ShitheadState {
        val laid = table.move(move.from, move.positions, pile)

        return copy(table = laid, notice = Notice("turns over ${laid[pile].last()}", seat), due = Due.BLIND_CARD)
    }

    private fun ShitheadState.withTheBlindCardPlayedBy(seat: Seat): ShitheadState {
        val card = table[pile].last()

        return if (accepts(card.rank, on = table[pile].dropLast(1))) followed(seat, "turns over", "$card") else withThePileTakenBy(seat, "turns over $card and takes the pile")
    }

    private fun ShitheadState.played(seat: Seat, move: CardMove.Play): ShitheadState {
        val laid = table.move(move.from, move.positions, pile)
        val refilled = laid.moveTop(deck, (ROW - laid[hand(seat)].size).coerceIn(0, laid[deck].size), hand(seat))

        return copy(table = refilled).followed(seat, "plays", laid[pile].last().rank.counted(move.positions.size))
    }

    /** What comes of the [cards] of one rank that [seat] has laid on the pile. */
    private fun ShitheadState.followed(seat: Seat, verb: String, cards: String): ShitheadState {
        val rank = table[pile].last().rank
        val burns = (rank == Rank.TEN && rules[tenBurns]) || (rules[fourOfAKindBurns] && table[pile].filterNot { it.isJoker }.takeLast(4).count { it.rank == rank } == 4)
        val after = if (source(seat) == null) copy(out = out + seat) else this

        val next = after.following(seat)
        val pastNext = after.following(next)
        // Skipping the only other seat is another turn: a seat that cannot follow its own 8 would only take it back, and two such seats forever
        val skips = rank == Rank.EIGHT && rules[eightSkips] && (pastNext != seat || after.plays(seat).any { it is CardMove.Play })

        val top = table[pile].top
        // A joker hides the card the next play goes on
        val on = if (rank == Rank.JOKER) top?.let { " on ${it.counted(1)}" } else null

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
                top != null && top == rules.under -> Notice("$verb $cards: next must be ${top.symbol} or lower", seat)
                else -> Notice("$verb $cards${on.orEmpty()}", seat)
            },
            due = Due.BURN.takeIf { burns },
        )
    }
}
