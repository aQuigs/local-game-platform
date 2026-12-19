package com.sqftware.gamenight.games.hothoops

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.clock
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** How many seconds are counted down before play, and how many ticks a ball lies in a tray before it is put on that end's empty lever, as a hand would. */
private const val COUNT = 3
private const val LOAD = 8

/** All the balls there are. */
private const val BALLS = 4

/**
 * Where everything is: so many seconds into the [count] before play, then so many [ticks] into play, with its [balls], how many ticks each end's
 * lever has stood empty while its tray [waited] on it, and how often a lever has snapped up, a ball has been heard to hit plastic, to bounce on a
 * floor and to drop through a net.
 */
data class HoopsState(
    val players: Int,
    val balls: List<Ball>,
    val seed: Long,
    val count: Int = COUNT,
    val ticks: Int = 0,
    val waited: List<Int> = listOf(0, 0),
    val snaps: Int = 0,
    val hits: Int = 0,
    val bounces: Int = 0,
    val baskets: Int = 0,
    val said: Notice? = null,
) {
    /** The ends that have a seat: alone, the far end is nobody's. */
    val ends: IntRange get() = 0 until players

    /** How many balls count for [end]. */
    fun left(end: Int): Int = balls.count { it.side == end }

    /** The first seated end with none left, which has won. */
    val emptied: Int? get() = ends.firstOrNull { left(it) == 0 }

    fun hasLoaded(end: Int): Boolean = balls.any { it.lying == Lying.Cup(end) }

    /** Whether [end]'s lever stands empty with a ball in its tray, to be put on it. */
    fun waits(end: Int): Boolean = !hasLoaded(end) && balls.any { (it.lying as? Lying.Tray)?.end == end }

    val isMoving: Boolean get() = balls.any { it.isMoving } || ends.any(::waits)
}

/** MGA's Hot Hoops of 2000: both players flip balls at the hoop over their court at once, and each basket rolls out on the other's side, until one of them has none left. */
object HotHoops : Game<HoopsState> {
    override val name = "Hot Hoops"
    override val players = 1..2
    override val options = emptyList<Nothing>()
    override val category = GameCategory.BOARD
    override val hasHands = false
    override val takesTurns = false
    override val hasChoices = false
    override val wire = 140

    internal val board = PileId("board")
    internal val pull = Move.Pull(board)

    override fun howToPlay(rules: Rules) = listOf(
        "Get rid of all your balls. Each of you has a lever at your end of the court, and a ball is put on it for you whenever it's empty and one is in your tray.",
        "Put your finger on the lever, pull it down and let go: the further you pull, the harder it flings the ball. Drag aside as you pull to aim it left or right.",
        "A basket drops through the net and rolls out on the other side of the court, down into the other player's tray. A miss rolls back down to you, and a ball that lands on the other side counts as gone too. Pull too hard and the ball may fly off the toy, and come back to your tray.",
        "Both of you shoot at once, as fast as you like. The first with no balls left on their side wins.",
        "Alone, you have all $BALLS balls: get them all to the other side as fast as you can.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): HoopsState {
        val balls = if (players == 1) {
            listOf(Ball(cup(0), Lying.Cup(0))) + (0 until BALLS - 1).map { Ball(slot(0, it), Lying.Tray(0, it)) }
        } else {
            (0..1).flatMap { end -> listOf(Ball(cup(end), Lying.Cup(end)), Ball(slot(end, 1), Lying.Tray(end, 1))) }
        }

        return HoopsState(players, balls, seed)
    }

    /** The count, through which nobody can shoot. */
    override fun onward(state: HoopsState): HoopsState? = if (state.count > 0) state.copy(count = state.count - 1) else null

    override fun pause(state: HoopsState) = 1.seconds

    /** While anything moves, or a lever is to be loaded, and alone all the while, since the time is the score. */
    override fun timer(state: HoopsState) = TICK.takeIf { state.count == 0 && state.emptied == null && (state.players == 1 || state.isMoving) }

    override fun showsTimer(state: HoopsState) = false

    // Its timer only lets the balls fly on
    override fun isDeadline(state: HoopsState) = false

    override fun timeUp(state: HoopsState): HoopsState {
        val tick = state.balls.ticked()
        val flown = tick.balls.withIndex().firstOrNull { (at, ball) -> ball.lying is Lying.Out && state.balls[at].lying !is Lying.Out }?.value
        val moved = state.copy(
            balls = tick.balls,
            ticks = state.ticks + 1,
            hits = state.hits + tick.hits,
            bounces = state.bounces + tick.bounces,
            baskets = state.baskets + tick.baskets,
            said = flown?.shooter?.let { Notice("sends a ball off the toy", Seat(it)) } ?: state.said,
        )

        return moved.ends.fold(moved) { now, end -> now.loading(end) }
    }

