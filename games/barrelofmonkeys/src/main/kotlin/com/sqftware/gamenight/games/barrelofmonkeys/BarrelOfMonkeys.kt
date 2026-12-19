package com.sqftware.gamenight.games.barrelofmonkeys

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.Monkeys.Companion.ALL
import com.sqftware.gamenight.table.Monkeys.Companion.TIPPED
import com.sqftware.gamenight.table.Monkeys.Companion.finger
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.clock
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The barrel takes so many ticks to tip and as many to stand again, and lets a monkey out every so many between. */
private const val TIPS = 10
private const val EACH = 2
private const val POURED = TIPS + ALL * EACH

/** How many ticks what is left of a chain hangs after a monkey dropped, for everyone to see what still does, before it scores and is put down. */
internal const val HANGS = 30

/** How many ticks after its finger last moved a chain hangs still for good, so that nothing more comes of it until the finger moves again. */
private const val STILLS = 20 * SECOND

/** What alone is called hooking all twelve within so many minutes, on Lakeside's sheet of rules. */
private val GRADES = listOf("Exceptional!", "Excellent!", "Very good!", "Good!", "Fair.")

/**
 * The [toy] in the [turn] of that number, so many ticks into the [pour] that starts the game. Once a monkey has dropped, what is left of the chain
 * [hangs] so many ticks more, and once the turn is over it has [scored]. A finger that [isPressed] has yet to lift before it can pick up a
 * monkey. [ticks] have gone by since the pour, and the finger last [moved] after so many.
 */
data class BarrelState(
    val scores: List<Int>,
    val seed: Long,
    val toy: Toy = Toy(),
    val pour: Int? = 0,
    val turn: Int = 0,
    val isPressed: Boolean = false,
    val scored: Int? = null,
    val hangs: Int = 0,
    val ticks: Int = 0,
    val moved: Int = 0,
) {
    val seat: Seat get() = Seat(turn % scores.size)

    val isAlone: Boolean get() = scores.size == 1

    /** Whether its seat may pick up a monkey or carries the chain. */
    val isPlayed: Boolean get() = pour == null && scored == null && hangs == 0

    /** Won with all twelve on one chain, or with twelve points once everything lies again. */
    val isOver: Boolean get() = scored == ALL || (!isAlone && !toy.isAloft && scores.max() >= ALL)

    val totals: Scores get() = scores.indices.associate { setOf(Seat(it)) to scores[it] }

    /** How far the barrel is tipped. */
    val tip: Int get() = pour?.let { TIPPED * minOf(it, TIPS, POURED + TIPS - it).coerceAtLeast(0) / TIPS } ?: 0

    fun ticked(catches: Boolean = true) = copy(toy = toy.ticked(catches), ticks = ticks + 1)
}

/** Barrel of Monkeys, as Milton Bradley sold it: take turns picking up a chain of monkeys, arm in arm, for a point each until one drops. */
object BarrelOfMonkeys : Game<BarrelState> {
    val pile = PileId("board")

    override val name = "Barrel of Monkeys"
    override val wire = 138
    override val players = 1..6
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.BOARD
    override val hasHands = false
    override val hasChoices = false

