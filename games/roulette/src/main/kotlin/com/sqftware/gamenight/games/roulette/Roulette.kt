package com.sqftware.gamenight.games.roulette

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RouletteWheel
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Settled
import com.sqftware.gamenight.table.Stakes
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.betting
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.chips
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.gained
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.rack
import com.sqftware.gamenight.table.rackAt
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.staked
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.thenPlayed
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

data class RouletteState(
    /** Feeds each spin and moves on with every use, so a replay spins the same. */
    val seed: Long,
    val rules: Rules,
    val stakes: Stakes<Bet>,
    /** How often the wheel has been spun, and the number the ball came to rest at. */
    val spins: Int = 0,
    val pocket: Int = 0,
    val isSpinning: Boolean = false,
    /** Those who are done betting. */
    val ready: Set<Seat> = emptySet(),
    /** What each seat had bet on the last spin that it bet on. */
    val last: Map<Seat, Map<Bet, Int>> = emptyMap(),
    /** What each seat won by the last spin, or lost if less than nothing. */
    val won: Map<Seat, Int> = emptyMap(),
)

/** Roulette: every seat bets on where a ball comes to rest in a wheel. The chips are play money, and whoever has the most once all have cashed out wins. */
object Roulette : Game<RouletteState> {
    internal val chipsOption = RuleOption.Pick("roulette.chips", "Chips to start with", choices = listOf(200, 500, 1000), default = 200)
    internal val zerosOption = RuleOption.Pick("roulette.zeros", "Wheel", choices = listOf(2, 1), default = 2, words = mapOf(2 to "0 and 00", 1 to "0 only"))
    internal val halfOption = RuleOption.Switch("roulette.half", "Half back on a zero", default = false)

    override val name = "Roulette"
    override val players = 1..8
    override val options = listOf(chipsOption, zerosOption, halfOption)
    override val category = GameCategory.GAMBLING
    override val hasHands = false
    override val takesTurns = false
    // The first with a wheel that a ball runs around
    override val wire = 91

    private val layouts = listOf(false, true).associateWith(::Layout)

    internal val spin = Move.Say("Spin")
    internal val sameBets = Move.Say("Same bets")

    override fun howToPlay(rules: Rules): List<String> = listOfNotNull(
        "Have the most chips at the end. Everyone starts with ${rules[chipsOption]} and bets against the house, not each other, so you can also play alone.",
        "There is no last spin. Once no bet of yours is on the table, you can cash out with what you have, and buy back in while others still play. The game ends when everyone has cashed out.",
        "Tap a chip, then tap where to bet it. It stays picked, so tap again to bet more. To take a bet back, tap your chip to put it down, then tap the bet.",
        "A chip on a number is on that one alone. On the line between two it is on both, and where four meet it is on all of them. " +
            "At the right end of a row it is on those three, and on the line between two rows there, on all six.",
        "The fewer numbers a bet is on, the more it pays. The boxes on the left and at the bottom are a dozen numbers each, or half of them: red or black, odd or even, low or high.",
        if (rules.hasDoubleZero) "0 and 00 are neither red nor black, odd nor even. Bets in those boxes lose to both." else "0 is neither red nor black, odd nor even. Bets in those boxes lose to it.",
        "But a bet on half of the numbers then loses only half, and the odd chip if there is one.".takeIf { rules[halfOption] },
        "Say Spin when you have bet, or want to sit one out. The wheel spins once everyone has. Bets that win stay where they are, for you to take back or leave, and Same bets has you bet just as you did on the last one.",
    )

    override fun worths(rules: Rules): List<Worth> = listOfNotNull(
        "One number" to 1,
        "Two" to 2,
        "Three" to 3,
        "Four" to 4,
        "0, 00, 1, 2 and 3".takeIf { rules.hasDoubleZero }?.let { it to 5 },
        "Six" to 6,
        "A dozen or a column" to 12,
        "Red, black, odd, even, low or high" to 18,
    ).map { (name, numbers) -> Worth(name, "${Bet((1..numbers).toSet()).pays}:1", PieceKind.CASINO_CHIP, pieces = emptyList()) }

    override fun start(players: Int, rules: Rules, seed: Long) = RouletteState(seed, rules, Stakes(seats(players).associateWith { rules[chipsOption] }))

    override fun choices(state: RouletteState, seat: Seat): List<Choice<RouletteState>> = with(state) {
        if (seat in stakes.left) return listOf(buyIn.then { copy(stakes = stakes.back(seat), ready = ready - seat) })

        val spots = layout.spots.associate { it.pile to it.bet }
        val bets = betting(stakes.chips.getValue(seat), spots.keys.toList())?.thenPlayed { made -> copy(stakes = stakes.put(seat, spots.getValue(made.to), made.staked)) }
        val back = layout.spots.filter { stakes.on(seat, it.bet) > 0 }.map { spot -> Move.Take(spot.pile, rack).then { copy(stakes = stakes.takeBack(seat, spot.bet)) } }
        val again = last[seat]?.takeIf { it != stakes.on(seat) && it.values.sum() <= stakes.worth(seat) }

        listOfNotNull(
            bets,
            cashOut.then { copy(stakes = stakes.leaving(seat)).spunOnceReady() }.takeIf { stakes.mayLeave(seat) },
            again?.let { bets -> sameBets.then { copy(stakes = stakes.replace(seat, bets)) } },
            spin.then { copy(ready = ready + seat).spunOnceReady() }.takeIf { seat in awaited },
        ) + back
    }

