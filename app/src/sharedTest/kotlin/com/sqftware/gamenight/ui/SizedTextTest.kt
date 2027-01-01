package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.layout
import com.sqftware.gamenight.show
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SizedTextTest {
    @get:Rule
    val compose = createComposeRule()

    private var room by mutableStateOf(40.dp)
    private var size by mutableStateOf(TextAutoSize.StepBased(5.sp, 20.sp))

    private val drawn get() = compose.onNodeWithText("Points 2").fetchSemanticsNode().layout.multiParagraph.maxIntrinsicWidth

    @Before
    fun show() = compose.show { Box(Modifier.width(200.dp).height(room)) { SizedText("Points 2", autoSize = size) } }

    @Test
    fun whatWasSqueezedIsAsLargeAsBefore() {
        val before = drawn

        compose.change { room = 8.dp }
        assertTrue("squeezed", drawn < before)

        compose.change { room = 40.dp }
        assertEquals(before, drawn, 0f)
    }

    @Test
    fun whatMayBeLargerIs() {
        val before = drawn

        compose.change { size = TextAutoSize.StepBased(5.sp, 10.sp) }
        assertTrue("smaller", drawn < before)

        compose.change { size = TextAutoSize.StepBased(5.sp, 20.sp) }
        assertEquals(before, drawn, 0f)
    }
}
