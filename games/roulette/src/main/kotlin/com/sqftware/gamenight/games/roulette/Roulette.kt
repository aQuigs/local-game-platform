package com.sqftware.gamenight.games.roulette

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GamblingGame
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.MidGame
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
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stakes
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.gained
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.outcome
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

@Serializable
data class RouletteState(
    /** Feeds each spin and moves on with every use, so a replay spins the same. The ball bounces as what the last spin left has it. */
    val seed: Long,
    val rules: Rules,
    val stakes: Stakes<Bet>,
    /** How often the wheel has been spun, and the number the ball came to rest at. */
    val spins: Int = 0,
    val pocket: Int = 0,
    val isSpinning: Boolean = false,
) {
    /** How the ball bounces, once for every seat shown it. It is not part of the state, whose fingerprint a saved game is resumed by. */
    val strikes by lazy { RouletteWheel.thrown(Random(seed.inv())) }
}

internal val Rules.hasDoubleZero get() = this[Roulette.zerosOption] == 2

/** Roulette: every seat bets on where a ball comes to rest in a wheel. The chips are play money, and whoever has the most once all have cashed out wins. */
object Roulette : GamblingGame<RouletteState> {
    internal val limits = Limits("roulette")
    internal val zerosOption = RuleOption.Pick("roulette.zeros", "Wheel", choices = listOf(2, 1), default = 2, words = mapOf(2 to "0 and 00", 1 to "0 only"))
    internal val halfOption = RuleOption.Switch("roulette.half", "Half back on a zero", default = false)

    override val name = "Roulette"
    override val overview = "Put your chips on a number, a color or a line, and watch the little ball run around the wheel."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = RouletteState.serializer()
    override val players = 1..MOST_SEATED
    override val usualMost = 8
    override val options = limits.options + listOf(zerosOption, halfOption)
    override val category = GameCategory.GAMBLING
    override val inPlay get() = recorded
    override val glimpse = MidGame(1, seats = 1)
    override val hasHands = false
    override val takesTurns = false
    // The first whose ball bounces its own way each spin
    override val wire = 113

    private val layouts = listOf(false, true).associateWith(::Layout)

    /** What a bet pays to one at least, to be cheered for. */
    private const val LONG_SHOT = 5

    internal val spin = Move.Say("Spin")

    override fun howToPlay(rules: Rules) = lessons(rules)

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

    override fun start(players: Int, rules: Rules, seed: Long) = RouletteState(seed, rules, limits.stakes(players, rules))

    override fun choices(state: RouletteState, seat: Seat): List<Choice<RouletteState>> = with(state) { stakes.round(seat, layout.bets, spin) { copy(stakes = it).spunOnceReady() } }

    override fun waitingOn(state: RouletteState, able: Set<Seat>) = state.stakes.waitedOn(state.isSpinning, able)

    /** What a spin comes to, which nobody is to be told before the ball is still. */
    override fun onward(state: RouletteState): RouletteState? = if (state.isSpinning) state.settled() else null

    override fun pause(state: RouletteState) = RouletteWheel.MILLIS.milliseconds

    override fun outcome(state: RouletteState): Outcome? = if (state.isOver) state.stakes.scores.outcome() else null

    override fun leastToPlay(rules: Rules) = rules[limits.smallestBetOption]

    override fun boughtInto(state: RouletteState, has: List<Int>) = state.copy(stakes = state.stakes.within(has))

    override fun takings(state: RouletteState) = state.stakes.takings

    override val stats: Stats<RouletteState> = Stats(
        count("Spins won") { seat -> won(seat)?.let { it > 0 } },
        count("Numbers hit") { seat -> isSettled && before.stakes.on(seat, Bet(after.pocket)) > 0 },
        mostScored("Biggest win") { it.stakes.scores },
        most("Biggest loss") { seat -> (-gained(seat) { it.stakes.scores }).takeIf { it > 0 } },
        rounds = Rounds("spin", label = "Bankroll after each spin", points = { it.stakes.scores }) { isSettled },
        totals = listOf(Total("red") { if (isSettled && isRed(after.pocket)) 1 else 0 }, Total("zero") { if (isSettled && isZero(after.pocket)) 1 else 0 }),
    )

    private val Change<RouletteState>.isSettled get() = before.isSpinning

    /** What [seat] won, or lost, by the spin that this settles, if it bet on it. */
    private fun Change<RouletteState>.won(seat: Seat): Int? = if (isSettled && before.stakes.on(seat).isNotEmpty()) after.stakes.gained(seat) else null

    override fun view(state: RouletteState, seat: Seat): TableView = with(state) {
        val hit = layout.box(pocket).takeIf { spins > 0 && !isSpinning }?.let { PileView(Layout.hit, "${name(pocket)} won", PileLayout.STACK, emptyList(), it, kind = PieceKind.CASINO_CHIP, glow = mapOf(0 to Glow.WON)) }
        val places = layout.spots.map { stakes.spot(seat, it.pile, it.label, it.cell, listOf(it.bet)) }

        TableView(
            listOfNotNull(hit) + places + PileView(Layout.wheel, "Wheel", PileLayout.STACK, listOf(layout.wheelAt(pocket, strikes)), Layout.wheelCell, kind = PieceKind.PROP, rolls = listOf(spins)) + stakes.rackAt(Layout.rackCell),
            outcome(state)?.lastWord(with = "${stakes.chips.getValue(seat).grouped} chips") ?: called(seat),
            facts(),
            board = layout.board,
            ask = if (seat in awaited) "Place your bets" else "",
        )
    }

    /** With a cheer for [seat] if it gained by a bet on few numbers. */
    private fun RouletteState.called(seat: Seat): Notice = called().copy(sound = Sound.CHEER.takeIf { stakes.hasGainedBy(seat) { it.pays >= LONG_SHOT } })

    private fun RouletteState.called(): Notice = when {
        isSpinning -> Notice("No more bets")
        spins == 0 -> Notice("Place your bets")
        isZero(pocket) -> Notice("${name(pocket)}, green")
        else -> Notice("$pocket, ${if (isRed(pocket)) "red" else "black"}")
    }

    private fun RouletteState.facts(): List<Fact> = listOf(Fact("Spin", "${if (isSpinning || isOver) spins else spins + 1}")) + stakes.facts

    private val RouletteState.layout get() = layouts.getValue(rules.hasDoubleZero)

    private val RouletteState.isOver get() = stakes.playing.isEmpty()

    private val RouletteState.awaited: Set<Seat> get() = if (isSpinning) emptySet() else stakes.awaited

    private fun RouletteState.spunOnceReady() = if (awaited.isEmpty() && !isOver) spun() else this

    private fun RouletteState.spun(): RouletteState {
        val random = Random(seed)
        val pockets = NUMBERS + rules[zerosOption]

        return copy(seed = random.nextLong(), spins = spins + 1, pocket = random.nextInt(pockets), isSpinning = true, stakes = stakes.closed())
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

        return copy(stakes = after, isSpinning = false)
    }
}
