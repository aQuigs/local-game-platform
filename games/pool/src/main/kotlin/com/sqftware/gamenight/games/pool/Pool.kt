package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Pocket
import com.sqftware.gamenight.table.PoolTable.Reach
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.mostInARow
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.toldAsSpin
import com.sqftware.gamenight.table.wonBy
import kotlin.math.atan2
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** What one game of pool keeps beside what lies on the table, such as whose balls are whose. */
interface Kept {
    /** What whoever's turn it is has to settle before anyone shoots, if anything. */
    val asks: String?
}

/** The table with the [cue] in the hands of whoever's turn it is, at [seat], or once that has struck, so many ticks into the [shot]. */
data class PoolState<out T : Kept>(
    val rules: Rules,
    val seat: Seat,

    /** All that are still on the table, but for a cue ball [inHand]. */
    val balls: List<Ball>,
    val cue: PoolCue,
    val kept: T,
    val isBreak: Boolean = true,
    val inHand: Reach? = Reach.BEHIND_LINE,
    val shot: Shot? = null,
    val tick: Int = 0,
    val hits: List<PoolTable.Hit> = emptyList(),
    val bends: Map<Int, List<PoolTable.Bend>> = emptyMap(),

    /** What was wrong with the last shot, if anything. */
    val foul: String? = null,
    val winner: Seat? = null,
    val said: Notice? = null,
) {
    val isRolling: Boolean get() = shot != null

    val isAiming: Boolean get() = !isRolling && kept.asks == null && winner == null

    /** The numbers of the object balls that are left, from the lowest. */
    val left: List<Int> get() = balls.map { it.number }.filter { it != 0 }.sorted()
}

/**
 * Pool, whichever game of it is played on the table: a break, then shots at the balls that may be hit first. The host rolls the balls. Whoever's turn it is has the cue, which
 * their own screen moves and says here how it is held, for all to see how they line up, and is only checked. A game of it says how the balls are racked, which of them may be
 * hit, and what a shot comes to.
 */
abstract class Pool<T : Kept>(private val fresh: T) : Game<PoolState<T>> {
    val board = PileId("table")

    override val players = 2..2
    override val category = GameCategory.COORDINATION
    override val hasHands = false

    /** What has to be called, as [calling] has it. */
    abstract val callOption: RuleOption.Pick

    internal abstract fun racked(seed: Long): List<Ball>

    /** Those that whoever's turn it is may hit first. */
    internal abstract fun PoolState<T>.targets(): List<Int>

    /** The only one that they may, where the table is to show which that is. */
    protected open fun PoolState<T>.first(): Int? = null

    /** Those that they may call, where they have to call what they sink. */
    protected abstract fun PoolState<T>.calls(): List<Int>

    /** Those that come back on the table before the next shot. */
    protected abstract fun PoolState<T>.missing(): List<Int>

    /** What they may say, in answer to what the game [asks][Kept.asks], or else instead of a shot. */
    protected abstract fun PoolState<T>.sayings(): List<Choice<PoolState<T>>>

    /** Once all lie still, with what [shot] comes to by the rules. */
    protected abstract fun PoolState<T>.judged(shot: Shot): PoolState<T>

    protected abstract fun PoolState<T>.facts(): List<Fact>

    /** What is left on the table, in words. */
    protected abstract fun PoolState<T>.described(): String

    /** What whoever's turn it is tries to do. */
    protected abstract fun PoolState<T>.goal(): String

    override fun start(players: Int, rules: Rules, seed: Long): PoolState<T> = opened(rules, Seat(Random(seed).nextInt(players)), seed)

    /** With the balls racked for that seat to break. */
    protected fun opened(rules: Rules, breaks: Seat, seed: Long): PoolState<T> = PoolState(rules, breaks, racked(seed), PoolCue(breaks), fresh, said = Notice("breaks", breaks)).toAim()

    override fun choices(state: PoolState<T>, seat: Seat): List<Choice<PoolState<T>>> = when {
        seat != state.seat || state.isRolling || state.winner != null -> emptyList()
        state.kept.asks != null -> state.sayings()
        else -> state.sayings() + Move.Hold(board).then { state.held(it.held as? PoolCue) }
    }

    override fun onward(state: PoolState<T>) = state.shot?.let { state.rolledOn(it) }

