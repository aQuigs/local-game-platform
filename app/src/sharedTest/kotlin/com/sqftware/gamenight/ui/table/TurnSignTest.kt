package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.platform.TurnSign
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TurnSignTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(2)
    private val bea = Seat(1)
    private val guest = Role.Guest("Bea", onLeave = {})

    private fun link(toAct: Set<Seat> = setOf(table.me)) = WrittenLink(table.me, table.view(hand = "7H KS"), listOf(table.play(0)), toAct)

    private fun show(vararg links: WrittenLink = arrayOf(link()), sign: TurnSign = TurnSign.BAR, role: Role = guest) = compose.show { TableScreen(table.players, links.toList(), role, turnSign = sign) }

    private fun bar() = compose.onNodeWithText("Your turn")

    @Test
    fun theBarComesWithTheTurnAndGoesWithIt() {
        val link = link(toAct = setOf(bea))
        show(link)
        bar().assertDoesNotExist()

        compose.change { link.snapshots.value = link.snapshots.value.copy(version = 1, toAct = setOf(table.me)) }
        bar().assertExists()

        compose.change { link.snapshots.value = link.snapshots.value.copy(version = 2, toAct = setOf(bea)) }
        bar().assertDoesNotExist()
        compose.onNodeWithText("Ann").assertExists()
    }

    @Test
    fun aPlayerWhoLikesAnotherSignHasTheirNameOnItsTag() {
        show(sign = TurnSign.RIM)

        bar().assertDoesNotExist()
        compose.onNodeWithContentDescription("Waiting on Ann").assertExists()
    }

    @Test
    fun itIsNobodysTurnWhileEveryoneActs() {
        show(link(toAct = setOf(table.me, bea)))

        bar().assertDoesNotExist()
    }

    @Test
    fun aPlayerWhoMayPickThemselvesSeesTheirName() {
        show(WrittenLink(table.me, table.view(hand = "7H KS"), table.players.map { Move.Point(it.seat) }, setOf(table.me)))

        bar().assertDoesNotExist()
        compose.onNodeWithContentDescription("Waiting on Ann").assertExists()
    }

    @Test
    fun aPhoneThatSeveralSeatsShareKeepsToTheTags() {
        show(link(), WrittenLink(bea, table.view(hand = "7H KS"), toAct = setOf(table.me)))

        bar().assertDoesNotExist()
        compose.onNodeWithContentDescription("Waiting on Ann").assertExists()
    }

    @Test
    fun aPhoneThatIsPassedAroundNamesWhoIsToHoldIt() {
        show(role = Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}))

        bar().assertDoesNotExist()
        compose.onNodeWithContentDescription("Waiting on Ann").assertExists()
    }
}
