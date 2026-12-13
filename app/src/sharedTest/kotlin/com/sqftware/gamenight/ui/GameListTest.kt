package com.sqftware.gamenight.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.show
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameListTest {
    @get:Rule
    val compose = createComposeRule()

    /** Each tile draws its game's picture, and one that Android cannot read crashes the app as its tab opens. */
    @Test
    fun everyGameIsShownUnderItsTab() {
        var medium by mutableStateOf(Catalog.first().medium)
        compose.show { GameList(Catalog, emptySet(), medium, onMedium = {}, onPick = {}, onFavorite = { _, _ -> }) }

        for ((tab, games) in Catalog.groupBy { it.medium }) {
            medium = tab
            for (game in games) {
                compose.onNodeWithText(game.name).assertExists()
            }
        }
    }
}
