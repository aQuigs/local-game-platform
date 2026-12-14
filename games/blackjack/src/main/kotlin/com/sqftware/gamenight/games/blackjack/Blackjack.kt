package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.chips
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.short
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.math.sign
import kotlin.random.Random

data class BlackjackState(
    val table: Table,
    val rules: Rules,
    /** Which of the game's hands is on the table. */
    val hand: Int,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** What each seat has besides what it has staked. */
    val chips: Map<Seat, Int>,
    /** What is bet on each hand: a seat that splits its own has two. */
    val bets: Map<PileId, Int>,
    /** The seats yet to say whether they insure their bets, and what those that do have paid for it. */
    val toInsure: Set<Seat>,
    val insurance: Map<Seat, Int>,
    /** The hands still to be played, in turn. */
    val toPlay: List<PileId>,
    val surrendered: Set<Seat>,
    /** What each seat won, or lost if less than nothing, once the dealer has played. */
    val won: Map<Seat, Int>?,
)

/**
 * Blackjack: every seat bets that its hand will come closer to 21 than the dealer's without going over. The rules play
 * the dealer, which has no seat. The chips are play money, and whoever has the most at the end wins.
 */
object Blackjack : CardGame<BlackjackState> {
    val handsOption = RuleOption.Pick("blackjack.hands", "Hands", choices = listOf(5, 10, 20), default = 10)

    /** The smallest bets pay 3:2 in whole chips. */
    val limits = Limits("blackjack", fewest = 100, smallest = listOf(10, 50, 100, 1_000, 10_000))
    val decksOption = RuleOption.Pick("blackjack.decks", "Decks", choices = listOf(1, 2, 4, 6), default = 1)
    val shuffleOption = RuleOption.Switch("blackjack.shuffleEveryHand", "Shuffle before every hand", default = false)

    /** In hundredths of the bet. */
    val blackjackPaysOption =
        RuleOption.Pick("blackjack.blackjackPays", "Blackjack pays", choices = listOf(150, 120, 100), default = 150, words = mapOf(150 to "3:2", 120 to "6:5", 100 to "1:1"))

    /** The lowest total that may be doubled, where not just any may. */
    val doubleOption = RuleOption.Pick("blackjack.double", "Double on", choices = listOf(0, 9, 10), default = 0, words = mapOf(0 to "Any", 9 to "9–11", 10 to "10–11"))
    val splitOption = RuleOption.Switch("blackjack.split", "Split pairs", default = true)
    val surrenderOption = RuleOption.Switch("blackjack.surrender", "Surrender for half your bet", default = false)
    val insuranceOption = RuleOption.Switch("blackjack.insurance", "Insurance against an ace", default = false)
    val fiveCardsOption = RuleOption.Switch("blackjack.fiveCards", "Five cards win", default = false)
    val softOption = RuleOption.Switch("blackjack.soft", "Dealer hits a soft 17", default = false)
    val tiesOption = RuleOption.Switch("blackjack.ties", "Dealer wins ties", default = false)

    override val name = "Blackjack"
    override val players = 1..5
    override val options = listOf(handsOption) + limits.options + listOf(
        decksOption,
        shuffleOption,
        blackjackPaysOption,
        doubleOption,
        splitOption,
        surrenderOption,
        insuranceOption,
        fiveCardsOption,
        softOption,
        tiesOption,
    )
    override val category = GameCategory.GAMBLING
    override val hasHands = false
    // The first to tell of what each bet has won
    override val wire = 92

    private const val BEST = 21
    private const val DEALER_STANDS = 17
    private const val HIGHEST_DOUBLE = 11
    private const val MANY_CARDS = 5

