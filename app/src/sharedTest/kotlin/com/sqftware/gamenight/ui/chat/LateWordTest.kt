package com.sqftware.gamenight.ui.chat

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.show
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A keyboard that commits the word it was on only after the remark it ends has been sent. */
@RunWith(AndroidJUnit4::class)
class LateWordTest {
    @get:Rule
    val compose = createComposeRule()

    private val said = mutableListOf<String>()
    private val state = ChatState(Chat(MutableStateFlow(emptyList())) { said += it }).apply { open() }

    private lateinit var keyboard: InputConnection

    @Before
    fun typeARemark() {
        compose.show { Chatting(state, "Ann") {} }
        compose.onNodeWithTag(REMARK_TAG).performClick()
        connect()

        keyboard {
            commitText("see you ", 1)
            setComposingText("there", 1)
        }
        assertEquals("see you there", state.everyone.typed)
    }

    private fun connect() {
        val root = compose.onNodeWithTag(REMARK_TAG).fetchSemanticsNode().root as ViewRootForTest

        keyboard = compose.runOnIdle { checkNotNull(root.view.onCreateInputConnection(EditorInfo())) }
    }

    private fun keyboard(act: InputConnection.() -> Unit) {
        compose.runOnIdle { keyboard.act() }
        compose.waitForIdle()
    }

    private fun touchSend() {
        compose.onNodeWithContentDescription("Send").performClick()
        compose.waitForIdle()
    }

    @Test
    fun aLateWordStaysOutOfTheFieldAndTheNextRemarkGoesIn() {
        touchSend()
        keyboard { commitText("there", 1) }
        assertEquals("", state.everyone.typed)

        connect()
        keyboard { commitText("there ", 1) }
        assertEquals("", state.everyone.typed)

        connect()
        keyboard { commitText("t", 1) }
        keyboard { commitText("here", 1) }
        assertEquals("there", state.everyone.typed)
        assertEquals(listOf("see you there"), said)
    }

    @Test
    fun aWordCommittedRightAfterTheSendKeyStaysOut() {
        keyboard {
            performEditorAction(EditorInfo.IME_ACTION_SEND)
            commitText("there ", 1)
        }

        assertEquals("", state.everyone.typed)
        assertEquals(listOf("see you there"), said)
    }

    @Test
    fun theSameWordCanBeSentAgainAMomentLater() {
        touchSend()
        compose.mainClock.advanceTimeBy(1_000)
        connect()
        keyboard { commitText("there", 1) }

        assertEquals("there", state.everyone.typed)
    }
}