    override fun howToPlay(rules: Rules) = listOf(
        "Make the longest chain of monkeys you can, hooked arm in arm.",
        "On your turn, touch a monkey to pick it up by the nearer arm. Lower its other arm onto the arm of a monkey that lies there to hook that one too, and keep going. A hook catches only once it's nearly still.",
        "Keep your finger down: letting go drops the chain, and scores nothing. In a browser, hold the mouse button down.",
        "Carry the chain with care. A jerk or a hard swing makes a hook slip, sooner where it caught only by its tip. When a monkey drops, your turn is over, and you score a point for each monkey still on your chain once it has stopped swinging.",
        "The monkeys lie where they fall. The first to $ALL points wins, so a chain of all $ALL wins at once.",
        "Alone, hook all $ALL against the clock: 1 minute or less is exceptional, 2 excellent, 3 very good, 4 good and 5 fair. A drop puts your chain down, and the clock runs on.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) = BarrelState(List(players) { 0 }, seed)

    /**
     * The pour, then after each turn the fall of what dropped and of the chain that is put down, through which nobody can pick up a monkey. Each
     * step after the pour is a tick, for the clock of one who plays alone.
     */
    override fun onward(state: BarrelState): BarrelState? = when {
        state.pour != null -> state.poured(state.pour)
        state.hangs > 0 -> state.ticked(catches = false).run { if (hangs > 1) copy(hangs = hangs - 1) else putDown(toy.chain.size) }
        state.scored == null || state.isOver -> null
        state.toy.isAloft -> state.ticked()
        else -> state.ticked().copy(turn = state.turn + 1, scored = null, isPressed = false)
    }

    override fun pause(state: BarrelState): Duration = TICK.seconds

    /** Alone, the clock counts even while nothing is held. With others, a chain whose finger keeps still is stepped only until it hangs still. */
    override fun timer(state: BarrelState): Duration? =
        TICK.seconds.takeIf { state.isPlayed && (state.isAlone || state.toy.hand != null && state.ticks - state.moved < STILLS) }

    override fun showsTimer(state: BarrelState) = false

    override fun isDeadline(state: BarrelState) = false

    override fun choices(state: BarrelState, seat: Seat): List<Choice<BarrelState>> =
        if (seat != state.seat || !state.isPlayed) emptyList() else listOf(Move.Hold(pile).then { made -> state.held(made) })

    /** Only the first press since the finger last lifted picks up a monkey, so one that missed does not slide onto an arm. */
    private fun BarrelState.held(hold: Move.Hold): BarrelState = when {
        !hold.isHeld -> if (toy.hand == null) copy(isPressed = false) else putDown(0)
        toy.hand != null -> copy(toy = toy.carried(finger(hold)), moved = ticks)
        isPressed -> this
        else -> copy(toy = toy.grabbed(finger(hold)), isPressed = true, moved = ticks)
    }

    override fun timeUp(state: BarrelState): BarrelState {
        val now = state.ticked()

        return when {
            now.toy.isWhole -> now.scoring(ALL)
            now.toy.drops > state.toy.drops -> now.copy(hangs = HANGS)
            else -> now
        }
    }

    private fun BarrelState.scoring(points: Int) = copy(scores = scores.with(seat, scores[seat.index] + points), scored = points, hangs = 0)

    private fun BarrelState.putDown(points: Int) = copy(toy = toy.letGo()).scoring(points)

    private fun BarrelState.poured(at: Int): BarrelState {
        val out = (at - TIPS).takeIf { it >= 0 && it % EACH == 0 && it < ALL * EACH }?.div(EACH)
        val toy = (if (out == null) toy else toy.poured(out, Random(seed + out))).ticked()

        return copy(toy = toy, pour = (at + 1).takeUnless { at >= POURED + TIPS && !toy.isAloft })
    }

    override fun view(state: BarrelState, seat: Seat): TableView {
        val toy = state.toy.shown(state.tip)
        val time = clock(state.ticks / SECOND)

        return TableView(
            listOf(PileView(pile, "${state.toy.chain.size} on the chain, ${state.toy.lying.size} on the table", PileLayout.STACK, listOf(toy), kind = PieceKind.MONKEYS)),
            notice = when (state.scored) {
                null -> Notice("A monkey dropped!").takeIf { state.hangs > 0 }
                ALL -> if (state.isAlone) Notice("All $ALL in $time. ${GRADES.getOrElse((state.ticks - 1) / (60 * SECOND)) { "" }}".trim(), sound = Sound.CHEER) else Notice("has all $ALL!", state.seat, Sound.CHEER)
                0 -> Notice("lets go of the chain", state.seat)
                else -> Notice(if (state.isAlone) "A monkey dropped!" else "A monkey dropped! ${state.seat.named} scores ${state.scored}")
            },
            facts = if (state.isAlone) listOf(Fact("Time", time)) else state.totals.facts("Points") + Fact("To win", "$ALL"),
            holdsTaps = false,
            ask = when {
                !state.isPlayed || seat != state.seat -> ""
                state.toy.hand == null -> "Pick up a monkey by an arm"
                else -> "Hook the next monkey by its arm"
            },
        )
    }

    override fun outcome(state: BarrelState): Outcome? = if (state.isOver) placedByHighest(state.scores.size) { state.scores[it.index] } else null

    override val stats: Stats<BarrelState> = Stats(
        most("Longest chain") { seat -> after.toy.chain.size.takeIf { it > 0 && seat == after.seat } },
        count("Drops") { seat -> seat == after.seat && starts { it.hangs > 0 } },
        most("Time", Measure.SECONDS) { (after.ticks / SECOND).takeIf { after.isAlone && after.isOver } },
        rounds = Rounds("turn", points = BarrelState::totals) { starts { it.scored != null } },
    )
}
