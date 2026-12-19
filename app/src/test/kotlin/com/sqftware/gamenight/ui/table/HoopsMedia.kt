package com.sqftware.gamenight.ui.table

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.lerp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.hothoops.HoopsState
import com.sqftware.gamenight.games.hothoops.HotHoops
import com.sqftware.gamenight.games.hothoops.Lying
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.ui.PoppingUp
import com.sqftware.gamenight.ui.theme.Felt
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.theme.Look
import java.io.File
import kotlin.math.hypot
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Throwaway, never merged: Hot Hoops' PR pictures and film, from real states of real games, drawn without the emulator

private typealias Game = Match<HoopsState>

private val board = PileId("board")

private class Driven(override val seat: Seat, first: Snapshot) : SeatLink {
    override val snapshots = MutableStateFlow(first)

    override fun play(move: Move, seen: Int) = Unit
}

private fun dealt(seed: Long, players: Int = 2): Game = Match.start(HotHoops, players, Rules.DEFAULT, seed).settled()

private fun Game.ticked(): Game = if (timer != null) timeUp() else this

/** A shot pulled [far] and [turn] in a game dealt from [seed], from the match it was pulled in to each tick after, with the index of its [ball]. */
private class Shot(val seed: Long, val far: Int, val turn: Int, val ball: Int, val ticks: List<Game>) {
    fun lying(at: Int) = ticks[at].state.balls[ball].lying

    fun ball(at: Int) = ticks[at].state.balls[ball]

    fun at(at: Int) = ball(at).at

    val isBasket get() = ticks.indices.any { lying(it) is Lying.Chute }
    val wentOff get() = ticks.indices.any { lying(it) is Lying.Out }

    /** The tick it first came to lie so, if it did. */
    fun first(lies: (Lying) -> Boolean) = ticks.indices.firstOrNull { lies(lying(it)) }

    val describe get() = "seed $seed far $far turn $turn\n" + ticks.indices.joinToString("\n") { tick ->
        val ball = ball(tick)
        "$tick ${ball.lying} at %.0f %.0f %.0f speed %.0f %.0f %.0f aloft ${ball.isAloft}".format(ball.at.x, ball.at.y, ball.at.z, ball.speed.x, ball.speed.y, ball.speed.z)
    }
}

private fun Game.shot(seat: Int, far: Int, turn: Int = 0, most: Int = 140): Shot {
    val ball = state.balls.indexOfFirst { it.lying == Lying.Cup(seat) }
    val pulled = checkNotNull(play(Seat(seat), Move.Pull(board, turn, far), version)) { "seat $seat could not pull" }

    return Shot(state.seed, far, turn, ball, generateSequence(pulled) { it.ticked() }.take(most).toList())
}

private fun shot(seed: Long, seat: Int, far: Int, turn: Int = 0) = dealt(seed).shot(seat, far, turn)

/** The first of [seeds] and [fars] whose shot by [seat], made once the count is over, is as [wanted]. */
private fun find(seat: Int, fars: List<Int>, turn: Int = 0, seeds: LongRange = 1L..60, wanted: (Shot) -> Boolean): Shot =
    seeds.asSequence().flatMap { seed -> fars.asSequence().map { far -> shot(seed, seat, far, turn) } }.first(wanted)

private const val BEST = 775
private val GOOD = listOf(BEST, 760, 790, 745, 805)

/** A shot that scores, straight at the hoop. */
private val basket by lazy { find(0, GOOD) { it.isBasket } }

/** A whole game, both seats pulling about as well as people do whenever a ball is on their lever: each state after a tick, and the first that was decided. */
private class Ending(val states: List<Game>, val decided: Int, val shots: Int)

private val ending by lazy {
    val random = Random(7)
    var game = dealt(3)
    val waited = IntArray(2)
    var shots = 0
    val states = mutableListOf(game)

    while (game.outcome == null) {
        for (seat in 0..1) {
            if (!game.state.isPlaying || !game.state.hasLoaded(seat)) {
                waited[seat] = 0
            } else if (++waited[seat] > 6 + seat * 3) {
                val far = (BEST + random.nextInt(-40, 41)).coerceIn(1, Move.Pull.ALL)
                game = checkNotNull(game.play(Seat(seat), Move.Pull(board, random.nextInt(-25, 26), far), game.version))
                waited[seat] = 0
                shots++
            }
        }
        game = game.ticked()
        states += game
        check(shots < 400) { "no end after $shots shots" }
    }

    Ending(states, states.indexOfFirst { it.state.decided != null }, shots)
}

private val names = listOf("Ann", "Bob")

abstract class HoopsMedia(size: String) {
    @get:Rule
    val compose = createComposeRule()

    protected val out = File("build/reports/hoops-media/$size").apply { mkdirs() }
    private lateinit var link: Driven

