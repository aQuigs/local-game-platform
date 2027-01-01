package com.sqftware.gamenight.games.threecardpoker

import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.HouseGame
import com.sqftware.gamenight.cards.HouseState
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Settled
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stakes
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.short
import com.sqftware.gamenight.table.then
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** What a seat can bet on, and where that is on the felt, as tools/threecardpoker.html draws it. */
enum class Bet(internal val label: String, internal val cell: PilePlace.Cell) {
    PAIR_PLUS("Pair Plus", bare(5, 62, 28, 22)),
    ANTE("Ante", bare(5, 84, 28, 22)),
    PLAY("Play", bare(5, 106, 28, 22)),
}

@Serializable
data class ThreeCardPokerState(
    override val table: Table,
    override val rules: Rules,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    override val stakes: Stakes<Bet>,
    override val hands: Int = 0,
    override val isPlaying: Boolean = false,
    /** The seats that are yet to play or fold. */
    val toAnswer: Set<Seat> = emptySet(),
) : HouseState<Bet>

/**
 * Three Card Poker: every seat bets before it sees its three cards. If it bet that they beat the dealer's, it then folds or bets as much again.
 * The rules deal for the dealer, which has no seat.
 */
object ThreeCardPoker : HouseGame<Bet, ThreeCardPokerState>() {
    override val limits = Limits("threecardpoker")
    override val felt = PrintedBoard.THREE_CARD_POKER

    override val name = "Three Card Poker"
    override val overview = "Poker against the dealer with only three cards. Look at yours, then play or fold."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = ThreeCardPokerState.serializer()
    override val players = 1..16
    override val usualMost = 6
    override val options = limits.options
    override val inPlay get() = recorded
    override val glimpse = MidGame(5, deal = 7, seats = 1)
    override val hasHands = true
    override val wire = 212

    internal const val EACH = 3

    internal val queenHigh = Hand(Kind.HIGH_CARD, listOf(Rank.QUEEN))

    internal val play = Move.Say("Play")
    internal val fold = Move.Say("Fold")

    private val deck = PileId("deck")
    internal val discard = PileId("discard")
    internal val dealer = PileId("dealer")

    internal fun cards(seat: Seat) = PileId("hand", seat)

    internal fun pileOf(bet: Bet, seat: Seat) = PileId(bet.name.lowercase(), seat)

    private val ownCell = bare(42, 63, 73, 33)

