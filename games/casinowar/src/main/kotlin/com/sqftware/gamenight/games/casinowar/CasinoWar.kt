package com.sqftware.gamenight.games.casinowar

import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.HouseGame
import com.sqftware.gamenight.cards.HouseState
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.RuleOption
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
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** What a seat can bet on, each in a circle of its own: that its card is the higher, that the two tie, and as much again as on its card to go to war. */
enum class Bet(internal val label: String) {
    CARD("Bet"),
    TIE("Tie"),
    WAR("War"),
}

@Serializable
data class CasinoWarState(
    override val table: Table,
    override val rules: Rules,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    override val stakes: Stakes<Bet>,
    override val hands: Int = 0,
    override val isPlaying: Boolean = false,
    /** The seats that tied the dealer and are yet to say what they do about it. */
    val toAnswer: Set<Seat> = emptySet(),
) : HouseState<Bet>

/**
 * Casino War: every seat bets that its one card will be higher than the dealer's, and may go to war over a tie. The rules deal for the
 * dealer, which has no seat.
 */
object CasinoWar : HouseGame<Bet, CasinoWarState>() {
    override val limits = Limits("casinowar")
    override val felt = PrintedBoard.CASINO_WAR
    internal val decksOption = RuleOption.Pick("casinowar.decks", "Decks", choices = listOf(1, 6, 8), default = 6)
    internal val tieOption = RuleOption.Pick("casinowar.tie", "A bet on a tie pays", choices = listOf(10, 11), default = 10, words = mapOf(10 to "10:1", 11 to "11:1"))
    internal val bonusOption = RuleOption.Switch("casinowar.bonus", "Bonus for a tie in a war", default = true)

    override val name = "Casino War"
    override val overview = "The simplest game in the casino: your card against the dealer's, and the higher one wins. On a tie, you can go to war."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = CasinoWarState.serializer()
    override val players = 1..MOST_SEATED
    override val usualMost = 7
    override val options = limits.options + listOf(decksOption, tieOption, bonusOption)
    override val inPlay get() = recorded
    override val glimpse = MidGame(18, deal = 2, seats = 1)
    // The first to tell of what each seat has in all
    override val wire = 99

    internal const val BURNED = 3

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

    internal fun pileOf(bet: Bet) = PileId(bet.name.lowercase())

    private val spots = listOf(Bet.CARD, Bet.TIE).associateBy(::pileOf)
    private val betPiles = Bet.entries.map(::pileOf)

    override fun howToPlay(rules: Rules) = lessons(rules)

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

    override fun spots(rules: Rules, seat: Seat) = spots

    override fun CasinoWarState.having(stakes: Stakes<Bet>) = copy(stakes = stakes)

    override fun CasinoWarState.dealing() = copy(table = (table.ids - deck - discard).fold(table) { left, id -> left.moveAll(id, discard) }, hands = hands + 1, isPlaying = true)

    override fun choices(state: CasinoWarState, seat: Seat): List<Choice<CasinoWarState>> = if (seat in state.toAnswer) state.answers(seat) else super.choices(state, seat)

    private fun CasinoWarState.answers(seat: Seat): List<Choice<CasinoWarState>> {
        val answered = copy(toAnswer = toAnswer - seat)
        val bet = stakes.on(seat, Bet.CARD)

        return listOfNotNull(
            surrender.then { answered.burnedOnceAllHaveAnswered() },
            goToWar.then { answered.copy(stakes = stakes.put(seat, Bet.WAR, bet)).burnedOnceAllHaveAnswered() }.takeIf { stakes.chips.getValue(seat) >= bet },
        )
    }

    /** With the cards put aside that come before a war's. */
    private fun CasinoWarState.burnedOnceAllHaveAnswered() = if (toAnswer.isEmpty() && atWar.isNotEmpty()) copy(table = table.moveTop(deck, BURNED, discard)) else this

    override fun waitingOn(state: CasinoWarState, able: Set<Seat>) = state.toAnswer.ifEmpty { super.waitingOn(state, able) }

    override fun onward(state: CasinoWarState): CasinoWarState? = with(state) {
        if (!isPlaying || toAnswer.isNotEmpty()) return null
        if (isShuffleDue) return copy(table = table.moveAll(discard, deck)).shuffled()

        val next = nextToDeal ?: return settled()
        val dealt = copy(table = table.moveTop(deck, 1, next))

        if (next == dealer && atWar.isEmpty()) dealt.copy(toAnswer = bettors.filterTo(mutableSetOf()) { stakes.on(it, Bet.CARD) > 0 && dealt.comparison(it) == 0 }) else dealt
    }

    /** Longer for the dealer's card, which is what everyone waits for, and to see that the dealer shuffles. */
    override fun pause(state: CasinoWarState) = if (state.nextToDeal?.seat != null && !state.isShuffleDue) 400.milliseconds else 1.seconds

    override val stats: Stats<CasinoWarState> = houseStats(
        count("Wars fought") { seat -> moveOf(seat) == goToWar },
        count("Wars won") { seat -> if (isSettled && seat in before.atWar) before.comparison(seat, card = 1) >= 0 else null },
        totals = listOf(Total("war") { if (isSettled && before.atWar.isNotEmpty()) 1 else 0 }),
    )

    /** The cards and bets of [seat] lie on the felt, and those of each other seat by its name. */
    override fun view(state: CasinoWarState, seat: Seat): TableView = with(state) {
        val whole = super.view(state, seat)
        val bets = circles.map { (bet, cell) -> stakes.spot(seat, pileOf(bet), bet.label, cell, listOf(bet)).copy(theirs = emptyList()) }

        whole.copy(piles = laidFor(seat, whole.piles, at = ownCell) + bets)
    }

    /** Each bets on an end of the table of their own, under names that all share, and is seen to by their cards. */
    override fun watched(state: CasinoWarState, alike: TableView) = alike.copy(piles = state.laidFor(seat = null, alike.piles.filter { it.id !in betPiles }, at = ownCell))

    override fun notice(state: CasinoWarState, seat: Seat): Notice? = with(state) {
        lastWord(seat) ?: when {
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

        return Notice("The dealer has ${card.rank.counted(1)}", sound = Sound.CHEER.takeIf { stakes.hasGainedBy(seat) { it != Bet.CARD } })
    }

    /** The dealer's card comes after the others, for all to see what it does to them. */
    private val CasinoWarState.nextToDeal get() = table.nextToDeal(atWar.ifEmpty { bettors }.map(::cards) + dealer, upTo = if (atWar.isEmpty()) 1 else 2)

    private val CasinoWarState.atWar get() = bettors.filter { stakes.on(it, Bet.WAR) > 0 }

    /** More than 0 where this [card] of [seat] beats the dealer's, less where it is beaten, and 0 where they tie. */
    private fun CasinoWarState.comparison(seat: Seat, card: Int = 0) = table[cards(seat)][card].rank.compareTo(table[dealer][card].rank)

    private fun CasinoWarState.shuffled() = table.shuffled(deck, seed).let { (table, seed) -> copy(table = table, seed = seed) }

    /** Before a hand, with too few cards left for one that everyone goes to war in. */
    private val CasinoWarState.isShuffleDue get() = table[discard].isNotEmpty() && table[cards(bettors.first())].isEmpty() && table[deck].size < BURNED + 2 * (bettors.size + 1)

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
