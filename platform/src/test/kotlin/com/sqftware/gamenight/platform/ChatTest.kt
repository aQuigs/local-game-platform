package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Seat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatTest {
    private val room = Room(Countdown, host = "Ann", seeds = { 0 })

    private suspend fun TestScope.seated(name: String, key: String? = null) = backgroundScope.join(room, name, key).also { it.place() }

    private suspend fun Chat.heard(count: Int) = remarks.filterNotNull().first { it.size == count }.map { "${it.by}: ${it.text}" }

    @Test
    fun everyoneHearsWhatAnyoneSaysUnderTheNameTheySitUnder() = runTest {
        val bea = seated("Bea")
        val other = seated("Bea")

        room.chat.say("Hello")
        bea.guest.chat.heard(1)
        other.guest.chat.say("Hi Ann")

        val heard = listOf("Ann: Hello", "Bea 2: Hi Ann")
        assertEquals(listOf(heard, heard, heard), listOf(room.chat, bea.guest.chat, other.guest.chat).map { it.heard(2) })
        assertEquals(listOf(1, 2), bea.guest.chat.remarks.value?.map { it.number })
    }

    @Test
    fun aGuestCatchesUpOnWhatWasSaidBeforeItCameAndWhileItWasAway() = runTest {
        room.chat.say("Anyone?")
        val bea = seated("Bea")
        assertEquals(listOf("Ann: Anyone?"), bea.guest.chat.heard(1))

        room.deal()
        bea.link()
        bea.guestEnd.close()
        room.place.first { it.away == setOf(Seat(1)) }
        room.chat.say("Come back")

        assertEquals(listOf("Ann: Anyone?", "Ann: Come back"), seated("Bea", bea.guest.visit.value.key).guest.chat.heard(2))
    }

    @Test
    fun whatIsSaidInAGameLeavesTheGameAlone() = runTest {
        val bea = seated("Bea")
        room.deal()
        val link = bea.link()

        bea.guest.chat.say("Good luck")
        room.chat.heard(1)
        runCurrent()

        assertEquals(link, bea.place().link)
        assertEquals(1, bea.hostEnd.sent.count(::isShowing))
    }

    @Test
    fun onlyThoseSeatedAreHeardOrHear() = runTest {
        val (hostEnd, guestEnd) = connectedLines()
        backgroundScope.launch { room.serve(hostEnd) }

        room.chat.say("Secret")
        guestEnd.send(FromGuest.Say("Boo").written())
        runCurrent()

        assertEquals(listOf("Ann: Secret"), room.chat.heard(1))
        assertEquals(emptyList<String>(), hostEnd.sent)
    }

    @Test
    fun aRemarkIsOneLineOfNoMoreThanAFewSentencesHoweverItArrives() = runTest {
        val bea = seated("Bea")

        bea.guest.chat.say("  \n ")
        bea.guest.chat.say(" one\ntwo ")
        bea.guest.chat.say("x".repeat(LONGEST_REMARK + 1))

        assertEquals(listOf("Bea: onetwo", "Bea: " + "x".repeat(LONGEST_REMARK)), room.chat.heard(2))
    }

    @Test
    fun aRemarkCannotBeMadeToReadBackward() = runTest {
        room.chat.say("\u202Ehttps://a.com/moc.b//:sptth\u2066")

        assertEquals(listOf("Ann: https://a.com/moc.b//:sptth"), room.chat.heard(1))
    }

    @Test
    fun aGuestWhoNeverStopsTalkingDoesNotSwampTheOthers() = runTest {
        val bea = seated("Bea")
        val cy = seated("Cy")
        runCurrent()

        repeat(1_000) { cy.guest.chat.say("$it") }
        bea.guest.chat.remarks.first { it?.lastOrNull()?.text == "999" }

        assertTrue(bea.hostEnd.sent.count { readFromHost(it) is FromHost.Said } < 5)
    }

    @Test
    fun onlyTheLatestAreKept() = runTest {
        repeat(80) { room.chat.say("$it") }

        assertEquals((31..80).toList(), room.chat.remarks.value?.map { it.number })
    }
}
