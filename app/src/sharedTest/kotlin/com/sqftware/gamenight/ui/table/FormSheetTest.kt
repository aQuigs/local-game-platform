package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Draft
import com.sqftware.gamenight.table.Form
import com.sqftware.gamenight.table.FormLine
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Timer
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A form filled in with the table's own keys, and what its host is sent of it when. */
@RunWith(AndroidJUnit4::class)
class FormSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val id = PileId("sheet", ann)
    private val fill = Move.Fill(id, lines = 12, most = 26)
    private val stop = Move.Say("I'm done")
    private val played = mutableListOf<Move>()

    private var form by mutableStateOf(Form(List(12) { FormLine("Something you would find in place $it") }, start = "R", title = "Round 1"))
    private var size by mutableStateOf(DpSize(360.dp, 640.dp))
    private var timer by mutableStateOf<Timer?>(null)
    private var moves by mutableStateOf(listOf(fill, stop))

    private fun show() {
        compose.mainClock.autoAdvance = false
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                val view = TableView(listOf(PileView(id, "Your answers", PileLayout.STACK, listOf(form), kind = PieceKind.FORM)), hasKeyboard = true)
                val seats = listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = true, here = false))

                GameTable(TableUi(view, seats, mapOf(ann to moves), timer = timer), onMove = { _, move -> played += move })
            }
        }
        passes(50)
    }

    private fun passes(millis: Long) = compose.mainClock.advanceTimeBy(millis)

    private fun change(to: () -> Unit) {
        compose.change(to)
        passes(50)
    }

    private fun type(text: String) = text.forEach {
        compose.onNodeWithTag(keyTag(it)).performClick()
        passes(100)
    }

    private fun line(at: Int) = compose.onNodeWithTag(lineTag(id, at))

    private fun showsText(at: Int, text: String) = line(at).assertTextContains(text)

    private fun Form.with(line: Int, text: String) = copy(lines = lines.mapIndexed { at, each -> if (at == line) each.copy(text = text) else each })

    private fun sent(vararg texts: String, line: Int = 0) = texts.map { fill.copy(line = line, text = it) }

    /** For whoever was done not to be taken for it as they type on. */
    @Test
    fun theFirstKeyIsSentAtOnceAndAllThatHasComeSinceEverySecond() {
        show()

        type("RUG")
        assertEquals(sent("R"), played)

        change { form = form.with(0, "R") }
        type("RAT")
        assertEquals(sent("R"), played)

        passes(1_000)
        assertEquals(sent("R", "RUGRAT"), played)
    }

    @Test
    fun aLineThatWasLeftIsSentWithTheNext() {
        form = form.with(1, "ROB")
        show()

        type("RUG${Draft.NEXT}")
        line(2).assertIsSelected()
        type("RYE")
        line(9).performClick()
        passes(1_000)

        assertEquals(sent("R", "RUG") + sent("RYE", line = 2), played)
        line(9).assertIsSelected()
    }

    /** Or the end of a word would be left to how long the line takes. */
    @Test
    fun everyKeyIsSentAtOnceAsTheTimeRunsOutAndNoneOnceItHas() {
        val clock = TestTimeSource()
        timer = Timer(3.minutes, clock.markNow() + 2_500.milliseconds)
        show()

        type("RU")
        assertEquals(sent("R"), played)

        clock += 1_000.milliseconds
        type("GS")
        assertEquals(sent("R", "RUG", "RUGS"), played)

        clock += 1_500.milliseconds
        type("Y")
        assertEquals(sent("R", "RUG", "RUGS"), played)
        showsText(0, "RUGS_")
    }

    @Test
    fun allOfItIsSentAheadOfAMoveThatMayEndTheWriting() {
        show()

        type("RUG")
        compose.onNodeWithText("I'm done").performClick()
        assertEquals(sent("R", "RUG") + stop, played)
    }

    /** As it comes back late to a phone that has typed on, or is turned. */
    @Test
    fun whatIsTypedIsKeptWhateverTheHostShowsMeanwhile() {
        show()

        type("RU")
        change {
            form = form.with(0, "R")
            size = DpSize(740.dp, 360.dp)
        }
        showsText(0, "RU_")

        type("G")
        passes(1_000)
        assertEquals(sent("R", "RUG"), played)
    }

    @Test
    fun whatTheHostDoesNotComeToShowIsSentAgain() {
        show()
        type("R")
        passes(1_000)
        assertEquals(sent("R", "R"), played)

        change { form = form.with(0, "R") }
        passes(5_000)
        assertEquals(2, played.size)
    }

    /** What came after the time was up is not on it. */
    @Test
    fun aFormThatWasGoneOverShowsWhatItsHostHasAndIsWrittenOnNoMore() {
        show()
        type("RUG")
        line(0).assertHasClickAction()

        change {
            form = form.with(0, "RU").run { copy(lines = lines.map { it.copy(mark = "1") }) }
            moves = emptyList()
        }
        showsText(0, "RU")
        line(0).assertHasNoClickAction()
    }

    @Test
    fun everyLineIsInSightOverTheKeysOfASmallPhoneEitherWayUp() {
        show()
        for (at in 0 until 12) line(at).assertHeightIsAtLeast(30.dp)

        change { size = DpSize(640.dp, 360.dp) }
        for (at in 0 until 12) line(at).assertHeightIsAtLeast(30.dp)
    }
}
