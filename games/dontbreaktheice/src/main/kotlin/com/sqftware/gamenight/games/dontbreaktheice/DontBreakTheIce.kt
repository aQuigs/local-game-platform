package com.sqftware.gamenight.games.dontbreaktheice

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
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
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** How many ticks are waited at most for all to lie still, as a block that is jammed in the heap may never quite. */
internal const val PATIENCE = 90

/** Where a round stands. */
enum class Stage {
    /** Whoever's turn it is aims. */
    AIMING,

    /** A mallet is on its way down, for all to see. */
    SWINGING,

    /** The ice moves by itself. */
    MOVING,

    /** The bear has fallen, and all is still for everyone to see who dropped it. */
    BROKEN,
}

@Serializable
data class IceState(
    val players: Int,
    val rules: Rules,
    val turn: Seat,
    val seed: Long,
    val ice: Ice,
    val stage: Stage = Stage.AIMING,
    val ticks: Int = 0,
    /** Those who dropped the bear, in the order they did. */
    val out: List<Seat> = emptyList(),
    /** The block last swung at in this turn, which ends as any falls through. */
    val target: Int? = null,
    /** The last strike, and how many there have been. */
    val strike: Move.Strike? = null,
    val strikes: Int = 0,
    /** When in the last tick each small block that came down on the table did, in milliseconds, and when the big one did. */
    val hits: List<Int> = emptyList(),
    val crash: Int? = null,
    /** How many blocks had fallen before this turn. */
    val had: Int = 0,
    val said: Notice? = null,
) {
    val left get() = seats(players) - out.toSet()

    internal val isOver get() = stage == Stage.BROKEN && (left.size == 1 || rules[DontBreakTheIce.oneRoundOption])

    internal val isStruck get() = stage == Stage.SWINGING || stage == Stage.MOVING
}

/** Don't Break the Ice: blocks are knocked out of a sheet of ice one at a time, and whoever makes the bear skating on it fall is out. */
object DontBreakTheIce : Game<IceState> {
    val oneRoundOption = RuleOption.Switch("dontbreaktheice.oneRound", "One round", default = false)

    override val name = "Don't Break the Ice"
    override val overview = "Tap out the ice blocks one at a time with a little hammer. Knock out one too many, and the polar bear falls through."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = IceState.serializer()
    override val players = 2..8
    override val options = listOf(oneRoundOption)
    override val category = GameCategory.COORDINATION
    override val inPlay = MidGame(8, deal = 1)
    override val hasHands = false
    override val wire = 143

    internal val tray = PileId("tray")

    /** For a block by its number, which comes after the tray itself in its pile. */
    internal fun strike(block: Int) = Move.Strike(tray, block + 1)

    private const val EDGE = IceTray.ACROSS * IceTray.BLOCK