    override fun howToPlay(rules: Rules) = listOfNotNull(
        "Have the most chips after ${rules[handsOption]} hands. Everyone starts with ${limits.stack(rules).grouped} and plays against the dealer, not each other, so you can also play alone. " +
            "The ${if (rules[decksOption] == 1) "deck is" else "${rules[decksOption]} decks are"} shuffled ${if (rules[shuffleOption]) "before every hand" else "only when few cards are left"}.",
        "Bet ${limits.bets(rules, limits.stack(rules)).let { "from ${it.first().grouped} to ${it.last().grouped}" }}, and you get two cards. Get closer to $BEST than the dealer without going over. " +
            "Number cards count what they say, jacks, queens and kings 10, and aces 1 or 11, whichever is better.",
        "On your turn, hit to take a card or stand to stop. Go over $BEST and you lose your bet. " +
            "Double, as your first move${if (rules[doubleOption] == 0) "" else " and only on ${doubleOption.said(rules[doubleOption])}"}, doubles your bet for exactly one more card.",
        "With two cards of one rank, you can split them into two hands, once. Each gets another card and a bet as big as your first. Split aces get no more cards than that."
            .takeIf { rules[splitOption] },
        "Surrender, as your first move, gives up your hand for half your bet back.".takeIf { rules[surrenderOption] },
        "If the dealer shows an ace, you can insure your bet for half as much. Insurance wins twice what it cost if the dealer has a blackjack, and is lost if not."
            .takeIf { rules[insuranceOption] },
        "Then the dealer turns over the hidden card and hits up to $DEALER_STANDS${if (rules[softOption]) ", and on a $DEALER_STANDS with an ace that counts 11" else ""}. " +
            "Beat the dealer and you win as much as you bet. ${if (rules[tiesOption]) "Tie and you lose, unless you both have a blackjack" else "Tie and you get your bet back"}.",
        "An ace with a 10 or a face card, as your first two cards, is a blackjack: it beats any other $BEST and pays ${blackjackPaysOption.said(rules[blackjackPaysOption])}.",
        "Five cards that don't go over $BEST win, whatever the dealer has.".takeIf { rules[fiveCardsOption] },
    )

    val hit = Move.Say("Hit")
    val stand = Move.Say("Stand")
    val double = Move.Say("Double")
    val split = Move.Say("Split")
    val surrender = Move.Say("Surrender")
    val insure = Move.Say("Insure")
    val decline = Move.Say("No insurance")

    fun bet(chips: Int) = Move.Say("Bet ${chips.short}")

    fun hand(seat: Seat) = PileId("hand", seat)

    /** Where the second card of a hand that is split starts another. */
    fun secondHand(seat: Seat) = PileId("hand2", seat)

    val deck = PileId("deck")
    val discard = PileId("discard")

    /** The dealer's hand is the card it keeps face down until every seat has played, and the rest. */
    val hole = PileId("hole")
    val upcards = PileId("upcards")

    override fun start(players: Int, rules: Rules, seed: Long): BlackjackState = laidOut(players, pack(rules[decksOption]), rules, seed).shuffled()

    /** A game whose first hand is dealt from [cards] as given, bottom card first, for tests that need to know every card. */
    internal fun laidOut(players: Int, cards: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): BlackjackState {
        val piles = buildMap {
            for (seat in seats(players)) {
                put(hand(seat), Pile(emptyList(), Faces.UP, "Hand", PileLayout.ROW))
                put(secondHand(seat), Pile(emptyList(), Faces.UP, "Second hand", PileLayout.ROW))
            }
            // Apart from the dealer's cards, so that its top card is not taken for one of them
            put(discard, Pile(emptyList(), Faces.UP, "Discard"))
            put(deck, Pile(cards, Faces.DOWN, "Deck"))
            put(hole, Pile(emptyList(), Faces.DOWN, "Dealer"))
            put(upcards, Pile(emptyList(), Faces.UP, "Dealer", PileLayout.ROW))
        }

        return BlackjackState(
            Table(piles),
            rules,
            hand = 1,
            seed,
            chips = seats(players).associateWith { limits.stack(rules) },
            bets = emptyMap(),
            toInsure = emptySet(),
            insurance = emptyMap(),
            toPlay = emptyList(),
            surrendered = emptySet(),
            won = null,
        )
    }

    override fun table(state: BlackjackState) = state.table

    /** A second hand has a place on the table only once there is one. */
    override fun view(state: BlackjackState, seat: Seat): TableView {
        val unsplit = state.chips.keys.filterNot { state.isSplit(it) }.map(::secondHand)
        val whole = super.view(state, seat)

        return whole.copy(piles = whole.piles.filter { it.id !in unsplit }.map { if (state.won != null && it.id in state.bets) it.copy(paid = state.winnings(it.id).coerceAtLeast(0)) else it })
    }

    override fun notice(state: BlackjackState, seat: Seat): Notice? = outcome(state)?.lastWord(with = "${state.chips.values.first().grouped} chips") ?: when {
        state.won != null -> Notice("The dealer has ${state.table.dealer.worth()}", sound = Sound.CHEER.takeIf { state.bets.keys.any { state.isBlackjack(it) && state.winnings(it) > 0 } })
        state.isShuffleDue -> Notice("The dealer shuffles")
        state.isDealersTurn -> Notice("The dealer plays")
        state.toInsure.isNotEmpty() -> Notice("The dealer may have a blackjack")
        state.toPlay.isEmpty() -> Notice("Place your bets")
        state.isSplit(state.playing.owner) -> state.playing.run { Notice("plays the ${if (this == hand(owner)) "first" else "second"} hand", owner) }
        else -> null
    }

