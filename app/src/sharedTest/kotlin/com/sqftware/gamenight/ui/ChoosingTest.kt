package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChoosingTest {
    @get:Rule
    val compose = createComposeRule()

    private val goals = listOf(0, 200, 500)

    private fun show(width: Dp) = compose.show {
        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(width, 640.dp))) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Choices("lives", listOf(1, 3, 5), chosen = 3) {}
                Choices("goal", goals, chosen = 0, title = { if (it == 0) "One hand" else "$it" }) {}
            }
        }
    }

    private fun height(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().size.height

    private fun goalHeights() = goals.map { height("goal:$it") }.toSet()

    @Test
    fun choicesKeepToOneLine() {
        show(411.dp)

        assertEquals(setOf(height("lives:3")), goalHeights())
    }

    @Test
    fun choicesWithNoRoomForOneLineAreAllAsTall() {
        show(200.dp)

        assertTrue(goalHeights().single() > height("lives:3"))
    }
}
