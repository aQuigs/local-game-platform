package com.sqftware.gamenight.games.perfection

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Race
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

enum class Phase {
    READY,
    RACING,

    /** Out of time, with every shape thrown out of its hole. */
    POPPED,
}

/** Everyone has the same shapes [lying] around the same tray, each where it is until it is fitted and turned so many degrees, and [landing] where it does if the tray throws it out. [ready] are the seats that wait for the others to be, [fitted] the shapes that each has in their holes, and [took] is how long each that fitted them all needed. */
data class PerfectionState(val lying: Map<Shape, Int>, val landing: Map<Shape, PilePlace.Cell>, val fitted: List<Set<Shape>>, val ready: Set<Seat> = emptySet(), val phase: Phase = Phase.READY, val took: Map<Seat, Duration> = emptyMap()) {
    val isEveryoneDone get() = fitted.all { it.size == lying.size }

    /** Those that [seat] has still to fit. */
    fun left(seat: Seat) = lying.keys - fitted[seat.index]

    internal fun readied(seat: Seat) = copy(ready = ready + seat).run { if (ready.size == fitted.size) copy(phase = Phase.RACING) else this }
}

/** Perfection: a race to fit every shape into its hole before the time is up and the tray throws them all out. */
object Perfection : Game<PerfectionState> {
    internal val time = 60.seconds

