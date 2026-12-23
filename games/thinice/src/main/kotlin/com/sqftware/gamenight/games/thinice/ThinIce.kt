package com.sqftware.gamenight.games.thinice

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TissueHoop.Companion.ALL
import com.sqftware.gamenight.table.TissueHoop.Companion.FINE
import com.sqftware.gamenight.table.Tweezers
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.fewestRemembering
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.math.hypot
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The letters a seat gets, one for each tissue that tears while it has the tweezers, which put it out once it has them all. */
private const val ICE = "ICE"

/** How many ticks a marble set down presses on the tissue, before its tweezers can be passed, and the most a set-down is told late, as long as a host waits to hear a seat out. */
private const val PRESSING = 3
private const val LATEST = 45

/** How far from the middle a marble can be set on the tissue, and the farthest and highest the tips of the tweezers reach, in centimeters. */
private const val REACH = 16
private const val HIGHEST = 26

/**
 * The tissue as it was [laid], so many [ticks] on, which [torn][tornAt] at that tick of it or not, and [isStill] or not, as at that tick. The seat
 * that [holds] the tweezers has them as it says, and set its marble down at that tick of the tissue, if it has yet. Each seat has so many [letters],
 * and those [out] have all of them, in that order.
 */
data class ThinIceState(
    val letters: List<Int>,
    val seed: Long,
    val holds: Seat,
    val tweezers: Tweezers = Tweezers(holds),
    val laid: Laid = Laid(seed, 0),
    val ticks: Int = 0,
    val placed: Int? = null,
    val tornAt: Int? = null,
    val isStill: Boolean = true,
    val out: List<Seat> = emptyList(),
) {
    val tick: Int get() = laid.tick + ticks

    val tissue: Int get() = laid.tissue

    val left: List<Seat> get() = seats(letters.size) - out.toSet()

    /** Whether the holder has no marble left to set down. */
    val isDry: Boolean get() = placed == null && laid.numbers.size == ALL

    val isPressing: Boolean get() = placed != null && tick < placed + PRESSING

    val isOver: Boolean get() = left.size == 1 && isStill

    internal val paper: Paper get() = laid.at(ticks)
}

/**
 * Thin Ice, as Pressman sold it in 1990: marbles from a channel of water are set on a tissue one at a time, each by whoever has the tweezers, who then passes
 * them on, until the wet tissue tears. Whoever holds the tweezers then gets a letter. The holder's own screen moves the tweezers and only says here what they
 * did; the tissue goes on here by itself a tick at a time, and as its tear is a deadline while the holder could pass, their own screen tells whether they did
 * first.
 */
object ThinIce : Game<ThinIceState> {
    val board = PileId("board")

    override val name = "Thin Ice"
    override val wire = 242
    override val players = 2..8
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.MARBLES
    override val inPlay = MidGame(230)
    override val hasHands = false

    override fun howToPlay(rules: Rules) = howToPlay

    override fun start(players: Int, rules: Rules, seed: Long) = ThinIceState(List(players) { 0 }, seed, Seat(Random(seed).nextInt(players)))

    override fun choices(state: ThinIceState, seat: Seat): List<Choice<ThinIceState>> = when {
        seat != state.holds || state.tornAt != null || state.isPressing || state.isDry -> emptyList()
        state.placed == null -> listOf(Move.Hold(board).then { state.held(it.held as? Tweezers) })
        else -> state.left.filter { it != seat }.map { to -> Move.Point(to).then { state.copy(holds = to, tweezers = Tweezers(to, grips = state.tweezers.grips), placed = null) } }
    }

    /** Only one that has the tissue to itself is waited on. */
    override fun waitingOn(state: ThinIceState, able: Set<Seat>) = if (state.tornAt == null) setOf(state.holds) else emptySet()

    /** A fresh tissue, once the marbles lie still after a tear, or with none left to set down, with every marble back in the water. */
    override fun onward(state: ThinIceState): ThinIceState? {
        if (!state.isStill || state.isOver || state.tornAt == null && !state.isDry) return null
        val holds = state.holds.takeIf { it in state.left } ?: state.left.inTurnAfter(state.holds).first()

        return state.copy(holds = holds, tweezers = Tweezers(holds, grips = state.tweezers.grips), laid = Laid(state.seed, state.tissue + 1), ticks = 0, placed = null, tornAt = null)
    }

    override fun pause(state: ThinIceState) = 3.seconds

    override fun timer(state: ThinIceState) = TICK_MILLIS.milliseconds.takeUnless { state.isStill }

    override fun showsTimer(state: ThinIceState) = false

