package com.sqftware.gamenight.games.hippos

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Feeding
import com.sqftware.gamenight.table.Feeding.Companion.COUNT
import com.sqftware.gamenight.table.Feeding.Companion.SECOND
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.quarter
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.time.Duration
import kotlinx.serialization.Serializable

/** How many there are with no chomp before time stops until the next, for a game left open to cost a phone nothing. */
private const val IDLE = 10 * SECOND

private const val MARBLES = 20

private val colors = listOf("Yellow", "Pink", "Green", "Orange")

/** [chomped] is the last tick with a chomp. */
@Serializable
data class HipposState(val feeding: Feeding, val golden: Boolean, val chomped: Int = COUNT) {
    fun isGold(marble: Int) = golden && marble == 0

    fun score(seat: Seat) = feeding.eaters[seat.index].got.let { it.size + it.count(::isGold) }
}

/** Hungry Hungry Hippos: everyone's hippo snaps at the marbles that roll around the pond, all at once, and whoever eats the most wins. */
object Hippos : Game<HipposState> {
    val golden = RuleOption.Switch("hippos.golden", "Golden marble", default = false)

    override val name = "Hungry Hungry Hippos"
    override val overview = "Mash your hippo's lever to gobble up the marbles bouncing around in the middle. No plan, just noise."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = HipposState.serializer()
    override val wire = 101
    override val players = 2..4
    override val options = listOf(golden)
    override val category = GameCategory.MARBLES
    override val inPlay get() = recorded
    override val glimpse = MidGame(40, deal = 1)
    override val hasHands = false
    override val takesTurns = false
    override val isReplayed = false
    override val hasChoices = false

    private val pond = PileId("pond")
    val chomp = Move.Say("Chomp", at = listOf(pond))

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long) = HipposState(Feeding.starting(seats(players).map { it.quarter(players) }, MARBLES, seed), rules[golden])

    /** The count, through which nobody can chomp. */
    override fun onward(state: HipposState) = if (state.feeding.ticks < COUNT) timeUp(state) else null

    override fun pause(state: HipposState) = Feeding.TICK

    override fun isStudied(state: HipposState) = false

    override fun timer(state: HipposState): Duration? = Feeding.TICK.takeIf { state.feeding.ticks in COUNT until state.chomped + IDLE }

    override fun showsTimer(state: HipposState) = false

    /** Offered even while it does nothing, so that what is offered never changes. */
    override fun choices(state: HipposState, seat: Seat): List<Choice<HipposState>> = listOf(
        chomp.then {
            val chomped = state.feeding.chomped(seat.index)

            if (chomped == state.feeding) state else state.copy(feeding = chomped, chomped = state.feeding.ticks)
        },
    )

    // Time that only goes by, which a move does as well just after
    override fun isDeadline(state: HipposState) = false

    override fun timeUp(state: HipposState) = state.copy(feeding = state.feeding.next())

    override fun view(state: HipposState, seat: Seat): TableView {
        val rolling = state.feeding.roll.size

        return TableView(
            listOf(PileView(pond, "$rolling marble${if (rolling == 1) "" else "s"} left", PileLayout.STACK, listOf(state.feeding.pond(isGold = state::isGold, ownedBy = ::Seat)), kind = PieceKind.POND)),
            notice = state.feeding.called("Go!")?.let { Notice(it) },
            facts = state.feeding.eaters.mapIndexed { index, hippo -> Fact(colors[hippo.side], "${state.score(Seat(index))}", setOf(Seat(index))) },
            holdsTaps = false,
            ask = "Tap to chomp",
        )
    }

    override fun outcome(state: HipposState): Outcome? =
        state.feeding.run { if (isOver) placedByHighest(eaters.size, score = state::score) else null }

    override val stats: Stats<HipposState> = Stats(
        count("Chomps") { seat -> starts { it.feeding.eaters[seat.index].isOut } },
        count("Empty chomps") { seat -> bitten(seat) == 0 },
        most("Most in one chomp") { seat -> bitten(seat) },
    )

    /** How many marbles the hippo of [seat] has in its mouth as it slaps down, if it does. */
    private fun Change<HipposState>.bitten(seat: Seat): Int? = if (starts { it.feeding.eaters[seat.index].slaps }) after.feeding.eaters[seat.index].mouth.size else null
}
