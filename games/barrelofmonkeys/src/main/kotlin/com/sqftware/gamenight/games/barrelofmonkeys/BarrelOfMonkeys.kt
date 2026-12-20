package com.sqftware.gamenight.games.barrelofmonkeys

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Monkeys.Companion.ALL
import com.sqftware.gamenight.table.Monkeys.Companion.TICK
import com.sqftware.gamenight.table.Monkeys.Companion.TIPPED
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
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.poured
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.ticked
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The barrel takes so many ticks to tip and as many to stand again, and lets a monkey out every so many between. */
private const val TIPS = 10
private const val EACH = 2
private const val POURED = TIPS + ALL * EACH

/** What alone is called hooking all twelve within so many minutes, on Lakeside's sheet of rules. */
private val GRADES = listOf("Exceptional!", "Excellent!", "Very good!", "Good!", "Fair.")

/**
 * The [toy] as whoever holds it last had it, or as it has gone on by itself since, in the [turn] of that number, or so many ticks into the
 * [pour] that starts the game. Alone, so many [seconds] have gone by since that.
 */
data class BarrelState(val scores: List<Int>, val seed: Long, val toy: Monkeys = Monkeys(emptyList()), val pour: Int? = 0, val turn: Int = 0, val seconds: Int = 0) {
    val seat: Seat get() = Seat(turn % scores.size)

    val isAlone: Boolean get() = scores.size == 1

    /** Whether its seat has had all twelve on one chain. */
    val hasAll: Boolean get() = toy.isWhole || toy.kept == ALL

    val best: Int get() = scores.max()

    /** Alone, once all twelve were on one chain. With others, once someone has twelve points and everyone has had as many turns. */
    val isOver: Boolean get() = toy.isAtRest && toy.kept != null && (if (isAlone) hasAll else best >= ALL && seat.index == scores.lastIndex)

    /** Whether its seat holds the toy. */
    val isPlayed: Boolean get() = pour == null && toy.isOpen

    val totals: Scores get() = scores.indices.associate { setOf(Seat(it)) to scores[it] }

    /** How far the barrel is tipped. */
    val tip: Int get() = pour?.let { TIPPED * minOf(it, TIPS, POURED + TIPS - it).coerceAtLeast(0) / TIPS } ?: 0
}

/**
 * Barrel of Monkeys, as Milton Bradley sold it: take turns picking up a chain of monkeys, arm in arm, for a point each until one drops. Whoever's
 * turn it is has the toy in hand, so their own screen moves it and says here what became of it, which is only checked. Once a monkey drops, the
 * chain is let go or all twelve hang, they can do no more with it, and it goes on here by itself, whatever becomes of their line.
 */
object BarrelOfMonkeys : Game<BarrelState> {
    val pile = PileId("board")

    override val name = "Barrel of Monkeys"
    override val wire = 144
    override val players = 1..6
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(700)
    override val hasHands = false
    override val hasChoices = false

