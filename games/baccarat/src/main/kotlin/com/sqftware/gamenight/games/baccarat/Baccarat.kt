package com.sqftware.gamenight.games.baccarat

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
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
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.added
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.gained
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** What a seat can bet on, what that [pays] to one and where it is on the felt, as tools/baccarat.html draws it. Every hand comes to one of the first three. */
enum class Bet(internal val label: String, internal val pays: Int, internal val cell: PilePlace.Cell) {
    PLAYER("Player", 1, bare(2, 109, 116, 18)),
    BANKER("Banker", 1, bare(2, 91, 116, 18)),
    TIE("Tie", 8, bare(48, 72, 24, 18)),
    PLAYER_PAIR("Player pair", 11, added(25, 72, 23, 18)),
    BANKER_PAIR("Banker pair", 11, added(72, 72, 23, 18)),
    PANDA("Panda 8", 25, added(2, 72, 23, 18)),
    DRAGON("Dragon 7", 40, added(95, 72, 23, 18)),
}

data class BaccaratState(
    val table: Table,
    val rules: Rules,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    val stakes: Stakes<Bet>,
    /** How many hands have been dealt, and whether the last of them is yet to be settled. */
    val hands: Int = 0,
    val isPlaying: Boolean = false,
    /** What each hand since the last shuffle came to. */
    val results: List<Bet> = emptyList(),
    /** The commission that each seat owes but for whole chips, which are taken from what it wins, in hundredths of a chip. */
    val owed: Map<Seat, Int> = emptyMap(),
)

/**
 * Baccarat, as casinos in the United States play it: every seat bets on which of the same two hands comes closer to 9. The rules deal both
 * and say which draws a third card. The chips are play money, and whoever has the most once all have cashed out wins.
 */
object Baccarat : CardGame<BaccaratState> {
    internal val limits = Limits("baccarat")
    internal val decksOption = RuleOption.Pick("baccarat.decks", "Decks", choices = listOf(6, 8), default = 8)
    internal val commissionOption = RuleOption.Pick("baccarat.commission", "Commission on Banker wins", choices = listOf(0, 5), default = 0, words = mapOf(0 to "None", 5 to "5%"))
    val pairsOption = RuleOption.Switch("baccarat.pairs", "Player and Banker pair bets", default = true)
    internal val threesOption = RuleOption.Switch("baccarat.threes", "Dragon 7 and Panda 8 bets", default = true)

    override val name = "Baccarat"
    override val players = 1..8
    override val options = limits.options + listOf(decksOption, commissionOption, pairsOption, threesOption)
    override val category = GameCategory.GAMBLING
    override val inPlay = MidGame(25, deal = 1)
    override val hasHands = false
    override val takesTurns = false
    // The first to tell of what each seat has in all
    override val wire = 99

    /** With fewer cards left than this, the shoe is shuffled. */
    private const val CUT = 16

    private const val BEADS_ABREAST = 12
    private const val MOST_BEADS = 3 * BEADS_ABREAST

    internal val deal = Move.Say("Deal")
    internal val sitOut = Move.Say("Sit out")

    internal val deck = PileId("deck")
    internal val discard = PileId("discard")
    internal val player = PileId("player's cards")
    internal val banker = PileId("banker's cards")
    private val board = PileId("board")

    private val beads = mapOf(Bet.PLAYER to Orb(Dye.BLUE), Bet.BANKER to Orb(Dye.RED), Bet.TIE to Orb(Dye.GREEN))
    private val boardCell = bare(27, 13, 66, 17)
    private val rackCell = bare(8, 131, 104, 15)

    internal fun pileOf(bet: Bet) = PileId(bet.name.lowercase())

    private fun spots(rules: Rules): Map<PileId, Bet> = Bet.entries.filter {
        when (it) {
            Bet.PLAYER_PAIR, Bet.BANKER_PAIR -> rules[pairsOption]
            Bet.PANDA, Bet.DRAGON -> rules[threesOption]
            else -> true
        }
    }.associateBy(::pileOf)

