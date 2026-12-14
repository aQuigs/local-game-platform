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
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Settled
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stakes
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.chips
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.short
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** How far a hand has come. While [CHECKING], those asked insure their bets or not, and then the dealer looks for a blackjack. Once there is no hand left to play while [PLAYING], it is the dealer's turn. */
enum class Stage { BETTING, DEALING, CHECKING, PLAYING, OVER }

data class BlackjackState(
    val table: Table,
    val rules: Rules,
    /** Which of the game's hands is on the table. */
    val hand: Int,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** What is bet on each hand, and as insurance. What a hand wins lies with its bet until the next one. */
    val stakes: Stakes<PileId>,
    val stage: Stage = Stage.BETTING,
    /** What each seat that has bet had before it did. */
    val brought: Map<Seat, Int> = emptyMap(),
    /** The piles yet to be dealt a card, in turn. */
    val toDeal: List<PileId> = emptyList(),
    /** The seats yet to say whether they insure their bets. */
    val toInsure: Set<Seat> = emptySet(),
    /** The hands still to be played, in turn, and whether the first of them [isDoubled], and so gets no more cards. */
    val toPlay: List<PileId> = emptyList(),
    val isDoubled: Boolean = false,
    /** The hands neither won nor lost yet. */
    val undecided: Set<PileId> = emptySet(),
    /** Those given up for half of what is bet on them. */
    val surrendered: Set<PileId> = emptySet(),
    /** What the dealer said in the last step. */
    val said: Notice? = null,
)

/**
 * Blackjack, as at a casino: every seat bets that its hand will come closer to 21 than the dealer's without going over. The rules play
 * the dealer, which has no seat. The chips are play money, and whoever has the most once all have cashed out wins.
 */
object Blackjack : CardGame<BlackjackState> {
    /** The smallest bets pay 3:2 in whole chips. */
    val limits = Limits("blackjack", fewest = 100, smallest = listOf(10, 50, 100, 1_000, 10_000))
    val decksOption = RuleOption.Pick("blackjack.shoe", "Decks", choices = listOf(1, 2, 4, 6, 8), default = 6)

    /** The penetration: in hundredths of the cards. */
    val shuffleOption =
        RuleOption.Pick("blackjack.penetration", "Dealt before a shuffle", choices = listOf(0, 50, 65, 75, 85), default = 75, words = mapOf(0 to "One hand") + listOf(50, 65, 75, 85).associateWith { "$it%" })

    /** In hundredths of the bet. */
    val blackjackPaysOption =
        RuleOption.Pick("blackjack.blackjackPays", "Blackjack pays", choices = listOf(150, 120, 100), default = 150, words = mapOf(150 to "3:2", 120 to "6:5", 100 to "1:1"))

    /** The lowest total that may be doubled, where not just any may. */
    val doubleOption = RuleOption.Pick("blackjack.double", "Double on", choices = listOf(0, 9, 10), default = 0, words = mapOf(0 to "Any", 9 to "9–11", 10 to "10–11"))
    val splitOption = RuleOption.Switch("blackjack.split", "Split pairs", default = true)
    val surrenderOption = RuleOption.Switch("blackjack.surrender", "Surrender for half your bet", default = false)
    val insuranceOption = RuleOption.Switch("blackjack.insuring", "Insurance against an ace", default = true)
    val fiveCardsOption = RuleOption.Switch("blackjack.fiveCards", "Five cards win", default = false)
    val softOption = RuleOption.Switch("blackjack.soft", "Dealer hits a soft 17", default = false)
    val tiesOption = RuleOption.Switch("blackjack.ties", "Dealer wins ties", default = false)