    // Still on one who plays alone while the wheel spins, or it would be their turn again after each
    override fun waitingOn(state: RouletteState, able: Set<Seat>) = if (state.isSpinning) state.stakes.playing.takeIf { it.size == 1 }.orEmpty() else state.awaited intersect able

    /** What a spin comes to, which nobody is to be told before the ball is still. */
    override fun onward(state: RouletteState): RouletteState? = if (state.isSpinning) state.settled() else null

    override fun pause(state: RouletteState) = RouletteWheel.MILLIS.milliseconds

    override fun outcome(state: RouletteState): Outcome? = if (state.isOver) state.stakes.worths.outcome() else null

    override fun takings(state: RouletteState) = state.stakes.takings(startedWith = state.rules[chipsOption])

    override val stats: Stats<RouletteState> = Stats(
        count("Spins won") { seat -> won(seat)?.let { it > 0 } },
        count("Numbers hit") { seat -> isSettled && before.stakes.on(seat, Bet(after.pocket)) > 0 },
        mostScored("Biggest win") { it.stakes.worths },
        most("Biggest loss") { seat -> (-gained(seat) { it.stakes.worths }).takeIf { it > 0 } },
        rounds = Rounds("spin", label = "Chips after each spin", points = { it.stakes.worths }) { isSettled },
        totals = listOf(Total("red") { if (isSettled && isRed(after.pocket)) 1 else 0 }, Total("zero") { if (isSettled && isZero(after.pocket)) 1 else 0 }),
    )

    private val Change<RouletteState>.isSettled get() = before.isSpinning

    /** What [seat] won, or lost, by the spin that this settles, if it bet on it. */
    private fun Change<RouletteState>.won(seat: Seat): Int? = if (isSettled && before.stakes.on(seat).isNotEmpty()) after.won.getValue(seat) else null

    override fun view(state: RouletteState, seat: Seat): TableView = with(state) {
        val (own, others) = stakes.on(seat) to stakes.besides(seat)
        val hit = layout.box(pocket).takeIf { spins > 0 && !isSpinning }?.let { PileView(Layout.hit, "${name(pocket)} won", PileLayout.STACK, emptyList(), it, kind = PieceKind.CASINO_CHIP, glow = mapOf(0 to Glow.WON)) }
        val places = layout.spots.map { spot ->
            fun of(bets: Map<Bet, Int>) = chips(bets[spot.bet] ?: 0)

            PileView(spot.pile, spot.label, PileLayout.STACK, emptyList(), spot.cell, chips = of(own), kind = PieceKind.CASINO_CHIP, theirs = of(others))
        }

        TableView(
            listOfNotNull(hit) + places + PileView(Layout.wheel, "Wheel", PileLayout.STACK, listOf(layout.wheelAt(pocket)), Layout.wheelCell, kind = PieceKind.PROP, rolls = listOf(spins)) + rackAt(Layout.rackCell),
            outcome(state)?.lastWord(with = "${stakes.chips.getValue(seat)} chips") ?: called(),
            facts(),
            board = layout.board,
            ask = if (seat in awaited) "Place your bets" else "",
        )
    }

    private fun RouletteState.called(): Notice = when {
        isSpinning -> Notice("No more bets")
        spins == 0 -> Notice("Place your bets")
        isZero(pocket) -> Notice("${name(pocket)}, green")
        else -> Notice("$pocket, ${if (isRed(pocket)) "red" else "black"}")
    }

    private fun RouletteState.facts(): List<Fact> = listOf(Fact("Spin", "${if (isSpinning || isOver) spins else spins + 1}")) + stakes.facts(won)

    private val Rules.hasDoubleZero get() = this[zerosOption] == 2

    private val RouletteState.layout get() = layouts.getValue(rules.hasDoubleZero)

    private val RouletteState.isOver get() = stakes.playing.isEmpty()

    private val RouletteState.awaited: Set<Seat> get() = if (isSpinning) emptySet() else stakes.playing - ready

    private fun RouletteState.spunOnceReady() = if (awaited.isEmpty() && !isOver) spun() else this

    private fun RouletteState.spun(): RouletteState {
        val random = Random(seed)
        val pockets = NUMBERS + rules[zerosOption]

        return copy(seed = random.nextLong(), spins = spins + 1, pocket = random.nextInt(pockets), isSpinning = true, ready = emptySet(), last = last + stakes.bets.filterValues { it.isNotEmpty() }, won = emptyMap())
    }

    /** A bet that wins stays up, and only its winnings are paid. */
    private fun RouletteState.settled(): RouletteState {
        val after = stakes.settle { _, bet, amount ->
            when {
                pocket in bet.numbers -> Settled(mapOf(bet to amount), amount * bet.pays)
                isZero(pocket) && bet.isEven && rules[halfOption] -> Settled(emptyMap(), amount / 2)
                else -> Settled(emptyMap())
            }
        }

        return copy(stakes = after, isSpinning = false, won = after.since(stakes))
    }
}
