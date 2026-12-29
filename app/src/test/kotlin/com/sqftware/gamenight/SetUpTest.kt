package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.twister.Mats
import com.sqftware.gamenight.games.twister.Twister
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.seated
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SetUpTest {
    @Test
    fun aTableWithNoGameYetSeatsAsManyAsTheLargestGame() = assertEquals(Catalog.maxOf { it.players.last }, MOST_SEATED)

    @Test
    fun aTableSeatsMoreIfItsSetupDid() {
        for (seatsMore in listOf(false, true)) {
            val model = testModel()
            model.host(Screen.Setup(War, players = 2, Rules.DEFAULT, seatsMore = seatsMore))

            assertEquals(War.seated(seatsMore).last, runBlocking { (model.screen as Screen.Hosting).table.place.first() }.run { players.size + free })
        }
    }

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
