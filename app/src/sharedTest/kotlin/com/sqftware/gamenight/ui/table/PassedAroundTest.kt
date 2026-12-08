package com.sqftware.gamenight.ui.table

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    private val players = listOf(Player(ann, "Ann"), Player(bea, "Bea"))
    private val links = players.map { WrittenLink(it.seat, TableView(emptyList()), toAct = setOf(ann)) }
    private val looked = mutableListOf<Seat>()

    @Test
    fun theCurtainFallsAMomentAfterAMoveAndStaysDownWhenThePhoneIsTurned() {
        val phone = StateRestorationTester(compose)
        phone.setContent {
            GameNightTheme {
                PassedAround(players, links, Role.OnePhone(onPlayAgain = {}, onLeave = {}), last = ann, onLook = { looked += it }) { Text("Seat ${it.seat.index} looks") }
            }
        }
        compose.mainClock.advanceTimeBy(5_000)
        assertTrue(compose.shows("Seat 0 looks"))

        compose.mainClock.autoAdvance = false
        links.forEach { it.snapshots.value = it.snapshots.value.copy(version = 1, toAct = setOf(bea)) }
        compose.mainClock.advanceTimeBy(1_400)
        assertTrue(compose.shows("Seat 0 looks"))

        compose.mainClock.advanceTimeBy(200)
        assertFalse(compose.shows("Seat 0 looks"))
        compose.onNodeWithText("I'm Bea").assertIsNotEnabled()
        compose.mainClock.autoAdvance = true

        phone.emulateSavedInstanceStateRestore()
        assertFalse(compose.shows("Seat 0 looks"))
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("I'm Bea").performClick()
        assertEquals(listOf(bea), looked)
    }
}