    protected fun show(game: Game, me: Int = 0, look: Look = Look(), results: Boolean = false) {
        val snapshot = game.snapshot(Seat(me)).let { if (results) it.copy(results = game.results()) else it }
        link = Driven(Seat(me), snapshot)
        val players = game.seats.map { Player(it, names[it.index]) }
        val host = Role.Host(onInvite = {}, onPlayAgain = {}, onPause = {}, onEnd = {}, onVote = {}, onGoOn = {})

        compose.setContent { GameNightTheme(look) { PoppingUp { TableScreen(players, listOf(link), host, "Hot Hoops") } } }
        // What is newly offered takes no touch for a moment
        compose.mainClock.advanceTimeBy(500)
    }

    /** Pulls once where nothing answers, so that the board shows no hint, as in a game where its player has pulled before. */
    protected fun pulledBefore() {
        compose.onNodeWithTag(pileTag(board)).performTouchInput {
            val (from, to) = pulledFor(Move.Pull(board, far = 500), width.toFloat())
            down(from)
            moveTo(to)
            up()
        }
        // The lever shows let go for a second, until the host would have shown the ball fly
        compose.mainClock.advanceTimeBy(1_500)
    }

    protected fun change(game: Game, me: Int = 0, results: Boolean = false) {
        link.snapshots.value = game.snapshot(Seat(me)).let { if (results) it.copy(results = game.results()) else it }
    }

