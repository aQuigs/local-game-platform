package com.sqftware.gamenight.ui.visit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.tap
import com.sqftware.gamenight.transport.lan.LanAddress
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FindScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val anns = OpenTable("a", Sign("Ann", "War"))
    private val cys = OpenTable("c", Sign("Cy", "Shithead"))
    private val typed = OpenTable("10.0.0.7", sign = null)
    private val invited = OpenTable("gamenight:ann", Sign("Ann"), far = true)
    private val unread = "That is not an address a table can be at. Check it against the host's screen."
    private val joined = mutableListOf<OpenTable>()
    private val typedIn = mutableListOf<String>()
    private var code: String? = null
    private var back = 0
    private var found by mutableStateOf(emptyList<OpenTable>())

    /** An address is read as the local network reads one, and only one message holds an invite. */
    private fun show(vararg tables: OpenTable, looks: Boolean = true, reachable: Boolean = true, linked: String = "") {
        found = tables.toList()
        compose.show {
            FindScreen(
                found,
                looks,
                reachable,
                linked,
                isLinked = linked.isNotEmpty(),
                tableAt = { text -> LanAddress.read(text)?.let { OpenTable(it.typed, sign = null) } ?: invited.takeIf { invited.id in text } },
                scan = { code },
                onTyped = { typedIn += it },
                onJoin = { joined += it },
                onBack = { back++ },
            )
        }
    }

    private fun enter(address: String) {
        compose.onNodeWithText("Enter an address").performClick()
        compose.onNodeWithTag(ADDRESS_TAG).performTextInput(address)
    }

    @Test
    fun withNoTableFoundItSaysItIsLookingAndWhatMakesATableFindable() {
        show()

        compose.onNodeWithText("Looking for tables nearby…").assertExists()
        compose.onNodeWithText("same Wi-Fi", substring = true).assertExists()
        compose.onNodeWithText("This phone is not on Wi-Fi.").assertDoesNotExist()
    }

    @Test
    fun onNoNetworkItSaysSoInsteadOfLookingAndAnAddressCanStillBeTyped() {
        show(reachable = false)

        compose.mainClock.advanceTimeBy(10_500)
        compose.onNodeWithText("This phone is not on Wi-Fi.").assertExists()
        compose.onNodeWithText("same Wi-Fi", substring = true).assertExists()
        compose.onNodeWithText("Looking for tables nearby…").assertDoesNotExist()
        compose.onNodeWithText("hotspot instead", substring = true).assertDoesNotExist()

        enter("10.0.0.7")
        compose.onNodeWithText("Join").performClick()

        assertEquals(listOf(typed), joined)
    }

    @Test
    fun withoutLookingNearbyItSaysSoInsteadAndATableCanStillBeJoinedOtherwise() {
        show(looks = false)

        compose.mainClock.advanceTimeBy(10_500)
        compose.onNodeWithText("Game Night may not look for phones nearby", substring = true).assertExists()
        compose.onNodeWithText("same Wi-Fi", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Looking for tables nearby…").assertDoesNotExist()
        compose.onNodeWithText("hotspot instead", substring = true).assertDoesNotExist()

        enter("10.0.0.7")
        compose.onNodeWithText("Join").performClick()

        assertEquals(listOf(typed), joined)
    }

    @Test
    fun afterLookingAWhileWithNothingFoundItSaysWhatToTryUntilATableShowsUp() {
        show()

        compose.mainClock.advanceTimeBy(9_000)
        compose.onNodeWithText("hotspot instead", substring = true).assertDoesNotExist()

        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("tap “Scan the host's code”", substring = true).assertExists()
        compose.onNodeWithText("tap “Enter an address”", substring = true).assertExists()
        compose.onNodeWithText("guest networks in hotels and cafés", substring = true).assertExists()
        compose.onNodeWithText("same Wi-Fi", substring = true).assertExists()

        found = listOf(anns)
        compose.onNodeWithText("hotspot instead", substring = true).assertDoesNotExist()
    }

    @Test
    fun eachTableFoundSaysWhoseItIsAndWhatIsPlayedThere() {
        show(anns, cys)

        compose.onNodeWithTag(tableTag(anns)).assertTextContains("Ann's table").assertTextContains("War")
        compose.onNodeWithTag(tableTag(cys)).assertTextContains("Cy's table").assertTextContains("Shithead")
        compose.onNodeWithText("Looking for tables nearby…").assertDoesNotExist()
    }

    @Test
    fun touchingATableJoinsThatOne() {
        show(anns, cys)

        compose.onNodeWithTag(tableTag(cys)).performClick()

        assertEquals(listOf(cys), joined)
    }

    @Test
    fun anAddressTypedJoinsTheTableThereWhateverIsFound() {
        show(anns)

        enter("10.0.0.7")
        compose.onNodeWithText("Join").performClick()

        assertEquals(listOf(typed), joined)
        assertEquals(listOf("10.0.0.7"), typedIn)
        compose.onNodeWithTag(ADDRESS_TAG).assertDoesNotExist()
    }

    @Test
    fun whatIsTypedThatCouldNotBeAnAddressStaysToBePutRight() {
        show()

        enter("Ann's phone")
        compose.onNodeWithText("As the host's screen shows it, like 192.168.1.23:29452. Type a dot for the colon.").assertExists()
        compose.onNodeWithText("Join").performClick()

        compose.onNodeWithText(unread).assertExists()
        compose.onNodeWithTag(ADDRESS_TAG).assertExists()
        assertEquals(emptyList<OpenTable>(), joined)

        compose.onNodeWithTag(ADDRESS_TAG).performTextReplacement("10.0.0.7")
        compose.onNodeWithText(unread).assertDoesNotExist()
        compose.onNodeWithTag(ADDRESS_TAG).performImeAction()

        assertEquals(listOf(typed), joined)
    }

    @Test
    fun theAddressIsReadyToBeTypedAsSoonAsItIsAskedFor() {
        show()

        compose.onNodeWithText("Enter an address").performClick()

        // A dialog is a window of its own, and nothing in it can be typed into before the device has turned to it
        compose.waitUntil("the address to be ready to type", 5_000) { compose.shows(hasTestTag(ADDRESS_TAG) and isFocused()) }
    }

    @Test
    fun anAddressBeingTypedCanBeGivenUp() {
        show()

        enter("10.0.0.7")
        compose.onNodeWithText("Cancel").performClick()

        compose.onNodeWithTag(ADDRESS_TAG).assertDoesNotExist()
        assertEquals(emptyList<OpenTable>(), joined)
    }

    @Test
    fun anInviteIsTakenUpFromTheMessageItCameIn() {
        show(anns)

        compose.onNodeWithText("Paste an invite").performClick()
        compose.onNodeWithTag(INVITE_TAG).performTextInput("Come play!")
        compose.onNodeWithText("Join").performClick()
        compose.onNodeWithText("There is no invite in that.", substring = true).assertExists()
        assertEquals(emptyList<OpenTable>(), joined)

        compose.onNodeWithTag(INVITE_TAG).performTextReplacement("Come play! gamenight:ann")
        compose.onNodeWithText("Join").performClick()

        assertEquals(listOf(invited), joined)
    }

    @Test
    fun theCodeOfATableNearbyJoinsItAtOnce() {
        code = LanAddress("10.0.0.7").code
        show()

        compose.onNodeWithText("Scan the host's code").performClick()
        compose.waitForIdle()

        assertEquals(listOf(typed), joined)
    }

    @Test
    fun anyOtherCodeIsThereToBeJoinedOnlyWhenThePlayerSaysSo() {
        code = "Come play! gamenight:ann"
        show()

        compose.onNodeWithText("Scan the host's code").performClick()
        compose.onNodeWithTag(INVITE_TAG).assertTextContains(code!!)
        assertEquals(emptyList<OpenTable>(), joined)

        compose.onNodeWithText("Join").performClick()
        assertEquals(listOf(invited), joined)
    }

    @Test
    fun backIsReported() {
        show()

        compose.tap("Back")

        assertEquals(1, back)
    }

    @Test
    fun whereALinkLeadsIsThereToBeJoinedOnlyWhenThePlayerSaysSo() {
        show(linked = "10.0.0.7")

        compose.onNodeWithTag(ADDRESS_TAG).assertTextContains("10.0.0.7")
        assertEquals(emptyList<OpenTable>(), joined)

        compose.onNodeWithText("Join").performClick()
        assertEquals(listOf(typed), joined)
    }
}