    override fun pause(state: PoolState<T>) = TICK.seconds

    /** Whatever ball it names, since one that may not be called is not. */
    private fun PoolState<T>.canHold(told: PoolCue) = told.seat == seat && told.isHeldRight && (inHand == null || table.isFree(told.at))

    /** With the cue as its holder says they hold it, where they can. Once it is struck, all it takes to set the balls rolling is there. */
    private fun PoolState<T>.held(told: PoolCue?): PoolState<T> {
        if (told == null || !canHold(told)) return this
        val cueBall = balls.firstOrNull { it.number == 0 } ?: Ball(0, told.at)
        val held = told.with(cueBall.at)
        if (!held.isStruck) return copy(cue = held)

        val lying = balls - cueBall + cueBall.struckWith(held)

        return copy(
            balls = lying,
            cue = table.struck(held),
            shot = Shot(targets(), inHand == Reach.BEHIND_LINE, lying.frozen()),
            tick = 0,
            hits = emptyList(),
            bends = emptyMap(),
            foul = null,
            said = null,
        )
    }

    private fun PoolState<T>.rolledOn(shot: Shot): PoolState<T> {
        val roll = balls.rolled()
        // Heard as the cue has come to the ball, which it does while the table is seen as it was struck
        val strike = if (tick == 0) listOf(PoolTable.Hit(PoolTable.On.CUE, 0, PoolTable.On.CUE.loudness(balls.last().speed.length))) else emptyList()
        val on = copy(balls = roll.balls, tick = tick + 1, hits = strike + roll.hits, bends = roll.bends)
        val now = shot.on(roll)

        return if (roll.balls.any(Ball::isMoving)) on.copy(shot = now) else on.copy(shot = null, inHand = null).judged(now)
    }

    /** Whether the ball that was called went where it was. */
    protected fun PoolState<T>.hasSunkCall(shot: Shot): Boolean = shot.sunk.any { (ball, pocket) -> ball == cue.ball && pocket.ordinal == cue.pocket }

    /** Whether a [ball] that has to be called went where it was, if anything has to be. */
    protected fun PoolState<T>.isAsCalled(ball: Int, shot: Shot): Boolean = rules[callOption] == NOTHING || cue.ball == ball && hasSunkCall(shot)

    /** What is said of a shot whose balls did not fall as they were called. */
    protected fun PoolState<T>.uncalled(shot: Shot): String = if (cue.ball in shot.made) "sinks the ${cue.ball}, but in the wrong pocket" else "sinks the ${shot.made.first()} without calling it"

    /** With the next shot [to] that seat, and the cue ball [inHand] as far as that, if at all. */
    protected fun PoolState<T>.handed(to: Seat, said: Notice?, kept: T = this.kept, inHand: Reach? = null, foul: String? = null): PoolState<T> {
        val lying = if (inHand == null) balls else balls.filter { it.number != 0 }

        return copy(
            seat = to,
            balls = missing().fold(lying, List<Ball>::withSpotted),
            kept = kept,
            isBreak = false,
            inHand = inHand,
            foul = foul,
            said = said,
        ).toAim()
    }

    /** With the cue in the hands of whoever is next, at the nearest ball that they may hit, and a cue ball in hand near where it is shot from. */
    private fun PoolState<T>.toAim(): PoolState<T> {
        val from = balls.firstOrNull { it.number == 0 }?.at ?: table.holding(Vector(0.0, PoolTable.HEAD_STRING))
        val targets = targets()
        val ahead = balls.filter { it.number in targets }.minByOrNull { (it.at - from).length }?.let { it.at - from }

        return copy(cue = PoolCue(seat, if (ahead == null) 0 else PoolCue.toward(atan2(ahead.x, ahead.y))).with(from))
    }

    private val PoolState<T>.table
        get() = PoolTable(
            balls.map { PoolTable.Ball(it.number, PoolTable.fine(it.at.x), PoolTable.fine(it.at.y), -PoolTable.fine(it.fallen), it.turned.told, it.spins.toldAsSpin, bends[it.number].orEmpty()) },
            tick,
            hits,
            inHand.takeIf { isAiming },
            calls = if (isAiming && !isBreak) calls() else emptyList(),
            hasLine = rules[lineOption],
            strays = rules[strayOption],
            first = if (isRolling || winner != null) null else first(),
        )

