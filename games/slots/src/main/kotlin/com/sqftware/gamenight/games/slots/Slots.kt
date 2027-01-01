package com.sqftware.gamenight.games.slots

import com.sqftware.gamenight.games.slots.money.CashMachine
import com.sqftware.gamenight.games.slots.money.GreenMachine
import com.sqftware.gamenight.games.slots.oceanmagic.OceanMagic
import com.sqftware.gamenight.games.slots.oceanmagic.OceanMagicGrand
import com.sqftware.gamenight.games.slots.redhot.TripleRedHot
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GamblingGame
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.Race
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stakes
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.buyInOption
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.serialization.Serializable

/**
 * A player on the way to machine [to], who gets there in so many ticks: long enough for a tap over the slowest line to reach the host while the
 * first is on the way, for all of them to be in the draw, so that a host is no sooner there.
 */
@Serializable
internal data class Walk(val to: Int, val left: Int = 5)

@Serializable
data class SlotsState internal constructor(
    /** Feeds each machine and moves on with every use, so a replay plays the same. */
    val seed: Long,
    val rules: Rules,
    internal val machines: List<Machine>,
    /** The one that each seat plays, by its place, which is kept for whoever has cashed out. */
    val at: Map<Seat, Int>,
    val purse: Stakes<Unit>,
    internal val walks: Map<Seat, Walk> = emptyMap(),
    /** The machines set going since the last tick, for which the next comes too soon to count. */
    val late: Set<Int> = emptySet(),
) {
    /** Those who are not out, as someone is only once what their last credits came to is paid. */
    val playing: List<Seat> by lazy { purse.playing.let { betting -> at.keys.filter { it in betting || !machine(it).isIdle } } }

    val isOver: Boolean get() = playing.isEmpty()

    val isTicking: Boolean get() = walks.isNotEmpty() || machines.any { it.isRunning }

    internal fun machine(seat: Seat): Machine = machines[at.getValue(seat)]

    val free: List<Int> get() = machines.indices - at.values.toSet()
}

/**
 * Slot machines side by side, each with the odds of a real one: everyone plays their own whenever they like, and may leave it for a free one that looks better.
 * The credits are play money, and whoever has the most once all have cashed out wins.
 */
object Slots : GamblingGame<SlotsState> {
    /** How long a tick is, by which machines go on while any runs. */
    private const val TICK = 250

    /** How many machines there are more than players. */
    private const val SPARE = 2

    internal val slots: List<Slot> = listOf(OceanMagic, OceanMagicGrand, CashMachine, GreenMachine, TripleRedHot)

    internal val slotOption = RuleOption.Pick("slots.slot", "Slot machine", slots.indices.toList(), default = 0, words = slots.indices.associateWith { slots[it].name })

    override val name = "Slots"
    override val overview = "Famous slot machines, side by side. Set your bet, pull, and see who leaves with the most."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = SlotsState.serializer()
    override val players = 1..MOST_SEATED
    override val usualMost = 8
    override val options = listOf(slotOption, buyInOption)
    override val category = GameCategory.GAMBLING
    override val inPlay get() = recorded
    override val glimpse = MidGame(1, deal = 46, seats = 1)
    // Each seat's own machine
    override val hasHands = true
    override val takesTurns = false
    override val isReplayed = false
    override val wire = 240

    /** How many ticks it takes for so many [millis] to go by, and how many of those go by in so many [ticks]. */
    internal fun ticks(millis: Int): Int = (millis + TICK - 1) / TICK
    internal fun millis(ticks: Int): Int = ticks * TICK

    internal fun slot(rules: Rules): Slot = slots[rules[slotOption]]

    override fun howToPlay(rules: Rules) = lessons(slot(rules), rules[buyInOption])

    override fun worths(rules: Rules) = slot(rules).worths

    override fun start(players: Int, rules: Rules, seed: Long): SlotsState {
        val random = Random(seed)
        val slot = slot(rules)
        val seats = seats(players)
        val machines = List(players + SPARE) { slot.machine(random) }

        return SlotsState(random.nextLong(), rules, machines, at = seats.associateWith { it.index }, Stakes(seats.associateWith { rules[buyInOption] }, worths = listOf(slot.smallestBet))).seated()
    }

    /** With each seat at the machine it [sits] at, and its credits on that. */
    private fun SlotsState.seated(sits: Map<Seat, Int> = at) = sits.entries.fold(this) { all, (seat, at) ->
        all.copy(machines = all.machines.with(at, all.machines[at].seating(all.credits(seat))), at = all.at + (seat to at))
    }

    override fun leastToPlay(rules: Rules) = slot(rules).smallestBet

    override fun boughtInto(state: SlotsState, has: List<Int>) = state.copy(purse = state.purse.within(has)).seated()

    override fun choices(state: SlotsState, seat: Seat): List<Choice<SlotsState>> {
        val machine = state.machine(seat)

        return when (seat) {
            in state.purse.left -> listOf(buyIn.then { state.copy(purse = state.purse.back(seat)) })
            !in state.playing, in state.walks -> emptyList()
            // Of the bubbles, one is as good as another
            else -> machine.keys(state.credits(seat) + (machine.owed ?: 0)).map { key -> state.press(key, seat).then(prompt = key.takeIf { it == Key.Bubble }) { state.pressed(seat, key) } } +
                if (machine.isIdle) state.leaving(seat) else emptyList()
        }
    }

    internal fun SlotsState.press(key: Key, seat: Seat) = Cabinet.press(slot(rules), key, seat)

    private fun SlotsState.credits(seat: Seat) = purse.chips.getValue(seat)

    private fun SlotsState.leaving(seat: Seat): List<Choice<SlotsState>> =
        free.map { to -> Move.PointAt(Cabinet.machine(to), 0).then { copy(walks = walks + (seat to Walk(to))) } } + cashOut.then { copy(purse = purse.leaving(seat)) }

