package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.bottomCenter
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.R
import com.sqftware.gamenight.change
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.show
import com.sqftware.gamenight.ui.chat.ChatState
import com.sqftware.gamenight.ui.chat.LocalChat
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The ways into the chat, the last move, how to play and the menu, at a table with all of them. */
@RunWith(AndroidJUnit4::class)
class MarkLineTest {
    @get:Rule
    val compose = createComposeRule()

    private val chat = ChatState(Chat(MutableStateFlow(emptyList()), say = {}))
    private val upright = DpSize(360.dp, 570.dp)
    private val sideways = DpSize(780.dp, 360.dp)
    private var phone by mutableStateOf(upright)
    private var players by mutableStateOf(5)
    private var isReplay by mutableStateOf(false)

    private fun show() = compose.show {
        val table = HandTable(players)
        val seats = table.players.map { SeatUi(it.seat, "Bartholomew Fitzgerald", toAct = it.seat.index == 1, here = it.seat == table.me) }

        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone)) {
            CompositionLocalProvider(LocalChat provides chat) {
                key(players) {
                    GameTable(TableUi(table.view("7H 8S", others = { Holding(up = "4D JC 2S") }), seats, emptyMap()), onMove = { _, _ -> }, menu = listOf(MenuItem(R.string.leave) {}), onGuide = {}, again = Again(isReplay, isLive = true) {})
                }
            }
        }
    }

    private fun assertClear(vararg marks: String) {
        val boxes = marks.map { compose.onNode(hasContentDescription(it) or hasText(it), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }
        val laid = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.TestTag), useUnmergedTree = true).fetchSemanticsNodes()
            .associate { it.config.getOrNull(SemanticsProperties.TestTag).orEmpty() to it.boundsInRoot }.filterKeys { it.startsWith("seat:") || it.startsWith("pile:") }

        assertTrue("$players at $phone", laid.size > players)
        assertEquals("$players at $phone", emptyMap<String, Any>(), laid.filterValues { box -> boxes.any { it.overlaps(box) } })
    }

    @Test
    fun nothingOnTheTableLiesUnderThem() {
        show()

        for (held in listOf(upright, sideways)) {
            // In a row, and in one that scrolls
            for (many in listOf(5, 12)) {
                compose.change {
                    phone = held
                    players = many
                }
                assertClear("Chat", "Replay", "How to play", "Menu")
            }
        }
    }

    @Test
    fun norUnderTheSignOfAReplay() {
        isReplay = true
        show()

        for (held in listOf(upright, sideways)) {
            compose.change { phone = held }
            assertClear("Replay")
        }
    }

    @Test
    fun anOpenMenuStaysOpenAsThePhoneIsTurned() {
        show()
        compose.onNodeWithContentDescription("Menu").performClick()

        for (held in listOf(sideways, upright)) {
            compose.change { phone = held }
            compose.onNodeWithText("Leave").assertExists()
        }
    }

    @Test
    fun aMarkIsTouchedDownToItsFootOverARowThatScrolls() {
        players = 12
        show()

        compose.onNodeWithContentDescription("Menu").performTouchInput { click(bottomCenter.copy(y = bottomCenter.y - 1)) }
        compose.onNodeWithText("Leave").assertExists()
    }
}
