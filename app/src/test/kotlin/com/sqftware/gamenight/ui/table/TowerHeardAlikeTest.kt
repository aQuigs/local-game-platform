package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.BlockTower
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Stacking
import com.sqftware.gamenight.table.SteadyHand
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.transport.lan.answers
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** How long a frame of either screen is, in milliseconds, how many are looked at, and how many of them a glide lasts, with the board that wakes for it and all that is still heard after it. */
private const val FRAME = 16
private const val FRAMES = 260
private const val GLIDES = 10

/** How another player's wood slides is heard alike in the app and on the page, for as long as each has it seen to, on a line that holds some of it up too, and how a player's own is on the page. */
@RunWith(AndroidJUnit4::class)
class TowerHeardAlikeTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val built = Stacking.built(Random(1))

    /** The tower as its host has it in each frame, as a finger waits, pulls a block, rests for longer than it pulled and pulls on, twice. */
    private val pulled by lazy {
        val hand = SteadyHand(built, Random(1))
        val block = built.spare.first { SteadyHand(built, Random(1)).feel(it) > 2 }
        val (ax, ay) = hand.stacking.blocks[block].axes

        hand.hold(block, listOf(-37.4, 0.0, 0.0))
        val told = List(240) { tick ->
            val far = tick / 80 * 14.0 + minOf(tick % 80, 28) * 0.5

            hand.drag(ax * far, ay * far)
            hand.tick()
            hand.shows
        }
        List(FRAMES) { frame -> if (frame < 20) built else told[((frame - 20) * FRAME * 60 / 1000).coerceAtMost(told.lastIndex)] }
    }

    @Test
    fun aSlideIsHeardAlikeForAsLongAsItIsSeen() {
        assertHeardAlike(pulled)
    }

    @Test
    fun aSlideThatALineHoldsUpIsHeardNoLongerThanItIsSeen() {
        assertHeardAlike(pulled.mapIndexed { frame, now -> if (frame in 34..48) pulled[34] else now })
    }

    @Test
    fun aSlideIsNotHeardAgainAsTheSameIsShownOnceMoreButThatOfANewTurnToldAsOftenIs() {
        val last = pulled[40]
        val app = assertHeardAlike(pulled.mapIndexed { frame, now -> if (frame < 40) now else if (frame < 80) last else if (frame < 120) last.copy() else last.copy(turn = last.turn + 1) })

        assertTrue("$app", app.subList(80, 120).all { it == 0f } && app.drop(120).any { it > 0.13f })
    }

    @Test
    fun nothingIsHeardAsABoardOpensOnATowerLastToldAsItSlid() {
        val shown = List(60) { pulled[40] }

        assertTrue("${pulled[40]}", pulled[40].rubs > 20)
        assertEquals("in the app and on the page", List(2) { List(60) { 0f } }, listOf(heardInTheApp(shown), heardOnThePage(shown)))
    }

    /** The app's own player is for `BlockTowerTest`. Here a finger presses blocks near the front left edge, each in a turn of its own, and pulls, rests and pulls on. */
    @Test
    fun aSlideUnderAFingerOnThePageIsHeardAsItMovesAndNotAsItRests() {
        val (down, again) = 30 to 90
        fun pulled(from: Int, x: Double, y: Double) = (0..25).associate { from + it to listOf(x - 0.4 * it, y) }
        val all = askThePage(
            List(16) { place ->
                val y = 260.0 + 20 * place

                asked(150, mapOf(0 to built.copy(turn = place + 1)), pulled(down, x = 140.0, y) + pulled(again, x = 130.0, y))
            },
        )

        assertTrue("$all", all.any { loud -> listOf(down, again).all { pull -> loud.subList(pull, pull + 30).count { it > 0.1f } > 8 && loud.subList(pull + 36, pull + 60).all { it == 0f } } })
    }

    private fun assertHeardAlike(shown: List<BlockTower>): List<Float> {
        val app = heardInTheApp(shown)
        val page = heardOnThePage(shown)
        val all = "the app has $app, the page $page"

        for ((frame, loud) in app.withIndex()) {
            assertTrue("frame $frame: $all", page.subList(maxOf(frame - 1, 0), minOf(frame + 2, FRAMES)).any { abs(it - loud) < 0.01f })
            if (frame >= GLIDES && (frame - GLIDES..frame).all { shown[it] == shown[frame] }) assertEquals("frame $frame, while nothing moves: $all", 0f, loud)
        }
        assertTrue(all, app.count { it > 0.13f } > 10)
        return app
    }

    /** How loud wood is kept heard to slide after each frame of the app from when its board opens, that has the tower as it is [shown] there. */
    private fun heardInTheApp(shown: List<BlockTower>): List<Float> {
        var tower by mutableStateOf(shown.first())
        var loud = 0f
        fun view() = TableView(listOf(PileView(PileId("tower"), "A tower", PileLayout.STACK, listOf(tower), kind = PieceKind.BLOCK_TOWER)), holdsTaps = false)
        val newest = derivedStateOf<Snapshot?> { Snapshot(0, view(), emptyList(), 0, setOf(Seat(1)), null) }

        compose.mainClock.autoAdvance = false
        compose.show {
            CompositionLocalProvider(LocalKept provides { _, part, _ -> loud = part }) {
                GameTable(TableUi(view(), listOf(SeatUi(Seat(0), "Ann", toAct = false, here = true)), emptyMap(), newest = newest), onMove = { _, _ -> })
            }
        }

        return shown.map {
            compose.change { tower = it }
            compose.mainClock.advanceTimeByFrame()
            loud
        }
    }

    /** The same on the page. */
    private fun heardOnThePage(shown: List<BlockTower>) = askThePage(listOf(asked(shown.size, shown.withIndex().filter { (frame, tower) -> tower !== shown.getOrNull(frame - 1) }.associate { it.index to it.value }))).single()

    private fun askThePage(asked: List<JsonObject>): List<List<Float>> =
        folder.answers(folder.newFile().apply { writeText(asked.joinToString("") { "$it\n" }) }, mapOf("tower-screen.mjs" to "/tower-screen.mjs", "blocktower.js" to "/browser/blocktower.js"), "tower-screen.mjs")
            .readLines().map { Json.decodeFromString(it) }

    /** So many [frames] of a page that has what is [shown] from each on, whose player holds it with a [finger] that is there from each on, if at all. */
    private fun asked(frames: Int, shown: Map<Int, BlockTower>, finger: Map<Int, List<Double>>? = null) = buildJsonObject {
        put("frames", frames)
        put("shown", Json.encodeToJsonElement(MapSerializer(Int.serializer(), Piece.serializer()), shown))
        if (finger != null) put("finger", Json.encodeToJsonElement(finger))
    }
}
