package com.sqftware.gamenight.games.hippos

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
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
import com.sqftware.gamenight.table.TableView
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

private const val MARBLES = 20

private val colors = listOf("Yellow", "Pink", "Green", "Orange")

/** The marbles that still [roll] are by their numbers. [hungry] counts the ticks with a head out since one was eaten. */
data class HipposState(val hippos: List<Hippo>, val roll: Map<Int, Marble>, val golden: Boolean, val seed: Long, val ticks: Int = 0, val hungry: Int = 0) {
    fun isGold(marble: Int) = golden && marble == 0

    fun score(seat: Seat) = hippos[seat.index].run { tray + mouth }.let { it.size + it.count(::isGold) }
}

/** Hungry Hungry Hippos: everyone's hippo snaps at the marbles that roll around the pond, all at once, and whoever eats the most wins. */
object Hippos : Game<HipposState> {
    val golden = RuleOption.Switch("hippos.golden", "Golden marble", default = false)

    override val name = "Hungry Hungry Hippos"
    override val players = 2..4
    override val options = listOf(golden)
    override val medium = PieceKind.CHECKER
    override val hasHands = false
    override val takesTurns = false
    override val hasChoices = false

    private val pond = PileId("pond")
    val chomp = Move.Say("Chomp", at = listOf(pond))

    override fun howToPlay(rules: Rules) = listOf(
        "Eat the most marbles. Your hippo is the one nearest you.",
        "Once the count is down to Go, tap anywhere on the pond to chomp. Your hippo's head shoots out, slaps down and eats whatever is under it.",
        "Everyone chomps at once, as fast as they like. Each chomp shakes the pond, which keeps the marbles rolling.",
        "The game ends when they are all eaten." + if (rules[golden]) " The golden marble counts for two." else "",
    )

    override fun start(players: Int, rules: Rules, seed: Long): HipposState {
        val random = Random(seed)
        // As many from each corner, clear of the heads
        val marbles = (0 until MARBLES).associateWith { Marble.fromRim(quarter = it % 4, degrees = 21 + it / 4 * 12, random) }

        return HipposState(seats(players).map { Hippo(side = if (players == 2) it.index * 2 else it.index) }, marbles, rules[golden], seed)
    }

    /** The count, through which nobody can chomp. */
    override fun onward(state: HipposState) = if (state.ticks < COUNT) timeUp(state) else null

    override fun pause(state: HipposState) = TICK

    override fun timer(state: HipposState): Duration? = TICK.takeIf { state.ticks >= COUNT }

    override fun showsTimer(state: HipposState) = false

    /** Offered even while it does nothing, so that what is offered never changes. */
    override fun choices(state: HipposState, seat: Seat): List<Choice<HipposState>> = listOf(
        chomp.then {
            val hippo = state.hippos[seat.index]

            if (hippo.isOut || state.roll.isEmpty()) state else state.copy(hippos = state.hippos.with(seat, hippo.copy(step = 1)))
        },
    )

    override fun timeUp(state: HipposState): HipposState {
        val random = Random(state.seed + state.ticks)
        val moved = state.hippos.map { it.next() }
        val rolled = state.roll.rolled(resting = (0..3) - moved.filter { it.isOut }.map { it.side }.toSet())
        val hippos = moved.map { hippo -> if (hippo.slaps) hippo.copy(mouth = rolled.filterValues(hippo::bites).keys.toList()) else hippo }
        val left = rolled - hippos.flatMap { it.mouth }.toSet()
        val shaken = hippos.filter { it.slaps }.fold(left) { marbles, hippo -> marbles.mapValues { (_, marble) -> hippo.shaken(marble, random) } }
        val hungry = if (left.size < rolled.size) 0 else if (hippos.any { it.isOut }) state.hungry + 1 else state.hungry
        val reached = if (hungry < HUNGRY) shaken else shaken.mapValues { (_, marble) -> hippos.minBy { it.far(marble) }.drawn(marble) }

        return state.copy(hippos = hippos, roll = reached, ticks = state.ticks + 1, hungry = hungry % HUNGRY)
    }

    override fun view(state: HipposState, seat: Seat): TableView {
        val eaten = state.hippos.flatMap { hippo -> (hippo.tray.mapIndexed { index, it -> it to hippo.inTray(index) } + hippo.mouth.map { it to hippo.inMouth }) }
        val marbles = (state.roll.mapValues { it.value.at } + eaten).toSortedMap().map { (marble, at) -> Pond.Marble(at.x.roundToInt(), at.y.roundToInt(), state.isGold(marble)) }
        val heads = (0..3).map { side -> state.hippos.indexOfFirst { it.side == side }.let { if (it < 0) Pond.Head() else state.hippos[it].run { Pond.Head(Seat(it), reach, isUp) } } }
        val left = COUNT - state.ticks

        return TableView(
            listOf(PileView(pond, "${state.roll.size} marble${if (state.roll.size == 1) "" else "s"} left", PileLayout.STACK, listOf(Pond(marbles, heads)), kind = PieceKind.POND)),
            notice = if (left > 0) Notice("${(left + SECOND - 1) / SECOND}") else Notice("Go!").takeIf { left > -SECOND },
            facts = state.hippos.mapIndexed { index, hippo -> Fact(colors[hippo.side], "${state.score(Seat(index))}", setOf(Seat(index))) },
            hasChoices = false,
            ask = "Tap the pond!",
        )
    }

    override fun outcome(state: HipposState): Outcome? =
        if (state.roll.isNotEmpty() || state.hippos.any { it.isOut }) null else Outcome(seats(state.hippos.size).groupBy(state::score).toSortedMap(reverseOrder()).values.map { it.toSet() })
}