    protected fun save(name: String, into: File = out) {
        compose.waitForIdle()
        compose.runOnUiThread {
            val view = (compose.onRoot().fetchSemanticsNode().root as ViewRootForTest).view.rootView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(into, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    protected fun note(name: String, text: String) = File(out, "$name.txt").writeText(text)

    @Test
    fun start() {
        val go = dealt(1)
        show(go)
        save("01-start")
        note("01-start", go.state.toString())
    }

    @Test
    fun heldDownAndTurned() {
        show(dealt(1))
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag(pileTag(board)).performTouchInput {
            val (from, to) = pulledFor(Move.Pull(board, turn = -110, far = 720), width.toFloat())
            down(from)
            moveTo(lerp(from, to, 0.5f))
            moveTo(to)
        }
        save("02-held-turned")
    }

    @Test
    fun aBasketFromApexToFunnel() {
        val shot = basket
        note("basket", shot.describe)
        val chute = checkNotNull(shot.first { it is Lying.Chute })
        val aloft = (0 until chute).filter { shot.lying(it) == Lying.Loose }
        val apex = aloft.maxBy { shot.at(it).z }
        // Nearest the rim's tube; the near hoop is 55 toward its shooter from the middle
        val rim = aloft.minBy { at -> shot.at(at).let { hypot(hypot(it.x, it.y + Hoops.RIM_Y) - Hoops.RIM, it.z - Hoops.RIM_Z) } }

        show(shot.ticks[apex])
        save("03-flight-apex")
        change(shot.ticks[rim])
        save("04-at-rim")
        change(shot.ticks[chute - 1])
        save("05-over-the-rim")
        change(shot.ticks[chute])
        save("05b-sinking-into-the-funnel")
        change(shot.ticks[chute + 1])
        save("05c-sunk-deeper")
        change(shot.ticks[chute + 2])
        save("05d-gone-into-the-elbow")
    }

    @Test
    fun aMissRollingBack() {
        val shot = find(0, listOf(560, 600, 640, 520)) { !it.isBasket && !it.wentOff && it.ball(it.ticks.lastIndex).side == 0 }
        note("miss", shot.describe)
        val landed = shot.ticks.indices.filter { at -> shot.ball(at).let { it.lying == Lying.Loose && !it.isAloft } }
        val rolling = landed.firstOrNull { at -> shot.ball(at).let { it.speed.y < -50 && it.at.y > -150 } } ?: landed.first()

        show(shot.ticks[rolling])
        pulledBefore()
        save("06-miss-rolling-back")
    }

    @Test
    fun offTheToy() {
        val shot = find(0, listOf(1000, 980, 950)) { it.wentOff }
        note("off", shot.describe)
        val out = checkNotNull(shot.first { it is Lying.Out })

        show(shot.ticks[out])
        pulledBefore()
        save("07-off-the-toy")
    }

    @Test
    fun theOtherBallArrivesInTheNearTray() {
        val shot = find(1, GOOD) { it.isBasket }
        note("arrives", shot.describe)
        val chute = checkNotNull(shot.first { it is Lying.Chute })
        val out = (chute until shot.ticks.size).first { shot.lying(it) !is Lying.Chute }
        val inTray = (out until shot.ticks.size).firstOrNull { shot.lying(it) is Lying.Tray } ?: shot.ticks.lastIndex

        show(shot.ticks[out])
        pulledBefore()
        save("08-other-ball-rolls-out")
        change(shot.ticks[(out + inTray) / 2])
        save("08b-other-ball-rolling-down")
        change(shot.ticks[inTray])
        save("08c-other-ball-in-tray")
    }

    @Test
    fun theEnd() {
        val (states, decided) = ending.let { it.states to it.decided }
        val last = states.last()
        val rolling = states[(decided + states.lastIndex) / 2]
        note("end", "${last.outcome} after ${ending.shots} shots, decided at tick ${states[decided].state.ticks}, over at ${last.state.ticks}\n" +
            "decided:\n${states[decided].state.balls.joinToString("\n")}\nover:\n${last.state.balls.joinToString("\n")}")

        show(states[decided])
        compose.mainClock.advanceTimeBy(300)
        save("09-won-balls-still-rolling")
        change(rolling)
        compose.mainClock.advanceTimeBy(300)
        save("09a-rolling-on")
        change(last, results = true)
        compose.mainClock.advanceTimeBy(300)
        save("09b-over-all-at-rest")
        compose.mainClock.advanceTimeBy(3_000)
        save("09c-result")
    }

    @Test
    fun charcoalFelt() {
        show(dealt(1), look = Look(felt = Felt.CHARCOAL))
        save("10-charcoal-felt")
    }

    @Test
    fun alone() {
        show(dealt(1, players = 1))
        save("11-alone")
    }

    @Test
    fun watchedFromTheFarEnd() {
        val shot = basket
        val chute = checkNotNull(shot.first { it is Lying.Chute })
        val aloft = (0 until chute).filter { shot.lying(it) == Lying.Loose }

        show(shot.ticks[aloft.maxBy { shot.at(it).z }], me = 1)
        pulledBefore()
        save("12-far-end-sees-apex")
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-420dpi")
class HoopsMediaSmall : HoopsMedia("360x640")

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class HoopsMediaLarge : HoopsMedia("411x891") {
    private var frames = File(out, "film")
    private var frame = 0
    private var time = 0L
    private var nextTick = Long.MAX_VALUE
    private lateinit var game: Game

    /** Draws a frame each 16 ms for so long, as Compose's test clock steps whole frames, with each tick of the game at its own 66 ms once it moves. */
    private fun film(millis: Long) {
        val until = time + millis
        while (time < until) {
            if (time >= nextTick) {
                game = game.ticked()
                change(game)
                nextTick += 66
            }
            compose.mainClock.advanceTimeBy(16)
            time += 16
            save("%04d".format(frame++), frames)
        }
    }

    /** The near player draws their lever down over a quarter of a second, holds it a moment and lets go. */
    private fun pull(far: Int, turn: Int) {
        val node = compose.onNodeWithTag(pileTag(board))
        lateinit var path: Pair<Offset, Offset>
        node.performTouchInput {
            path = pulledFor(Move.Pull(board, turn, far), width.toFloat())
            down(path.first)
        }
        for (step in 1..24) {
            node.performTouchInput { moveTo(lerp(path.first, path.second, minOf(1f, step / 16f))) }
            film(16)
        }
        node.performTouchInput { up() }
        game = checkNotNull(game.play(Seat(0), Move.Pull(board, turn, far), game.version))
        change(game)
        nextTick = time + 66
    }

    @Test
    fun aFullPull() {
        assumeTrue(System.getenv("HOOPS_FILM") == "full")
        frames = File(out, "film-full").apply { mkdirs() }
        val shot = find(0, listOf(1000, 980, 950)) { it.wentOff }
        game = dealt(shot.seed)
        show(game)
        compose.mainClock.autoAdvance = false
        film(600)

        pull(shot.far, shot.turn)
        film(3_500)
        note("film-full", "$frame frames at 16 ms, seed ${shot.seed}, pulled ${shot.far}")
    }

    @Test
    fun aBasketThenAMiss() {
        assumeTrue(System.getenv("HOOPS_FILM") == "basket")
        frames.mkdirs()
        val shot = basket
        game = dealt(shot.seed)
        show(game)
        compose.mainClock.autoAdvance = false
        film(1_200)

        pull(shot.far, shot.turn)
        film(5_000)
        val miss = listOf(560, 600, 520, 640).first { far -> game.shot(0, far, 60).let { !it.isBasket && !it.wentOff && it.ball(it.ticks.lastIndex).side == 0 } }
        pull(miss, 60)
        film(4_000)
        note("film", "$frame frames at 16 ms, seed ${shot.seed}, basket pulled ${shot.far}, then a miss pulled $miss turned 6 degrees\n${game.state}")
    }

    @Test
    fun theEndFilmed() {
        assumeTrue(System.getenv("HOOPS_FILM") == "end")
        frames = File(out, "film-end").apply { mkdirs() }
        val states = ending.states
        var at = maxOf(0, ending.decided - 45)
        game = states[at]
        show(game)
        compose.mainClock.autoAdvance = false

        var due = time + 66
        while (at < states.lastIndex) {
            compose.mainClock.advanceTimeBy(16)
            time += 16
            if (time >= due) {
                at++
                change(states[at], results = at == states.lastIndex)
                due += 66
            }
            save("%04d".format(frame++), frames)
        }
        film(3_500)
        note("film-end", "$frame frames at 16 ms, decided at frame ${(45 * 66) / 16}, ${states.size - ending.decided} ticks from decided to over")
    }
}