    override fun facts(state: BlackjackState, seat: Seat): List<Fact> = buildList {
        add(Fact("Hand", "${state.hand} of ${state.rules[handsOption]}"))
        // Until the showdown, the dealer is worth no more than it shows
        val dealer = if (state.table.faces(hole) == Faces.DOWN) state.table[upcards] else state.table.dealer
        if (dealer.isNotEmpty()) {
            add(Fact("Dealer", dealer.worth()))
        }

        for ((owner, chips) in state.chips) {
            val whose = setOf(owner)
            val won = state.won?.get(owner)
            val hands = state.handsOf(owner)

            add(Fact("Chips", chips.short, whose))
            when {
                hands.isEmpty() -> Unit
                won == null -> add(Fact("Bet", listOfNotNull(hands.sumOf(state.bets::getValue), state.insurance[owner]).joinToString(" + ") { it.short }, whose))
                won == 0 -> add(Fact("Even", seats = whose))
                else -> add(if (won > 0) Fact("Won", won.short, whose) else Fact("Lost", (-won).short, whose))
            }
            when {
                owner in state.surrendered -> add(Fact("Surrendered", seats = whose))
                // Across a full table there is no room for more than the numbers
                state.isSplit(owner) -> add(Fact(hands.joinToString(" and ") { "${state.table[it].total}" }, seats = whose))
                state.table[hand(owner)].isNotEmpty() -> add(state.table[hand(owner)].worthTo(whose))
            }
        }
    }

    /** Once the dealer has played, what each hand gets back. */
    override fun stakes(state: BlackjackState): Map<PileId, List<Int>> = state.bets.keys.associateWith { chips(if (state.won == null) state.staked(it) else state.returned(it)) }

    override fun choices(state: BlackjackState, seat: Seat): List<Choice<BlackjackState>> = when {
        state.won != null -> if (seat in state.bettors) listOf(nextHand.together { state.cleared() }) else emptyList()
        state.toInsure.isNotEmpty() -> if (seat in state.toInsure) state.answers(seat) else emptyList()
        state.toPlay.isEmpty() -> if (seat in state.toBet) state.wagers(seat) else emptyList()
        seat == state.playing.owner -> state.plays(state.playing)
        else -> emptyList()
    }

    override fun onward(state: BlackjackState): BlackjackState? = when {
        state.isShuffleDue -> state.restocked()
        state.isDealersTurn -> state.dealerPlayed()
        else -> null
    }

    override fun outcome(state: BlackjackState): Outcome? {
        val over = state.won != null && (state.hand == state.rules[handsOption] || state.chips.values.all { it == 0 })

        return if (over) placedByHighest(state.chips.size, score = state.chips::getValue) else null
    }

    override fun takings(state: BlackjackState) = Takings(seats(state.chips.size).map(state.chips::getValue), startedWith = limits.stack(state.rules))

    override val stats: Stats<BlackjackState> = Stats(
        count("Hands won") { seat -> won(seat)?.let { it > 0 } },
        count("Blackjacks") { seat -> won(seat) != null && after.isBlackjack(hand(seat)) },
        sum("Busts") { seat -> if (isSettled) after.handsOf(seat).count { after.table[it].total > BEST } else 0 },
        count("Times doubled") { seat -> moveOf(seat) == double },
        most("Biggest win") { seat -> won(seat)?.takeIf { it > 0 } },
        most("Biggest loss") { seat -> won(seat)?.let { -it }?.takeIf { it > 0 } },
        rounds = Rounds("hand", label = "Bankroll after each hand", points = { state -> state.chips.mapKeys { setOf(it.key) } }) { isSettled },
        totals = listOf(Total("dealer bust") { if (isSettled && after.table.dealer.total > BEST) 1 else 0 }),
    )

    private val Change<BlackjackState>.isSettled get() = starts { it.won != null }

    /** What [seat] won, or lost, in the hand that this settles, if it bet on one. */
    private fun Change<BlackjackState>.won(seat: Seat): Int? = if (isSettled) after.won?.get(seat) else null

    private val PileId.owner get() = checkNotNull(seat)

    private fun BlackjackState.isSplit(seat: Seat) = table[secondHand(seat)].isNotEmpty()

    /** The hands [seat] has bet on. */
    private fun BlackjackState.handsOf(seat: Seat) = listOf(hand(seat), secondHand(seat)).filter { it in bets }

