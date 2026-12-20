package com.sqftware.gamenight.games.hothoops

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.Hoops.Hits
import com.sqftware.gamenight.table.MidGame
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
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** How many seconds are counted down before play, and how many ticks a ball lies at rest in a tray before a hand takes it up for that end's empty lever. */
private const val COUNT = 3
private const val LOAD = 3

/** All the balls there are. */
private const val BALLS = 4

/**
 * How long at most the balls settle once a seated end has none left, before it is decided as they lie: longer than any settle seen, a shot flown
 * off the toy and carried back included, and never while a hand carries a ball or one waits on the table for it, so that none stops in the air.
 */
internal val RUN_ON = (6.seconds / TICK).toInt()

/** In ticks: how long the balls lie at rest before it is decided, since the last came to rest moving a little and a screen glides there a tick, a frame late. */
private const val SEEN = 2

/**
 * Where everything is: so many seconds into the [count] before play, then so many [ticks] into play, with its [balls], how many ticks each end's
 * lever has stood empty while its tray [waited] on it, how often each end's lever has snapped up, what a ball has been heard to hit, and so many
 * ticks into play that a seated end was left with none, while the balls are [settling] since, and for how many ticks every ball has [rested].
 */
data class HoopsState(
    val players: Int,
    val balls: List<Ball>,
    val seed: Long,
    val count: Int = COUNT,
    val ticks: Int = 0,
    val waited: List<Int> = listOf(0, 0),
    val snaps: List<Int> = listOf(0, 0),
    val hits: Hits = Hits(),
    val said: Notice? = null,
    val settling: Int? = null,
    val rested: Int = 0,
) {
    /** The ends that have a seat: alone, the far end is nobody's. */
    val ends: IntRange get() = 0 until players

    /** How many balls count for [end] now. */
    fun left(end: Int): Int = balls.count { it.side == end }

    /** The first seated end with none left. */
    val emptied: Int? get() = ends.firstOrNull { left(it) == 0 }

    fun hasLoaded(end: Int): Boolean = balls.any { it.lying == Lying.Cup(end) }

    /** Past the count, and not settling. */
    val isPlaying: Boolean get() = count == 0 && settling == null

    /** Settled, with every ball at rest in a cup or a tray for as long as a screen takes to show it there, or after long enough with none in a hand or on the table. */
    val isSettled: Boolean get() = settling != null && (rested > SEEN || ticks - settling >= RUN_ON && balls.none { it.lying is Lying.Carried || it.lying is Lying.Out })

    /** Settled with a seated end that still has none left, which has won. */
    val isOver: Boolean get() = isSettled && emptied != null

    /** Whether [end]'s lever stands empty, with its hand free, and a ball in its tray that the hand would put on it. */
    fun waits(end: Int): Boolean = !hasLoaded(end) && !balls.isHandBusy(end) && balls.any { it.isToHand(end) }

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
    override val wire = 151
    override val inPlay = MidGame(12)

    internal val board = PileId("board")
    internal val pull = Move.Pull(board)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Get rid of all your balls. Each of you has a lever at your end of the court, and a ball is put on it for you whenever it's empty and one is in your tray.",
        "Put your finger on the lever, pull it down and let go: the further you pull, the harder it flings the ball. Drag aside as you pull to aim it left or right.",
        "A basket drops through the net and rolls out on the other side of the court, down into the other player's tray. A miss rolls back down to you, and a ball that lands on the other side counts as gone too. Pull too hard and the ball may fly off the toy, and come back to your tray.",
        "Both of you shoot at once, as fast as you like. Once a side has no balls left, the levers lock until every ball has come to rest: if that side is still empty, it wins, and if a ball came back to it, play goes on.",
        "Alone, you have all $BALLS balls: get them all to the other side as fast as you can.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): HoopsState {
        val balls = if (players == 1) {
            listOf(Ball(cup(0), Lying.Cup(0))) + (0 until BALLS - 1).map { lyingIn(0, it) }
        } else {
            (0..1).flatMap { end -> listOf(Ball(cup(end), Lying.Cup(end)), lyingIn(end, 1)) }
        }

        return HoopsState(players, balls, seed)
    }

    /** The count, through which nobody can shoot. */
    override fun onward(state: HoopsState): HoopsState? = if (state.count > 0) state.copy(count = state.count - 1) else null

    override fun pause(state: HoopsState) = 1.seconds

    /** While anything moves, or a lever is to be loaded, and alone all the while, since the time is the score; once a seat has won, until it is over. */
    override fun timer(state: HoopsState) = TICK.takeIf { state.count == 0 && !state.isOver && (state.players == 1 || state.isMoving || state.settling != null) }

    override fun showsTimer(state: HoopsState) = false

    // Its timer only lets the balls fly on
    override fun isDeadline(state: HoopsState) = false

    override fun timeUp(state: HoopsState): HoopsState {
        val tick = state.balls.ticked()
        val flown = tick.balls.withIndex().firstOrNull { (at, ball) -> (ball.lying as? Lying.Out)?.isShot == true && state.balls[at].lying !is Lying.Out }?.value
        val moved = state.copy(
            balls = tick.balls,
            ticks = state.ticks + 1,
            hits = state.hits + tick.hits,
            said = flown?.shooter?.let { Notice("sends a ball off the toy", Seat(it)) } ?: state.said,
            rested = if (tick.balls.none { it.isMoving }) state.rested + 1 else 0,
        )
        val now = moved.copy(settling = moved.settling ?: moved.ticks.takeIf { moved.emptied != null })
        // While the balls settle no lever is loaded, and once they have, play goes on unless a side is still empty
        if (now.settling != null && (now.isOver || !now.isSettled)) return now

        val playing = now.copy(settling = null)

        return playing.ends.fold(playing) { then, end -> then.loading(end) }
    }

    /**
     * With a ball taken up from [end]'s tray for its lever once that has waited long enough, of those a hand would take the one nearest the lever's
     * cup, unless another hand is in the way.
     */
    private fun HoopsState.loading(end: Int): HoopsState {
        val waiting = if (waits(end)) waited[end] + 1 else 0
        if (waiting < LOAD) return copy(waited = waited.with(Seat(end), waiting))

        val cup = cup(end)
        val taken = balls.withIndex().filter { (_, ball) -> ball.isToHand(end) }.minBy { (_, ball) -> (ball.at - cup).length }.index
        val carried = balls.takenUp(taken, end, isToLever = true, cup) ?: return copy(waited = waited.with(Seat(end), waiting))

        return copy(balls = balls.mapIndexed { at, ball -> if (at == taken) carried else ball }, waited = waited.with(Seat(end), 0))
    }

    // As on the toy, a lever can be pulled whenever, so that while seats race nobody waits on another. A pull answers whether its lever was
    // loaded, so one made at an empty lever goes stale once a ball is put on it, rather than fling a ball its player had yet to see
    override fun choices(state: HoopsState, seat: Seat): List<Choice<HoopsState>> =
        if (state.isPlaying) listOf(pull.then(prompt = state.hasLoaded(seat.index)) { state.pulled(seat.index, it) }) else emptyList()

    // Alone nobody races, so what happens by itself is paced for anyone watching
    override fun isContested(state: HoopsState) = state.players > 1

    private fun HoopsState.pulled(end: Int, move: Move.Pull): HoopsState {
        val at = balls.indexOfFirst { it.lying == Lying.Cup(end) }
        val snapped = snaps.with(Seat(end), snaps[end] + 1)
        if (at < 0) return copy(snaps = snapped)

        // A spring and a light ball never fly the same twice
        val random = Random(seed + snaps.sum())
        val flying = balls[at].shot(end, move.turn, move.far, unsteady = random.nextDouble(-1.0, 1.0), astray = random.nextDouble(-1.0, 1.0))

        return copy(balls = balls.mapIndexed { index, ball -> if (index == at) flying else ball }, snaps = snapped, said = null)
    }

    override fun outcome(state: HoopsState): Outcome? = if (state.isOver) placedByLowest(state.players) { seat -> state.left(seat.index) } else null

    override val stats: Stats<HoopsState> = Stats(
        count("Shots") { seat -> moveOf(seat) != null && before.hasLoaded(seat.index) },
        count("Baskets") { seat -> becomes(seat) { it is Lying.Chute } },
        count("Off the toy") { seat -> becomes(seat) { it is Lying.Out && it.isShot } },
    )

    /** Whether a ball [seat] shot is [lying] so now, and was not before. */
    private fun Change<HoopsState>.becomes(seat: Seat, lying: (Lying) -> Boolean) =
        after.balls.indices.any { at -> after.balls[at].shooter == seat.index && lying(after.balls[at].lying) && !lying(before.balls[at].lying) }

    /** Alone, from when the side was left empty, since nothing can bring a ball back to it. */
    private val HoopsState.seconds: Int get() = (TICK * (settling ?: ticks)).inWholeSeconds.toInt()

    override fun view(state: HoopsState, seat: Seat): TableView {
        val isRolling = state.balls.any { it.lying is Lying.Chute || it.isRollingOut }
        val hoops = Hoops(state.balls.map { it.shown() }, state.snaps, state.hits, isRolling)

        return TableView(
            listOf(PileView(board, "Hot Hoops", PileLayout.STACK, listOf(hoops), kind = PieceKind.HOOPS)),
            notice = state.said(),
            facts = if (state.players == 1) listOf(Fact("Through", "${BALLS - state.left(0)} of $BALLS"), Fact("Time", clock(state.seconds))) else seats(state.players).map { Fact("Balls", "${state.left(it.index)}", setOf(it)) },
            holdsTaps = false,
            ask = if (state.isPlaying) "Pull your lever down and let go · drag aside to aim" else "",
        )
    }

    private fun HoopsState.said(): Notice? {
        val first = emptied?.takeIf { isOver }

        return when {
            count > 0 -> Notice("$count", isPassing = true)
            first != null && players == 1 -> Notice("gets all $BALLS through in ${clock(seconds)}!", Seat(first), Sound.CHEER)
            first != null -> Notice("has no balls left!", Seat(first), Sound.CHEER)
            said != null -> said
            snaps.sum() == 0 -> Notice("Go!", isPassing = true)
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
        is Lying.Carried -> if (lying.isToLever) Hoops.BallState.LOADING else Hoops.BallState.FREE
        Lying.Loose, is Lying.Tray, is Lying.Out -> Hoops.BallState.FREE
    },
    listOf(turned.w, turned.x, turned.y, turned.z).map { (it * Hoops.TURNED).roundToInt() },
    listOf(spins.x, spins.y, spins.z).map { (it * Hoops.SPIN).roundToInt() },
)
