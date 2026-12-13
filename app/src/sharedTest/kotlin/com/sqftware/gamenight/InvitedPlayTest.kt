package com.sqftware.gamenight

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.home.INVITE_TAG
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Play between phones that are not near each other, by invite. */
@RunWith(AndroidJUnit4::class)
class InvitedPlayTest : PhonesNearby() {
    private fun GameNightModel.invites(): String {
        does { invite(screen as Screen.Hosting, address = null) }

        return inviteShown()
    }

    private fun GameNightModel.inviteShown(): String {
        val invitation = (screen as Screen.Hosting).table.invitation

        await("an invite to $name's table") { invitation.value is Invitation.Open }
        return (invitation.value as Invitation.Open).code
    }

    @Test
    fun aHostSeatsFriendsNearbyAndElsewhereAtOneTable() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        val cy = phone("Cy")
        show(ann)

        hostByTouch()
        shoot("invite-none")
        tap("Invite friends elsewhere")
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
        tap("Invite friends elsewhere")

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

        tap("Join with an invite")
        compose.onNodeWithTag(INVITE_TAG).performTextInput(invite)
        shoot("invite-pasted")
        tap("Join")
        awaitText("Waiting for Ann to deal")

        ann.does { home() }
        awaitText("Ann closed the table.")
        assertEquals(Parting.ENDED, bea.visit().parted)
        tap("OK")
        awaitText("Host a game")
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

        awaitText("Waiting for Ann to deal")
    }

    @Test
    fun aGuestWhoLeavesTheWifiMidGameComesBackByAnInviteFromTheTable() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        ann.hostsWar()
        bea.joins()
        ann.deals()
        show(ann)

        awaitDescribed("Menu")
        compose.openAtTable("Invite players back")
        tap("Invite friends elsewhere")
        awaitText("Share invite")
        shoot("invite-back")
        val invite = ann.inviteShown()
        goOutOfRange()
        await("Bea to lose the line") { bea.visit().returning }

        show(bea)
        bea.does { follow(invite) }
        tap("Join")

        await("Bea's seat") { bea.link()?.seat == Seat(1) }
    }

    @Test
    fun oneWhoseFriendsGameIsUnderWayIsLeftWhereTheyCameFrom() {
        val ann = phone("Ann")
        ann.hostsWar()
        val invite = ann.invites()
        phone("Cy").joins()
        ann.deals()
        show(phone("Bea"))

        tap("Join with an invite")
        compose.onNodeWithTag(INVITE_TAG).performTextInput(invite)
        tap("Join")
        awaitText("OK")
        tap("OK")

        awaitText("Join with an invite")
    }
}