    override val name = "Perfection"
    override val players = 1..6
    override val options = listOf(showMoves)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25)
    // Each has a tray that only they see, or they could copy one another
    override val hasHands = true
    override val takesTurns = false
    // Each fits pieces into a tray of their own, which every seat is shown under the same names
    override val isWatched = false
    override val movesStandAlone = true
    override val wire = 78

    internal val go = Move.Say("Start")

    // Short, as every shape may be tried in every hole
    internal fun spot(shape: Shape) = PileId("s${shape.ordinal}")
    internal fun hole(shape: Shape) = PileId("h${shape.ordinal}")

    internal fun fit(shape: Shape, into: Shape = shape) = Move.Play(spot(shape), listOf(0), hole(into))

    override fun howToPlay(rules: Rules) = paragraphs(
        "Fit all ${Shape.entries.size} shapes into their holes before time runs out... or POP! goes Perfection.",
        "Everyone has the same tray and races at once. When you're all ready, the timer starts.",
        "Tap a shape and then its hole, or drag it there. Each shape fits only one hole.",
        "The shapes are thrown down any way around, and tipped over. One that you pick lies flat, and it turns to fit its hole by itself.",
        "The first to fit them all wins, and the rest play on for the other places. You can also play alone, against the timer.",
        "You have ${time.inWholeSeconds} seconds. Then the trays of anyone not done pop up and throw out every shape in them, and they place by how many they had fitted.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): PerfectionState {
        val random = Random(seed)

        return PerfectionState(Shape.entries.shuffled(random).associateWith { random.nextInt(360) }, Shape.entries.associateWith { anywhere(random) }, List(players) { emptySet() })
    }

    override fun choices(state: PerfectionState, seat: Seat): List<Choice<PerfectionState>> = when (state.phase) {
        // For as long as it takes them all, since a race that starts without someone costs them its time
        Phase.READY -> if (seat in state.ready) emptyList() else listOf(go.then { state.readied(seat) })
        Phase.RACING -> state.left(seat).map { shape ->
            fit(shape).then(prompt = Phase.RACING) { state.copy(fitted = state.fitted.with(seat, state.fitted[seat.index] + shape)) }
        }
        Phase.POPPED -> emptyList()
    }

    override fun tries(state: PerfectionState, seat: Seat): List<Try> {
        if (state.phase != Phase.RACING) return emptyList()

        val left = state.left(seat)

        return left.flatMap { shape -> left.map { into -> Try(fit(shape, into)) { "That doesn't fit" } } }
    }

    /** Only a last shape can come before another's. */
    override fun isContested(state: PerfectionState) = state.fitted.any { it.size == state.lying.size - 1 }

    override fun clocked(state: PerfectionState, seat: Seat, took: Duration) = if (state.left(seat).isEmpty()) state.copy(took = state.took + (seat to took)) else state

    override fun timer(state: PerfectionState) = time.takeIf { state.phase == Phase.RACING }

    // Their dial stopped when they fitted the last shape
    override fun showsTimerTo(state: PerfectionState, seat: Seat) = state.left(seat).isNotEmpty()

    override fun timeUp(state: PerfectionState) = state.copy(phase = Phase.POPPED)

    override fun outcome(state: PerfectionState) =
        if (state.phase == Phase.POPPED || state.isEveryoneDone) placedByHighest(state.fitted.size, Tiebreaker("less time") { -(state.took[it] ?: time).inWholeMilliseconds.toInt() }) { state.fitted[it.index].size } else null

    override val stats: Stats<PerfectionState> = Stats(
        atTheEnd("Shapes fitted") { seat -> fitted[seat.index].size },
        count("Fitted first") { seat -> after.fitted.size > 1 && (after.fitted[seat.index] - before.fitted.flatten().toSet()).isNotEmpty() },
        race = Race("Shapes fitted", points = { state -> seats(state.fitted.size).associate { setOf(it) to state.fitted[it.index].size } }) { it.phase != Phase.READY },
    )

    override fun view(state: PerfectionState, seat: Seat): TableView {
        val left = state.left(seat)
        val isPopped = state.phase == Phase.POPPED && left.isNotEmpty()

        val loose = state.lying.toList().zip(SPOTS) { (shape, turn), place ->
            when {
                shape in left -> pile(spot(shape), "", shape.thrown(turn), place)
                // It looks as it did in its hole, for it to be seen flying from there
                isPopped -> pile(spot(shape), "", shape.token, state.landing.getValue(shape))
                else -> pile(spot(shape), "", null, place)
            }
        }

        return TableView(
            listOf(Panel(PanelMake.DIAL, "${state.read(seat)}").at(DIAL, PileId("dial"), "Timer")) +
                Shape.entries.map { pile(hole(it), "${it.word} hole", if (isPopped || it in left) null else it.token, it.hole) } +
                loose,
            state.said(),
            seats(state.fitted.size).map { Fact("Fitted", "${state.fitted[it.index].size}", setOf(it)) },
            holdsTaps = false,
            board = PrintedBoard.PERFECTION,
            ticks = 1_000.takeIf { timer(state) != null && showsTimerTo(state, seat) },
        )
    }

    /** How many seconds [seat]'s dial stands at while it doesn't turn. A game cut short can leave [took] longer than the timer. */
    private fun PerfectionState.read(seat: Seat) = (took[seat] ?: if (phase == Phase.POPPED) time else Duration.ZERO).coerceAtMost(time).inWholeSeconds

    private fun pile(id: PileId, label: String, token: Token?, place: PilePlace) = PileView(id, label, PileLayout.STACK, listOfNotNull(token), place, kind = PieceKind.TOKEN)

    private fun PerfectionState.said(): Notice? {
        val best = outcome(this)?.places?.first() ?: return lastDone()
        val first = best.first()
        val most = fitted[first.index].size
        val how = took[first]?.let { "in ${it.inWholeSeconds} seconds" } ?: "with $most fitted"
        val isPopped = phase == Phase.POPPED
        val (pop, sound) = if (isPopped) "Pop! " to Sound.TWANG else "" to Sound.CHEER
        val text = when {
            fitted.size == 1 && isPopped -> "${pop}You fitted $most"
            fitted.size == 1 -> "Perfection $how!"
            best.size > 1 -> "${pop}It's a tie at $most"
            else -> "$pop${first.named} wins $how"
        }

        return Notice(text, sound = sound)
    }

    /** The last to have fitted them all, while others play on. */
    private fun PerfectionState.lastDone() = took.entries.maxByOrNull { it.value }?.let { Notice("fits them all in ${it.value.inWholeSeconds} seconds!", it.key, Sound.CHEER) }

    private val DIAL = bare(17, 3, 15, 15)
}