    private val BlackjackState.bettors get() = chips.keys.filter { hand(it) in bets }

    private val BlackjackState.toBet get() = (chips.keys - bettors.toSet()).filter { chips.getValue(it) > 0 }

    private val BlackjackState.playing get() = toPlay.first()

    private fun BlackjackState.wagers(seat: Seat) = limits.bets(rules, chips.getValue(seat)).map { chips -> bet(chips).then { betting(hand(seat), chips).run { if (toBet.isEmpty()) dealt() else this } } }

    private fun BlackjackState.answers(seat: Seat) = listOf(insure.then { insuring(seat).answered(seat) }, decline.then { answered(seat) })

    private fun BlackjackState.plays(hand: PileId): List<Choice<BlackjackState>> {
        val cards = table[hand]
        val untouched = cards.size == 2
        val whole = untouched && !isSplit(hand.owner)
        val affordsAnother = chips.getValue(hand.owner) >= bets.getValue(hand)
        val doubles = rules[doubleOption] == 0 || cards.total in rules[doubleOption]..HIGHEST_DOUBLE

        // Those that come and go are first: a table lines up its buttons from the right, where hit and stand then stay put
        return listOfNotNull(
            surrender.then { copy(surrendered = surrendered + hand.owner).finished() }.takeIf { rules[surrenderOption] && whole },
            split.then { splitting(hand.owner) }.takeIf { rules[splitOption] && whole && affordsAnother && cards[0].rank == cards[1].rank },
            double.then { betting(hand, bets.getValue(hand)).drawing(hand).finished() }.takeIf { untouched && affordsAnother && doubles },
            stand.then { finished() },
            hit.then { drawing(hand).run { if (mayHit(hand)) this else finished() } },
        )
    }

    private fun BlackjackState.paying(seat: Seat, amount: Int) = copy(chips = chips + (seat to chips.getValue(seat) - amount))

    private fun BlackjackState.betting(hand: PileId, amount: Int) = paying(hand.owner, amount).copy(bets = bets + (hand to (bets[hand] ?: 0) + amount))

    private fun BlackjackState.shuffled(): BlackjackState {
        val random = Random(seed)

        return copy(table = table.shuffle(deck, random), seed = random.nextLong())
    }

    /** One deck, which counts 340, always has a card left: ten hands that count 30 at the most and the dealer's 26 are fewer. */
    private fun BlackjackState.drawing(to: PileId): BlackjackState {
        val stocked = if (table[deck].isEmpty()) restocked() else this

        return stocked.copy(table = stocked.table.moveTop(deck, 1, to))
    }

    /** Between hands, the discards go back into the deck if too few cards are left in it to deal the next. */
    private val BlackjackState.isShuffleDue get() =
        won == null && bets.isEmpty() && table[discard].isNotEmpty() && (rules[shuffleOption] || table[deck].size < 2 * (toBet.size + 1))

    private fun BlackjackState.restocked() = copy(table = table.moveAll(discard, deck)).shuffled()

    private fun BlackjackState.cleared(): BlackjackState {
        val swept = (table.ids - deck - discard).fold(table) { left, id -> left.moveAll(id, discard) }.turned(hole, Faces.DOWN)

        return copy(table = swept, hand = hand + 1, bets = emptyMap(), insurance = emptyMap(), surrendered = emptySet(), won = null)
    }

    private fun BlackjackState.dealt(): BlackjackState {
        val hands = bettors.map(::hand)
        val dealt = (hands + hands + upcards + hole).fold(this) { state, pile -> state.drawing(pile) }
        val insurable = rules[insuranceOption] && dealt.table[upcards].single().rank == Rank.ACE
        val asked = if (insurable) bettors.filter { insuranceFor(it) in 1..chips.getValue(it) } else emptyList()

        return if (asked.isEmpty()) dealt.opened() else dealt.copy(toInsure = asked.toSet())
    }

    /** A blackjack leaves its seat nothing to play for but the showdown, and the dealer's leaves nobody anything. */
    private fun BlackjackState.opened() = copy(toPlay = if (table.dealer.isBlackjack) emptyList() else bettors.map(::hand).filterNot { isBlackjack(it) })

    private fun BlackjackState.insuranceFor(seat: Seat) = bets.getValue(hand(seat)) / 2

    private fun BlackjackState.insuring(seat: Seat) = paying(seat, insuranceFor(seat)).copy(insurance = insurance + (seat to insuranceFor(seat)))

    private fun BlackjackState.answered(seat: Seat) = copy(toInsure = toInsure - seat).run { if (toInsure.isEmpty()) opened() else this }

