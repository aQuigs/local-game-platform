package com.sqftware.gamenight.ui.table

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PassedAroundTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val links = listOf(ann, bea).map { WrittenLink(it, TableView(emptyList()), toAct = setOf(bea)) }
    private val players = listOf(Player(ann, "Ann"), Player(bea, "Bea"))
    private val role = Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {})
    private var looker: Seat? by mutableStateOf(null)

    @Test
    fun theTableTurnsToTheFirstPlayerAtOnceAndToTheNextAMomentAfterAMove() {
        compose.show {
            PassedAround(players, links, role, looker, onLook = { looker = it }) { link, onlookers -> Text("Seat ${link.seat?.index} plays before ${onlookers.map { it.seat?.index }}") }
        }
        assertTrue(compose.shows("Seat 1 plays before [0]"))

        compose.mainClock.autoAdvance = false
        links.forEach { it.snapshots.value = it.snapshots.value.copy(version = 1, toAct = setOf(ann)) }
        compose.mainClock.advanceTimeBy(1_400)
        assertTrue(compose.shows("Seat 1 plays before [0]"))

        compose.mainClock.advanceTimeBy(200)
        assertTrue(compose.shows("Seat 0 plays before [1]"))

        // At once while a timer ticks
        links.forEach { it.snapshots.value = it.snapshots.value.copy(version = 2, view = TableView(emptyList(), ticks = 400), toAct = setOf(bea)) }
        compose.mainClock.advanceTimeBy(200)
        assertTrue(compose.shows("Seat 1 plays before [0]"))
    }
}
