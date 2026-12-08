package com.sqftware.gamenight.platform

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoritesTest {
    @Test
    fun noGameIsAFavoriteUntilOneIsChosen() = assertEquals(emptySet<String>(), SavedFavorites(TestStore()).current)

    @Test
    fun whatAPlayerChoseIsStillThereTheNextTimeTheAppRuns() {
        val store = TestStore()

        for (chosen in listOf(setOf("War"), setOf("War", "Go Fish"), emptySet())) {
            SavedFavorites(store).current = chosen

            assertEquals(chosen, SavedFavorites(store).current)
        }
    }

    @Test
    fun favoritesAreReadBackAsPhonesHaveAlwaysSavedThem() =
        assertEquals(setOf("War", "Go Fish"), SavedFavorites(TestStore("favorites" to "War\nGo Fish")).current)
}
