package com.sqftware.gamenight.games.casinowar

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
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PrintedBoard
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
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.chips
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.gained
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** What a seat can bet on, each in a circle of its own: that its card is the higher, that the two tie, and as much again as on its card to go to war. */
enum class Bet(internal val label: String) {
    CARD("Bet"),
    TIE("Tie"),
    WAR("War"),
}

data class CasinoWarState(
    val table: Table,
    val rules: Rules,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    val stakes: Stakes<Bet>,
    /** How many hands have been dealt, and whether the last of them is yet to be settled. */
    val hands: Int = 0,
    val isPlaying: Boolean = false,
    /** The seats that tied the dealer and are yet to say what they do about it. */
    val toAnswer: Set<Seat> = emptySet(),
)

/**
 * Casino War: every seat bets that its one card will be higher than the dealer's, and may go to war over a tie. The rules deal for the
 * dealer, which has no seat. The chips are play money, and whoever has the most once all have cashed out wins.
 */
object CasinoWar : CardGame<CasinoWarState> {
    internal val limits = Limits("casinowar")
    internal val decksOption = RuleOption.Pick("casinowar.decks", "Decks", choices = listOf(1, 6, 8), default = 6)
    internal val tieOption = RuleOption.Pick("casinowar.tie", "A bet on a tie pays", choices = listOf(10, 11), default = 10, words = mapOf(10 to "10:1", 11 to "11:1"))
    internal val bonusOption = RuleOption.Switch("casinowar.bonus", "Bonus for a tie in a war", default = true)

    override val name = "Casino War"
    override val players = 1..6
    override val options = limits.options + listOf(decksOption, tieOption, bonusOption)
    override val category = GameCategory.GAMBLING
    override val inPlay = MidGame(50, deal = 3)
    override val hasHands = false
    override val takesTurns = false
    // Each bets on an end of the table of their own, which every seat is shown under the same names
    override val isWatched = false
    // The first to tell of what each seat has in all
    override val wire = 99

    private const val BURNED = 3

    internal val deal = Move.Say("Deal")
    internal val sitOut = Move.Say("Sit out")
    internal val goToWar = Move.Say("Go to war")
    internal val surrender = Move.Say("Surrender")

    internal val deck = PileId("deck")
    internal val discard = PileId("discard")
    internal val dealer = PileId("dealer")

    internal fun cards(seat: Seat) = PileId("hand", seat)

    // Where everything lies on the felt, as tools/casinowar.html draws it
    private val deckCell = bare(6, 5, 20, 28)
    private val dealerCell = bare(38, 5, 44, 28)
    private val discardCell = bare(94, 5, 20, 28)
    private val ownCell = bare(38, 68, 44, 28)
    private val circles = mapOf(Bet.CARD to bare(46, 99, 28, 28), Bet.TIE to bare(5, 70, 28, 28), Bet.WAR to bare(87, 70, 28, 28))
    private val rackCell = bare(8, 131, 104, 15)

    internal fun pileOf(bet: Bet) = PileId(bet.name.lowercase())

    private val spots = listOf(Bet.CARD, Bet.TIE).associateBy(::pileOf)

