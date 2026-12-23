package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.twister.Mats
import com.sqftware.gamenight.games.twister.Twister
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Finger
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Mat.Call
import com.sqftware.gamenight.table.Mat.Fingertip
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Timer
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MatTest {
    @get:Rule
    val compose = createComposeRule()

    private val board = PileId("board")
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val annsIndex = 0
    private val mat = Mat(List(Mat.DOTS) { if (it == annsIndex) Fingertip(ann, Finger.INDEX) else null }, bea, Call(Finger.PINKY, Dye.GREEN), degrees = 124)
    private val greens = (0 until Mat.DOTS).filter { Mat.colorOf(it) == Dye.GREEN }
    private val pile = PileView(board, "Twister mat", PileLayout.STACK, listOf(mat), kind = PieceKind.MAT, rolls = listOf(3))
    private val timer get() = Timer(10.seconds, TimeSource.Monotonic.markNow() + 9.seconds)
    private val played = mutableListOf<Pair<Seat, Move>>()

    private fun show(here: Boolean) = compose.show {
        GameTable(
            TableUi(
                TableView(listOf(pile)),
                listOf(SeatUi(ann, "Ann", toAct = false, here = here), SeatUi(bea, "Bea", toAct = true, here = here)),
                if (here) mapOf(bea to greens.map { Move.Touch(board, it) }, ann to listOf(Move.Touch(board, annsIndex, isDown = false))) else emptyMap(),
                timer = timer,
            ),
            onMove = { seat, move -> played += seat to move },
        )
    }

    /** Where [spot] is drawn, between the ends of the mat. */
    private fun TouchInjectionScope.dot(spot: Int): Offset {
        val end = MatEnd.toPx()

        return DotsOf { Size(width.toFloat(), height - 2 * end) }.center(spot) + Offset(0f, end)
    }

    /** Ann's phone, where she plays the mats [on] with others on phones of their own. */
    private fun showAnns(vararg on: PileView, isCalled: Boolean = true) = compose.show {
        val dots = greens.filter { (on.first().pieces.single() as Mat).held[it] == null }

        GameTable(
            TableUi(
                TableView(on.toList()),
                listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(bea, "Bea", toAct = true, here = false)),
                mapOf(ann to if (isCalled) dots.map { Move.Touch(on.first().id, it) } else emptyList()),
                timer = timer.takeIf { isCalled },
            ),
            onMove = { seat, move -> played += seat to move },
        )
    }

    private fun mat(held: Map<Int, Fingertip>, landing: Set<Seat>, of: Seat? = null) =
        pile.copy(id = PileId("board", of), pieces = listOf(mat.copy(held = List(Mat.DOTS, held::get), turn = null, landing = landing)))

    @Test
    fun aFingerOnAFreeDotOfTheColorCalledIsTheCalledFingerOfTheSeatWhoseSpinItIs() {
        show(here = true)

        compose.onNodeWithTag(pileTag(board)).performTouchInput { down(dot(greens.last())) }

        compose.waitForIdle()
        assertEquals(listOf(bea to Move.Touch(board, greens.last())), played)
    }

    @Test
    fun aFingerPutBackOnItsDotThenLiftedLetsGo() {
        show(here = true)
        val mat = compose.onNodeWithTag(pileTag(board))

        mat.performTouchInput { down(0, dot(annsIndex)) }
        mat.performTouchInput { down(1, dot(1)) }
        compose.waitForIdle()
        assertEquals("a finger where none was called counts for nothing", emptyList<Pair<Seat, Move>>(), played)

        mat.performTouchInput { up(0) }
        compose.waitForIdle()
        assertEquals(listOf(ann to Move.Touch(board, annsIndex, isDown = false)), played)
    }

    @Test
    fun aPhoneThatPlaysNoSeatShowsTheSpinner() {
        show(here = false)

        compose.onNodeWithText("PINKY").assertIsDisplayed()
        compose.onNodeWithText("Bea's spin").assertIsDisplayed()
    }

    @Test
    fun aSpinAmongTheRulesIsNobodys() {
        val ui = TableUi(TableView(listOf(pile)), seats = emptyList(), moves = emptyMap(), timer = timer)
        compose.show { MatBoard.draw(pile, ui, Touches(emptyMap(), emptyMap(), { _, _ -> }, { _, _ -> }, { _, _ -> }), Modifier) }

        compose.onNodeWithText("PINKY").assertIsDisplayed()
        compose.onNodeWithText("'s spin", substring = true).assertDoesNotExist()
    }

    @Test
    fun onHerOwnPhoneAPlayerIsShownWhoWasFirstToADotTheyTapped() {
        showAnns(mat(mapOf(greens.last() to Fingertip(bea, Finger.PINKY)), setOf(ann)))
        compose.onNodeWithText("Bea has it!").assertDoesNotExist()

        // Under the one head, over who has which mark
        compose.onNodeWithTag(pileTag(board)).performTouchInput { down(Offset(width * 7 / 8f, MatEnd.toPx() + 40.dp.toPx())) }

        compose.onNodeWithText("Bea has it!").assertIsDisplayed()
        assertEquals("a dot that is taken cannot be landed on", emptyList<Pair<Seat, Move>>(), played)
    }

    @Test
    fun aPlayerWithAMatOfTheirOwnSeesTheOthersSmallOverIt() {
        val others = mat(emptyMap(), setOf(bea), of = bea)
        showAnns(mat(emptyMap(), setOf(ann), of = ann), others)

        compose.onNodeWithText("Everyone's spin").assertIsDisplayed()
        compose.onNodeWithTag(pileTag(PileId("board", ann))).performTouchInput { down(Offset(width * 7 / 8f, height - 40.dp.toPx())) }

        compose.waitForIdle()
        assertEquals(listOf(ann to Move.Touch(PileId("board", ann), greens.first())), played)
    }

    @Test
    fun aPlayerWhoIsOutSeesTheSpinner() {
        showAnns(mat(mapOf(1 to Fingertip(bea, Finger.INDEX)), setOf(bea)), isCalled = false)

        compose.onNodeWithText("Everyone's spin").assertIsDisplayed()
        compose.onNodeWithTag(pileTag(board)).performTouchInput { down(center) }
        assertEquals(emptyList<Pair<Seat, Move>>(), played)
    }

    @Test
    fun theMatLiesStillUnderItsPlayersFingersWhateverHappens() {
        val random = Random(0)

        fun dealt(way: Mats, players: Int) = Match.start(Twister, players, Rules.DEFAULT.with(Twister.mats, way.ordinal), seed = 1)
        var match by mutableStateOf(dealt(Mats.SHARED, 4))
        compose.show {
            val last = match.seats.last()
            val shown = match.snapshot(last)
            val seats = match.seats.map { SeatUi(it, "Player ${it.index}", it in shown.toAct, here = it == last) }

            key(seats.size) {
                GameTable(TableUi(shown.view, seats, mapOf(last to shown.moves), timer = timer.takeUnless { match.state.isSpinning }, isRace = match.isRace), onMove = { _, _ -> })
            }
        }

        for ((way, players) in listOf(Mats.SHARED to 4, Mats.EACH to 8)) {
            match = dealt(way, players)
            fun dots() = compose.onNodeWithTag(DOTS).getBoundsInRoot()
            compose.onAllNodesWithText("Player 0").assertCountEquals(1)
            val first = dots()

            // Everyone lands, and then the next of the others lets go, until one is left
            for (out in match.seats.dropLast(2)) {
                match = checkNotNull(match.timeUp())
                assertEquals("$way, called", first, dots())

                for (seat in match.seats) {
                    val moves = match.snapshot(seat).moves.filterIsInstance<Move.Touch>()
                    if (!match.state.isSpinning) moves.filter { it.isDown }.randomOrNull(random)?.let { match = checkNotNull(match.play(seat, it, match.version)) }
                    assertEquals("$way, $seat landed", first, dots())
                }
                match = checkNotNull(match.play(out, match.snapshot(out).moves.first { it is Move.Touch && !it.isDown }, match.version))
                assertEquals("$way, $out is out", first, dots())
            }
        }
    }
}