    // Half the RIM of icetray.glsl: the middle of the frame's top
    private const val RIM = 325

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long) =
        seats(players).random(Random(seed)).let { first -> IceState(players, rules, first, seed, Ice.packed(seed), said = Notice("goes first", first)) }

    override fun choices(state: IceState, seat: Seat): List<Choice<IceState>> {
        if (seat != state.turn || state.stage != Stage.AIMING) return emptyList()

        return (0 until BIG).filterNot { state.ice.bodies[it].isOut }.map { block -> strike(block).then { state.struck(it) } }
    }

    /**
     * The mallet comes down where the finger ended, whichever block the swing was for. No place is less than 0, so one past the ice is sent as at its edge,
     * and lands on the frame.
     */
    private fun IceState.struck(made: Move.Strike): IceState {
        fun landing(at: Int) = if (at <= 0) -RIM else if (at >= EDGE) EDGE + RIM else at

        return copy(stage = Stage.SWINGING, target = made.position - 1, strike = made.copy(x = landing(made.x), y = landing(made.y)), strikes = strikes + 1, ticks = 0, hits = emptyList(), crash = null, said = null)
    }

    override fun waitingOn(state: IceState, able: Set<Seat>) = if (able.isEmpty() && state.isStruck) setOf(state.turn) else able

    override fun onward(state: IceState) = when (state.stage) {
        Stage.AIMING -> null
        Stage.SWINGING -> checkNotNull(state.strike).let { state.copy(stage = Stage.MOVING, ice = state.ice.struck(it.x, it.y, it.fast)).ticked() }
        Stage.MOVING -> state.ticked()
        Stage.BROKEN -> if (state.isOver) null else state.iced(state.left.inTurnAfter(state.out.last()).first())
    }

    override fun pause(state: IceState) = when (state.stage) {
        Stage.SWINGING -> IceTray.SWING.milliseconds
        Stage.BROKEN -> 3.seconds
        else -> 66.milliseconds
    }

    /** With new ice, which fits another way each time, for a round that [first] starts. */
    private fun IceState.iced(first: Seat) =
        IceState(players, rules, first, seed, Ice.packed(seed + out.size), out = out, strike = strike, strikes = strikes, said = Notice("goes first", first))

    private fun IceState.ticked(): IceState {
        val ticked = ice.ticked()
        val moved = ticked.ice
        val next = copy(ice = moved, ticks = ticks + 1, hits = ticked.hits, crash = ticked.crash, said = if (ticked.crash == null) said else dropping())

        return when {
            // What still falls lands in this turn, or the big block would put out whoever came next
            !moved.isStill && (ticks < PATIENCE || moved.isFalling) -> next
            else -> next.copy(ice = moved.rested()).rested()
        }
    }

    private fun IceState.dropping() = Notice(if (rules[oneRoundOption] || left.size == 2) "drops the bear" else "drops the bear, and is out", turn)

    /** Now that all is still: the round is over, or the turn is as a block fell, or it goes on. */
    private fun IceState.rested(): IceState {
        val knocked = ice.fallen - had

        return when {
            ice.isBroken -> copy(stage = Stage.BROKEN, out = out + turn, said = dropping())
            knocked == 0 -> copy(stage = Stage.AIMING)
            else -> copy(stage = Stage.AIMING, turn = left.inTurnAfter(turn).first(), target = null, had = ice.fallen, said = Notice(if (knocked == 1) "knocks out a block" else "knocks out $knocked blocks", turn))
        }
    }

    override fun outcome(state: IceState) = if (state.isOver) placedByHighest(state.players) { seat -> state.out.indexOf(seat).takeIf { it >= 0 } ?: state.players } else null

    override val stats: Stats<IceState> = Stats(
        sum("Blocks knocked out") { seat -> if (isStrikeOf(seat)) added { it.ice.fallen } else null },
        most("Most in one turn") { seat -> if (isStrikeOf(seat)) after.ice.fallen - before.had else null },
        count("Clean turns") { seat -> isStrikeOf(seat) && after.turn != seat && after.ice.fallen - before.had == 1 },
    )

    private fun Change<IceState>.isStrikeOf(seat: Seat) = before.isStruck && before.turn == seat

    override fun view(state: IceState, seat: Seat): TableView {
        val ice = state.ice
        val frame = IceTray(state.target?.takeUnless { ice.bodies[it].isOut }?.let { it + 1 }, state.strikes, state.strike?.x ?: 0, state.strike?.y ?: 0, state.strike?.fast ?: 0, state.hits, state.crash, ice.landed)
        val left = BIG - ice.fallen

        return TableView(
            listOf(PileView(tray, "$left small block${if (left == 1) "" else "s"} of ice", PileLayout.STACK, listOf(frame) + List(BLOCKS, ice::pose), kind = PieceKind.ICE_TRAY)),
            state.said,
            state.out.map { Fact("Out", seats = setOf(it)) },
            ask = when {
                state.stage != Stage.AIMING || seat != state.turn -> ""
                state.target == null -> "Tap a block, then swipe onto it"
                else -> "Swipe onto the rings, or tap another block"
            },
        )
    }
}
