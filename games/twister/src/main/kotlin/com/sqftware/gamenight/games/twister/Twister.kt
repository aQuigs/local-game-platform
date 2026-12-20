package com.sqftware.gamenight.games.twister

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Finger
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Mat.Call
import com.sqftware.gamenight.table.Mat.Fingertip
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** As long as the arrow takes to come to rest on a screen, which shows the call only then, and how long a player then has to land the finger called. */
private val SPIN = 1200.milliseconds
private val CALL = 20.seconds

/** The fingers whose quarters of the spinner follow one another clockwise from straight up, and the colors around each quarter, clockwise too. */
private val QUARTERS = listOf(Finger.MIDDLE, Finger.PINKY, Finger.RING, Finger.INDEX)
private val AROUND = listOf(Dye.RED, Dye.GREEN, Dye.YELLOW, Dye.BLUE)

/** How far from the middle of its dot the arrow may come to rest, in degrees. */
private const val OFF = 7

/** The [mat] after so many [spins], while its arrow [isSpinning] still, and once someone is [out], who let go unless they [ranOutOfTime]. */
data class TwisterState(val mat: Mat, val spins: Int, val isSpinning: Boolean, val seed: Long, val out: Seat? = null, val ranOutOfTime: Boolean = false)

/** The dots of [dye] that no finger is on. */
internal fun List<Fingertip?>.free(dye: Dye): List<Int> = indices.filter { Mat.colorOf(it) == dye && this[it] == null }

/**
 * The arrow spun for [turn] the [spins]th time, again and again until it stops on a color with a dot free, as the referee spins again, and where
 * it comes to rest on that color in the finger's quarter.
 */
internal fun spin(held: List<Fingertip?>, turn: Seat, seed: Long, spins: Int): Mat {
    val random = Random(seed + spins)
    val call = generateSequence { Call(Finger.entries.random(random), Mat.colors.random(random)) }.first { (_, dye) -> held.free(dye).isNotEmpty() }
    val degrees = 90 * QUARTERS.indexOf(call.finger) + 90.0 / AROUND.size * (AROUND.indexOf(call.dye) + 0.5) + random.nextInt(-OFF, OFF + 1)

    return Mat(held, turn, call, degrees.roundToInt())
}

/**
 * Twister on one phone lying flat between two players, its screen the mat: each spin calls a finger of one of them, in turn, to put on a free dot
 * of a color, and whoever lets go of any other, or takes too long, is out.
 */
object Twister : Game<TwisterState> {
    override val name = "Twister"
    override val players = 2..2
    override val options = emptyList<Nothing>()
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(6, deal = 3)
    override val hasHands = false
    override val isPlayedOnTheHost = true
    override val wire = 133

    val board = PileId("board")

    override fun howToPlay(rules: Rules) = paragraphs(
        "Twister for two, on one phone lying flat between you, an end toward each of you. Play with one hand: your index, middle, ring and pinky fingers, never your thumb. No fingers start on the mat.",
        "Each spin is for one of you in turn, and calls one of your fingers and a color. Put that finger on a free dot of that color within ${CALL.inWholeSeconds} seconds. If it's already on the mat, move it to another dot of that color, even if it's on that color already.",
        "Only one finger fits on a dot. Where every dot of the color is covered, the arrow is spun again.",
        "Lift any other finger, or run out of time, and you're out: the other player wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) = TwisterState(spin(List(Mat.DOTS) { null }, Seat(0), seed, spins = 1), spins = 1, isSpinning = true, seed)

    override fun choices(state: TwisterState, seat: Seat): List<Choice<TwisterState>> = with(state) {
        val downs = if (isSpinning || mat.turn != seat) emptyList() else mat.held.free(mat.call.dye).map { dot -> Move.Touch(board, dot).then { landed(dot) } }
        // The arrow can be read before it has come to rest, so the finger it calls may go by then
        val lifts = mat.held.indices.filter { mat.held[it]?.seat == seat && mat.held[it] != mat.called }.map { dot ->
            Move.Touch(board, dot, isDown = false).then { copy(mat = mat.copy(held = mat.held.toMutableList().also { it[dot] = null }), out = seat) }
        }

        downs + lifts
    }

    private fun TwisterState.landed(dot: Int): TwisterState {
        val held = mat.held.mapIndexed { at, tip -> if (at == dot) mat.called else tip.takeUnless { it == mat.called } }

        return copy(mat = spin(held, mat.turn.other, seed, spins + 1), spins = spins + 1, isSpinning = true)
    }

    override fun waitingOn(state: TwisterState, able: Set<Seat>) = able.filterTo(mutableSetOf()) { it == state.mat.turn }

    override fun timer(state: TwisterState) = if (state.isSpinning) SPIN else CALL

    // While the arrow spins, time only goes by
    override fun isDeadline(state: TwisterState) = !state.isSpinning

    override fun showsTimer(state: TwisterState) = !state.isSpinning

    override fun timeUp(state: TwisterState) = if (state.isSpinning) state.copy(isSpinning = false) else state.copy(out = state.mat.turn, ranOutOfTime = true)

    override fun view(state: TwisterState, seat: Seat) = TableView(
        listOf(PileView(board, "", PileLayout.STACK, listOf(state.mat), kind = PieceKind.MAT, rolls = listOf(state.spins))),
        notice = state.said(),
    )

    private fun TwisterState.said(): Notice? = when {
        out != null -> Notice(if (ranOutOfTime) "ran out of time" else "let go!", out)
        isSpinning -> null
        else -> Notice("${mat.turn.named}: ${mat.call.finger.name.lowercase()}, ${mat.call.dye.word}")
    }

    override fun outcome(state: TwisterState) = state.out?.let { wonBy(setOf(it.other)) }

    override val stats: Stats<TwisterState> = Stats(
        count("Spins survived") { seat -> (moveOf(seat) as? Move.Touch)?.isDown },
        atTheEnd("Fingers on the mat") { seat -> mat.held.count { it?.seat == seat } },
    )
}
