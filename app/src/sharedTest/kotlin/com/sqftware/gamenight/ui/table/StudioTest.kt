package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.ChipDrop
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.PrizeWheel
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.Wedge
import com.sqftware.gamenight.table.WedgeColor
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.ui.pieces.sizeOf
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StudioTest {
    @get:Rule
    val compose = createComposeRule()

    private val played = mutableListOf<Move>()

    private fun show(vararg panels: PileId, moves: List<Move>) =
        show(panels.mapIndexed { index, id -> Panel(PanelMake.CASE, "$index").at(bare(index * 12, 0, 12, 24), id, "Case $index") }, moves)

    private fun show(piles: List<PileView>, moves: List<Move> = emptyList(), timer: Timer? = null) {
        val ui = TableUi(TableView(piles, board = PrintedBoard.STUDIO), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to moves), timer = timer)

        compose.show { GameTable(ui, onMove = { _, move -> played += move }) }
    }

    @Test
    fun aPanelTakesUpAllOfItsPlaceAndIsTouchedForItsMove() {
        val (one, other) = listOf("one", "other").map { PileId(it) }
        show(one, other, moves = listOf(Move.Flip(one, one), Move.Flip(other, other)))

        val (first, second) = listOf(one, other).map { compose.onNodeWithTag(pileTag(it)).getUnclippedBoundsInRoot() }
        assertTrue("$first is not twice as tall as it is wide", (first.height - first.width * 2) in (-4).dp..4.dp)
        assertTrue("$first and $second are apart", second.left - first.right in 0.dp..4.dp)

        compose.onNodeWithTag(pileTag(other)).performClick()
        assertEquals(listOf<Move>(Move.Flip(other, other)), played)
    }

    @Test
    fun aClockHasTheSecondsThatAreLeft() {
        val clock = Panel(PanelMake.CLOCK).at(bare(0, 0, 20, 20), PileId("clock"), "Clock")
        show(listOf(clock), timer = Timer(60.seconds, TimeSource.Monotonic.markNow() + 29.5.seconds))

        compose.onNode(hasText("30") or hasText("29"), useUnmergedTree = true).assertExists()
    }

    @Test
    fun aLightShrinksToItsMiddleAsTheTimeRunsOut() {
        val light = PileId("light")
        show(listOf(Panel(PanelMake.LIGHT).at(bare(0, 0, 84, 10), light, "Light")), timer = Timer(60.seconds, TimeSource.Monotonic.markNow() + 30.seconds))

        val box = compose.onNodeWithTag(pileTag(light)).fetchSemanticsNode().boundsInRoot
        val isLit = listOf(0.15f, 0.35f, 0.65f, 0.85f).map { compose.pixels()[(box.left + box.width * it).toInt(), box.center.y.toInt()].luminance() > 0.5f }
        assertEquals(listOf(false, true, true, false), isLit)
    }

    @Test
    fun aDialStartsFromZeroWithItsTimer() {
        val id = PileId("dial")
        var words by mutableStateOf("0")
        var timer by mutableStateOf<Timer?>(null)

        compose.show {
            val dial = Panel(PanelMake.DIAL, words).at(bare(0, 0, 40, 40), id, "Timer")

            GameTable(TableUi(TableView(listOf(dial), board = PrintedBoard.PERFECTION), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), emptyMap(), timer = timer), onMove = { _, _ -> })
        }

        fun looks(): List<Color> {
            compose.waitForIdle()
            val box = compose.onNodeWithTag(pileTag(id)).fetchSemanticsNode().boundsInRoot
            val pixels = compose.pixels()

            return (1..19).flatMap { x -> (1..19).map { y -> pixels[(box.left + box.width * x / 20).toInt(), (box.top + box.height * y / 20).toInt()] } }
        }

        val atZero = looks()
        words = "60"
        assertNotEquals(atZero, looks())

        // So long that it does not turn while this looks
        timer = Timer(1.days, TimeSource.Monotonic.markNow() + 1.days)
        assertEquals(atZero, looks())
    }

    @Test
    fun aPanelIsInFrontOfThoseListedBeforeItWhereverTheyStart() {
        val strike = Panel(PanelMake.STRIKE).at(bare(0, 0, 40, 40), PileId("strike"), "Strike")
        val slot = Panel(PanelMake.SLOT, "1").at(bare(0, 20, 40, 20), PileId("slot"), "Answer 1")
        show(listOf(slot, strike))

        val red = compose.onNodeWithTag(pileTag(strike.id)).fetchSemanticsNode().boundsInRoot.let { compose.pixels()[(it.left + it.width * 0.7f).toInt(), (it.top + it.height * 0.7f).toInt()] }
        assertTrue("$red", red.red > 0.8f && red.blue < 0.3f)
    }

    @Test
    fun panelsAreTouchedInOrderToTypeWhatTheButtonSays() {
        val (one, other) = listOf("one", "other").map { PileId(it) }
        val write = Move.Write("Lock in", 2, 2, blanks = "__", signs = "AB", letters = false, at = listOf(one, other))
        show(one, other, moves = listOf(write))

        for ((touched, reads) in listOf(one to "A_", one to "__", other to "B_", one to "BA")) {
            compose.onNodeWithTag(pileTag(touched)).performClick()
            compose.onNodeWithText("Lock in $reads").assertExists()
        }

        compose.onNodeWithText("Lock in BA").performClick()
        assertEquals(listOf<Move>(write.copy(text = "BA")), played)
    }

    @Test
    fun aWheelTurnsFromWhereItLayToWhereItStopsUnderItsPointer() {
        val (red, blue) = listOf(Color(0xFFD3202F), Color(0xFF5FB0E2))
        var wheel by mutableStateOf(PrizeWheel(listOf(WedgeColor.RED, WedgeColor.GREEN, WedgeColor.BLUE, WedgeColor.YELLOW).map { Wedge("", it) }))
        val id = PileId("wheel")

        compose.mainClock.autoAdvance = false
        compose.show {
            val pile = PileView(id, "Wheel", PileLayout.STACK, listOf(wheel), bare(0, 40, 84, 52), kind = PieceKind.WHEEL, rolls = listOf(wheel.turned))

            GameTable(TableUi(TableView(listOf(pile), board = PrintedBoard.STUDIO), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), emptyMap()), onMove = { _, _ -> }, animated = true)
        }
        compose.mainClock.advanceTimeBy(100)

        fun underPointer() = compose.onNodeWithTag(pileTag(id)).fetchSemanticsNode().boundsInRoot.let { compose.pixels()[it.center.x.toInt(), (it.top + it.height * 0.54f).toInt()] }
        assertEquals(red, underPointer())

        compose.runOnUiThread { wheel = wheel.copy(stop = 2, turned = 6) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(50)
        assertNotEquals("at once", blue, underPointer())

        compose.mainClock.advanceTimeBy(4_000)
        assertEquals("in the end", blue, underPointer())
    }

    @Test
    fun aWheelTurnsWhateverIsWrittenOnIt() {
        val wheel = PrizeWheel(listOf("", " ", "A B C D E F G H I J K L M").map { Wedge(it, WedgeColor.GOLD, isGlittering = true, token = it) })
        show(listOf(PileView(PileId("wheel"), "Wheel", PileLayout.STACK, listOf(wheel), bare(0, 40, 84, 52), kind = PieceKind.WHEEL)))

        compose.pixels()
    }

    @Test
    fun aChipIsTouchedOverTheBoardThatItFallsThrough() {
        val chip = PileId("chip")
        val board = PileView(PileId("board"), "Board", PileLayout.STACK, listOf(ChipDrop()), bare(0, 14, 84, 78), kind = PieceKind.PROP)
        show(listOf(board, Panel(PanelMake.CHIP).at(bare(37, 14, 9, 9), chip)), listOf(Move.Flip(chip, chip)))

        compose.onNodeWithTag(pileTag(chip)).performClick()
        assertEquals(listOf<Move>(Move.Flip(chip, chip)), played)
    }

    @Test
    fun aPanelOfAnyShapeIsDrawn() {
        show(PanelMake.entries.flatMapIndexed { index, make -> listOf(bare(index % 42 * 2, 0, 1, 50), bare(index % 28 * 3, 50, 3, 18), bare(0, 68 + index % 24, 84, 1)).mapIndexed { shape, place -> Panel(make, "8").at(place, PileId("$make$shape")) } })

        compose.pixels()
    }

    @Test
    fun wordsArePrintedAsLargeAsFitInLinesThatEndBetweenThem() {
        val line = sizeOf("No deal", wide = 10f, high = 1f)
        assertEquals("limited by its height", 1 / 1.1f, line, 0.001f)
        assertTrue("limited by its width", sizeOf("No deal", wide = 2f, high = 1f) < line)
        assertEquals("an emoji is as wide as it is tall", sizeOf("国国", wide = 2f, high = 1f), sizeOf("🎲🎲", wide = 2f, high = 1f), 0f)
        assertTrue("larger over two lines", sizeOf("No deal", wide = 2f, high = 4f) > sizeOf("Nodeal", wide = 2f, high = 4f))
    }
}