    private fun BlackjackState.splitting(seat: Seat): BlackjackState {
        val both = listOf(hand(seat), secondHand(seat))
        val aces = table[hand(seat)].first().rank == Rank.ACE
        val apart = copy(table = table.moveTop(hand(seat), 1, secondHand(seat))).betting(secondHand(seat), bets.getValue(hand(seat)))
        val split = both.fold(apart) { state, hand -> state.drawing(hand) }

        return split.finished().run { if (aces) this else copy(toPlay = both.filter { mayHit(it) } + toPlay) }
    }

    private fun BlackjackState.mayHit(hand: PileId) = table[hand].total < BEST && !winsOnFive(hand)

    private fun BlackjackState.finished() = copy(toPlay = toPlay.drop(1))

    private val BlackjackState.isDealersTurn get() = won == null && toInsure.isEmpty() && toPlay.isEmpty() && table[hole].isNotEmpty()

    /** The dealer turns over the hidden card, then draws a card at a time. */
    private fun BlackjackState.dealerPlayed(): BlackjackState {
        val shown = if (table.faces(hole) == Faces.DOWN) copy(table = table.turned(hole, Faces.UP)) else drawing(upcards)

        return if (shown.dealerDraws) shown else shown.settled()
    }

    /** Against hands that have all been won or lost, no card the dealer draws would change anything. */
    private val BlackjackState.dealerDraws: Boolean get() {
        val hits = table.dealer.run { total < DEALER_STANDS || (rules[softOption] && total == DEALER_STANDS && isSoft) }

        return hits && bets.keys.any { !isDecided(it) }
    }

    private fun BlackjackState.isDecided(hand: PileId) = table[hand].total > BEST || hand.owner in surrendered || isBlackjack(hand) || winsOnFive(hand)

    /** A hand that has been split can reach 21, but not be a blackjack. */
    private fun BlackjackState.isBlackjack(hand: PileId) = table[hand].isBlackjack && !isSplit(hand.owner)

    private fun BlackjackState.winsOnFive(hand: PileId) = rules[fiveCardsOption] && table[hand].run { size >= MANY_CARDS && total <= BEST }

    private fun BlackjackState.settled(): BlackjackState {
        val won = bettors.associateWith { seat -> handsOf(seat).sumOf { winnings(it) } }

        return bettors.fold(copy(won = won)) { state, seat -> state.paying(seat, -handsOf(seat).sumOf { returned(it) }) }
    }

    /** A seat insures its bet before it can split, so its first hand. */
    private fun BlackjackState.insured(hand: PileId) = if (hand == hand(hand.owner)) insurance.getOrDefault(hand.owner, 0) else 0

    private fun BlackjackState.staked(hand: PileId) = bets.getValue(hand) + insured(hand)

    private fun BlackjackState.returned(hand: PileId) = staked(hand) + winnings(hand)

    private fun BlackjackState.winnings(hand: PileId) = wonOnBet(hand) + insured(hand) * if (table.dealer.isBlackjack) 2 else -1

    private fun BlackjackState.wonOnBet(hand: PileId): Int {
        val bet = bets.getValue(hand)
        val total = table[hand].total
        val dealer = table.dealer

        return when {
            hand.owner in surrendered -> bet / 2 - bet
            total > BEST -> -bet
            isBlackjack(hand) -> if (dealer.isBlackjack) 0 else bet * rules[blackjackPaysOption] / 100
            dealer.isBlackjack -> -bet
            winsOnFive(hand) || dealer.total > BEST -> bet
            total == dealer.total && rules[tiesOption] -> -bet
            else -> bet * (total - dealer.total).sign
        }
    }

    private val Table.dealer get() = this[upcards] + this[hole]

    private val List<Card>.low get() = sumOf { it.rank.aceLow.coerceAtMost(10) }

    /** Whether an ace counts as 11. */
    private val List<Card>.isSoft get() = low + 10 <= BEST && any { it.rank == Rank.ACE }

    private val List<Card>.total get() = if (isSoft) low + 10 else low

    private val List<Card>.isBlackjack get() = size == 2 && total == BEST

    private fun List<Card>.worthTo(seats: Set<Seat>) = when {
        isBlackjack -> Fact("Blackjack", seats = seats)
        else -> Fact(if (total > BEST) "Bust" else "Total", "$total", seats)
    }

    private fun List<Card>.worth() = when {
        isBlackjack -> "blackjack"
        total > BEST -> "$total (bust)"
        else -> "$total"
    }
}
