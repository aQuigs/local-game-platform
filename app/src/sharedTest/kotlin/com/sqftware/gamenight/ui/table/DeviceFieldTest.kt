package com.sqftware.gamenight.ui.table

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.boundsOf
import com.sqftware.gamenight.inputConnection
import com.sqftware.gamenight.keyboard
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Form
import com.sqftware.gamenight.table.FormLine
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.theme.insideRail
import com.sqftware.gamenight.ui.theme.overKeyboard
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What is typed on the device's own keyboard, in a field on the table or on a form. */
@RunWith(AndroidJUnit4::class)
class DeviceFieldTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val title = Move.Write("Use it", least = 1, most = 20, spaced = true)
    private val bid = Move.Write("Bid", least = 1, most = 7, signs = "0123456789", letters = false)
    private val sheet = PileId("sheet", ann)
    private val fill = Move.Fill(sheet, lines = 3, most = 26)
    private val played = mutableListOf<Move>()
    private var moves by mutableStateOf(emptyList<Move>())

    private var high by mutableIntStateOf(0)

    private fun show(move: Move, vararg piles: PileView) {
        moves = listOf(move)
        compose.show {
            DeviceConfigurationOverride(keyboard(high)) { GameTable(TableUi(TableView(piles.toList(), hasKeyboard = true), listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = false, here = false)), mapOf(ann to moves), typesOnDevice = true), onMove = { _, made -> played += made }) }
        }
    }

    private fun showForm(fill: Move.Fill = this.fill) = show(fill, PileView(sheet, "Your answers", PileLayout.STACK, listOf(Form(List(fill.lines) { FormLine("Something $it", if (it == 1) "ROB" else "") }, start = "R")), kind = PieceKind.FORM))

    private val field get() = compose.onNodeWithTag(TYPED_TAG)

    private fun on(line: Int) = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(lineTag(sheet, line))))

    @Test
    fun theFieldIsReadyToTypeInAndTheTableHasNoKeysOfItsOwn() {
        show(title)

        field.assertIsFocused()
        assertFalse(compose.shows(hasTestTag(keyTag('A'))))
    }

    @Test
    fun aPhraseIsSentInCapitalsWithoutWhatTheGameTakesNoneOf() {
        show(title)
        compose.onNodeWithText("Use it").assertIsNotEnabled()

        field.performTextInput("don't  Panic!")
        field.assertTextEquals("DONT PANIC")

        compose.onNodeWithText("Use it").performClick()
        assertEquals(listOf<Move>(title.copy(text = "DONT PANIC")), played)
        field.assertTextEquals("")
    }

    @Test
    fun theKeyboardsOwnKeySendsItToo() {
        show(title)

        field.performImeAction()
        assertEquals(emptyList<Move>(), played)

        field.performTextInput("ice cream")
        field.performImeAction()
        assertEquals(listOf<Move>(title.copy(text = "ICE CREAM")), played)
    }

    @Test
    fun soDoesEnterOnAKeyboardWithRealKeys() {
        show(title)

        field.performTextInput("ice cream")
        field.performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf<Move>(title.copy(text = "ICE CREAM")), played)
    }

    @Test
    fun accentsAndSignsAreReadAsTheLettersTheyStandFor() {
        show(title)

        field.performTextInput("Ñandú & co-op")
        field.assertTextEquals("NANDU AND CO OP")
    }

    @Test
    fun theCaretStaysWhereItIsTypedAt() {
        show(bid)

        field.performTextInput("234")
        field.performTextInputSelection(TextRange(0))
        "19".forEach { field.performTextInput("$it") }
        field.assertTextEquals("19,234")
    }

    @Test
    fun aDoubledLetterIsTypedHoweverSoonTheSecondComes() {
        show(bid)

        connected {
            commitText("1", 1)
            commitText("1", 1)
        }
        field.assertTextEquals("11")
    }

    @Test
    fun aNumberHasItsCommas() {
        show(bid)

        "27x99".forEach { field.performTextInput("$it") }
        field.assertTextEquals("2,799")

        field.performImeAction()
        assertEquals(listOf<Move>(bid.copy(text = "2799")), played)
    }

    @Test
    fun noMoreIsTypedThanThereIsRoomFor() {
        show(bid)

        field.performTextInput("123456789")
        field.assertTextEquals("1,234,567")
    }

    @Test
    fun aWordToFillInAroundItsLettersHasTheTablesKeys() {
        show(Move.Write("Guess it", least = 3, most = 3, blanks = "B_N_N_"))

        assertTrue(compose.shows(hasTestTag(keyTag('A'))))
        assertFalse(compose.shows(hasSetTextAction()))
    }

    @Test
    fun aFormIsWrittenOnItsLinesAndNextGoesOnToAnEmptyOne() {
        showForm()
        assertFalse(compose.shows(hasTestTag(keyTag('A'))))

        on(0).performTextInput("rug 7")
        on(0).performImeAction()
        on(2).assertIsFocused()
        on(2).performTextInput("rye")
        compose.mainClock.advanceTimeBy(1_000)

        assertEquals(fill.copy(line = 0, text = "RUG "), played.filterIsInstance<Move.Fill>().last { it.line == 0 })
        assertEquals(fill.copy(line = 2, text = "RYE"), played.last())
    }

    /** With less room over the keyboard, a long form has two columns, and so its later lines another place. */
    @Test
    fun theKeyboardStaysUpAsTheFormIsLaidOutAnotherWayAndStaysAwayOnceItIsPutAway() {
        showForm(fill.copy(lines = 12))
        val line = lineTag(sheet, 8)
        val whole = compose.boundsOf(line).left

        compose.onNodeWithTag(line).performClick()
        on(8).assertIsFocused()

        high = with(compose.density) { 340.dp.roundToPx() }
        compose.waitForIdle()
        assertNotEquals(whole, compose.boundsOf(line).left)
        on(8).assertIsFocused()

        high = 0
        compose.waitForIdle()
        assertEquals(whole, compose.boundsOf(line).left)
        on(8).assertIsNotFocused()

        on(8).performClick()
        on(8).assertIsFocused()
    }

    /** As Gboard does. */
    @Test
    fun aWordCommittedOnceItsLineIsLeftStaysOffTheNext() {
        showForm()

        connected {
            setComposingText("rug", 1)
            performEditorAction(EditorInfo.IME_ACTION_NEXT)
            setComposingText("rugs", 1)
            finishComposingText()
        }
        on(2).assertIsFocused()
        on(2).assertTextEquals("")
        compose.mainClock.advanceTimeBy(1_000)

        assertEquals(setOf(0), played.filterIsInstance<Move.Fill>().map { it.line }.toSet())
    }

    @Test
    fun theTableKeepsOverTheKeyboardAndGoesOutOfSightAtItsTopBeforeItIsTooLow() {
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(300.dp, 600.dp)) then keyboard(high)) {
                Box(Modifier.insideRail().overKeyboard(least = 400.dp).fillMaxSize().testTag("table"))
            }
        }

        fun table() = compose.onNodeWithTag("table").fetchSemanticsNode().run { Rect(positionInRoot, size.toSize()) }
        val rail = 7.5f
        val whole = table()
        val dp = whole.width / (300 - 2 * rail)

        for ((over, least) in listOf(100 to false, 300 to true)) {
            high = (over * dp).roundToInt()
            compose.waitForIdle()

            assertEquals(if (least) 400 * dp else whole.height - (over - rail) * dp, table().height, 2f)
            assertEquals(whole.bottom - (over - rail) * dp, table().bottom, 2f)
        }
    }

    private fun connected(info: EditorInfo = EditorInfo(), act: InputConnection.() -> Unit) {
        val connection = compose.inputConnection(info)

        compose.runOnIdle { connection.act() }
        compose.waitForIdle()
    }

    @Test
    fun theKeyboardIsAskedToLearnNothing() {
        show(title)

        val info = EditorInfo()
        connected(info) {}
        assertNotEquals(0, info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        assertEquals(0, info.inputType and EditorInfo.TYPE_TEXT_FLAG_AUTO_CORRECT)
    }

    /** As SwiftKey does. */
    @Test
    fun aWordTheKeyboardPutsBackOnceItIsSentStaysOut() {
        show(title)

        connected { setComposingText("there", 1) }
        field.assertTextEquals("THERE")

        compose.onNodeWithText("Use it").performClick()
        connected { commitText("there ", 1) }
        field.assertTextEquals("")
    }
}
