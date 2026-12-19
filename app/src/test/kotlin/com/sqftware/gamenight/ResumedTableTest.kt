package com.sqftware.gamenight

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Journal
import com.sqftware.gamenight.platform.Journals
import com.sqftware.gamenight.platform.TestJournals
import com.sqftware.gamenight.table.Seat
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowToast

/** On the JVM only, where a toast can be read. */
@RunWith(AndroidJUnit4::class)
class ResumedTableTest : PhonesNearby() {
    private val journals = HeldJournals()

    @Test
    fun aHostWhoGoesOnWithAGameLetsFriendsElsewhereBackInAndIsToldTheyNeedANewLink() {
        val journals = TestJournals()
        val left = phone("Ann", journals = journals)
        val bea = phone("Bea")
        left.hostsWar()
        val invite = left.invites()
        bea.does { visit(checkNotNull(tableAt(invite))) }
        await("a seat for Bea") { bea.visit().place != null }
        left.deals()
        left.does { home() }

        val ann = phone("Ann", journals = journals)
        show(ann)
        awaitText("Resume War")
        tap("Resume War")
        await("Ann's table") { ann.screen is Screen.Hosting }
        ann.inviteShown()
        await("Ann to be told") { ShadowToast.shownToastCount() > 0 }
        assertEquals("Friends elsewhere need a new link: tap Menu, then “Invite players back”.", ShadowToast.getTextOfLatestToast())

        val (_, own) = ann.run { (screen as Screen.Hosting).let { ownInvites(it, it.table.invitation.value) } }.single()
        bea.does { visit(checkNotNull(tableAt(own))) }
        await("Bea's seat") { bea.link()?.seat == Seat(1) }
    }

    /** Ann's table, drawn, where a game she paused is loading to go on until [journals] are let go. */
    private fun resumingAtTable(): GameNightModel {
        val ann = phone("Ann", journals = journals)
        show(ann)
        hostByTouch()
        phone("Bea").joins()
        awaitText("Bea")
        tap("Deal")
        await("the game") { ann.link() != null }
        ann.does { (screen as Screen.Hosting).table.pause() }
        await("the game to be kept") { ann.paused.isNotEmpty() }

        journals.isHeld = true
        ann.does { resume(paused.single()) }

        return ann
    }

    @Test
    fun aHostDoesNothingElseInTheLobbyWhileAGameLoadsToGoOn() {
        val ann = resumingAtTable()
        tap("Change game")
        tap("Deal")
        compose.onNodeWithTag("war.jokers").performScrollTo().performClick().assertIsOff()
        compose.onNodeWithText("Keep score").assertExists()
        assertEquals(null, ann.link())

        journals.letGo()
        await("the game to go on") { ann.link() != null }
    }

    @Test
    fun aHostWhoLeavesWhileAGameLoadsIsHeldUpAtNoOtherTable() {
        val ann = resumingAtTable()
        ann.does { home() }
        ann.hostsWar()
        awaitText("Keep score")

        tap("Change game")
        awaitText("Speed")
        journals.letGo()
    }

    /** Hold up whatever is read from them once [isHeld], until they are [let go][letGo]. */
    private class HeldJournals(private val journals: TestJournals = TestJournals()) : Journals by journals {
        private val gate = CountDownLatch(1)

        @Volatile
        var isHeld = false

        override fun get(name: String): Journal = journals[name].let { journal ->
            object : Journal by journal {
                override fun read() = journal.read().also { if (isHeld) gate.await(10, TimeUnit.SECONDS) }
            }
        }

        fun letGo() = gate.countDown()
    }
}
