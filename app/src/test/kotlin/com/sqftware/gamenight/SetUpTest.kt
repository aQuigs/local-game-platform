package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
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
}
