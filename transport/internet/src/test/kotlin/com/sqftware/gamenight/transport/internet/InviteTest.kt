package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.Sign
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InviteTest {
    private val invite = Invite(Door("203.0.113.200", 65535), Invite.newSecret(), Sign("Ann 🂡", "War"))

    @Test
    fun anInviteIsReadFromWhereverInAMessageItIs() {
        val read = Invite.read("Come play!\n${invite.code}\n\nSent from my phone")!!

        assertEquals(invite.door, read.door)
        assertArrayEquals(invite.secret, read.secret)
        assertEquals(invite.sign, read.sign)
        assertEquals(invite.code, read.code)
    }

    @Test
    fun anInviteIsSentAsALinkToThePage() = assertEquals("http://203.0.113.200:65535/#${invite.code}", invite.link)

    @Test
    fun aPlayersOwnInviteLeadsToTheSameTableWithAPassToTheirSeat() {
        val own = invite.link.withPass("Bea & co", "1-a")

        assertEquals("${invite.link}&seat=1-a&name=Bea+%26+co", own)
        assertEquals(invite.code, Invite.read(own)!!.code)
        assertEquals("1-a", passIn("Bea: $own"))
    }

    @Test
    fun aMessageToEveryoneDoesNotSayWhoIsReadingIt() = assertNull(passIn("Bea: ${invite.link.withPass("Bea", "1")}\nCy: ${invite.link.withPass("Cy", "2")}"))

    @Test
    fun whatIsNotAWholeInviteIsNotRead() {
        for (text in listOf("", "Come play!", "gamenight:", "gamenight:AAAA", invite.code.dropLast(1), invite.code.dropLast(4), invite.code + "AAAA", invite.code.replace("gamenight:Ac", "gamenight:As"), invite.code.removePrefix("gamenight:"))) {
            assertNull(text, Invite.read(text))
        }
    }

    @Test
    fun theNamesInAnInviteAreCutToFitAScreen() {
        val long = Invite(invite.door, invite.secret, Sign("A\nn".repeat(50), "War"))

        assertEquals(24, Invite.read(long.code)!!.sign.host.length)
    }
}