    override fun spots(rules: Rules, seat: Seat) = listOf(Bet.PAIR_PLUS, Bet.ANTE).associateBy { pileOf(it, seat) }

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): ThreeCardPokerState = laidOut(players, standardDeck(), rules, seed).shuffled()

    /** A game whose first hand is dealt from [cards] as given, bottom card first, for tests that need to know every card. */
    internal fun laidOut(players: Int, cards: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): ThreeCardPokerState {
        val piles = buildMap {
            for (seat in seats(players)) put(cards(seat), Pile(emptyList(), Faces.OWNER, "Cards", PileLayout.SPREAD))
            put(discard, Pile(emptyList(), Faces.DOWN, "Discard", place = bare(95, 5, 20, 28)))
            put(deck, Pile(cards, Faces.DOWN, "Deck", place = bare(5, 5, 20, 28)))
            put(dealer, Pile(emptyList(), Faces.DOWN, "Dealer", PileLayout.SPREAD, bare(29, 5, 62, 28)))
        }

        return ThreeCardPokerState(Table(piles), rules, seed, limits.stakes(players, rules))
    }

    override fun ThreeCardPokerState.having(stakes: Stakes<Bet>) = copy(stakes = stakes)

    /** Every hand but the first is dealt from all the cards, shuffled again. */
    override fun ThreeCardPokerState.dealing(): ThreeCardPokerState {
        val whole = if (hands == 0) this else copy(table = stakes.chips.keys.fold(table.gathered(deck).turned(dealer, Faces.DOWN)) { left, seat -> left.turned(cards(seat), Faces.OWNER) }).shuffled()

        return whole.copy(hands = hands + 1, isPlaying = true)
    }

    private fun ThreeCardPokerState.shuffled() = table.shuffled(deck, seed).let { (table, seed) -> copy(table = table, seed = seed) }

    /** As a casino's dealer asks, with as much left as the Ante, or all there would be to do is fold. */
    override fun hasEnough(stakes: Stakes<Bet>, seat: Seat) = stakes.chips.getValue(seat) >= stakes.on(seat, Bet.ANTE)

    override fun leastToPlay(rules: Rules) = 2 * super.leastToPlay(rules)

    override fun choices(state: ThreeCardPokerState, seat: Seat): List<Choice<ThreeCardPokerState>> =
        if (seat in state.toAnswer) listOf(fold.then { state.folded(seat) }, play.then { state.played(seat) }) else super.choices(state, seat)

    private fun ThreeCardPokerState.folded(seat: Seat) = copy(table = table.moveAll(cards(seat), discard), toAnswer = toAnswer - seat)

    private fun ThreeCardPokerState.played(seat: Seat) = copy(stakes = stakes.put(seat, Bet.PLAY, stakes.on(seat, Bet.ANTE)), toAnswer = toAnswer - seat)

    override fun waitingOn(state: ThreeCardPokerState, able: Set<Seat>) = state.toAnswer.ifEmpty { super.waitingOn(state, able) }

    override fun onward(state: ThreeCardPokerState): ThreeCardPokerState? = with(state) {
        when {
            !isPlaying || toAnswer.isNotEmpty() -> null
            !isDealt -> dealtNext()
            !isShown -> copy(table = dealtIn.fold(table.turned(dealer, Faces.UP)) { left, seat -> left.turned(cards(seat), Faces.UP) })
            else -> settled()
        }
    }

    /** Shorter for a card than where there are fewer to deal. */
    override fun pause(state: ThreeCardPokerState) = when {
        state.isShown -> 2.seconds
        !state.isDealt -> 250.milliseconds
        else -> 400.milliseconds
    }

    override val stats: Stats<ThreeCardPokerState> = houseStats(
        count("Hands folded") { seat -> moveOf(seat) == fold },
        count("Straights or better") { seat -> isSettled && seat in before.dealtIn && before.table[cards(seat)].hand.kind >= Kind.STRAIGHT },
        totals = listOf(Total("time the dealer didn't qualify", "times the dealer didn't qualify") { if (isSettled && !before.qualifies) 1 else 0 }),
    )

    override fun view(state: ThreeCardPokerState, seat: Seat): TableView = with(state) {
        val whole = super.view(state, seat)
        val won = stakes.chips.keys.filter { stakes.gained(it) > 0 }.map(::cards) + if (!isPlaying && hasPlayed(seat) && comparison(seat) < 0) listOf(dealer) else emptyList()
        val cards = laidFor(seat, whole.piles, at = ownCell).map { pile ->
            pile.copy(
                layout = if (isShown && pile.place == PilePlace.AtSeat) PileLayout.ROW else pile.layout,
                glow = if (pile.id in won) pile.pieces.indices.associateWith { Glow.WON } else emptyMap(),
            )
        }
        val bets = Bet.entries.map { stakes.spot(seat, pileOf(it, seat), it.label, it.cell, listOf(it)).copy(theirs = emptyList()) }

        whole.copy(piles = cards + bets, ask = if (isPlaying || hasEnough(stakes, seat)) whole.ask else "Keep ${stakes.on(seat, Bet.ANTE).grouped} for Play")
    }

    override fun watched(state: ThreeCardPokerState, alike: TableView) = alike.copy(piles = state.laidFor(seat = null, alike.piles, at = ownCell))

    override fun facts(state: ThreeCardPokerState, seat: Seat): List<Fact> = with(state) {
        val shown = if (isShown) dealtIn.mapNotNull { seat -> kindOf(seat)?.takeIf { it > Kind.HIGH_CARD }?.let { Fact(it.label, seats = setOf(seat)) } } else emptyList()
        val folded = if (isPlaying && !table[dealer].isEmpty()) (bettors - dealtIn.toSet()).map { Fact("Folded", seats = setOf(it)) } else emptyList()
        val own = if (seat in toAnswer) listOf(Fact("You have", "${table[cards(seat)].hand}", isSecret = true)) else emptyList()

        super.facts(state, seat) + shown + folded + own
    }

    override fun ThreeCardPokerState.results(seat: Seat): List<Fact> {
        if (isPlaying || !isShown || seat !in dealtIn && stakes.gained(seat) == 0) return emptyList()

        val before = stakes.before.getValue(seat)
        val up = if (hasPlayed(seat)) before + (Bet.PLAY to before.getValue(Bet.ANTE)) else before
        val bonus = bonus(seat, up[Bet.ANTE] ?: 0)

        return Bet.entries.flatMap { bet ->
            val gain = up[bet]?.let { Fact(bet.label, gain(seat, bet, it).told) }

            listOfNotNull(gain, Fact("Bonus", bonus.told).takeIf { bet == Bet.ANTE && bonus > 0 })
        }
    }

    private val Int.told get() = if (this > 0) "+$short" else if (this < 0) "-${(-this).short}" else "back"

    override fun notice(state: ThreeCardPokerState, seat: Seat): Notice? = with(state) {
        lastWord(seat) ?: when {
            isShown -> dealersHand(seat)
            toAnswer.isNotEmpty() -> Notice("Play or fold")
            else -> Notice(if (isPlaying) "No more bets" else "Place your bets")
        }
    }

    /** What the dealer has, and once the bets are settled, how it went for [seat] against that. */
    private fun ThreeCardPokerState.dealersHand(seat: Seat): Notice {
        val dealers = table[dealer].hand
        if (!qualifies) return Notice("The dealer's ${dealers.name} doesn't qualify", sound = cheer(seat))
        if (isPlaying || !hasPlayed(seat)) return Notice("The dealer has $dealers", sound = cheer(seat))

        val own = table[cards(seat)].hand
        val isAlike = own.name == dealers.name
        val won = comparison(seat)

        return Notice(
            when {
                won > 0 -> "Your ${own.name} ${own.beats} the dealer's${if (isAlike) "" else " ${dealers.name}"}"
                won < 0 -> "The dealer's ${dealers.name} ${dealers.beats} ${if (isAlike) "yours" else "your ${own.name}"}"
                else -> "Your ${own.name} ties the dealer's"
            },
            sound = cheer(seat),
        )
    }

    private fun ThreeCardPokerState.cheer(seat: Seat) = Sound.CHEER.takeIf { stakes.gained(seat) > 0 && table[cards(seat)].hand.kind >= Kind.STRAIGHT }

    private val ThreeCardPokerState.isShown get() = table.faces(dealer) == Faces.UP

    private val ThreeCardPokerState.qualifies get() = table[dealer].hand >= queenHigh

    private val ThreeCardPokerState.dealtIn get() = stakes.chips.keys.filter { table[cards(it)].isNotEmpty() }

    /** Whether [seat] is up against the dealer, once the cards are shown. */
    private fun ThreeCardPokerState.hasPlayed(seat: Seat) = seat in dealtIn && Bet.ANTE in stakes.before.getValue(seat)

    private val ThreeCardPokerState.isDealt get() = table[dealer].size == EACH

    private fun ThreeCardPokerState.dealtNext(): ThreeCardPokerState {
        val next = checkNotNull(table.nextToDeal(bettors.map(::cards) + dealer, EACH))
        val dealt = copy(table = table.moveTop(deck, 1, next))

        return if (dealt.isDealt) dealt.copy(toAnswer = bettors.filterTo(mutableSetOf()) { stakes.on(it, Bet.ANTE) > 0 }) else dealt
    }

    /** 1 where the cards of [seat] beat the dealer's or those don't qualify, -1 where they are beaten, and 0 where they tie. */
    private fun ThreeCardPokerState.comparison(seat: Seat): Int = if (qualifies) table[cards(seat)].hand.compareTo(table[dealer].hand).coerceIn(-1, 1) else 1

    private fun ThreeCardPokerState.kindOf(seat: Seat): Kind? = table[cards(seat)].ifEmpty { null }?.hand?.kind

    /** What so much on a [bet] gains [seat] but for any [bonus], or loses if less than nothing. */
    private fun ThreeCardPokerState.gain(seat: Seat, bet: Bet, amount: Int): Int {
        val kind = kindOf(seat) ?: return -amount

        return when (bet) {
            Bet.PAIR_PLUS -> if (kind.pays > 0) amount * kind.pays else -amount
            Bet.ANTE -> amount * comparison(seat)
            Bet.PLAY -> if (qualifies) amount * comparison(seat) else 0
        }
    }

    private fun ThreeCardPokerState.bonus(seat: Seat, ante: Int): Int = ante * (kindOf(seat)?.bonus ?: 0)

    /** An Ante or a Pair Plus that wins or comes back stays up. */
    private fun ThreeCardPokerState.settled(): ThreeCardPokerState {
        val after = stakes.settle { seat, bet, amount ->
            val gain = gain(seat, bet, amount)

            when {
                bet == Bet.PLAY -> Settled(emptyMap(), amount + gain)
                gain < 0 -> Settled(emptyMap(), if (bet == Bet.ANTE) bonus(seat, amount) else 0)
                else -> Settled(mapOf(bet to amount), gain + if (bet == Bet.ANTE) bonus(seat, amount) else 0)
            }
        }

        return copy(stakes = after, isPlaying = false)
    }
}