    override fun view(state: PoolState<T>, seat: Seat): TableView = TableView(
        listOf(PileView(board, "Pool table with ${state.described()}", PileLayout.STACK, listOf(state.cue, state.table), kind = PieceKind.POOL_TABLE)),
        state.said,
        facts = state.facts(),
        // Nobody shoots by mistake
        holdsTaps = state.kept.asks != null,
        ask = when {
            seat != state.seat || state.isRolling || state.winner != null -> ""
            state.kept.asks != null -> state.kept.asks.orEmpty()
            state.isBreak -> "Break: place the cue ball behind the line"
            state.inHand == Reach.BEHIND_LINE -> "Ball in hand: place it behind the line"
            state.inHand != null -> "Ball in hand: place it anywhere"
            else -> state.goal()
        },
    )

    override fun outcome(state: PoolState<T>): Outcome? = state.winner?.let { wonBy(setOf(it)) }

    override val stats: Stats<PoolState<T>> = Stats(
        sum("Balls sunk") { seat -> if (before.isRolling && before.seat == seat) before.left.size - after.left.size else 0 },
        mostInARow("Most shots in a row") { seat -> if (before.isRolling && !after.isRolling && before.seat == seat) (after.winner ?: after.seat) == seat else null },
        count("Fouls") { seat -> before.isRolling && before.seat == seat && after.foul != null },
        totals = listOf(Total("shot") { if (!before.isRolling && after.isRolling) 1 else 0 }),
    )

    /** As if these were all that is left on a table, with the cue ball first, for a picture or a test. */
    internal fun lying(cueBall: Vector, vararg balls: Pair<Int, Vector>, rules: Rules = Rules.DEFAULT, kept: T = fresh): PoolState<T> = PoolState(
        rules,
        Seat(0),
        listOf(Ball(0, cueBall)) + balls.map { (number, at) -> Ball(number, at) },
        PoolCue(Seat(0)).with(cueBall),
        kept,
        isBreak = false,
        inHand = null,
    )

    /** As its shooter says the cue is held. */
    internal fun PoolState<T>.hold(cue: PoolCue): PoolState<T> = Move.Hold(board, cue).let { made -> choices(this, seat).single { it.move.covers(made) }.effect(made) }

    internal fun PoolState<T>.shoot(ball: Int, pocket: Pocket, fast: Int = 1750, above: Int = 0): PoolState<T> = hold(aimedAt(ball, pocket).copy(fast = fast, above = above))

    /** As the balls roll, up to where they all lie still. */
    internal fun PoolState<T>.rolls(): Sequence<PoolState<T>> = generateSequence(this, ::onward)

    companion object {
        val lineOption = RuleOption.Switch("pool.line", "Aiming line", default = true)

        /** How much a push off its line counts, in hundredths. */
        const val HIGH = 100
        const val LOW = 25
        const val OFF = 0
        val strayOption = RuleOption.Pick("pool.stray", "Shot inaccuracy", listOf(HIGH, LOW, OFF), HIGH, words = mapOf(HIGH to "High", LOW to "Low", OFF to "Off"))

        val missOption = RuleOption.Switch("pool.miss", "Table scratch if you miss your ball", default = true)
        val cushionOption = RuleOption.Switch("pool.cushion", "Table scratch if no cushion is hit", default = true)

        const val EVERY = 2
        const val ONLY_LAST = 1
        const val NOTHING = 0

        /** What has to be called in a game that ends with the [last] ball. */
        internal fun calling(key: String, last: Int, default: Int) =
            RuleOption.Pick(key, "Call your shots", listOf(EVERY, ONLY_LAST, NOTHING), default, words = mapOf(EVERY to "All", ONLY_LAST to "Only the $last", NOTHING to "None"))
    }
}

/** The cue held so that the cue ball sends that ball to the [pocket], where nothing is in the way. */
internal fun PoolState<*>.aimedAt(ball: Int, pocket: Pocket): PoolCue {
    val at = balls.first { it.number == ball }.at
    val way = at - (pocket.mouth - at).to(2 * PoolTable.BALL) - balls.first { it.number == 0 }.at

    return cue.copy(toward = PoolCue.toward(atan2(way.x, way.y)))
}
