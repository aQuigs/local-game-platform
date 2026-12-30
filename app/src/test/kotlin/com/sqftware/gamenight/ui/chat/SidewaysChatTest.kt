package com.sqftware.gamenight.ui.chat

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.show
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** On the JVM alone, where a window can be as low as what a keyboard leaves of a small phone on its side. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w640dp-h97dp-land-mdpi")
class SidewaysChatTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun whatIsTypedIsSeenWhole() {
        val state = ChatState(chat()).apply {
            confide(Talk(chat()).apply { only = listOf("Bea") })
            open()
        }
        compose.show { Chatting(state, "Ann") {} }

        compose.onNodeWithTag(REMARK_TAG).assertHeightIsAtLeast(56.dp)
    }

    private fun chat() = Chat(MutableStateFlow(emptyList())) {}
}
