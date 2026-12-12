package com.sqftware.gamenight

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.ui.chat.REMARK_TAG
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Players at a table of phones nearby talking to each other. */
@RunWith(AndroidJUnit4::class)
class ChatNearbyTest : PhonesNearby() {
    private val GameNightModel.chat: Chat get() = when (val at = screen) {
        is Screen.Hosting -> at.table.chat
        is Screen.Visiting -> at.visited.chat
        else -> error("$name is at no table")
    }

    private fun GameNightModel.says(text: String) = does { chat.say(text) }

    private fun GameNightModel.hears(text: String) = await("$name to hear \"$text\"") { chat.remarks.value?.lastOrNull()?.text == text }

    private fun type(text: String) = compose.onNodeWithTag(REMARK_TAG).performTextInput(text)

    private fun touch(described: String) = compose.onNodeWithContentDescription(described).performClick()

    /** What pops up goes again by itself. */
    private fun awaitGone(text: String) {
        compose.mainClock.advanceTimeBy(4_000)
        await("\"$text\" to go") { !compose.shows(text) }
    }

    /** On a device, the first press of back may only put the keyboard away. */
    private fun close() {
        while (compose.shows(hasTestTag(REMARK_TAG))) compose.back()
    }

    @Test
    fun aHostChatsInTheLobbyAndThroughAGame() {
        val bea = phone("Bea")
        show(phone("Ann"))
        hostByTouch()
        bea.joins()
        awaitText("Bea")
        bea.says("Anyone there?")
        awaitText("Anyone there?")
        shoot("chat-arrives-lobby")
        awaitGone("Anyone there?")
        awaitText("1")
        shoot("chat-unread-lobby")

        tap("Chat")
        awaitText("Anyone there?")
        compose.onNodeWithContentDescription("Send").assertIsNotEnabled()
        type("Ready when you are")
        shoot("chat-typing", KEYBOARD)
        touch("Send")
        bea.hears("Ready when you are")
        bea.says("Rules are at www.pagat.com/war/war.html. Deal!")
        awaitText("Rules are at www.pagat.com/war/war.html. Deal!")
        shoot("chat")
        close()

        tap("Deal")
        awaitDescribed("Chat")
        bea.says("Good luck")
        awaitDescribed("Chat, 1 unread")
        awaitText("Good luck")
        shoot("chat-arrives-table")
        awaitGone("Good luck")
        shoot("chat-unread-table")
        touch("Chat, 1 unread")
        awaitText("Good luck")
        close()
        awaitDescribed("Chat")

        bea.says("Nice one")
        awaitText("Nice one")
        tap("Nice one")
        await("the chat") { compose.shows(hasTestTag(REMARK_TAG)) }
    }

    @Test
    fun whatAGuestTypesIsKeptUntilItCanBeHeard() {
        val ann = phone("Ann")
        ann.hostsWar()
        show(phone("Bea"))
        joinByTouch("Ann")
        awaitText("Waiting for Ann to deal")
        ann.deals()
        awaitDescribed("Chat")
        touch("Chat")
        type("Hello")

        goOutOfRange()
        await("no way to send") { compose.shows(hasContentDescription("Send") and isNotEnabled()) }
        compose.onNodeWithTag(REMARK_TAG).assertTextContains("Hello")

        neighborhood.cannotReach = false
        await("a way to send") { compose.shows(hasContentDescription("Send") and isEnabled()) }
        touch("Send")
        ann.hears("Hello")
    }

    @Test
    fun onlyWhatIsSaidOnceAGuestIsThereIsNews() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        ann.hostsWar()
        ann.says("Anyone?")
        show(bea)
        joinByTouch("Ann")
        bea.hears("Anyone?")
        awaitText("1")
        assertFalse(compose.shows("Anyone?"))

        ann.says("Welcome")
        awaitText("Welcome")
    }

    @Test
    fun aTableOnOnePhoneHasNoChat() {
        show(phone("Ann"))
        tap("War")
        compose.dealHere()
        awaitDescribed("How to play")

        assertFalse(compose.shows(hasContentDescription("Chat")))
    }
}
