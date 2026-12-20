package com.sqftware.gamenight.games.shithead

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.cardsDrawn
import com.sqftware.gamenight.cards.cardsPlayed
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.playedBy
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Chosen
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.ORDINALS
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonByGoingOut
import kotlin.random.Random

internal data class Dealt(val blind: List<Card>, val faceUp: List<Card>, val hand: List<Card>)

/** What the last move has yet to come to: what happens by itself once the table has seen it, but for the pile, which the seat in turn takes. */
enum class Due { BURN, BLIND_CARD, PILE_TAKEN }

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
    /** The seats that are done swapping cards. Once all are, they race to start. */
    val ready: Set<Seat> = emptySet(),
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
    val underOnAnything = RuleOption.Switch("shithead.underOnAnything", "The play-under card goes on anything", default = false, onlyWith = Chosen(playUnder) { it != 0 })
    val eightSkips = RuleOption.Switch("shithead.eightSkips", "An 8 skips the next player", default = false)
    val jokers = RuleOption.Switch("shithead.jokers", "Jokers", default = false)
    val decks = RuleOption.Pick("shithead.decks", "Decks", choices = listOf(1, 2, 3, 4), default = 1, most = mapOf(1 to MOST_AT_ONE_DECK))

    override val name = "Shithead"
    override val players = 2..8
    override val options = listOf(chooseFaceUp, twoResets, tenBurns, fourOfAKindBurns, playUnder, underOnAnything, eightSkips, jokers, decks)
    override val inPlay get() = recorded
    override val hasHands = true

    /** How many cards a seat is dealt blind, face up and in hand, and what a hand is drawn back up to. */
    private const val ROW = 3

    /** As many as one deck deals to. */
    private const val MOST_AT_ONE_DECK = 5

    override fun howToPlay(rules: Rules) = listOfNotNull(
        "Get rid of all your cards. The last player still holding any is the Shithead.",
        "You start with three cards face down that nobody has seen, three face up, and three in your hand." +
            if (rules[chooseFaceUp]) " Before play, you can swap cards between your hand and your face-up cards. You'll play those near the end, so keep good ones there." else "",
        "The lowest card in anyone's hand, usually a 3, starts. If several players have one, it's a race to play it.",
        "On your turn, play a card that matches or beats the top of the pile. Aces are high. " +
            "You can play several cards of the same rank from your hand together. Until the deck runs out, you draw back up to three. " +
            "If you can't play, or don't want to, take the whole pile into your hand.",
        specialCards(rules),
        "When your hand is empty and the deck is gone, play your face-up cards, one at a time. After those, play your " +
            "face-down cards one at a time, without looking. If one can't go on the pile, you take it and the pile.",
        when (val decks = rules[decks]) {
            1 -> "With more than $MOST_AT_ONE_DECK players, two decks are used."
            else -> "${listOf("Two", "Three", "Four")[decks - 2]} decks are used."
        },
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
        val cards = packFor(players, rules).shuffled(Random(seed))
        val dealt = cards.chunked(3 * ROW).take(players).map { Dealt(it.take(ROW), it.subList(ROW, 2 * ROW), it.drop(2 * ROW)) }

        return deal(dealt, deck = cards.drop(players * 3 * ROW), rules = rules)
    }

    internal fun packFor(players: Int, rules: Rules): List<Card> = pack(rules.fitted(options, players)[decks], rules[jokers])

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(seats: List<Dealt>, deck: List<Card> = emptyList(), pile: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT): ShitheadState {
        val piles = buildMap {
            seats.forEachIndexed { index, cards ->
                // In the order a seat plays them, so that a table lays its hand nearest it
                put(hand(Seat(index)), Pile(cards.hand, Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(faceUp(Seat(index)), Pile(cards.faceUp, Faces.UP, "Face up", PileLayout.ROW, PilePlace.Over(blind(Seat(index))), keepsGaps = true))
                put(blind(Seat(index)), Pile(cards.blind, Faces.DOWN, "Face down", PileLayout.ROW, keepsGaps = true))
            }
            put(Shithead.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(Shithead.pile, Pile(pile, Faces.UP, "Pile", PileLayout.HEAP))
            put(burned, Pile(emptyList(), Faces.DOWN, "Burned", PileLayout.ASIDE))
        }
        val dealt = ShitheadState(Table(piles), seats.size, rules, turn = null, out = emptyList(), notice = null)

        return if (rules[chooseFaceUp]) dealt else dealt.started()
    }

    override fun table(state: ShitheadState) = state.table

    override fun notice(state: ShitheadState, seat: Seat) = if (state.isSwapping(seat)) Notice("Swap cards, then tap Ready") else state.notice

    override fun choices(state: ShitheadState, seat: Seat): List<Choice<ShitheadState>> = when {
        state.isSwapping(seat) -> state.swaps(seat) + Move.Say("Ready").then { state.readied(seat) }
        state.isRacing -> state.starts(seat)
        seat == state.turn -> state.plays(seat)
        else -> emptyList()
    }

    override fun onward(state: ShitheadState): ShitheadState? = when (state.due) {
        null, Due.PILE_TAKEN -> null
        Due.BURN -> state.copy(table = state.table.moveAll(pile, burned), due = null)
        Due.BLIND_CARD -> state.copy(due = null).withTheBlindCardPlayedBy(checkNotNull(state.turn))
    }

    override fun outcome(state: ShitheadState): Outcome? {
        val holding = seats(state.players) - state.out

        return if (holding.size > 1) null else wonByGoingOut(state.players, state.out.map(::setOf))
    }

    override val stats: Stats<ShitheadState> = Stats(
        cardsPlayed(),
        cardsDrawn(deck, table = ShitheadState::table),
        count("Piles picked up") { seat -> pickedUp(seat) > 0 },
        sum("Cards picked up") { seat -> pickedUp(seat) },
        count("Piles burned") { seat -> starts { it.due == Due.BURN } && mover == seat },
        sum("2s played") { seat -> playedBy(seat, ShitheadState::table).count { it.rank == Rank.TWO } },
        sum("10s played") { seat -> playedBy(seat, ShitheadState::table).count { it.rank == Rank.TEN } },
    )

    /** Who a change is the doing of, as a blind card's is that comes to something by itself. */
    private val Change<ShitheadState>.mover get() = seat ?: before.turn

    private fun Change<ShitheadState>.pickedUp(seat: Seat): Int =
        if (mover == seat && after.table[pile].isEmpty() && after.table[burned] == before.table[burned]) before.table[pile].size else 0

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

    private val ShitheadState.isRacing get() = turn == null && ready.size == players

    private fun ShitheadState.swaps(seat: Seat): List<Choice<ShitheadState>> = table[hand(seat)].indices.flatMap { held ->
        table[faceUp(seat)].indices.map { Move.Swap(hand(seat), held, faceUp(seat), it).then { swap -> copy(table = table.swap(swap)) } }
    }

    private fun ShitheadState.readied(seat: Seat) = copy(ready = ready + seat).run { if (ready.size == players) started() else this }

    /**
     * Every play the seat whose turn it is may make, and taking the pile, which may be the better choice. Cards before it
     * go one at a time, a blind one whatever it is.
     */
    private fun ShitheadState.plays(seat: Seat): List<Choice<ShitheadState>> {
        val take = Move.Take(pile, hand(seat)).then { withThePileTakenBy(seat) }
        if (due == Due.PILE_TAKEN) return listOf(take)

        val from = source(seat) ?: return emptyList()
        val plays = when (from) {
            hand(seat) -> playsFromHand(seat) { accepts(it) }
            blind(seat) -> table[from].indices.map { at -> Move.Play(from, listOf(at), pile).then { turnedOver(seat, at) } }
            else -> table[from].indices.filter { accepts(table[from][it].rank) }.map { at -> Move.Play(from, listOf(at), pile).then { played(seat, from, listOf(at)) } }
        }

        return plays + listOf(take).filter { table[pile].isNotEmpty() }
    }

    /** One or more cards of one rank. Four decks have 16 of each, too many to list every choice of them. */
    private fun ShitheadState.playsFromHand(seat: Seat, prompt: Any? = null, allowed: (Rank) -> Boolean): List<Choice<ShitheadState>> {
        val held = table[hand(seat)]

        return held.indices.groupBy { held[it].rank }.filterKeys(allowed).values.map { cards ->
            Move.Play(hand(seat), cards, pile, most = cards.size).then(prompt) { played(seat, it.from, it.positions) }
        }
    }

    /** The lowest rank in any hand, which starts the game. A rank with a power is no low card. */
    private val ShitheadState.lowest: Rank? get() = (seats(players).flatMap { table[hand(it)] }.map { it.rank } - powers).minOrNull()

    /** The plays that start the game, which every seat with such a card races to make. */
    private fun ShitheadState.starts(seat: Seat): List<Choice<ShitheadState>> {
        val lowest = lowest

        return playsFromHand(seat, prompt = ready) { it == lowest }
    }

    /** Every seat is ready. With no low card to race to play, the first seat starts. */
    private fun ShitheadState.started(): ShitheadState {
        val lowest = lowest

        return copy(ready = seats(players).toSet(), turn = Seat(0).takeIf { lowest == null }, notice = lowest?.let { Notice("First to play ${it.counted(1)} starts") })
    }

    private fun ShitheadState.withThePileTakenBy(seat: Seat) =
        copy(table = table.moveAll(pile, hand(seat)), turn = following(seat), notice = Notice("takes the pile", seat), due = null)

    /** A blind card lies on the pile for all to see before anything comes of it. */
    private fun ShitheadState.turnedOver(seat: Seat, position: Int): ShitheadState {
        val laid = table.move(blind(seat), listOf(position), pile)

        return copy(table = laid, notice = Notice("turns over ${laid[pile].last()}", seat), due = Due.BLIND_CARD)
    }

    private fun ShitheadState.withTheBlindCardPlayedBy(seat: Seat): ShitheadState {
        val card = table[pile].last()

        return if (accepts(card.rank, on = table[pile].dropLast(1))) followed(seat, "turns over", "$card") else copy(notice = Notice("turns over $card and has to take the pile", seat), due = Due.PILE_TAKEN)
    }

    private fun ShitheadState.played(seat: Seat, from: PileId, positions: List<Int>): ShitheadState {
        val laid = table.move(from, positions, pile)
        val refilled = laid.moveTop(deck, (ROW - laid[hand(seat)].size).coerceIn(0, laid[deck].size), hand(seat))

        return copy(table = refilled).followed(seat, "plays", laid[pile].last().rank.counted(positions.size))
    }

    /** What comes of the [cards] of one rank that [seat] has laid on the pile. */
    private fun ShitheadState.followed(seat: Seat, verb: String, cards: String): ShitheadState {
        val rank = table[pile].last().rank
        val burns = (rank == Rank.TEN && rules[tenBurns]) || (rules[fourOfAKindBurns] && table[pile].filterNot { it.isJoker }.takeLast(4).count { it.rank == rank } == 4)
        val after = if (source(seat) == null) copy(out = out + seat) else this

        val next = after.following(seat)
        val pastNext = after.following(next)
        // Skipping the only other seat is another turn: a seat that cannot follow its own 8 would only take it back, and two such seats forever
        val skips = rank == Rank.EIGHT && rules[eightSkips] && (pastNext != seat || after.plays(seat).any { it.move is Move.Play })

        val top = table[pile].top
        // A joker hides the card the next play goes on
        val on = if (rank == Rank.JOKER) top?.let { " on ${it.counted(1)}" } else null

        val isUnder = !burns && top != null && top == rules.under
        // Said of a seat that goes out with it, since it tells the next what to do
        val needed = if (burns) "" else if (skips) " ${next.named} is skipped" else if (isUnder) " Next: ${top.symbol} or lower" else ""

        return after.copy(
            turn = when {
                // Before the skip, since 8s that burn the pile go with it and pass over nobody
                burns -> if (seat in after.out) next else seat
                skips -> pastNext
                else -> next
            },
            notice = when {
                outcome(after) != null -> Notice("is the Shithead", next)
                seat in after.out -> Notice("is out ${ORDINALS[out.size]}!$needed", seat, Sound.CHEER)
                burns -> Notice("burns the pile with $cards", seat)
                // About the seat passed over, which nothing else on the table shows
                skips -> Notice("is skipped by $cards", next)
                isUnder -> Notice("$verb $cards: next must be ${top.symbol} or lower", seat)
                else -> Notice("$verb $cards${on.orEmpty()}", seat)
            },
            due = Due.BURN.takeIf { burns },
        )
    }
}
