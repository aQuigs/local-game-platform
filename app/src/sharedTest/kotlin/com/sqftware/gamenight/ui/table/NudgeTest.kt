package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The words that say who the table waits on, touched to nudge them. */
@RunWith(AndroidJUnit4::class)
class NudgeTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(3)
    private val others = table.players.filter { it.seat != table.me }
    private val names = others.joinToString { it.name }
    private val link = WrittenLink(table.me, table.view(hand = "7H KS"), toAct = others.map { it.seat }.toSet())

    private fun show(role: Role = Role.Guest("Bea", onLeave = {})) = compose.show { TableScreen(table.players, listOf(link), role) }

    private fun nudged(vararg by: Pair<Seat, Seat?>) = compose.change { link.nudges.value = mapOf(*by) }

    @Test
    fun aTouchOnThemNudgesUntilAllOfThoseHaveBeen() {
        val (first, second) = others.map { it.seat }
        show()
        nudged(first to second, second to null)

        compose.onNodeWithText("Waiting on $names").performClick()
        assertEquals(1, link.nudged)

        nudged(first to second, second to table.me)
        compose.onNodeWithText("Nudged $names").assertHasNoClickAction()
    }

    @Test
    fun theyAreOnlyWordsWhereNobodyHearsANudge() {
        show()

        compose.onNodeWithText("Waiting on $names").assertHasNoClickAction()
    }

    @Test
    fun theyAreOnlyWordsOnAPhoneThatIsShared() {
        show(Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}))
        nudged(*others.map { it.seat to null }.toTypedArray())

        compose.onNodeWithText("Waiting on $names").assertHasNoClickAction()
    }

    @Test
    fun aPlayerIsToldWhoNudgesThem() {
        show()
        nudged(table.me to null)

        nudged(table.me to others.first().seat)

        compose.onNodeWithText("${others.first().name} nudged you").assertExists()
    }
}