    override val name = "Blackjack"
    override val players = 1..5
    override val options = limits.options + listOf(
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

    private const val DEALER_STANDS = 17
    private const val HIGHEST_DOUBLE = 11
    private const val MANY_CARDS = 5

    /** The most hands that a seat may split its own into. */
    private const val MOST_HANDS = 4

    /** The most hands at the table for each deck, which counts 340: hands of 30 at the most and the dealer's 26 always leave some of it. */
    private const val HANDS_A_DECK = 10

    /** More than most hands take, for the cards to seldom run out amid one. */
    private const val CARDS_A_HAND = 4

    override fun howToPlay(rules: Rules) = listOfNotNull(
        "Have the most chips at the end. Everyone starts with ${limits.stack(rules).grouped} and plays against the dealer, not each other, so you can also play alone.",
        "There is no last hand. Before you bet, you can cash out with what you have, and buy back in while others still play. The game ends when everyone has cashed out.",
        "Bet ${limits.bets(rules, limits.stack(rules)).let { "from ${it.first().grouped} to ${it.last().grouped}" }}, and you get two cards. Get closer to $BEST than the dealer without going over. " +
            "Number cards count what they say, jacks, queens and kings 10, and aces 1 or 11, whichever is better.",
        "An ace with a 10 or a face card, as your first two cards, is a blackjack: it pays ${blackjackPaysOption.said(rules[blackjackPaysOption])} at once, unless the dealer has one too.",
        "If the dealer shows an ace, you can insure your bet for half as much. Insurance pays 2:1 if the dealer has a blackjack, and is lost if not."
            .takeIf { rules[insuranceOption] },
        "With an ace, a 10 or a face card showing, the dealer checks the hidden card before anyone plays. On a blackjack the hand is over, and only another blackjack ties it.",
        "On your turn, hit to take a card or stand to stop. Go over $BEST and you lose your bet at once. " +
            "Double, as your first move${if (rules[doubleOption] == 0) "" else " and only on ${doubleOption.said(rules[doubleOption])}"}, doubles your bet for exactly one more card.",
        "With two cards that count the same, you can split them into two hands, the second with a bet as big as the first. Each gets its second card when its turn comes, and you can split again, up to $MOST_HANDS hands. Split aces get no more cards than that."
            .takeIf { rules[splitOption] },
        "Surrender, as your first move, gives up your hand for half your bet back.".takeIf { rules[surrenderOption] },
        "Then the dealer turns over the hidden card and hits up to $DEALER_STANDS${if (rules[softOption]) ", and on a $DEALER_STANDS with an ace that counts 11" else ""}. " +
            "Beat the dealer and you win as much as you bet. ${if (rules[tiesOption]) "Tie and you lose, unless you both have a blackjack" else "Tie and you get your bet back"}.",
        "Five cards that don't go over $BEST win at once, whatever the dealer has.".takeIf { rules[fiveCardsOption] },
        "The ${if (rules[decksOption] == 1) "deck is" else "${rules[decksOption]} decks are"} shuffled ${if (rules[shuffleOption] == 0) "before every hand" else "between hands, once ${shuffleOption.said(rules[shuffleOption])} of the cards have been dealt or too few are left"}.",
    )

    val hit = Move.Say("Hit")
    val stand = Move.Say("Stand")
    val double = Move.Say("Double")
    val split = Move.Say("Split")
    val surrender = Move.Say("Surrender")
    val insure = Move.Say("Insure")
    val decline = Move.Say("No insurance")

    fun bet(chips: Int) = Move.Say("Bet ${chips.short}")

    /** A seat that splits its hand has more than one. */
    fun hand(seat: Seat, number: Int = 1) = PileId(if (number == 1) "hand" else "hand$number", seat)

    /** What a seat has bet on a blackjack of the dealer's. It is no pile, but lies with its first hand. */
    private fun insurance(seat: Seat) = PileId("insurance", seat)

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
                for (number in 1..MOST_HANDS) put(hand(seat, number), Pile(emptyList(), Faces.UP, if (number == 1) "Hand" else "Hand $number", PileLayout.ROW))
            }
            put(discard, Pile(emptyList(), Faces.UP, "Discard"))
            put(deck, Pile(cards, Faces.DOWN, "Deck"))
            // On a line of their own, for the deck to stay where it is as the dealer draws
            put(hole, Pile(emptyList(), Faces.DOWN, "Dealer", place = PilePlace.InMiddle))
            put(upcards, Pile(emptyList(), Faces.UP, "Dealer", PileLayout.ROW, PilePlace.InMiddle))
        }

        return BlackjackState(Table(piles), rules, hand = 1, seed, limits.stakes(players, rules))
    }

    override fun table(state: BlackjackState) = state.table

    /** A hand that is split off has a place on the table only once there is one, and the one being played is then marked. */
    override fun view(state: BlackjackState, seat: Seat): TableView {
        val whole = super.view(state, seat)
        val marked = state.toPlay.firstOrNull()?.takeIf { state.isSplit(it.owner) }

        return whole.copy(
            piles = whole.piles.filter { it.pieces.isNotEmpty() || it.id.seat == null || it.id == hand(it.id.owner) }.map { pile ->
                val paid = pile.id.bets.sumOf { state.stakes.last?.paid?.get(pile.id.seat)?.get(it) ?: 0 }

                pile.copy(paid = paid, glow = if (pile.id == marked) pile.pieces.indices.associateWith { Glow.MOVED } else emptyMap())
            },
        )
    }

    override fun notice(state: BlackjackState, seat: Seat): Notice? = with(state) {
        outcome(state)?.lastWord(with = "${stakes.worth(seat).grouped} chips") ?: when {
            isShuffleDue -> Notice("The dealer shuffles")
            said != null -> said
            stage == Stage.BETTING -> Notice("Place your bets")
            stage == Stage.DEALING -> Notice("The dealer deals")
            toInsure.isNotEmpty() -> Notice("The dealer may have a blackjack")
            stage == Stage.CHECKING -> Notice("The dealer checks for a blackjack")
            isHoleUp && !dealerDraws -> Notice("The dealer has ${table.dealer.worth()}")
            isDealersTurn -> Notice("The dealer plays")
            else -> handsOf(playing.owner).takeIf { it.size > 1 }?.let { Notice("plays hand ${it.indexOf(playing) + 1} of ${it.size}", playing.owner) }
        }
    }

    override fun facts(state: BlackjackState, seat: Seat): List<Fact> = with(state) {
        // Until the showdown, the dealer is worth no more than it shows
        val dealer = if (isHoleUp) table.dealer else table[upcards]

        listOfNotNull(Fact("Hand", "$hand"), Fact("Dealer", dealer.worth()).takeIf { dealer.isNotEmpty() }) + stakes.chips.keys.flatMap { factsOf(it) }
    }

    private fun BlackjackState.factsOf(owner: Seat): List<Fact> {
        val whose = setOf(owner)
        val hands = handsOf(owner)

        return listOfNotNull(
            Fact("Chips", (if (isDecided(owner)) stakes.worth(owner) else stakes.chips.getValue(owner)).short, whose),
            when {
                owner in stakes.left -> Fact("Cashed out", seats = whose)
                owner !in brought -> null
                !isDecided(owner) -> Fact("Bet", listOf(undecided.sumOf { stakes.on(owner, it) }, stakes.on(owner, insurance(owner))).filter { it > 0 }.joinToString(" + ") { it.short }, whose)
                else -> won(owner).let { if (it == 0) Fact("Even", seats = whose) else if (it > 0) Fact("Won", it.short, whose) else Fact("Lost", (-it).short, whose) }
            },
            when {
                hand(owner) in surrendered -> Fact("Surrendered", seats = whose)
                // Across a full table there is no room for more than the numbers
                hands.size > 1 -> Fact(hands.joinToString(", ") { "${table[it].total}" }, seats = whose)
                else -> hands.singleOrNull()?.let { table[it].worthTo(whose) }
            },
        )
    }

    override fun stakes(state: BlackjackState): Map<PileId, List<Int>> =
        state.stakes.chips.keys.flatMap { hands(it) }.associateWith { hand -> chips(hand.bets.sumOf { state.stakes.on(hand.owner, it) }) }

    override fun choices(state: BlackjackState, seat: Seat): List<Choice<BlackjackState>> = with(state.movedOn) {
        when {
            seat in stakes.left -> listOf(buyIn.then { copy(stakes = stakes.back(seat)) })
            stage == Stage.BETTING && seat in toBet -> wagers(seat) + cashOut.then { copy(stakes = stakes.leaving(seat)).dealtOnceAllHaveBet() }
            seat in toInsure -> listOf(insure.then { insuring(seat).answered(seat) }, decline.then { answered(seat) })
            stage == Stage.PLAYING && seat == toPlay.firstOrNull()?.seat -> plays(playing)
            // One who has come back in is not to be kept waiting by those who have lost all they had
            stage == Stage.OVER && seat in brought.keys + stillIn -> listOf(nextHand.together { cleared() })
            else -> emptyList()
        }
    }

    // One who plays alone is waited on whatever the dealer does, or it would be their turn again after each card
    override fun waitingOn(state: BlackjackState, able: Set<Seat>) = when {
        able.isNotEmpty() -> able - state.stakes.left
        state.stage == Stage.PLAYING && !state.isDealersTurn -> setOf(state.playing.owner)
        else -> state.stillIn.takeIf { it.size == 1 }.orEmpty()
    }

    override fun onward(state: BlackjackState): BlackjackState? = with(state.movedOn) {
        when {
            isShuffleDue -> restocked()
            stage == Stage.DEALING -> drawing(toDeal.first()).copy(toDeal = toDeal.drop(1)).run { if (toDeal.isEmpty()) dealt() else this }
            stage == Stage.CHECKING && toInsure.isEmpty() -> checked()
            stage != Stage.PLAYING -> null
            isDealersTurn -> dealerPlayed()
            toPlay.any { isBlackjack(it) } -> blackjacksPaid()
            isOwedCard -> drawing(playing)
            !mayHit(playing) -> (if (table[playing].isBust || winsOnFive(playing)) settled(setOf(playing)) else this).finished()
            else -> null
        }
    }

    override fun pause(state: BlackjackState) = when {
        state.stage == Stage.DEALING || state.isOwedCard -> 400.milliseconds
        // For the chips to be seen as they come
        state.stakes.last?.paid.orEmpty().values.any { it.isNotEmpty() } -> 2.seconds
        else -> 1.seconds
    }

    override fun outcome(state: BlackjackState): Outcome? =
        if (state.stillIn.isEmpty() && (state.stage == Stage.BETTING || state.stage == Stage.OVER)) state.stakes.scores.outcome() else null

    override fun takings(state: BlackjackState) = state.stakes.takings(startedWith = limits.stack(state.rules))

    override val stats: Stats<BlackjackState> = Stats(
        count("Hands won") { seat -> won(seat)?.let { it > 0 } },
        count("Blackjacks") { seat -> won(seat) != null && after.isBlackjack(hand(seat)) },
        sum("Busts") { seat -> if (isSettled) after.handsOf(seat).count { after.table[it].isBust } else 0 },
        count("Times doubled") { seat -> moveOf(seat) == double },
        most("Biggest win") { seat -> won(seat)?.takeIf { it > 0 } },
        most("Biggest loss") { seat -> won(seat)?.let { -it }?.takeIf { it > 0 } },
        rounds = Rounds("hand", label = "Bankroll after each hand", points = { it.stakes.scores }) { isSettled },
        totals = listOf(Total("dealer bust") { if (isSettled && after.table.dealer.isBust) 1 else 0 }),
    )

    private val Change<BlackjackState>.isSettled get() = starts { it.stage == Stage.OVER }

    /** What [seat] won, or lost, in the hand that this settles, if it bet on one. */
    private fun Change<BlackjackState>.won(seat: Seat): Int? = if (isSettled && seat in after.brought) after.won(seat) else null

    /** What was said and paid in one step is done with in the next. */
    private val BlackjackState.movedOn get() = copy(stakes = stakes.copy(last = null), said = null)

    private val PileId.owner get() = checkNotNull(seat)

    /** What is bet on this hand, or lies with it. */
    private val PileId.bets get() = listOfNotNull(this, seat?.takeIf { this == hand(it) }?.let(::insurance))

    private fun hands(seat: Seat) = (1..MOST_HANDS).map { hand(seat, it) }

    private fun BlackjackState.handsOf(seat: Seat) = hands(seat).filter { table[it].isNotEmpty() }

    private fun BlackjackState.isSplit(seat: Seat) = handsOf(seat).size > 1

    /** What [seat] has come out of this hand ahead by, or behind if less than nothing. */
    private fun BlackjackState.won(seat: Seat) = stakes.worth(seat) - brought.getValue(seat)

    /** Whether each hand of [seat] has been won or lost. */
    private fun BlackjackState.isDecided(seat: Seat) = seat in brought && undecided.none { it.seat == seat }

    private val BlackjackState.stillIn get() = (stakes.chips.keys - stakes.left).filterTo(mutableSetOf()) { stakes.worth(it) > 0 }

    private val BlackjackState.toBet get() = stillIn - brought.keys

    private val BlackjackState.playing get() = toPlay.first()

    private val BlackjackState.isDealersTurn get() = stage == Stage.PLAYING && toPlay.isEmpty()

    private val BlackjackState.isHoleUp get() = table.faces(hole) == Faces.UP

    /** Whether the hand being played has only just been split. */
    private val BlackjackState.isOwedCard get() = stage == Stage.PLAYING && toPlay.isNotEmpty() && table[playing].size == 1

    private fun BlackjackState.wagers(seat: Seat) = limits.bets(rules, stakes.chips.getValue(seat)).map { chips ->
        bet(chips).then { copy(stakes = stakes.put(seat, hand(seat), chips), brought = brought + (seat to stakes.worth(seat)), undecided = undecided + hand(seat)).dealtOnceAllHaveBet() }
    }

    /** Each gets a card, and the dealer last, then each another. */
    private fun BlackjackState.dealtOnceAllHaveBet(): BlackjackState {
        val round = brought.keys.sortedBy { it.index }.map { hand(it) }

        return if (toBet.isEmpty() && round.isNotEmpty()) copy(stage = Stage.DEALING, toDeal = round + upcards + round + hole, toPlay = round) else this
    }

    private fun BlackjackState.dealt(): BlackjackState {
        val shown = table[upcards].single()
        val asked = if (rules[insuranceOption] && shown.rank == Rank.ACE) brought.keys.filter { insuranceFor(it) in 1..stakes.chips.getValue(it) } else emptyList()

        return copy(stage = if (shown.rank == Rank.ACE || shown.count == 10) Stage.CHECKING else Stage.PLAYING, toInsure = asked.toSet())
    }

    private fun BlackjackState.insuranceFor(seat: Seat) = stakes.on(seat, hand(seat)) / 2

    private fun BlackjackState.insuring(seat: Seat) = copy(stakes = stakes.put(seat, insurance(seat), insuranceFor(seat)))

    private fun BlackjackState.answered(seat: Seat) = copy(toInsure = toInsure - seat)

    private val BlackjackState.isInsured get() = brought.keys.any { stakes.on(it, insurance(it)) > 0 }

    /** The dealer has looked at the hidden card. A blackjack is turned over, and leaves nobody anything to play for. */
    private fun BlackjackState.checked(): BlackjackState = copy(stage = Stage.PLAYING).run {
        when {
            table.dealer.isBlackjack -> copy(table = table.turned(hole, Faces.UP), toPlay = emptyList())
            isInsured -> insuranceSettled(times = 0).copy(said = Notice("No blackjack, so insurance loses"))
            else -> copy(said = Notice("The dealer has no blackjack"))
        }
    }

    /** The dealer has none by now, so nothing can tie them. */
    private fun BlackjackState.blackjacksPaid(): BlackjackState {
        val paid = toPlay.filterTo(mutableSetOf()) { isBlackjack(it) }

        return settled(paid).copy(toPlay = toPlay - paid, said = Notice("Blackjack pays ${blackjackPaysOption.said(rules[blackjackPaysOption])}", sound = Sound.CHEER))
    }

    private fun BlackjackState.plays(hand: PileId): List<Choice<BlackjackState>> {
        val seat = hand.owner
        val cards = table[hand]
        val bet = stakes.on(seat, hand)
        val untouched = cards.size == 2
        val affordsAnother = stakes.chips.getValue(seat) >= bet
        val doubles = rules[doubleOption] == 0 || cards.total in rules[doubleOption]..HIGHEST_DOUBLE
        val splits = rules[splitOption] && cards.first().count == cards.last().count && handsOf(seat).size < MOST_HANDS && brought.keys.sumOf { handsOf(it).size } < HANDS_A_DECK * rules[decksOption]

        // Those that come and go are first: a table lines up its buttons from the right, where hit and stand then stay put
        return listOfNotNull(
            surrender.then { copy(surrendered = surrendered + hand).settled(setOf(hand)).finished() }.takeIf { rules[surrenderOption] && untouched && !isSplit(seat) },
            split.then { splitting(hand, bet) }.takeIf { untouched && affordsAnother && splits },
            double.then { copy(stakes = stakes.put(seat, hand, bet), isDoubled = true).drawing(hand) }.takeIf { untouched && affordsAnother && doubles },
            stand.then { finished() },
            hit.then { drawing(hand) },
        )
    }

    /** A seat plays its hands from left to right. */
    private fun BlackjackState.splitting(hand: PileId, bet: Int): BlackjackState {
        val apart = hands(hand.owner).first { table[it].isEmpty() }

        return copy(table = table.moveTop(hand, 1, apart), stakes = stakes.put(hand.owner, apart, bet), toPlay = (toPlay + apart).sortedBy { it.owner.index }, undecided = undecided + apart)
    }

    private fun BlackjackState.mayHit(hand: PileId): Boolean {
        val isSplitAce = isSplit(hand.owner) && table[hand].first().rank == Rank.ACE

        return table[hand].total < BEST && !winsOnFive(hand) && !isSplitAce && !isDoubled
    }

    private fun BlackjackState.finished() = copy(toPlay = toPlay.drop(1), isDoubled = false)

    private fun BlackjackState.shuffled(): BlackjackState {
        val random = Random(seed)

        return copy(table = table.shuffle(deck, random), seed = random.nextLong())
    }

    private fun BlackjackState.drawing(to: PileId) = copy(table = table.moveTop(deck, 1, to))

    /** The discards go back into the deck between hands, once enough of it has been dealt or too little is left, and amid one only if it runs out. */
    private val BlackjackState.isShuffleDue: Boolean get() {
        val left = table[deck].size

        return table[discard].isNotEmpty() && when (stage) {
            Stage.BETTING -> brought.isEmpty() && (100 * left <= (100 - rules[shuffleOption]) * table.cards.size || left < CARDS_A_HAND * (toBet.size + 1))
            Stage.OVER -> false
            else -> left == 0
        }
    }

    private fun BlackjackState.restocked() = copy(table = table.moveAll(discard, deck)).shuffled()

    private fun BlackjackState.cleared(): BlackjackState {
        val swept = (table.ids - deck - discard).fold(table) { left, id -> left.moveAll(id, discard) }.turned(hole, Faces.DOWN)

        return BlackjackState(swept, rules, hand + 1, seed, stakes.allBack())
    }

    /** The dealer turns over the hidden card, then draws a card at a time, and pays only once all of that has been seen. */
    private fun BlackjackState.dealerPlayed(): BlackjackState = when {
        !isHoleUp -> copy(table = table.turned(hole, Faces.UP))
        isInsured -> insuranceSettled(times = 3).copy(said = Notice("Insurance pays 2:1"))
        dealerDraws -> drawing(upcards)
        else -> settled(undecided).copy(stage = Stage.OVER)
    }

    /** Against hands that have all been won or lost, no card the dealer draws would change anything. */
    private val BlackjackState.dealerDraws: Boolean get() = undecided.isNotEmpty() && table.dealer.run { total < DEALER_STANDS || (rules[softOption] && total == DEALER_STANDS && isSoft) }

    /** A hand that has been split can reach 21, but not be a blackjack. */
    private fun BlackjackState.isBlackjack(hand: PileId) = table[hand].isBlackjack && !isSplit(hand.owner)

    private fun BlackjackState.winsOnFive(hand: PileId) = rules[fiveCardsOption] && table[hand].run { size >= MANY_CARDS && !isBust }

    private fun BlackjackState.settled(hands: Set<PileId>) =
        copy(stakes = stakes.settle { _, bet, chips -> Settled(mapOf(bet to if (bet in hands) returned(bet, chips) else chips)) }, undecided = undecided - hands)

    private fun BlackjackState.insuranceSettled(times: Int) =
        copy(stakes = stakes.settle { seat, bet, chips -> if (bet == insurance(seat)) Settled(emptyMap(), paid = times * chips) else Settled(mapOf(bet to chips)) })

    /** What becomes of a [bet] on [hand]. */
    private fun BlackjackState.returned(hand: PileId, bet: Int): Int {
        val cards = table[hand]
        val dealer = table.dealer

        return when {
            hand in surrendered -> bet / 2
            cards.isBust -> 0
            isBlackjack(hand) -> if (dealer.isBlackjack) bet else bet + bet * rules[blackjackPaysOption] / 100
            dealer.isBlackjack -> 0
            winsOnFive(hand) || dealer.isBust || cards.total > dealer.total -> 2 * bet
            cards.total == dealer.total && !rules[tiesOption] -> bet
            else -> 0
        }
    }

    private val Table.dealer get() = this[upcards] + this[hole]

    private fun List<Card>.worthTo(seats: Set<Seat>) = if (isBlackjack) Fact("Blackjack", seats = seats) else Fact(if (isBust) "Bust" else "Total", "$total", seats)

    private fun List<Card>.worth() = if (isBlackjack) "blackjack" else if (isBust) "$total (bust)" else "$total"
}