    private fun SlotsState.pressed(seat: Seat, key: Key): SlotsState {
        val ready = paid(seat)
        val random = Random(ready.seed)
        val index = at.getValue(seat)
        val machine = ready.machines[index].pressed(key, ready.credits(seat), random)

        return ready.copy(
            seed = random.nextLong(),
            machines = ready.machines.with(index, machine),
            purse = if (key == Key.Spin) ready.purse.replace(seat, mapOf(Unit to machine.bet)) else ready.purse,
            late = if (isTicking && machine.isRunning) late + index else late,
        )
    }

    /** Once what the machine of [seat] owes it is paid, in place of what it bet. */
    private fun SlotsState.paid(seat: Seat): SlotsState {
        val owed = machine(seat).owed ?: return this

        return copy(
            machines = machines.with(at.getValue(seat), machine(seat).paid()),
            purse = purse.paying(seat, owed),
        )
    }

    /** Everyone is at a machine of their own, and keeps nobody waiting. */
    override fun waitingOn(state: SlotsState, able: Set<Seat>) = emptySet<Seat>()

    // Each picks bubbles on their own machine alone, as fast as they like, so that nobody races
    override val movesStandAlone = true

    override fun isStudied(state: SlotsState) = false

    override fun isContested(state: SlotsState) = false

    // Always some, since a table without waits on somebody
    override fun timer(state: SlotsState) = if (state.isTicking) TICK.milliseconds else 1.minutes

    override fun showsTimer(state: SlotsState) = false

    // Time that only goes by, which a move does as well just after
    override fun isDeadline(state: SlotsState) = false

    override fun timeUp(state: SlotsState): SlotsState {
        if (!state.isTicking) return state

        val random = Random(state.seed)
        val machines = state.machines.mapIndexed { at, machine -> if (machine.isRunning && at !in state.late) machine.ticked(random) else machine }
        // What was bet goes into the machine a tick after the spin, and not with what a spin during the count pays, for all of that to be seen to be won
        val spent = state.purse.bets.filterValues { it.isNotEmpty() }.keys.fold(state.purse) { purse, seat -> purse.paying(seat, 0) }
        val ticked = state.copy(machines = machines, purse = spent, walks = state.walks.mapValues { (_, walk) -> walk.copy(left = walk.left - 1) }, late = emptySet())
        val paid = state.at.keys.filter { !ticked.machine(it).isRunning }.fold(ticked) { all, seat -> all.paid(seat) }

        return paid.arriving(random).copy(seed = random.nextLong())
    }

    /** With whoever has got to a machine at it. Of all on the way there by then, one is drawn, for nobody to be first by a quicker line. */
    private fun SlotsState.arriving(random: Random): SlotsState {
        val taken = walks.values.filter { it.left == 0 }.map { it.to }.toSet()
        val got = taken.associateBy { to -> walks.filterValues { it.to == to }.keys.random(random) }

        return seated(got).copy(walks = walks.filterValues { it.to !in taken })
    }

    override fun outcome(state: SlotsState): Outcome? = if (state.isOver) state.purse.scores.outcome() else null

    override fun takings(state: SlotsState) = state.purse.takings

    override val stats: Stats<SlotsState> = Stats(
        count("Spins") { seat -> isSpin(seat) },
        count("Spins that won") { seat -> won(seat) != null },
        most("Biggest win") { seat -> won(seat) },
        count("Bonus rounds") { seat -> starts { it.machine(seat).freeGames != null } },
        sum("Free games") { seat -> after.machine(seat).freeGames.takeIf { starts { it.machine(seat).freeGames != null } } },
        count("Respins") { seat -> isSpin(seat) && after.machine(seat).isRespun },
        race = Race("Credits over time", { it.purse.scores }),
    )

    private fun Change<SlotsState>.isSpin(seat: Seat) = moveOf(seat) == before.press(Key.Spin, seat)

    /** What the last spin of [seat] won, if this paid it: nothing else adds to what a seat has, since its bets are gone into its machine by then. */
    private fun Change<SlotsState>.won(seat: Seat): Int? = added { it.purse.worth(seat) }.takeIf { it > 0 }

    override fun view(state: SlotsState, seat: Seat): TableView = with(state) {
        val machine = machine(seat)
        val seated = at.entries.associate { (seat, at) -> at to seat }
        val slot = slot(rules)
        val strip = Cabinet.cells(slot, machines.size).flatMapIndexed { index, (cell, name) ->
            val whose = seated[index]?.let { "${it.named}'s machine" } ?: "Free machine"

            listOf(
                screen(Cabinet.machine(index), whose, machines[index], cell) { aside },
                Panel(PanelMake.PLAIN, seated[index]?.named ?: "Free").at(name, Cabinet.name(index)),
            )
        }

        TableView(
            Cabinet.deck(slot, machine.set) + screen(Cabinet.screen(seat), "Your machine", machine, slot.screenCell) { screen } + strip,
            outcome(state)?.lastWord(with = "${credits(seat).grouped} credits"),
            purse.chips.flatMap { (seat, credits) -> listOfNotNull(purse.holding(seat, credits, "Credits"), Fact("Cashed out", seats = setOf(seat)).takeIf { seat in purse.left }) },
            board = slot.cabinet,
            // Each pops another bubble
            holdsTaps = Key.Bubble !in machine.keys(credits(seat)),
        )
    }

    private fun screen(id: PileId, label: String, machine: Machine, place: PilePlace, shown: Machine.() -> Prop) =
        PileView(id, label, PileLayout.STACK, listOf(machine.shown()), place, kind = PieceKind.PROP, rolls = listOf(machine.rolls))
}
