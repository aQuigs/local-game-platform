package com.sqftware.gamenight.ui.visit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FindScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val anns = OpenTable("a", Sign("Ann", "War"))
    private val cys = OpenTable("c", Sign("Cy", "Shithead"))
    private val joined = mutableListOf<OpenTable>()
    private var back = 0

    private fun show(vararg tables: OpenTable) {
        compose.setContent {
            GameNightTheme {
                FindScreen(tables.toList(), onJoin = { joined += it }, onBack = { back++ })
            }
        }
    }

    @Test
    fun withNoTableFoundItSaysItIsLookingAndWhatMakesATableFindable() {
        show()

        compose.onNodeWithText("Looking for tables nearby…").assertExists()
        compose.onNodeWithText("same Wi-Fi", substring = true).assertExists()
    }

    @Test
    fun afterLookingAWhileWithNothingFoundItSaysWhatToTryUntilATableShowsUp() {
        var found by mutableStateOf(emptyList<OpenTable>())
        compose.setContent {
            GameNightTheme {
                FindScreen(found, onJoin = {}, onBack = {})
            }
        }

        compose.mainClock.advanceTimeBy(9_000)
        compose.onNodeWithText("hotspot instead", substring = true).assertDoesNotExist()

        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("guest networks in hotels and cafés", substring = true).assertExists()
        compose.onNodeWithText("same Wi-Fi", substring = true).assertExists()

        found = listOf(anns)
        compose.onNodeWithText("hotspot instead", substring = true).assertDoesNotExist()
    }

    @Test
    fun eachTableFoundSaysWhoseItIsAndWhatIsPlayedThere() {
        show(anns, cys)

        compose.onNodeWithTag(tableTag(anns)).assertTextContains("Ann's table").assertTextContains("War")
        compose.onNodeWithTag(tableTag(cys)).assertTextContains("Cy's table").assertTextContains("Shithead")
        compose.onNodeWithText("Looking for tables nearby…").assertDoesNotExist()
    }

    @Test
    fun touchingATableJoinsThatOne() {
        show(anns, cys)

        compose.onNodeWithTag(tableTag(cys)).performClick()

        assertEquals(listOf(cys), joined)
    }

    @Test
    fun backIsReported() {
        show()

        compose.onNodeWithText("Back").performClick()

        assertEquals(1, back)
    }
}