    override fun howToPlay(rules: Rules) = limits.howToPlay(rules, round = "hand") + paragraphs(
        "However many play, there are two hands: the Player's and the Banker's. Bet on the one that will come closer to 9, or on a tie, then say Deal. The dealer does the rest.",
        "An ace counts 1, and a 10, jack, queen or king nothing. Only the last digit of a total counts, so a 7 and an 8 make 5.",
        "Each hand gets two cards. If either has 8 or 9, both stand. If not, the Player draws a third card with 5 or less.",
        "If the Player stood, the Banker draws with 5 or less, too. If it drew, the Banker draws with 2 or less, with 3 unless the Player's third card was an 8, with 4 if it was a 2 to 7, with 5 if it was a 4 to 7, and with 6 if it was a 6 or 7.",
        "On a tie, bets on the Player and the Banker neither win nor lose. " +
            if (rules[commissionOption] == 0) "Nor do bets on the Banker when it wins with a 7 of three cards." else "The house keeps ${rules[commissionOption]}% of what a bet on the Banker wins. It adds that up, and takes it from a win once it comes to a whole chip.",
        "You can also bet on a pair: that the first two cards of the Player, or of the Banker, will be of one rank, such as two kings.".takeIf { rules[pairsOption] },
        "Dragon 7 is a bet that the Banker will win with a 7 of three cards, and Panda 8 that the Player will win with an 8 of three.".takeIf { rules[threesOption] },
        "There are ${rules[decksOption]} decks in the shoe. The beads at the top show who won the last hands: blue for the Player, red for the Banker and green for a tie. They are cleared when the dealer shuffles.",
        "Bets that win stay where they are, for you to take back or leave, and Same bets has you bet just as you did on the last hand.",
    )

    override fun worths(rules: Rules): List<Worth> = spots(rules).values.map { bet ->
        val less = if (bet == Bet.BANKER && rules[commissionOption] > 0) ", less ${rules[commissionOption]}%" else ""

        Worth(bet.label, "${bet.pays}:1$less", PieceKind.CASINO_CHIP, pieces = emptyList())
    }

    override fun start(players: Int, rules: Rules, seed: Long): BaccaratState = laidOut(players, pack(rules[decksOption]), rules, seed).shuffled()

    /** A game that is dealt from [cards] as given, bottom card first, for tests that need to know every card. */
    internal fun laidOut(players: Int, cards: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): BaccaratState {
        val piles = mapOf(
            deck to Pile(cards, Faces.DOWN, "Shoe", place = bare(4, 4, 18, 26)),
            discard to Pile(emptyList(), Faces.DOWN, "Discard", place = bare(98, 4, 18, 26)),
            player to Pile(emptyList(), Faces.UP, "Player's cards", PileLayout.SPREAD, bare(3, 42, 56, 26)),
            banker to Pile(emptyList(), Faces.UP, "Banker's cards", PileLayout.SPREAD, bare(61, 42, 56, 26)),
        )

        return BaccaratState(Table(piles), rules, seed, limits.stakes(players, rules))
    }

    override fun table(state: BaccaratState) = state.table

    override fun choices(state: BaccaratState, seat: Seat): List<Choice<BaccaratState>> = with(state) {
        if (isPlaying) return emptyList()

        // There is no hand to sit out for one who is alone
        val done = deal.takeIf { stakes.on(seat).isNotEmpty() } ?: sitOut.takeIf { stakes.playing.size > 1 }

        return stakes.round(seat, spots(rules), done) { copy(stakes = it).dealtOnceReady() }
    }

    override fun waitingOn(state: BaccaratState, able: Set<Seat>) = state.stakes.waitedOn(state.isPlaying, able)

    override fun onward(state: BaccaratState): BaccaratState? = with(state) {
        if (!isPlaying) return null
        if (isShuffleDue) return copy(table = table.moveAll(discard, deck), results = emptyList()).shuffled()

        return toDraw?.let { copy(table = table.moveTop(deck, 1, it)) } ?: settled()
    }

    /** Longer for a third card, which is what everyone waits for, and to see that the dealer shuffles. */
    override fun pause(state: BaccaratState) = if (state.isDealt || state.isShuffleDue) 1200.milliseconds else 400.milliseconds