    override fun howToPlay(rules: Rules) = paragraphs(
        "Make the longest chain of monkeys you can, hooked arm in arm.",
        "On your turn, touch a monkey to pick it up by the nearer arm, and lift it clear of the rest. Then hook the next one with its free hand, which is open at the top left: bring it down to the right of an arm, slide it left under the arm, and lift.",
        "A hook takes an arm only through its opening. From above or from the side it just bumps into the arms that lie there, and dragging it against one can tip your last monkey off.",
        "Keep your finger down: letting go drops the chain, and scores nothing. In a browser, hold the mouse button down.",
        "Carry the chain with care: a jerk or a hard swing makes a monkey slide off its hook. When one drops, your turn is over, and you score a point for each monkey still on your chain once it has stopped swinging.",
        "The monkeys lie where they fall. Once someone has $ALL points, everyone still to play in that round gets their turn. Then the most points win.",
        "Alone, hook all $ALL against the clock: 1 minute or less is exceptional, 2 excellent, 3 very good, 4 good and 5 fair. A drop puts your chain down, and the clock runs on.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) = BarrelState(List(players) { 0 }, seed)

    /** The pour and what the toy does once its holder can do no more, a tick at a time, for a point each that the chain kept as it is put down, and the next turn once everything lies again. */
    override fun onward(state: BarrelState): BarrelState? = when {
        state.pour != null -> state.poured(state.pour)
        state.toy.isOpen || state.isOver -> null
        state.toy.isAtRest -> state.copy(toy = state.toy.copy(kept = null), turn = state.turn + 1)
        else -> state.toy.ticked().let { next -> state.copy(toy = next, scores = state.scores.with(state.seat, state.scores[state.seat.index] + (next.kept?.takeIf { state.toy.kept == null } ?: 0))) }
    }

    override fun pause(state: BarrelState): Duration = TICK.seconds

    /** Alone, the clock counts the seconds, whatever is held, until all twelve hang. */
    override fun timer(state: BarrelState): Duration? = 1.seconds.takeIf { state.isAlone && state.pour == null && !state.hasAll }

    override fun showsTimer(state: BarrelState) = false

    override fun isDeadline(state: BarrelState) = false

    override fun timeUp(state: BarrelState) = state.copy(seconds = state.seconds + 1)

    /** The toy is as its holder says it is now, where that can have come of how it was. */
    override fun choices(state: BarrelState, seat: Seat): List<Choice<BarrelState>> =
        if (seat != state.seat || !state.isPlayed) emptyList() else listOf(Move.Hold(pile).then { made -> (made.held as? Monkeys)?.takeIf { it.follows(state.toy) }?.let { state.copy(toy = it) } ?: state })

    private fun BarrelState.poured(at: Int): BarrelState {
        val out = (at - TIPS).takeIf { it >= 0 && it % EACH == 0 && it < ALL * EACH }?.div(EACH)
        val next = (if (out == null) toy else toy.poured(Random(seed + out))).ticked()

        return copy(toy = next, pour = (at + 1).takeUnless { at >= POURED + TIPS && next.isAtRest })
    }

    override fun view(state: BarrelState, seat: Seat): TableView {
        val toy = state.toy.copy(tip = state.tip)
        val time = clock(state.seconds)

        return TableView(
            listOf(PileView(pile, "${toy.hanging} on the chain, ${toy.monkeys.size - toy.hanging} on the table", PileLayout.STACK, listOf(toy), kind = PieceKind.MONKEYS)),
            notice = when {
                state.hasAll -> if (state.isAlone) Notice("All $ALL in $time. ${GRADES.getOrElse((state.seconds - 1) / 60) { "" }}".trim(), sound = Sound.CHEER) else Notice("has all $ALL!", state.seat, Sound.CHEER)
                toy.kept == 0 -> Notice("lets go of the chain", state.seat)
                toy.kept != null && !state.isAlone -> Notice("A monkey dropped! ${state.seat.named} scores ${toy.kept}")
                toy.kept != null || toy.hangs > 0 -> Notice("A monkey dropped!")
                else -> null
            },
            facts = if (state.isAlone) listOf(Fact("Time", time)) else state.totals.facts("Points") + if (state.best < ALL) Fact("To win", "$ALL") else Fact("Last round, to beat", "${state.best}"),
            holdsTaps = false,
            ask = when {
                seat != state.seat || !state.isPlayed -> ""
                toy.hand == null -> "Pick up a monkey by an arm"
                !toy.isClear -> "Lift the chain clear of the rest"
                else -> "Bring the hook up under an arm"
            },
        )
    }

    override fun outcome(state: BarrelState): Outcome? = if (state.isOver) placedByHighest(state.scores.size) { state.scores[it.index] } else null

    override val stats: Stats<BarrelState> = Stats(
        most("Longest chain") { seat -> after.toy.hanging.takeIf { it > 0 && seat == after.seat } },
        count("Drops") { seat -> seat == after.seat && starts { it.toy.hangs > 0 && !it.toy.isWhole } },
        most("Time", Measure.SECONDS) { after.seconds.takeIf { after.isAlone && after.isOver } },
        rounds = Rounds("turn", points = BarrelState::totals) { starts { it.toy.kept != null } },
    )
}
