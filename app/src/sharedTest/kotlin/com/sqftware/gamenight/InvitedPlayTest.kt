package com.sqftware.gamenight

import android.content.Context
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.copiedText
import com.sqftware.gamenight.ui.visit.INVITE_TAG
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Play between phones that are not near each other, by invite. */
@RunWith(AndroidJUnit4::class)
class InvitedPlayTest : PhonesNearby() {
    @Test
    fun aHostSeatsFriendsNearbyAndElsewhereAtOneTable() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        val cy = phone("Cy")
        show(ann)

        hostByTouch()
        shoot("invite-none")
        tap("Send an invite")
        awaitText("Share invite")
        shoot("invite-open")
        bea.joins()
        cy.does { visit(checkNotNull(tableAt(ann.inviteShown()))) }
        awaitText("Cy")

        tap("Deal")
        await("cards for Bea and Cy") { bea.link() != null && cy.link() != null }
    }

    @Test
    fun aHostWhoseRouterIsShutIsToldHowToOpenIt() {
        internet.shut = Invitation.RouterShut(29453, "192.168.1.23")
        show(phone("Ann"))

        hostByTouch()
        tap("Send an invite")

        awaitText("Enter public address")
        shoot("invite-router-shut")
    }

    @Test
    fun aFriendElsewhereJoinsByTheirInviteAndGoesHomeWhenTheTableEnds() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        ann.hostsWar()
        val invite = ann.invites()
        show(bea)
        shoot("invite-home")

        tap("Join a table")
        tap("Paste an invite")
        compose.onNodeWithTag(INVITE_TAG).performTextInput(invite)
        shoot("invite-pasted")
        tap("Join")
        awaitText("Waiting for Ann to start")

        ann.does { home() }
        awaitText("Ann closed the table.")
        assertEquals(Parting.ENDED, bea.visit().parted)
        tap("OK")
        awaitDescribed("Your stats")
    }

    @Test
    fun aFriendElsewhereWhoTapsTheirInviteIsAskedAndJoins() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        ann.hostsWar()
        val invite = ann.invites()
        show(bea)

        bea.does { follow(invite) }
        awaitText("Not now")
        shoot("invite-tapped")
        tap("Join")

        awaitText("Waiting for Ann to start")
    }

    @Test
    fun aGuestWhoLeavesTheWifiMidGameComesBackByAnInviteFromTheTable() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        ann.hostsWar()
        bea.joins()
        phone("Cy").joins()
        ann.deals()
        show(ann)

        awaitDescribed("Menu")
        compose.openAtTable("Invite players back")
        tap("Send an invite")
        awaitText("Share invite")
        shoot("invite-back")
        tap("Copy everyone's links")
        val message = ApplicationProvider.getApplicationContext<Context>().copiedText()
        assertEquals(listOf("Tap your own link to get back to the game:", "Bea: ", "Cy: "), message.lines().map { it.substringBefore("invite:") })
        val invite = ann.inviteShown()
        goOutOfRange()
        await("Bea to lose the line") { bea.visit().returning }

        show(bea)
        bea.does { follow(invite) }
        tap("Join")

        await("Bea's seat") { bea.link()?.seat == Seat(1) }

        val tablet = phone("Cy's tablet")
        tablet.does { visit(checkNotNull(tableAt(message.lines().last()))) }
        await("Cy's seat") { tablet.link()?.seat == Seat(2) }
    }

    @Test
    fun aGuestByInviteWhoJoinsTheHostsWifiMidGameRejoinsFromHome() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        ann.hostsWar()
        val invite = ann.invites()
        bea.does { visit(checkNotNull(tableAt(invite))) }
        await("Bea at the table") { bea.visit().place != null }
        ann.deals()
        await("Bea's cards") { bea.link() != null }

        bea.does { home() }
        runBlocking { internet.goOutOfRange() }
        show(bea)
        awaitText("Rejoin Ann's table")
        compose.onNodeWithText("Join Ann's table?").assertDoesNotExist()
        rejoin("Rejoin Ann's table")

        await("Bea's seat") { bea.link()?.seat == Seat(1) }
    }

    @Test
    fun oneTurnedAwayFromAFriendsGameIsLeftWhereTheyCameFrom() {
        val ann = phone("Ann")
        ann.hostsWar()
        val invite = ann.invites()
        phone("Cy").joins()
        ann.deals()
        // Anyone else would watch
        show(phone("Cy"))

        tap("Join a table")
        tap("Paste an invite")
        compose.onNodeWithTag(INVITE_TAG).performTextInput(invite)
        tap("Join")
        awaitText("OK")
        tap("OK")

        awaitText("Paste an invite")
    }
}