    override fun outcome(state: BaccaratState): Outcome? = if (state.isOver) state.stakes.scores.outcome() else null

    override fun takings(state: BaccaratState) = state.stakes.takings(startedWith = limits.stack(state.rules))

    override val stats: Stats<BaccaratState> = Stats(
        count("Hands won") { seat -> isSettled && after.stakes.gained(seat) > 0 },
        mostScored("Biggest win") { it.stakes.scores },
        most("Biggest loss") { seat -> (-gained(seat) { it.stakes.scores }).takeIf { it > 0 } },
        rounds = Rounds("hand", label = "Bankroll after each hand", points = { it.stakes.scores }) { isSettled },
        totals = listOf(Total("Player win") { comesTo(Bet.PLAYER) }, Total("Banker win") { comesTo(Bet.BANKER) }, Total("tie") { comesTo(Bet.TIE) }),
    )

    private val Change<BaccaratState>.isSettled get() = before.isPlaying && !after.isPlaying

    private fun Change<BaccaratState>.comesTo(result: Bet) = if (isSettled && after.results.last() == result) 1 else 0

    override fun view(state: BaccaratState, seat: Seat): TableView = with(state) {
        val whole = super.view(state, seat)
        val winner = mapOf(Bet.PLAYER to player, Bet.BANKER to banker)[results.lastOrNull()].takeIf { !isPlaying }
        val cards = whole.piles.map { pile -> if (pile.id == winner) pile.copy(glow = mapOf(0 to Glow.WON)) else pile }
        val bets = spots(rules).map { (pile, bet) -> stakes.spot(seat, pile, bet.label, bet.cell, listOf(bet)) }

        whole.copy(
            piles = cards + resultsShown() + bets + stakes.rackAt(rackCell),
            board = PrintedBoard.BACCARAT,
            ask = if (!isPlaying && seat in stakes.awaited) "Place your bets" else "",
        )
    }

    /** As many of the last results as there is room for, less a row at a time, so that the beads stay where they are. */
    private fun BaccaratState.resultsShown(): PileView {
        val rowsPast = ((results.size - MOST_BEADS).coerceAtLeast(0) + BEADS_ABREAST - 1) / BEADS_ABREAST
        val shown = results.drop(rowsPast * BEADS_ABREAST)

        return PileView(board, "Results", PileLayout.SPREAD, shown.map(beads::getValue), boardCell, gaps = (shown.size until MOST_BEADS).toSet(), kind = PieceKind.CHIP)
    }

    override fun facts(state: BaccaratState, seat: Seat): List<Fact> = with(state) {
        val points = listOf("Player" to player, "Banker" to banker).filter { (_, hand) -> table[hand].isNotEmpty() }.map { (name, hand) -> Fact(name, "${table[hand].points}") }

        listOf(Fact("Hand", "${hands.coerceAtLeast(1)}")) + points + stakes.facts
    }

    override fun notice(state: BaccaratState, seat: Seat): Notice? = with(state) {
        outcome(state)?.lastWord(with = "${stakes.chips.getValue(seat).grouped} chips") ?: when {
            isPlaying -> Notice(told())
            hands == 0 -> Notice("Place your bets")
            else -> Notice(result(), sound = Sound.CHEER.takeIf { stakes.gained(seat) > 0 && hasWonLongShot(seat) })
        }
    }

    /** What the dealer says while the cards are dealt. */
    private fun BaccaratState.told(): String = when {
        isShuffleDue -> "The dealer shuffles"
        !isDealt -> "No more bets"
        toDraw == player -> "The Player draws"
        toDraw == banker -> "The Banker draws"
        else -> "Player ${table[player].points}, Banker ${table[banker].points}"
    }

    private fun BaccaratState.result(): String {
        val (players, bankers) = table[player].points to table[banker].points

        return when {
            Bet.DRAGON in won -> "The Banker wins with a Dragon 7"
            Bet.PANDA in won -> "The Player wins with a Panda 8"
            Bet.BANKER in won -> "The Banker wins, $bankers to $players"
            Bet.PLAYER in won -> "The Player wins, $players to $bankers"
            else -> "A tie at $players"
        }
    }

