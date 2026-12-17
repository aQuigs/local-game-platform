package com.sqftware.gamenight

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.ui.chat.REMARK_TAG
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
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
        compose.awaitGone("Anyone there?")
        awaitText("1")
        shoot("chat-unread-lobby")

        tap("Chat")
        awaitText("Anyone there?")
        compose.onNodeWithContentDescription("Send").assertIsNotEnabled()
        type("Ready when you are")
        shoot("chat-typing", KEYBOARD)
        tap("Send")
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
        compose.awaitGone("Good luck")
        shoot("chat-unread-table")
        tap("Chat, 1 unread")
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
        awaitText("Waiting for Ann to start")
        ann.deals()
        awaitDescribed("Chat")
        tap("Chat")
        type("Hello")

        goOutOfRange()
        await("no way to send") { compose.shows(hasContentDescription("Send") and isNotEnabled()) }
        compose.onNodeWithTag(REMARK_TAG).assertTextContains("Hello")

        neighborhood.cannotReach = false
        await("a way to send") { compose.shows(hasContentDescription("Send") and isEnabled()) }
        tap("Send")
        ann.hears("Hello")
    }

    @Test
    fun aGuestKeepsTheChatOpenWhileTheGameDealtIsYetToBeShown() {
        val dealt = CompletableDeferred<Unit>()
        // What a host says between a deal and its first view, which a real one sends at once
        openTable("Flo") { line ->
            line.send("""{"type":"seated","game":"War","players":["Flo","Bea"],"seat":1,"key":"k","match":null}""")
            dealt.await()
            line.send("""{"type":"seated","game":"War","players":["Flo","Bea"],"seat":1,"key":"k","match":1}""")
            awaitCancellation()
        }
        val bea = phone("Bea")
        show(bea)
        joinByTouch("Flo")
        awaitText("Waiting for Flo to start")
        tap("Chat")
        await("the chat") { compose.shows(hasTestTag(REMARK_TAG)) }

        dealt.complete(Unit)
        await("the deal") { bea.visit().place?.match != null }
        compose.onNodeWithTag(REMARK_TAG).assertExists()
        compose.onNodeWithText("Joining", substring = true).assertDoesNotExist()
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
        awaitDescribed("Menu")

        assertFalse(compose.shows(hasContentDescription("Chat")))
    }
}
