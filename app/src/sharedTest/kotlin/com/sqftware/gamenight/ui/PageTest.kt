package com.sqftware.gamenight.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.breaksBetweenWords
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.layout
import com.sqftware.gamenight.keyboard
import com.sqftware.gamenight.show
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PageTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aGamesNameBesideItsPictureIsBrokenOnlyBetweenWordsOnASmallPhoneInLargeText() {
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(1.5f)) {
                Page("") {
                    for (game in Catalog) {
                        PageTitle(game.name, back = {}, game.name)
                    }
                }
            }
        }

        val broken = Catalog.map { it.name }.filterNot { compose.onNode(hasText(it)).fetchSemanticsNode().layout.breaksBetweenWords }

        assertEquals(emptyList<String>(), broken)
    }

    @Test
    fun aPageStaysAboveAKeyboard() {
        val high = 500
        compose.show { DeviceConfigurationOverride(keyboard(high)) { Page("Games", footer = { Text("Foot") }) {} } }

        val top = compose.onAllNodes(isRoot()).onFirst().fetchSemanticsNode().size.height - high

        assertTrue(compose.onNodeWithText("Foot").fetchSemanticsNode().boundsInRoot.bottom <= top)
    }
}
