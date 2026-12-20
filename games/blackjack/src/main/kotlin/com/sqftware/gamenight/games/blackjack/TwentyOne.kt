package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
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
import com.sqftware.gamenight.table.Premove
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
import com.sqftware.gamenight.table.clearBets
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.short
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val DEALER_STANDS = 17
private const val MANY_CARDS = 5

/** The most hands that a seat may split its own into. */
internal const val MOST_HANDS = 4

/** The most hands at the table for each deck, which counts 340: hands of 30 at the most and the dealer's 26 always leave some of it. The six at least of [Spanish21] never come to that many. */
private const val HANDS_A_DECK = 10

/** More than most hands take, for the cards to seldom run out amid one. */
private const val CARDS_A_HAND = 4

/** How far a hand has come. While [CHECKING], those asked insure their bets or not, and then the dealer looks for a blackjack. Once there is no hand left to play while [PLAYING], it is the dealer's turn. */
enum class Stage { BETTING, DEALING, MATCHING, CHECKING, PLAYING, OVER }

data class TwentyOneState(
    val table: Table,
    val rules: Rules,
    /** Which of the game's hands is on the table. */
    val hand: Int,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** What is bet on each hand, on a match and as insurance. A bet that wins lies with its hand until the next one. */
    val stakes: Stakes<PileId>,
    val stage: Stage = Stage.BETTING,
    /** What each seat that has bet had before it did. */
    val brought: Map<Seat, Int> = emptyMap(),
    /** The piles yet to be dealt a card, in turn. */
    val toDeal: List<PileId> = emptyList(),
    /** The seats yet to say whether they bet on a match, and later whether they insure their bets. */
    val toMatch: Set<Seat> = emptySet(),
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

/** How a house plays [TwentyOne]. */
data class House(
    val decks: Int,
    /** The penetration: how many hundredths of the cards are dealt before a shuffle, or 0 for one before every hand. */
    val dealt: Int = 75,
    /** What a blackjack pays, in hundredths of the bet. */
    val blackjackPays: Int = 150,
    /** The totals that may be doubled, and whether with more than two cards too. Where a double [isRescued], half of it may be given up for the rest. */
    val doubles: IntRange = 0..BEST,
    val doublesLate: Boolean = false,
    val isRescued: Boolean = false,
    val splits: Boolean = true,
    val splitAcesPlay: Boolean = false,
    val takesSurrender: Boolean = false,
    val insures: Boolean = true,
    val winsOnFive: Boolean = false,
    val hitsSoft: Boolean = false,
    val winsTies: Boolean = false,
    /** Whether a 21 wins whatever the dealer has, and at once. */
    val isBestSafe: Boolean = false,
    val matching: Matching? = null,
)

/** What a bet on a match with the dealer's upcard pays to one, for each of a seat's first two cards that has its rank, and for each with its suit too. */
data class Matching(val rank: Int, val suited: Int)

internal val blackjackPays = mapOf(150 to "3:2", 120 to "6:5", 100 to "1:1")

/**
 * Twenty-one, as at a casino: every seat bets that its hand will come closer to 21 than the dealer's without going over. The rules play
 * the dealer, which has no seat. The chips are play money, and whoever has the most once all have cashed out wins.
 */
abstract class TwentyOne : CardGame<TwentyOneState> {
    abstract val limits: Limits

    protected abstract fun house(rules: Rules): House

    protected abstract fun pack(rules: Rules): List<Card>

    /** What a [BEST] that is no blackjack and was not doubled pays where it is safe, in hundredths of the bet. */
    protected open fun pays(cards: List<Card>): Int = 100

    private val TwentyOneState.house get() = house(rules)

    override val category = GameCategory.GAMBLING
    override val hasHands = false
    // The first to tell of what each seat has in all
    override val wire = 99

    protected fun opening(rules: Rules) = paragraphs(
        "Have the most chips at the end. Everyone starts with ${limits.stack(rules).grouped} and plays against the dealer, not each other, so you can also play alone.",
        "There is no last hand. Before you bet, you can cash out with what you have, and buy back in while others still play. Until the deal, Clear bets takes your bet back. The game ends when everyone has cashed out.",
    )

    protected fun betting(rules: Rules) =
        "Bet ${limits.bets(rules, limits.stack(rules)).let { "from ${it.first().grouped} to ${it.last().grouped}" }}, and you get two cards. Get closer to $BEST than the dealer without going over."

    protected fun insuring(rules: Rules) =
        "If the dealer shows an ace, you can insure your bet for half as much. Insurance pays 2:1 if the dealer has a blackjack, and is lost if not.".takeIf { house(rules).insures }

    protected fun dealing(rules: Rules) = "Then the dealer turns over the hidden card and hits up to $DEALER_STANDS${if (house(rules).hitsSoft) ", and on a $DEALER_STANDS with an ace that counts 11" else ""}."

    protected fun shuffling(rules: Rules) = with(house(rules)) {
        "The ${if (decks == 1) "deck is" else "$decks decks are"} shuffled ${if (dealt == 0) "before every hand" else "between hands, once $dealt% of the cards have been dealt or too few are left"}."
    }

    val hit = Move.Say("Hit")
    val stand = Move.Say("Stand")
    val double = Move.Say("Double")
    val split = Move.Say("Split")
    val surrender = Move.Say("Surrender")
    val insure = Move.Say("Insure")
    val decline = Move.Say("No insurance")
    val rescue = Move.Say("Rescue")
    val noMatch = Move.Say("No match bet")

    fun bet(chips: Int) = Move.Say("Bet ${chips.short}")

    fun match(chips: Int) = Move.Say("${chips.short} on a match")

    /** A seat that splits its hand has more than one. */
    fun hand(seat: Seat, number: Int = 1) = PileId(if (number == 1) "hand" else "hand$number", seat)

    /** What a seat has bet on a blackjack of the dealer's, and on a match. Neither is a pile, but lies with its first hand. */
    private fun insurance(seat: Seat) = PileId("insurance", seat)

    private fun onMatch(seat: Seat) = PileId("match", seat)

    val deck = PileId("deck")
    val discard = PileId("discard")

    /** The dealer's hand is the card it keeps face down until every seat has played, and the rest. */
    val hole = PileId("hole")
    val upcards = PileId("upcards")

    override fun start(players: Int, rules: Rules, seed: Long): TwentyOneState = laidOut(players, pack(rules), rules, seed).shuffled()

    /** A game whose first hand is dealt from [cards] as given, bottom card first, for tests that need to know every card. */
    internal fun laidOut(players: Int, cards: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): TwentyOneState {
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

        return TwentyOneState(Table(piles), rules, hand = 1, seed, limits.stakes(players, rules))
    }

    override fun table(state: TwentyOneState) = state.table

    /** A hand that is split off has a place on the table only once there is one, and the one being played is then marked. */
    override fun view(state: TwentyOneState, seat: Seat): TableView {
        val whole = super.view(state, seat)
        val marked = state.toPlay.firstOrNull()?.takeIf { state.isSplit(it.owner) }

        return whole.copy(
            piles = whole.piles.filter { it.pieces.isNotEmpty() || it.id.seat == null || it.id == hand(it.id.owner) }.map { pile ->
                val paid = pile.id.seat?.let { state.stakes.paid(it, pile.id.bets) } ?: 0

                pile.copy(paid = paid, glow = if (pile.id == marked) pile.pieces.indices.associateWith { Glow.MOVED } else emptyMap())
            },
        )
    }

    override fun notice(state: TwentyOneState, seat: Seat): Notice? = with(state) {
        outcome(state)?.lastWord(with = "${stakes.worth(seat).grouped} chips") ?: when {
            isShuffleDue -> Notice("The dealer shuffles")
            toInsure.isNotEmpty() -> Notice("The dealer may have a blackjack")
            said != null -> said
            stage == Stage.BETTING -> Notice("Place your bets")
            stage == Stage.DEALING -> Notice("The dealer deals")
            stage == Stage.MATCHING -> Notice("The dealer looks for a match")
            stage == Stage.CHECKING -> Notice("The dealer checks for a blackjack")
            isHoleUp && !dealerDraws -> Notice("The dealer has ${table.dealer.worth()}")
            isDealersTurn -> Notice("The dealer plays")
            else -> handsOf(playing.owner).takeIf { it.size > 1 }?.let { Notice("plays hand ${it.indexOf(playing) + 1} of ${it.size}", playing.owner) }
        }
    }

    override fun facts(state: TwentyOneState, seat: Seat): List<Fact> = with(state) {
        // Until the showdown, the dealer is worth no more than it shows
        val dealer = if (isHoleUp) table.dealer else table[upcards]

        listOfNotNull(Fact("Hand", "$hand"), Fact("Dealer", dealer.worth()).takeIf { dealer.isNotEmpty() }) + stakes.chips.keys.flatMap { factsOf(it) }
    }

    private fun TwentyOneState.factsOf(owner: Seat): List<Fact> {
        val whose = setOf(owner)
        val hands = handsOf(owner)

        return listOfNotNull(
            stakes.holding(owner, if (isDecided(owner)) stakes.worth(owner) else stakes.chips.getValue(owner)),
            when {
                owner in stakes.left -> Fact("Cashed out", seats = whose)
                owner !in brought -> null
                !isDecided(owner) -> Fact("Bet", listOf(undecided.sumOf { stakes.on(owner, it) }, stakes.on(owner, onMatch(owner)), stakes.on(owner, insurance(owner))).filter { it > 0 }.joinToString(" + ") { it.short }, whose)
                else -> won(owner).let { if (it == 0) Fact("Even", seats = whose) else if (it > 0) Fact("Won", it.short, whose) else Fact("Lost", (-it).short, whose) }
            },
            when {
                hands.size == 1 && hand(owner) in surrendered -> Fact(if (table[hand(owner)].size > 2) "Rescued" else "Surrendered", seats = whose)
                // Across a full table there is no room for more than the numbers
                hands.size > 1 -> Fact(hands.joinToString(", ") { "${table[it].total}" }, seats = whose)
                else -> hands.singleOrNull()?.let { table[it].worthTo(whose) }
            },
        )
    }

    override fun stakes(state: TwentyOneState): Map<PileId, List<Int>> =
        state.stakes.chips.keys.flatMap { hands(it) }.associateWith { hand -> chips(hand.bets.sumOf { state.stakes.on(hand.owner, it) }) }

    override fun choices(state: TwentyOneState, seat: Seat): List<Choice<TwentyOneState>> = with(state.movedOn) {
        when {
            seat in stakes.left -> listOf(buyIn.then { copy(stakes = stakes.back(seat)) })
            stage == Stage.BETTING && seat in toBet -> wagers(seat) + cashOut.then { copy(stakes = stakes.leaving(seat)).dealtOnceAllHaveBet() }
            seat in toMatch -> matchings(seat) + clearing(seat)
            stage == Stage.BETTING && seat in brought -> listOf(clearing(seat))
            seat in toInsure -> listOf(insure.then { insuring(seat).answered(seat) }, decline.then { answered(seat) })
            stage == Stage.PLAYING && seat == toPlay.firstOrNull()?.seat -> plays(playing)
            // One who has come back in is not to be kept waiting by those who have lost all they had
            stage == Stage.OVER && seat in brought.keys + stillIn -> listOf(nextHand.together { cleared() })
            else -> emptyList()
        }
    }

    /** How a seat whose hand comes after another's will play its first, which nothing before it changes. Not a bet, nor insurance. */
    override fun premoves(state: TwentyOneState, seat: Seat): List<Premove> {
        val hand = state.toPlay.firstOrNull { it.owner == seat }

        return if (state.stage != Stage.PLAYING || hand == null || seat == state.playing.owner) emptyList() else state.copy(isDoubled = false).plays(hand).map { Premove(it.move) }
    }

    // One who plays alone is waited on whatever the dealer does, or it would be their turn again after each card. One who has bet waits on the others, though they may take it back
    override fun waitingOn(state: TwentyOneState, able: Set<Seat>) = when {
        able.isNotEmpty() -> able - state.stakes.left - (if (state.stage == Stage.BETTING) state.brought.keys - state.toMatch else emptySet())
        state.stage == Stage.PLAYING && !state.isDealersTurn -> setOf(state.playing.owner)
        else -> state.stillIn.takeIf { it.size == 1 }.orEmpty()
    }

    override fun onward(state: TwentyOneState): TwentyOneState? = with(state.movedOn) {
        when {
            isShuffleDue -> restocked()
            stage == Stage.DEALING -> drawing(toDeal.first()).copy(toDeal = toDeal.drop(1)).run { if (toDeal.isNotEmpty()) this else if (isMatching) copy(stage = Stage.MATCHING) else dealt() }
            stage == Stage.MATCHING -> matchesSettled()
            stage == Stage.CHECKING && toInsure.isEmpty() -> checked()
            stage != Stage.PLAYING -> null
            isDealersTurn -> dealerPlayed()
            toPlay.any { isBlackjack(it) } -> blackjacksPaid()
            isOwedCard -> drawing(playing)
            !mayHit(playing) && !mayRescue -> (if (isOver(playing)) settled(setOf(playing)) else this).finished()
            else -> null
        }
    }

    override fun pause(state: TwentyOneState) = when {
        state.stage == Stage.DEALING || state.isOwedCard -> 400.milliseconds
        // For the chips to be seen as they come
        state.stakes.last?.paid.orEmpty().values.any { it.isNotEmpty() } -> 2.seconds
        else -> 1.seconds
    }

    override fun outcome(state: TwentyOneState): Outcome? =
        if (state.stillIn.isEmpty() && (state.stage == Stage.BETTING || state.stage == Stage.OVER)) state.stakes.scores.outcome() else null

    override fun takings(state: TwentyOneState) = state.stakes.takings(startedWith = limits.stack(state.rules))

    override val stats: Stats<TwentyOneState> = Stats(
        count("Hands won") { seat -> won(seat)?.let { it > 0 } },
        count("Blackjacks") { seat -> won(seat) != null && after.isBlackjack(hand(seat)) },
        sum("Busts") { seat -> if (isSettled) after.handsOf(seat).count { after.table[it].isBust } else 0 },
        count("Times doubled") { seat -> moveOf(seat) == double },
        most("Biggest win") { seat -> won(seat)?.takeIf { it > 0 } },
        most("Biggest loss") { seat -> won(seat)?.let { -it }?.takeIf { it > 0 } },
        rounds = Rounds("hand", label = "Bankroll after each hand", points = { it.stakes.scores }) { isSettled },
        totals = listOf(Total("dealer bust") { if (isSettled && after.table.dealer.isBust) 1 else 0 }),
    )

    private val Change<TwentyOneState>.isSettled get() = starts { it.stage == Stage.OVER }

    /** What [seat] won, or lost, in the hand that this settles, if it bet on one. */
    private fun Change<TwentyOneState>.won(seat: Seat): Int? = if (isSettled && seat in after.brought) after.won(seat) else null

    /** What was said and paid in one step is done with in the next. */
    private val TwentyOneState.movedOn get() = copy(stakes = stakes.copy(last = null), said = null)

    private val PileId.owner get() = checkNotNull(seat)

    /** What is bet on this hand, or lies with it. */
    private val PileId.bets get() = listOf(this) + seat?.takeIf { this == hand(it) }?.let { listOf(insurance(it), onMatch(it)) }.orEmpty()

    private fun hands(seat: Seat) = (1..MOST_HANDS).map { hand(seat, it) }

    private fun TwentyOneState.handsOf(seat: Seat) = hands(seat).filter { table[it].isNotEmpty() }

    private fun TwentyOneState.isSplit(seat: Seat) = handsOf(seat).size > 1

    /** What [seat] has come out of this hand ahead by, or behind if less than nothing. */
    private fun TwentyOneState.won(seat: Seat) = stakes.worth(seat) - brought.getValue(seat)

    /** Whether each hand of [seat] has been won or lost. */
    private fun TwentyOneState.isDecided(seat: Seat) = seat in brought && undecided.none { it.seat == seat }

    private val TwentyOneState.stillIn get() = (stakes.chips.keys - stakes.left).filterTo(mutableSetOf()) { stakes.worth(it) > 0 }

    private val TwentyOneState.toBet get() = stillIn - brought.keys

    private val TwentyOneState.playing get() = toPlay.first()

    private val TwentyOneState.isDealersTurn get() = stage == Stage.PLAYING && toPlay.isEmpty()

    private val TwentyOneState.isHoleUp get() = table.faces(hole) == Faces.UP

    /** Whether the hand being played has only just been split. */
    private val TwentyOneState.isOwedCard get() = stage == Stage.PLAYING && toPlay.isNotEmpty() && table[playing].size == 1

    private fun TwentyOneState.wagers(seat: Seat) = limits.bets(rules, stakes.chips.getValue(seat)).map { chips ->
        bet(chips).then { copy(stakes = stakes.put(seat, hand(seat), chips), brought = brought + (seat to stakes.worth(seat)), undecided = undecided + hand(seat)).run { if (house.matching != null && stakes.chips.getValue(seat) >= matchBet) copy(toMatch = toMatch + seat) else this }.dealtOnceAllHaveBet() }
    }

    private fun TwentyOneState.clearing(seat: Seat) =
        clearBets.then { copy(stakes = stakes.replace(seat, emptyMap()), brought = brought - seat, undecided = undecided - hand(seat), toMatch = toMatch - seat) }

    private val TwentyOneState.matchBet get() = rules[limits.smallestBetOption]

    private fun TwentyOneState.matchings(seat: Seat) = copy(toMatch = toMatch - seat).run {
        listOf(noMatch.then { dealtOnceAllHaveBet() }, match(matchBet).then { copy(stakes = stakes.put(seat, onMatch(seat), matchBet)).dealtOnceAllHaveBet() })
    }

    private val TwentyOneState.isMatching get() = brought.keys.any { stakes.on(it, onMatch(it)) > 0 }

    private fun TwentyOneState.matchesSettled(): TwentyOneState {
        val settled = stakes.settle { seat, bet, chips -> if (bet == onMatch(seat)) Settled(emptyMap(), paid = matched(seat).let { if (it == 0) 0 else (it + 1) * chips }) else Settled(mapOf(bet to chips)) }
        val isAny = settled.last?.paid.orEmpty().values.any { it.isNotEmpty() }

        return copy(stakes = settled, said = if (isAny) Notice("A match with the dealer pays", sound = Sound.CHEER) else Notice("Nothing matches the dealer")).dealt()
    }

    /** What a bet of [seat] on a match pays to one, or 0 where there is none. */
    private fun TwentyOneState.matched(seat: Seat): Int {
        val odds = house.matching ?: return 0
        val upcard = table[upcards].single()

        return table[hand(seat)].filter { it.rank == upcard.rank }.sumOf { if (it.suit == upcard.suit) odds.suited else odds.rank }
    }

    /** Each gets a card, and the dealer last, then each another. */
    private fun TwentyOneState.dealtOnceAllHaveBet(): TwentyOneState {
        val round = brought.keys.sortedBy { it.index }.map { hand(it) }

        return if (toBet.isEmpty() && toMatch.isEmpty() && round.isNotEmpty()) copy(stage = Stage.DEALING, toDeal = round + upcards + round + hole, toPlay = round) else this
    }

    private fun TwentyOneState.dealt(): TwentyOneState {
        val shown = table[upcards].single()
        val asked = if (house.insures && shown.rank == Rank.ACE) brought.keys.filter { insuranceFor(it) in 1..stakes.chips.getValue(it) } else emptyList()

        return copy(stage = if (shown.rank == Rank.ACE || shown.count == 10) Stage.CHECKING else Stage.PLAYING, toInsure = asked.toSet())
    }

    private fun TwentyOneState.insuranceFor(seat: Seat) = stakes.on(seat, hand(seat)) / 2

    private fun TwentyOneState.insuring(seat: Seat) = copy(stakes = stakes.put(seat, insurance(seat), insuranceFor(seat)))

    private fun TwentyOneState.answered(seat: Seat) = copy(toInsure = toInsure - seat)

    private val TwentyOneState.isInsured get() = brought.keys.any { stakes.on(it, insurance(it)) > 0 }

    /** The dealer has looked at the hidden card. A blackjack is turned over, and leaves nobody anything to play for. */
    private fun TwentyOneState.checked(): TwentyOneState = copy(stage = Stage.PLAYING).run {
        when {
            table.dealer.isBlackjack -> copy(table = table.turned(hole, Faces.UP), toPlay = emptyList())
            isInsured -> insuranceSettled(times = 0).copy(said = Notice("No blackjack, so insurance loses"))
            else -> copy(said = Notice("The dealer has no blackjack"))
        }
    }

    /** The dealer has none by now, so nothing can tie them. */
    private fun TwentyOneState.blackjacksPaid(): TwentyOneState {
        val paid = toPlay.filterTo(mutableSetOf()) { isBlackjack(it) }

        return settled(paid).copy(toPlay = toPlay - paid, said = Notice("Blackjack pays ${blackjackPays[house.blackjackPays]}", sound = Sound.CHEER))
    }

    private fun TwentyOneState.plays(hand: PileId): List<Choice<TwentyOneState>> {
        val seat = hand.owner
        val cards = table[hand]
        val bet = stakes.on(seat, hand)
        val untouched = cards.size == 2
        val affordsAnother = stakes.chips.getValue(seat) >= bet
        if (isDoubled) return listOf(rescue.then { givingUp(hand) }, stand.then { finished() })

        val doubles = (untouched || house.doublesLate) && cards.total in house.doubles
        val splits = house.splits && cards.first().count == cards.last().count && handsOf(seat).size < MOST_HANDS && brought.keys.sumOf { handsOf(it).size } < HANDS_A_DECK * house.decks

        // Those that come and go are first: a table lines up its buttons from the right, where hit and stand then stay put
        return listOfNotNull(
            surrender.then { givingUp(hand) }.takeIf { house.takesSurrender && untouched && !isSplit(seat) },
            split.then { splitting(hand, bet) }.takeIf { untouched && affordsAnother && splits },
            double.then { copy(stakes = stakes.put(seat, hand, bet), isDoubled = true).drawing(hand) }.takeIf { affordsAnother && doubles },
            stand.then { finished() },
            hit.then { drawing(hand) },
        )
    }

    private fun TwentyOneState.givingUp(hand: PileId) = copy(surrendered = surrendered + hand).settled(setOf(hand)).finished()

    /** A seat plays its hands from left to right. */
    private fun TwentyOneState.splitting(hand: PileId, bet: Int): TwentyOneState {
        val apart = hands(hand.owner).first { table[it].isEmpty() }

        return copy(table = table.moveTop(hand, 1, apart), stakes = stakes.put(hand.owner, apart, bet), toPlay = (toPlay + apart).sortedBy { it.owner.index }, undecided = undecided + apart)
    }

    private fun TwentyOneState.mayHit(hand: PileId): Boolean {
        val isSplitAce = isSplit(hand.owner) && table[hand].first().rank == Rank.ACE && !house.splitAcesPlay

        return table[hand].total < BEST && !winsOnFive(hand) && !isSplitAce && !isDoubled
    }

    private val TwentyOneState.mayRescue get() = house.isRescued && isDoubled && table[playing].total < BEST

    /** Whether nothing that the dealer has changes what [hand] comes to. */
    private fun TwentyOneState.isOver(hand: PileId) = table[hand].isBust || winsOnFive(hand) || house.isBestSafe && table[hand].total == BEST

    private fun TwentyOneState.finished() = copy(toPlay = toPlay.drop(1), isDoubled = false)

    private fun TwentyOneState.shuffled(): TwentyOneState {
        val random = Random(seed)

        return copy(table = table.shuffle(deck, random), seed = random.nextLong())
    }

    private fun TwentyOneState.drawing(to: PileId) = copy(table = table.moveTop(deck, 1, to))

    /** The discards go back into the deck between hands, once enough of it has been dealt or too little is left, and amid one only if it runs out. */
    private val TwentyOneState.isShuffleDue: Boolean get() {
        val left = table[deck].size

        return table[discard].isNotEmpty() && when (stage) {
            Stage.BETTING -> brought.isEmpty() && (100 * left <= (100 - house.dealt) * table.cards.size || left < CARDS_A_HAND * (toBet.size + 1))
            Stage.OVER -> false
            else -> left == 0
        }
    }

    private fun TwentyOneState.restocked() = copy(table = table.moveAll(discard, deck)).shuffled()

    private fun TwentyOneState.cleared(): TwentyOneState {
        val swept = (table.ids - deck - discard).fold(table) { left, id -> left.moveAll(id, discard) }.turned(hole, Faces.DOWN)

        return TwentyOneState(swept, rules, hand + 1, seed, stakes.allBack())
    }

    /** The dealer turns over the hidden card, then draws a card at a time, and pays only once all of that has been seen. */
    private fun TwentyOneState.dealerPlayed(): TwentyOneState = when {
        !isHoleUp -> copy(table = table.turned(hole, Faces.UP))
        isInsured -> insuranceSettled(times = 3).copy(said = Notice("Insurance pays 2:1"))
        dealerDraws -> drawing(upcards)
        else -> settled(undecided).copy(stage = Stage.OVER)
    }

    /** Against hands that have all been won or lost, no card the dealer draws would change anything. */
    private val TwentyOneState.dealerDraws: Boolean get() = undecided.isNotEmpty() && table.dealer.run { total < DEALER_STANDS || (house.hitsSoft && total == DEALER_STANDS && isSoft) }

    /** A hand that has been split can reach 21, but not be a blackjack. */
    private fun TwentyOneState.isBlackjack(hand: PileId) = table[hand].isBlackjack && !isSplit(hand.owner)

    private fun TwentyOneState.winsOnFive(hand: PileId) = house.winsOnFive && table[hand].run { size >= MANY_CARDS && !isBust }

    /** A bet that wins stays with its hand, and only its winnings are paid. */
    private fun TwentyOneState.settled(hands: Set<PileId>): TwentyOneState {
        val after = stakes.settle { _, bet, chips ->
            val returned = if (bet in hands) returned(bet, chips) else chips

            Settled(mapOf(bet to minOf(returned, chips)), paid = maxOf(returned - chips, 0))
        }

        return copy(stakes = after, undecided = undecided - hands)
    }

    private fun TwentyOneState.insuranceSettled(times: Int) =
        copy(stakes = stakes.settle { seat, bet, chips -> if (bet == insurance(seat)) Settled(emptyMap(), paid = times * chips) else Settled(mapOf(bet to chips)) })

    /** What becomes of a [bet] on [hand]. */
    private fun TwentyOneState.returned(hand: PileId, bet: Int): Int {
        val cards = table[hand]
        val dealer = table.dealer

        return when {
            hand in surrendered -> bet / 2
            cards.isBust -> 0
            isBlackjack(hand) -> if (dealer.isBlackjack && !house.isBestSafe) bet else bet + bet * house.blackjackPays / 100
            house.isBestSafe && cards.total == BEST -> bet + if (isDoubled) bet else bet * pays(cards) / 100
            dealer.isBlackjack -> 0
            winsOnFive(hand) || dealer.isBust || cards.total > dealer.total -> 2 * bet
            cards.total == dealer.total && !house.winsTies -> bet
            else -> 0
        }
    }

    private val Table.dealer get() = this[upcards] + this[hole]

    private fun List<Card>.worthTo(seats: Set<Seat>) = if (isBlackjack) Fact("Blackjack", seats = seats) else Fact(if (isBust) "Bust" else "Total", "$total", seats)

    private fun List<Card>.worth() = if (isBlackjack) "blackjack" else if (isBust) "$total (bust)" else "$total"
}