    /** With [end]'s lever loaded from its tray once that has waited long enough, the ball nearest the middle first. */
    private fun HoopsState.loading(end: Int): HoopsState {
        if (!waits(end)) return copy(waited = waited.mapIndexed { at, ticks -> if (at == end) 0 else ticks })
        if (waited[end] + 1 < LOAD) return copy(waited = waited.mapIndexed { at, ticks -> if (at == end) ticks + 1 else ticks })

        val tray = balls.withIndex().filter { (_, ball) -> (ball.lying as? Lying.Tray)?.end == end }.minBy { (_, ball) -> abs(ball.at.x) }.index

        return copy(balls = balls.mapIndexed { at, ball -> if (at == tray) ball.loaded(end) else ball }, waited = waited.mapIndexed { at, ticks -> if (at == end) 0 else ticks })
    }

    override fun choices(state: HoopsState, seat: Seat): List<Choice<HoopsState>> =
        if (state.count > 0 || state.emptied != null || !state.hasLoaded(seat.index)) emptyList() else listOf(pull.then(prompt = board) { state.pulled(seat.index, it) })

    private fun HoopsState.pulled(end: Int, move: Move.Pull): HoopsState {
        val at = balls.indexOfFirst { it.lying == Lying.Cup(end) }
        // A spring and a light ball never fly the same twice
        val random = Random(seed + snaps)
        val shot = balls[at].shot(end, move.turn, move.far, unsteady = random.nextDouble(-1.0, 1.0), astray = random.nextDouble(-1.0, 1.0))

        return copy(balls = balls.mapIndexed { index, ball -> if (index == at) shot else ball }, snaps = snaps + 1, said = null)
    }

    override fun outcome(state: HoopsState): Outcome? = state.emptied?.let { placedByLowest(state.players) { seat -> state.left(seat.index) } }

    override val stats: Stats<HoopsState> = Stats(
        count("Shots") { seat -> moveOf(seat) != null },
        count("Baskets") { seat -> becomes(seat) { it is Lying.Chute } },
        count("Off the toy") { seat -> becomes(seat) { it is Lying.Out } },
    )

    /** Whether a ball [seat] shot is [lying] so now, and was not before. */
    private fun Change<HoopsState>.becomes(seat: Seat, lying: (Lying) -> Boolean) =
        after.balls.indices.any { at -> after.balls[at].shooter == seat.index && lying(after.balls[at].lying) && !lying(before.balls[at].lying) }

    private val HoopsState.seconds: Int get() = (ticks * TICK.inWholeMilliseconds / 1000).toInt()

    override fun view(state: HoopsState, seat: Seat): TableView {
        val hoops = Hoops(state.balls.map { it.shown() }, state.snaps, state.hits, state.bounces, state.baskets)
        val isLoaded = state.count == 0 && state.emptied == null && state.hasLoaded(seat.index)

        return TableView(
            listOf(PileView(board, "Hot Hoops", PileLayout.STACK, listOf(hoops), kind = PieceKind.HOOPS)),
            notice = state.said(),
            facts = if (state.players == 1) listOf(Fact("Through", "${BALLS - state.left(0)} of $BALLS"), Fact("Time", clock(state.seconds))) else seats(state.players).map { Fact("Balls", "${state.left(it.index)}", setOf(it)) },
            holdsTaps = false,
            ask = if (isLoaded) "Pull your lever down and let go · drag aside to aim" else "",
        )
    }

    private fun HoopsState.said(): Notice? {
        val first = emptied

        return when {
            count > 0 -> Notice("$count", isPassing = true)
            first != null && players == 1 -> Notice("gets all $BALLS through in ${clock(seconds)}!", Seat(first), Sound.CHEER)
            first != null -> Notice("has no balls left!", Seat(first), Sound.CHEER)
            said != null -> said
            snaps == 0 -> Notice("Go!", isPassing = true)
            else -> null
        }
    }
}

private fun Ball.shown() = Hoops.Ball(
    at.x.roundToInt(),
    at.y.roundToInt(),
    at.z.roundToInt(),
    when (lying) {
        is Lying.Cup -> Hoops.BallState.CUP
        is Lying.Chute -> Hoops.BallState.CHUTE
        is Lying.Out -> Hoops.BallState.OUT
        Lying.Loose, is Lying.Tray -> Hoops.BallState.FREE
    },
)