    override fun howToPlay(rules: Rules) = limits.howToPlay(rules, round = "hand") + paragraphs(
        "Bet in your circle, then say Deal. You and the dealer each get a card, from ${if (rules[decksOption] == 1) "one deck" else "${rules[decksOption]} decks"}. The higher one wins as much as you bet. Aces are high, and suits don't matter.",
        "If you tie, you can surrender, which gives you half your bet back but not the odd chip, or go to war, with a second bet as big as your first. The dealer burns $BURNED cards, and you each get one more. With too few chips left to match your bet, you can only surrender.",
        "Beat the dealer's new card or tie it, and your second bet wins as much as it is, while your first only comes back. Get a lower one, and you lose both.",
        "Tie again and you win a bonus as big as your first bet, too.".takeIf { rules[bonusOption] },
        "You can also bet that your first card ties the dealer's. That pays ${rules[tieOption]}:1, whatever you do about the tie.",
        "Bets that win stay where they are, but for the second of a war, for you to take back or leave, and Same bets has you bet just as you did on the last hand.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): CasinoWarState = laidOut(players, pack(rules[decksOption]), rules, seed).shuffled()

    /** A game that is dealt from [cards] as given, bottom card first, for tests that need to know every card. */
    internal fun laidOut(players: Int, cards: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): CasinoWarState {
        val piles = buildMap {
            for (seat in seats(players)) put(cards(seat), Pile(emptyList(), Faces.UP, "Card", PileLayout.ROW))
            put(discard, Pile(emptyList(), Faces.DOWN, "Discard", place = discardCell))
            put(deck, Pile(cards, Faces.DOWN, "Deck", place = deckCell))
            put(dealer, Pile(emptyList(), Faces.UP, "Dealer", PileLayout.SPREAD, dealerCell))
        }

        return CasinoWarState(Table(piles), rules, seed, limits.stakes(players, rules))
    }

    override fun table(state: CasinoWarState) = state.table

    override fun choices(state: CasinoWarState, seat: Seat): List<Choice<CasinoWarState>> = with(state) {
        if (isPlaying) return if (seat in toAnswer) answers(seat) else emptyList()

        // There is no hand to sit out for one who is alone
        val done = deal.takeIf { seat in bettors } ?: sitOut.takeIf { stakes.playing.size > 1 }

        return stakes.round(seat, spots, done) { copy(stakes = it).dealtOnceReady() }
    }

    private fun CasinoWarState.answers(seat: Seat): List<Choice<CasinoWarState>> {
        val answered = copy(toAnswer = toAnswer - seat)
        val bet = stakes.on(seat, Bet.CARD)

        return listOfNotNull(
            surrender.then { answered },
            goToWar.then { answered.copy(stakes = stakes.put(seat, Bet.WAR, bet)) }.takeIf { stakes.chips.getValue(seat) >= bet },
        )
    }

    override fun waitingOn(state: CasinoWarState, able: Set<Seat>) = state.toAnswer.ifEmpty { state.stakes.waitedOn(state.isPlaying, able) }

    /** The dealer's card comes after the others, for all to see what it does to them. */
    override fun onward(state: CasinoWarState): CasinoWarState? = with(state) {
        when {
            !isPlaying || toAnswer.isNotEmpty() -> null
            isShuffleDue -> copy(table = table.moveAll(discard, deck)).shuffled()
            table[cards(bettors.first())].isEmpty() -> dealing(bettors)
            table[dealer].isEmpty() -> dealerDealt().run { copy(toAnswer = bettors.filterTo(mutableSetOf()) { stakes.on(it, Bet.CARD) > 0 && comparison(it) == 0 }) }
            atWar.isEmpty() || table[dealer].size > 1 -> settled()
            table[cards(atWar.first())].size == 1 -> copy(table = table.moveTop(deck, BURNED, discard)).dealing(atWar)
            else -> dealerDealt()
        }
    }

    override fun outcome(state: CasinoWarState): Outcome? = if (state.isOver) state.stakes.scores.outcome() else null

    override fun takings(state: CasinoWarState) = state.stakes.takings(startedWith = limits.stack(state.rules))

    override val stats: Stats<CasinoWarState> = Stats(
        count("Hands won") { seat -> won(seat)?.let { it > 0 } },
        count("Wars fought") { seat -> moveOf(seat) == goToWar },
        count("Wars won") { seat -> if (isSettled && seat in before.atWar) before.comparison(seat, card = 1) >= 0 else null },
        mostScored("Biggest win") { it.stakes.scores },
        most("Biggest loss") { seat -> (-gained(seat) { it.stakes.scores }).takeIf { it > 0 } },
        rounds = Rounds("hand", label = "Bankroll after each hand", points = { it.stakes.scores }) { isSettled },
        totals = listOf(Total("war") { if (isSettled && before.atWar.isNotEmpty()) 1 else 0 }),
    )

    private val Change<CasinoWarState>.isSettled get() = before.isPlaying && !after.isPlaying

    /** What [seat] won, or lost, in the hand that this settles, if it bet on one. */
    private fun Change<CasinoWarState>.won(seat: Seat): Int? = if (isSettled && seat in before.bettors) after.stakes.gained(seat) else null

    /** The cards and bets of [seat] lie on the felt, and those of each other seat by its name. */
    override fun view(state: CasinoWarState, seat: Seat): TableView = with(state) {
        val whole = super.view(state, seat)
        val cards = whole.piles.map { pile ->
            when (val owner = pile.id.seat) {
                null -> pile
                seat -> pile.copy(layout = PileLayout.SPREAD, place = ownCell)
                else -> pile.copy(chips = chips(stakes.on(owner).values.sum()), paid = stakes.paid(owner, circles.keys))
            }
        }
        val bets = circles.map { (bet, cell) -> stakes.spot(seat, pileOf(bet), bet.label, cell, listOf(bet)).copy(theirs = emptyList()) }

        whole.copy(
            piles = cards + bets + stakes.rackAt(rackCell),
            board = PrintedBoard.CASINO_WAR,
            ask = if (!isPlaying && seat in stakes.awaited) "Place your bets" else "",
        )
    }

    override fun facts(state: CasinoWarState, seat: Seat): List<Fact> = with(state) { listOf(Fact("Hand", "${if (isPlaying || isOver) hands else hands + 1}")) + stakes.facts }

    override fun notice(state: CasinoWarState, seat: Seat): Notice? = with(state) {
        outcome(state)?.lastWord(with = "${stakes.chips.getValue(seat).grouped} chips") ?: when {
            isPlaying -> if (isShuffleDue) Notice("The dealer shuffles") else tied(seat)
            hands == 0 -> Notice("Place your bets")
            else -> dealersCard(seat)
        }
    }

    private fun CasinoWarState.tied(seat: Seat): Notice? {
        val tied = toAnswer + atWar

        return if (seat in tied) Notice("It's a tie with the dealer") else tied.firstOrNull()?.let { Notice("ties the dealer", it) }
    }

    /** The one that [seat] was up against, with a cheer for it if it gained by a war or a tie. */
    private fun CasinoWarState.dealersCard(seat: Seat): Notice {
        val card = table[dealer][if (table[cards(seat)].size > 1) 1 else 0]
        val won = stakes.last?.paid?.get(seat).orEmpty().keys

        return Notice("The dealer has ${card.rank.counted(1)}", sound = Sound.CHEER.takeIf { stakes.gained(seat) > 0 && won.any { it != Bet.CARD } })
    }

    private val CasinoWarState.isOver get() = !isPlaying && stakes.playing.isEmpty()

    private val CasinoWarState.bettors get() = stakes.bets.filterValues { it.isNotEmpty() }.keys.toList()

    private val CasinoWarState.atWar get() = bettors.filter { stakes.on(it, Bet.WAR) > 0 }

    /** More than 0 where this [card] of [seat] beats the dealer's, less where it is beaten, and 0 where they tie. */
    private fun CasinoWarState.comparison(seat: Seat, card: Int = 0) = table[cards(seat)][card].rank.compareTo(table[dealer][card].rank)

    /** Until then the cards of the last hand lie there, for all to see how it ended. */
    private fun CasinoWarState.dealtOnceReady(): CasinoWarState = when {
        stakes.awaited.isNotEmpty() || isOver -> this
        bettors.isEmpty() -> copy(stakes = stakes.copy(ready = emptySet()))
        else -> copy(table = (table.ids - deck - discard).fold(table) { left, id -> left.moveAll(id, discard) }, stakes = stakes.closed(), hands = hands + 1, isPlaying = true)
    }

    private fun CasinoWarState.shuffled(): CasinoWarState {
        val random = Random(seed)

        return copy(table = table.shuffle(deck, random), seed = random.nextLong())
    }

    /** Before a hand, with too few cards left for one that everyone goes to war in. */
    private val CasinoWarState.isShuffleDue get() = table[discard].isNotEmpty() && table[cards(bettors.first())].isEmpty() && table[deck].size < BURNED + 2 * (bettors.size + 1)

    private fun CasinoWarState.dealing(seats: List<Seat>) = copy(table = table.dealt(deck, seats.map(::cards), each = 1))

    private fun CasinoWarState.dealerDealt() = copy(table = table.moveTop(deck, 1, dealer))

    /** A bet that wins or comes back stays up, but for the second of a war. One who tied and is not at war has surrendered. */
    private fun CasinoWarState.settled(): CasinoWarState {
        val after = stakes.settle { seat, bet, amount ->
            val first = comparison(seat)
            val second = if (seat in atWar) comparison(seat, card = 1) else null

            fun stays(paid: Int) = Settled(mapOf(bet to amount), paid)
            val lost = Settled<Bet>(emptyMap())

            when {
                bet == Bet.TIE -> if (first == 0) stays(amount * rules[tieOption]) else lost
                first != 0 -> if (first > 0) stays(amount) else lost
                second == null -> Settled(emptyMap(), amount / 2)
                second < 0 -> lost
                bet == Bet.WAR -> Settled(emptyMap(), amount * 2)
                else -> stays(if (second == 0 && rules[bonusOption]) amount else 0)
            }
        }

        return copy(stakes = after, isPlaying = false)
    }
}
