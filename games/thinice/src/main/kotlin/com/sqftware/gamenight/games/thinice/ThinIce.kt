package com.sqftware.gamenight.games.thinice

import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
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
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Tweezers
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.fewestRemembering
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** The letters a seat gets, one for each tissue that tears while it has the tweezers, which put it out once it has them all. */
private const val ICE = "ICE"

/** The farthest from the middle and highest the tips of the tweezers reach, in centimeters. */
private const val REACH = 16
private const val HIGHEST = 26

/**
 * The tissue as it was [laid], so many [ticks] on, which [tore][tornAt] at that tick of it or not, and [isStill] or not, as at that tick. The seat that
 * [holds] the [tweezers] has them as it says, and was [passed] them at that tick of the tissue. Each seat has so many [letters], and those [out] have
 * all of them, in that order.
 */
@Serializable
data class ThinIceState(
    val letters: List<Int>,
    val tweezers: Tweezers,
    val laid: Laid,
    val ticks: Int = 0,
    val passed: Int = 0,
    val tornAt: Int? = null,
    val isStill: Boolean = true,
    val out: List<Seat> = emptyList(),
) {
    val holds: Seat get() = tweezers.seat

    val tick: Int get() = laid.tick + ticks

    val tissue: Int get() = laid.tissue

    val left: List<Seat> get() = seats(letters.size) - out.toSet()

    /** Whether the holder has set a marble down on the tissue, and so is to pass the tweezers. */
    val hasSetDown: Boolean get() = tweezers.drop != null

    /** Whether the holder has no marble left to set down. */
    val isDry: Boolean get() = !hasSetDown && laid.numbers.size == ALL

    /** Whether the marble the holder set down still presses on the tissue, as the tweezers cannot be passed until it stops. */
    val isPressing: Boolean get() = hasSetDown && paper.isPressing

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
    override val overview = "Wet marbles go one by one onto a stretched tissue. It sags lower and lower, until somebody's marble breaks through."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = ThinIceState.serializer()
    override val wire = 243
    override val players = 2..8
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.MARBLES
    override val inPlay get() = recorded
    override val glimpse = MidGame(270)
    override val hasHands = false

    override fun howToPlay(rules: Rules) = howToPlay

    override fun start(players: Int, rules: Rules, seed: Long) = ThinIceState(List(players) { 0 }, Tweezers(Seat(Random(seed).nextInt(players))), Laid(seed, 0))

    override fun choices(state: ThinIceState, seat: Seat): List<Choice<ThinIceState>> = when {
        seat != state.holds || state.tornAt != null || state.isPressing || state.isDry -> emptyList()
        !state.hasSetDown -> listOf(Move.Hold(board).then { state.held(it.held as? Tweezers) })
        else -> state.left.filter { it != seat }.map { to -> Move.Point(to).then { state.copy(tweezers = state.tweezers.laidDown(to), passed = state.tick) } }
    }

    /** Only one that has the tissue to itself is waited on. */
    override fun waitingOn(state: ThinIceState, able: Set<Seat>) = if (state.tornAt == null) setOf(state.holds) else emptySet()

    /** A fresh tissue, once the marbles lie still after a tear, or with none left to set down, with every marble back in the water. */
    override fun onward(state: ThinIceState): ThinIceState? {
        if (!state.isStill || state.isOver || state.tornAt == null && !state.isDry) return null
        val holds = state.holds.takeIf { it in state.left } ?: state.left.inTurnAfter(state.holds).first()

        return state.copy(tweezers = state.tweezers.laidDown(holds), laid = Laid(state.laid.seed, state.tissue + 1), ticks = 0, passed = 0, tornAt = null)
    }

    override fun pause(state: ThinIceState) = 3.seconds

    override fun isStudied(state: ThinIceState) = false

    override fun timer(state: ThinIceState) = TICK_MILLIS.milliseconds.takeUnless { state.isStill }

    override fun showsTimer(state: ThinIceState) = false

    /**
     * A tick that tears the tissue, where the holder could have passed the tweezers just before, and the first since they were passed: the tissue waits
     * there until its holder's screen has shown them, or it would go on under a marble yet to be set down for longer the slower their line.
     */
    override fun isDeadline(state: ThinIceState) = state.tornAt == null && if (!state.hasSetDown) state.tick == state.passed else !state.isPressing && state.laid.at(state.ticks + 1).isTorn

    override fun timeUp(state: ThinIceState) = state.copy(ticks = state.ticks + 1).seen()

    /** As the tissue is at its tick: still or not, and torn, which gives its holder a letter. */
    private fun ThinIceState.seen(): ThinIceState = (if (tornAt == null && paper.isTorn) torn() else this).copy(isStill = paper.isStill)

    /** As the tissue tears now, while its holder puts the tweezers down, a marble they carried going back into the water. */
    private fun ThinIceState.torn(): ThinIceState {
        val letters = letters.with(holds, letters[holds.index] + 1)

        return copy(tornAt = tick, letters = letters, out = if (letters[holds.index] == ICE.length) out + holds else out, tweezers = tweezers.laidDown())
    }

    /**
     * As the holder says the tweezers are, where those can have come of how they were: picking up a marble from the water, carrying it, or letting go of it,
     * on the tissue as it is when that comes here, or anywhere off it, back into the water. A set-down is not laid at the tick its screen showed: what
     * comes of it runs from when it comes, so that a tear is as far from it, and the tweezers as soon passed, whoever has them and however slow their line.
     */
    private fun ThinIceState.held(held: Tweezers?): ThinIceState {
        if (held == null || !follows(held)) return this
        val (number, drop) = held.marble to held.drop
        if (number == null || drop == null) return copy(tweezers = held)
        if (!held.isOverTissue) return copy(tweezers = held.laidDown())

        val next = copy(tweezers = held, laid = Laid(laid.seed, tissue, laid, ticks, number, held.x, held.y, drop), ticks = 0)
        return next.copy(isStill = next.paper.isStill)
    }

    /**
     * Whether its holder can have moved the tweezers so: carrying a marble within reach, the one they picked up until they let go of it anywhere, and one
     * from the water once they have, or in place of it, as after a let-go that never came.
     */
    private fun ThinIceState.follows(held: Tweezers): Boolean {
        val isInReach = held.drop != null || hypot(held.x.toDouble(), held.y.toDouble()) <= REACH * FINE && held.z in 0..HIGHEST * FINE

        return held.seat == holds && isInReach && (held.drop == null || held.marble != null && held.drop in 0..Tweezers.HARD) && (held.marble == null || held.marble in 0 until ALL) && when {
            held.grips == tweezers.grips + 1 -> held.marble != null && held.marble !in laid.numbers
            tweezers.isCarrying -> held.marble == tweezers.marble && held.grips == tweezers.grips
            else -> held.marble == null && held.grips == tweezers.grips
        }
    }

    /** A marble that was being carried as the game was cut short goes back into the water: its let-go never comes. */
    override fun resumed(state: ThinIceState) = if (state.tweezers.isCarrying) state.copy(tweezers = state.tweezers.laidDown()) else state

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
            // As Spoons tells the rounds lost
            facts = seats(state.letters.size).filter { state.letters[it.index] > 0 }.map { if (it in state.out) Fact("Out", seats = setOf(it)) else Fact("Letters", spelled(state.letters[it.index]), setOf(it)) },
            holdsTaps = false,
            ask = when (choices(state, seat).firstOrNull()?.move) {
                null -> ""
                is Move.Point -> "Pass the tweezers: tap a player"
                else -> if (state.tweezers.isCarrying) "Set the marble down on the tissue" else "Pick up a marble from the water"
            },
        )
    }

    private fun spelled(letters: Int) = ICE.take(letters).toList().joinToString(" ")

    override fun outcome(state: ThinIceState): Outcome? = if (state.isOver) placedByHighest(state.letters.size) { state.out.indexOf(it).takeIf { at -> at >= 0 } ?: state.out.size } else null

    override val stats: Stats<ThinIceState> = Stats(
        count("Marbles set down") { seat -> before.holds == seat && !before.hasSetDown && after.hasSetDown },
        fewestRemembering("Closest escape", Measure.MILLIS) { seat, earlier ->
            val tore = after.tornAt.takeIf { before.tornAt == null } ?: return@fewestRemembering null
            earlier.lastOrNull { it.move is Move.Point }?.takeIf { it.seat == seat && it.after.tissue == after.tissue }?.let { (tore - it.after.tick) * TICK_MILLIS }
        },
        rounds = Rounds("tissue") { starts { it.tornAt != null } },
    )
}