    private fun BaccaratState.hasWonLongShot(seat: Seat) = stakes.last?.paid?.get(seat).orEmpty().keys.any { it != Bet.PLAYER && it != Bet.BANKER }

    private val BaccaratState.isOver get() = !isPlaying && stakes.playing.isEmpty()

    /** Only before a hand. */
    private val BaccaratState.isShuffleDue get() = table[discard].isNotEmpty() && table[player].isEmpty() && table[deck].size < CUT

    /** Whether both hands have their first two cards. */
    private val BaccaratState.isDealt get() = table[banker].size >= 2

    /** The hand that gets the next card, if either does. */
    private val BaccaratState.toDraw: PileId? get() {
        val (players, bankers) = table[player] to table[banker]

        return when {
            !isDealt -> if (players.size == bankers.size) player else banker
            bankers.size > 2 || players.isNatural || bankers.isNatural -> null
            players.size == 2 && players.points <= 5 -> player
            bankers.points <= mostToDrawWith(players.getOrNull(2)) -> banker
            else -> null
        }
    }

    /** The most points that the Banker draws with, after the Player's [third] card if it drew one. */
    private fun mostToDrawWith(third: Card?): Int = when (third?.points) {
        null, 4, 5 -> 5
        6, 7 -> 6
        2, 3 -> 4
        8 -> 2
        else -> 3
    }

    /** Until then the cards of the last hand lie there, for all to see how it ended. */
    private fun BaccaratState.dealtOnceReady(): BaccaratState = when {
        stakes.awaited.isNotEmpty() || isOver -> this
        stakes.bets.values.all { it.isEmpty() } -> copy(stakes = stakes.copy(ready = emptySet()))
        else -> copy(table = table.moveAll(player, discard).moveAll(banker, discard), stakes = stakes.closed(), hands = hands + 1, isPlaying = true)
    }

    private fun BaccaratState.shuffled(): BaccaratState {
        val random = Random(seed)

        return copy(table = table.shuffle(deck, random), seed = random.nextLong())
    }

    /** The bets that the cards on the table win, of which the first is what the hand comes to. */
    private val BaccaratState.won: Set<Bet> get() {
        val (players, bankers) = table[player] to table[banker]
        val result = if (players.points == bankers.points) Bet.TIE else if (players.points > bankers.points) Bet.PLAYER else Bet.BANKER

        return setOfNotNull(
            result,
            Bet.PLAYER_PAIR.takeIf { players.startsWithPair },
            Bet.BANKER_PAIR.takeIf { bankers.startsWithPair },
            Bet.PANDA.takeIf { result == Bet.PLAYER && players.size == 3 && players.points == 8 },
            Bet.DRAGON.takeIf { result == Bet.BANKER && bankers.size == 3 && bankers.points == 7 },
        )
    }

    /** A bet that wins or comes back stays up. A house with no commission has its edge from paying nothing on the Banker for a dragon. */
    private fun BaccaratState.settled(): BaccaratState {
        val commission = rules[commissionOption]
        val owing = stakes.bets.mapValues { (seat, up) -> (owed[seat] ?: 0) + if (Bet.BANKER in won) (up[Bet.BANKER] ?: 0) * commission else 0 }

        val after = stakes.settle { seat, bet, amount ->
            fun pays(chips: Int) = Settled(mapOf(bet to amount), chips)

            when {
                bet !in won -> if (Bet.TIE in won && (bet == Bet.PLAYER || bet == Bet.BANKER)) pays(0) else Settled(emptyMap())
                bet != Bet.BANKER -> pays(amount * bet.pays)
                commission == 0 && Bet.DRAGON in won -> pays(0)
                else -> pays(amount - owing.getValue(seat) / 100)
            }
        }

        return copy(stakes = after, isPlaying = false, results = results + won.first(), owed = owing.mapValues { it.value % 100 })
    }

    private val Card.points get() = rank.aceLow.let { if (it < 10) it else 0 }

    private val List<Card>.points get() = sumOf { it.points } % 10

    private val List<Card>.isNatural get() = size == 2 && points >= 8

    private val List<Card>.startsWithPair get() = this[0].rank == this[1].rank
}