    /** Only a tick that tears the tissue, and only where the holder could have passed the tweezers just before. */
    override fun isDeadline(state: ThinIceState) = state.tornAt == null && state.placed != null && !state.isPressing && state.laid.at(state.ticks + 1).isTorn

    override fun timeUp(state: ThinIceState) = state.copy(ticks = state.ticks + 1).seen()

    /** As the tissue is at its tick: still or not, and torn, which gives its holder a letter. */
    private fun ThinIceState.seen(): ThinIceState = (if (tornAt == null && paper.isTorn) torn(tick) else this).copy(isStill = paper.isStill)

    private fun ThinIceState.torn(at: Int): ThinIceState {
        val letters = letters.with(holds, letters[holds.index] + 1)

        return copy(tornAt = at, letters = letters, out = if (letters[holds.index] == ICE.length) out + holds else out)
    }

    /**
     * As the holder says the tweezers are, where those can have come of how they were: picking up a marble from the water, carrying it, or letting go of it,
     * on the tissue as their screen showed it then, from which it goes on to now, or off it, back into the water.
     */
    private fun ThinIceState.held(held: Tweezers?): ThinIceState {
        if (held == null || !follows(held)) return this
        val (number, drop) = held.marble to held.drop
        if (number == null || drop == null || !held.isOverTissue) return copy(tweezers = held)

        val at = held.tick.coerceIn(maxOf(laid.tick, tick - LATEST), tick)
        val next = copy(tweezers = held, laid = Laid(seed, tissue, laid, at - laid.tick, number, held.x, held.y, drop), ticks = tick - at, placed = at)
        val tore = (1..next.ticks).firstOrNull { next.laid.at(it).isTorn }

        return (if (tore == null) next else next.torn(at + tore)).copy(isStill = next.paper.isStill)
    }

    /** Whether its holder can have moved the tweezers so, within reach: the same marble until they let go of it, or once they have, none or one more from the water. */
    private fun ThinIceState.follows(held: Tweezers): Boolean = held.seat == holds && hypot(held.x.toDouble(), held.y.toDouble()) <= REACH * FINE && held.z in 0..HIGHEST * FINE &&
        (held.drop == null || held.marble != null && held.drop in 0..Tweezers.HARD) && when {
            tweezers.isCarrying -> held.marble == tweezers.marble && held.grips == tweezers.grips
            held.marble == null -> held.grips == tweezers.grips
            else -> held.marble !in laid.numbers && held.grips == tweezers.grips + 1
        }

    override fun view(state: ThinIceState, seat: Seat): TableView {
        val label = if (state.tornAt == null) "${state.laid.numbers.size} on the tissue" else "The tissue tore"

        return TableView(
            listOf(PileView(board, label, PileLayout.STACK, listOf(state.tweezers, state.paper.hoop), kind = PieceKind.TISSUE_HOOP)),
            notice = when {
                state.tornAt != null -> Notice(if (state.holds in state.out) "had the tweezers: ${spelled(ICE.length)}, and is out" else "had the tweezers: ${spelled(state.letters[state.holds.index])}", state.holds)
                state.isDry && state.isStill -> Notice("The marbles ran out: a fresh tissue")
                state.tick == 0 && state.laid.numbers.isEmpty() -> Notice("has the tweezers", state.holds)
                else -> null
            },
            facts = seats(state.letters.size).filter { state.letters[it.index] > 0 }.map { Fact(spelled(state.letters[it.index]), if (it in state.out) "out" else "", setOf(it)) },
            holdsTaps = false,
            ask = when {
                seat != state.holds || state.tornAt != null || state.isPressing || state.isDry -> ""
                state.placed != null -> "Pass the tweezers: tap a player"
                state.tweezers.isCarrying -> "Set the marble down on the tissue"
                else -> "Pick up a marble from the water"
            },
        )
    }

    private fun spelled(letters: Int) = ICE.take(letters).toList().joinToString(" ")

    override fun outcome(state: ThinIceState): Outcome? = if (state.isOver) placedByHighest(state.letters.size) { state.out.indexOf(it).takeIf { at -> at >= 0 } ?: state.out.size } else null

    override val stats: Stats<ThinIceState> = Stats(
        count("Marbles set down") { seat -> before.holds == seat && before.placed == null && after.placed != null },
        fewestRemembering("Closest escape", Measure.MILLIS) { seat, earlier ->
            val tore = after.tornAt.takeIf { before.tornAt == null } ?: return@fewestRemembering null
            earlier.lastOrNull { it.move is Move.Point }?.takeIf { it.seat == seat && it.after.tissue == after.tissue }?.let { (tore - it.after.tick) * TICK_MILLIS }
        },
        rounds = Rounds("tissue") { starts { it.tornAt != null } },
    )
}
