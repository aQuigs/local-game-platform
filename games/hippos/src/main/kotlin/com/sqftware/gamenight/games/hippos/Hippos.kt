package com.sqftware.gamenight.games.hippos

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Marble
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Pond
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.quarter
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private val TICK = 66.milliseconds
private const val SECOND = 15

/** How many ticks there are before Go. */
private const val COUNT = 3 * SECOND

/** How many there are with a head out and nothing eaten before what is left comes into reach. */
private const val HUNGRY = 10 * SECOND

/** How many there are with no chomp before time stops until the next, for a game left open to cost a phone nothing. */
private const val IDLE = 10 * SECOND

private const val MARBLES = 20

private val colors = listOf("Yellow", "Pink", "Green", "Orange")

/** The marbles that still [roll] are by their numbers. [hungry] counts the ticks with a head out since one was eaten, [chomped] is the last with a chomp, and [strikes] counts how often two marbles have been heard to hit each other. */
data class HipposState(val hippos: List<Hippo>, val roll: Map<Int, Marble>, val golden: Boolean, val seed: Long, val ticks: Int = 0, val hungry: Int = 0, val chomped: Int = COUNT, val strikes: Int = 0) {
    fun isGold(marble: Int) = golden && marble == 0

    fun score(seat: Seat) = hippos[seat.index].run { tray + mouth }.let { it.size + it.count(::isGold) }
}

/** Hungry Hungry Hippos: everyone's hippo snaps at the marbles that roll around the pond, all at once, and whoever eats the most wins. */
object Hippos : Game<HipposState> {
    val golden = RuleOption.Switch("hippos.golden", "Golden marble", default = false)

    override val name = "Hungry Hungry Hippos"
    override val wire = 101
    override val players = 2..4
    override val options = listOf(golden)
    override val category = GameCategory.MARBLES
    override val inPlay = MidGame(40, deal = 1)
    override val hasHands = false
    override val takesTurns = false
    override val hasChoices = false

    private val pond = PileId("pond")
    val chomp = Move.Say("Chomp", at = listOf(pond))

    override fun howToPlay(rules: Rules) = paragraphs(
        "Eat the most marbles. Your hippo is the one nearest you.",
        "Once the count is down to Go, tap anywhere on the pond to chomp. Your hippo's head shoots out, slaps down and eats whatever is under it.",
        "Everyone chomps at once, as fast as they like. Each chomp shakes the pond, which keeps the marbles rolling.",
        "The game ends when they are all eaten." + if (rules[golden]) " The golden marble counts for two." else "",
    )

    override fun start(players: Int, rules: Rules, seed: Long): HipposState {
        val random = Random(seed)
        // As many from each corner, clear of the heads
        val marbles = (0 until MARBLES).associateWith { fromRim(quarter = it % 4, degrees = 21 + it / 4 * 12, random) }

        return HipposState(seats(players).map { Hippo(side = it.quarter(players)) }, marbles, rules[golden], seed)
    }

    /** The count, through which nobody can chomp. */
    override fun onward(state: HipposState) = if (state.ticks < COUNT) timeUp(state) else null

    override fun pause(state: HipposState) = TICK

    override fun timer(state: HipposState): Duration? = TICK.takeIf { state.ticks in COUNT until state.chomped + IDLE }

    override fun showsTimer(state: HipposState) = false

    /** Offered even while it does nothing, so that what is offered never changes. */
    override fun choices(state: HipposState, seat: Seat): List<Choice<HipposState>> = listOf(
        chomp.then {
            val hippo = state.hippos[seat.index]

            if (hippo.isOut || state.roll.isEmpty()) state else state.copy(hippos = state.hippos.with(seat, hippo.copy(step = 1)), chomped = state.ticks)
        },
    )

    // Time that only goes by, which a move does as well just after
    override fun isDeadline(state: HipposState) = false

    override fun timeUp(state: HipposState): HipposState {
        val random = Random(state.seed + state.ticks)
        val moved = state.hippos.map { it.next() }
        var strikes = state.strikes
        val rolled = state.roll.rolled(resting = (0..3) - moved.filter { it.isOut }.map { it.side }.toSet()) { strikes++ }
        val hippos = moved.map { hippo -> if (hippo.slaps) hippo.copy(mouth = rolled.filterValues(hippo::bites).keys.toList()) else hippo }
        val left = rolled - hippos.flatMap { it.mouth }.toSet()
        val shaken = hippos.filter { it.slaps }.fold(left) { marbles, hippo -> marbles.mapValues { (_, marble) -> hippo.shaken(marble, random) } }
        val hungry = if (left.size < rolled.size) 0 else if (hippos.any { it.isOut }) state.hungry + 1 else state.hungry
        val reached = if (hungry < HUNGRY) shaken else shaken.mapValues { (_, marble) -> marble.rollingTo(hippos.map { it.bait }.minBy { (it - marble.at).length }) }

        return state.copy(hippos = hippos, roll = reached, ticks = state.ticks + 1, hungry = hungry % HUNGRY, strikes = strikes)
    }

    override fun view(state: HipposState, seat: Seat): TableView {
        val marbles = (state.roll.mapValues { it.value.at } + state.hippos.flatMap { it.eaten }).toSortedMap().map { (marble, at) -> Pond.Marble(at.x.roundToInt(), at.y.roundToInt(), state.isGold(marble)) }
        val heads = state.hippos.mapIndexed { index, hippo -> hippo.side to Pond.Head(Seat(index), hippo.reach, hippo.isUp) }.toMap()
        val left = COUNT - state.ticks

        return TableView(
            listOf(PileView(pond, "${state.roll.size} marble${if (state.roll.size == 1) "" else "s"} left", PileLayout.STACK, listOf(Pond(marbles, List(4) { heads[it] ?: Pond.Head() }, state.strikes, eaten = marbles.size - state.roll.size)), kind = PieceKind.POND)),
            notice = if (left > 0) Notice("${(left + SECOND - 1) / SECOND}") else Notice("Go!").takeIf { left > -SECOND },
            facts = state.hippos.mapIndexed { index, hippo -> Fact(colors[hippo.side], "${state.score(Seat(index))}", setOf(Seat(index))) },
            holdsTaps = false,
            ask = "Tap to chomp",
        )
    }

    override fun outcome(state: HipposState): Outcome? =
        if (state.roll.isNotEmpty() || state.hippos.any { it.isOut }) null else placedByHighest(state.hippos.size, score = state::score)

    override val stats: Stats<HipposState> = Stats(
        count("Chomps") { seat -> starts { it.hippos[seat.index].isOut } },
        count("Empty chomps") { seat -> bitten(seat) == 0 },
        most("Most in one chomp") { seat -> bitten(seat) },
    )

    /** How many marbles the hippo of [seat] has in its mouth as it slaps down, if it does. */
    private fun Change<HipposState>.bitten(seat: Seat): Int? = if (starts { it.hippos[seat.index].slaps }) after.hippos[seat.index].mouth.size else null
}
