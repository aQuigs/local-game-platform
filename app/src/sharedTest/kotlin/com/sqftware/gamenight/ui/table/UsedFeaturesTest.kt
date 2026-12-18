package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.openAtTable
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.ui.chat.ChatState
import com.sqftware.gamenight.ui.chat.Chatting
import com.sqftware.gamenight.ui.chat.REMARK_TAG
import com.sqftware.gamenight.ui.theme.GameNightTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Where using the chat or the guide is a move of the game, as in Mao, what comes of it shows with the table in view. */
@RunWith(AndroidJUnit4::class)
class UsedFeaturesTest {
    @get:Rule
    val compose = createComposeRule()

    private val said = mutableListOf<String>()
    private val chat = ChatState(Chat(MutableStateFlow(emptyList())) { said += it })

    /** A table at which the seat here is offered [moves]. */
    private fun show(moves: List<Move>): WrittenLink {
        val table = HandTable(3)
        val link = WrittenLink(table.me, table.view(hand = "3C 7H"), moves)

        compose.setContent {
            GameNightTheme {
                Chatting(chat, "Ann") { TableScreen(table.players, listOf(link), Role.Guest("Ann", onLeave = {}), "Mao", Guide(listOf("The only rule I can tell you."))) }
            }
        }

        return link
    }

    /** Whether the chat is still open once [text] is said in it. */
    private fun remark(text: String): Boolean {
        compose.runOnIdle { chat.isOpen = true }
        compose.onNodeWithTag(REMARK_TAG).performTextInput(text)
        compose.onNodeWithTag(REMARK_TAG).performImeAction()

        return compose.runOnIdle { chat.isOpen }
    }

    @Test
    fun aRemarkClosesTheChatOnlyWhereSayingAnythingIsAMove() {
        val link = show(listOf(Move.Use(Feature.CHAT)))
        assertEquals(false, remark("hi"))

        link.snapshots.value = link.snapshots.value.copy(moves = emptyList())
        assertEquals(true, remark("hello"))
        assertEquals(listOf("hi", "hello"), said)
    }

    @Test
    fun closingTheGuideMakesItsMoveRatherThanOpeningIt() {
        val link = show(listOf(Move.Use(Feature.GUIDE)))

        compose.openAtTable("How to play")
        compose.onNodeWithText("The only rule I can tell you.").assertExists()
        assertEquals(emptyList<Feature>(), link.used)

        compose.onNodeWithText("Close").performClick()
        compose.runOnIdle { assertEquals(listOf(Feature.GUIDE), link.used) }
    }

    @Test
    fun aMarkBesideTheMenuOpensHowToPlay() {
        show(listOf(Move.Use(Feature.CHAT)))

        compose.onNodeWithContentDescription("How to play").performClick()
        compose.onNodeWithText("The only rule I can tell you.").assertExists()
    }

    @Test
    fun theMarkMakesTheMoveOfReadingAsTheMenuDoes() {
        val link = show(listOf(Move.Use(Feature.GUIDE)))

        compose.onNodeWithContentDescription("How to play").performClick()
        compose.onNodeWithText("Close").performClick()
        compose.runOnIdle { assertEquals(listOf(Feature.GUIDE), link.used) }
    }
}
