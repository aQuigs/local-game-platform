package com.sqftware.gamenight.games.quickhands

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Control
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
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
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.math.pow
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val COUNT = 3

/** How many calls in a row everyone may miss before they share the win, so that a table left alone comes to an end. */
private const val MISSES = 3

private val SLOWEST = 2_500.milliseconds
private val FASTEST = 600.milliseconds
private const val QUICKENING = 0.95

/**
 * [answers] are whether each seat that has answered this call was right and in time, [outs] how many had been [cleared] as each
 * seat that is out went, and [missed] how many in a row nobody got.
 */
data class QuickHandsState(
    val players: Int,
    val controls: List<Control>,
    val seed: Long,
    val count: Int = COUNT,
    val calls: Int = 0,
    val cleared: Int = 0,
    val missed: Int = 0,
    val answers: Map<Seat, Boolean> = emptyMap(),
    val outs: Map<Seat, Int> = emptyMap(),
) {
    val call get() = controls.random(Random(seed + calls))
    val standing get() = seats(players) - outs.keys
    val isAnswered get() = answers.keys.containsAll(standing)
    val wrong get() = answers.filterValues { !it }.keys

    /** Alone there is nobody left to go on against, so a miss is the end. */
    val isMissedByAll get() = players > 1 && wrong.size == standing.size

    /** How long there is to answer. */
    val window get() = maxOf(SLOWEST * QUICKENING.pow(cleared), FASTEST)

    val isOver get() = missed == MISSES || standing.size <= if (players == 1) 0 else 1
}

/** Everyone is called to do the same thing to the same gadget, ever faster, and the last to keep up wins. */
object QuickHands : Game<QuickHandsState> {
    val shake = RuleOption.Switch("quickhands.shake", "Shake the phone", default = true)

    override val name = Skin.name
    override val wire = 72
    override val players = 1..8
    override val options = listOf(shake)
    override val medium = PieceKind.CHECKER
    override val hasHands = false
    override val takesTurns = false

    override fun howToPlay(rules: Rules) = listOf(
        "Everyone gets the same call at the same moment. Do what it says before the time is up.",
        "The calls are ${controls(rules).joinToString(" ") { Skin.call(it) }}",
        "Each call that is cleared leaves less time for the next. Make the wrong move, or none in time, and you are out.",
        "The last one standing wins. If everyone left misses the same call, they all stay in. After $MISSES of those in a row, they share the win.",
    )

    private fun controls(rules: Rules) = Control.entries.filter { it != Control.SHAKE || rules[shake] }

    override fun start(players: Int, rules: Rules, seed: Long) = QuickHandsState(players, controls(rules), seed)

    override fun choices(state: QuickHandsState, seat: Seat): List<Choice<QuickHandsState>> =
        if (seat !in state.standing || seat in state.answers) emptyList() else state.controls.map { control ->
            Move.Say(Skin.call(control)).then(prompt = state.calls) { state.answered(seat, control == state.call) }
        }

    /** A table waits a little for moves made in time to get to it, so one that was made late is told by this. */
    override fun clocked(state: QuickHandsState, seat: Seat, took: Duration) = if (took <= state.window) state else state.answered(seat, isRight = false)

    private fun QuickHandsState.answered(seat: Seat, isRight: Boolean) = copy(answers = answers + (seat to isRight))

    override fun timer(state: QuickHandsState): Duration? = state.window.takeIf { state.count == 0 && !state.isAnswered }

    override fun timeUp(state: QuickHandsState) = state.copy(answers = state.standing.associateWith { false } + state.answers)

    override fun onward(state: QuickHandsState) = when {
        state.count > 0 -> state.copy(count = state.count - 1)
        state.isAnswered -> state.next()
        else -> null
    }

    /** A beat between calls, or long enough to read who went out. */
    override fun pause(state: QuickHandsState) = if (state.count > 0 || state.wrong.isNotEmpty()) 1.seconds else state.window / 4

    private fun QuickHandsState.next(): QuickHandsState {
        val next = copy(calls = calls + 1, answers = emptyMap())

        return if (isMissedByAll) next.copy(missed = missed + 1)
        else next.copy(cleared = if (wrong.size < standing.size) cleared + 1 else cleared, missed = 0, outs = outs + wrong.associateWith { cleared })
    }

    override fun view(state: QuickHandsState, seat: Seat) = TableView(
        piles = listOf(PileView(PileId("gadget"), name, PileLayout.STACK, listOf(Skin.gadget(state.controls)), kind = PieceKind.GADGET)),
        notice = Notice(said(state), sound = heard(state)),
        facts = listOf(Fact("Cleared", "${state.cleared}")) + state.outs.map { (out, cleared) -> Fact("Out after", "$cleared", setOf(out)) },
        holdsTaps = false,
    )

    private fun said(state: QuickHandsState) = when {
        state.count > 0 -> "${state.count}"
        !state.isAnswered || state.wrong.isEmpty() -> Skin.call(state.call)
        state.isMissedByAll -> "Everyone missed. Go again!"
        else -> state.wrong.sortedBy { it.index }.joinToString(" and ", postfix = if (state.wrong.size == 1) " is out" else " are out") { it.named }
    }

    /** Nothing once a call is cleared, so that the same one again is heard anew. */
    private fun heard(state: QuickHandsState) = when {
        state.count > 0 -> null
        !state.isAnswered -> state.call.call
        else -> Sound.MISSED.takeIf { state.wrong.isNotEmpty() }
    }

    override fun outcome(state: QuickHandsState): Outcome? {
        if (!state.isOver) return null

        val out = state.outs.entries.groupBy({ it.value }, { it.key }).toSortedMap(reverseOrder()).values.map { it.toSet() }

        return Outcome(listOf(state.standing.toSet()).filter { it.isNotEmpty() } + out)
    }
}
