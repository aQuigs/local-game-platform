package com.sqftware.gamenight

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.TestJournals
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowToast

/** On the JVM only, where a toast can be read. */
@RunWith(AndroidJUnit4::class)
class ResumedTableTest : PhonesNearby() {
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
}
