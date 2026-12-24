package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.twister.Mats
import com.sqftware.gamenight.games.twister.Twister
import com.sqftware.gamenight.platform.MOST_SEATED
import com.sqftware.gamenight.table.Rules
import org.junit.Assert.assertEquals
import org.junit.Test

class SetUpTest {
    @Test
    fun aTableWithNoGameYetSeatsAsManyAsTheLargestGame() = assertEquals(Catalog.maxOf { it.players.last }, MOST_SEATED)

    @Test
    fun aGameOfMoreThanOnePhoneIsForIsSetUpThereForAsManyAsItIs() {
        val model = testModel()
        fun setUp(sharing: Boolean) = model.run {
            setUp(Twister, players = 4, Rules.DEFAULT.with(Twister.mats, Mats.SHARED.ordinal), sharing = sharing)
            screen as Screen.Setup
        }

        assertEquals(listOf(4 to Mats.SHARED, 2 to Mats.ONE), listOf(false, true).map { sharing -> setUp(sharing).let { it.players to Mats.entries[it.played[Twister.mats]] } })
    }
}
