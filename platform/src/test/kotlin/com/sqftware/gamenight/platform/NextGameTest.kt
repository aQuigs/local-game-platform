package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.left
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A table going from one game to another, by its host's choice or by a vote. */
@OptIn(ExperimentalCoroutinesApi::class)
class NextGameTest {
    private class Named(override val name: String, override val players: IntRange) : Game<Countdown.State> by Countdown

    private val duel = Named("Duel", 2..2)
    private val crowd = Named("Crowd", 3..8)
    private val games = listOf(Countdown, duel, crowd)
    private val room = Room(Countdown, host = "Ann", seeds = { 0 })

    private suspend fun TestScope.seated(name: String) = backgroundScope.join(room, name).also { it.place() }

    private suspend fun ballot() = room.place.first().ballot?.associate { it.game to it.votes.map(Seat::index) }

    private suspend fun winOneGame(guest: SeatLink) {
        val links = listOf(room.hostLink(), guest)

        while (true) {
            val now = links.first().snapshots.first().takeIf { it.outcome == null } ?: return
            val link = links[now.toAct.single().index]
            link.snapshots.first { it.version == now.version }.let { link.play(it.moves.first(), it.version) }
            links.first().snapshots.first { it.version > now.version }
        }
    }

    @Test
    fun aTableChangesGamesAndKeepsItsPlayersAndTheirStandings() = runTest {
        val bea = seated("Bea")
        room.deal()
        winOneGame(bea.link())

        assertTrue(room.change(crowd, Rules.DEFAULT.with(Countdown.startOption, 21)))

        val place = bea.guest.visit.first { it.place?.game == "Crowd" }.place!!
        assertEquals(listOf("Ann", "Bea"), place.players)
        assertEquals(listOf(1, 1), place.standings.map { it.tally.played })
        assertEquals(Countdown.guide(Rules.DEFAULT.with(Countdown.startOption, 21)), place.guide)
        assertNull(place.link)
        assertFalse("too few for it", room.deal())

        val cy = seated("Cy")
        assertTrue(room.deal())
        assertEquals(21, cy.link().snapshots.first().left)
    }

    @Test
    fun aMoveFromTheGameBeforeIsNoMoveInTheNext() = runTest {
        val bea = seated("Bea")
        room.deal()
        val before = bea.link()
        room.hostLink().let { it.take(1, it.snapshots.first().version) }
        before.snapshots.first { it.version == 1 }

        room.change(duel, Rules.DEFAULT)
        room.deal()
        before.take(1, 1)
        runCurrent()

        assertEquals(10, room.hostLink().snapshots.first().left)
    }

    @Test
    fun aTableDoesNotChangeToAGameThatTakesFewerThanAreAtIt() = runTest {
        seated("Bea")
        seated("Cy")

        assertFalse(room.change(duel, Rules.DEFAULT))
        assertEquals("Countdown", room.place.first().game)
    }

    @Test
    fun theGameChangedToSaysHowManyMaySit() = runTest {
        seated("Bea")
        room.change(duel, Rules.DEFAULT)
        assertEquals(Parting.FULL, backgroundScope.join(room, "Cy").parted())

        room.change(crowd, Rules.DEFAULT)
        assertEquals(3, seated("Cy").place().players.size)
    }

    @Test
    fun aLineupCountsItsGamesForPointsOneAfterAnotherUntilItIsOver() = runTest {
        val bea = seated("Bea")
        room.lineUp(Lineup(listOf("Countdown", "Duel"), prize = Prize.WINS))
        room.deal()
        winOneGame(bea.link())

        val one = checkNotNull(bea.guest.visit.first { it.place?.lineup?.played == 1 }.place?.lineup)
        assertEquals("Duel", one.next)
        assertEquals(1, one.scores.sumOf { it.total })

        room.change(duel, Rules.DEFAULT)
        room.deal()
        winOneGame(bea.guest.visit.first { it.place?.game == "Duel" && it.place?.link != null }.place!!.link!!)
        assertEquals("over, until another game is dealt", null, room.place.first { it.lineup?.played == 2 }.lineup?.next)

        room.deal()
        assertNull(room.place.first().lineup)
    }

    @Test
    fun aGameDealtInsteadOfTheOneUpNextTakesItsPlace() = runTest {
        val bea = seated("Bea")
        room.lineUp(Lineup(listOf("Countdown", "Duel"), prize = Prize.WINS))
        room.deal()
        winOneGame(bea.link())

        // As where more are at the table by now than the next one takes
        room.deal()

        assertEquals(listOf("Countdown", "Countdown"), room.place.first().lineup?.games)
    }

    @Test
    fun aGameOfALineupThatIsCutShortIsStillToBePlayed() = runTest {
        seated("Bea")
        room.lineUp(Lineup(listOf("Countdown", "Duel"), prize = Prize.WINS))
        room.deal()
        room.gather()

        assertEquals("Countdown", room.place.first().lineup?.next)
    }

    @Test
    fun everyoneVotesForAsManyGamesAsTheyLikeAndSeesTheVotes() = runTest {
        val bea = seated("Bea")
        room.takeVote(games)
        bea.guest.visit.first { it.place?.ballot != null }

        bea.guest.vote("Countdown", isFor = true)
        bea.guest.vote("Duel", isFor = true)
        room.vote("Duel", isFor = true)
        runCurrent()

        assertEquals(mapOf("Countdown" to listOf(1), "Duel" to listOf(0, 1)), ballot())
        assertEquals(room.place.first().ballot, bea.place().ballot)

        bea.guest.vote("Duel", isFor = false)
        bea.guest.vote("No such game", isFor = true)
        runCurrent()
        assertEquals(mapOf("Countdown" to listOf(1), "Duel" to listOf(0)), ballot())
    }

    @Test
    fun onlyGamesThatSuitThoseAtTheTableAreVotedOn() = runTest {
        val bea = seated("Bea")
        val cy = seated("Cy")
        room.takeVote(games)
        cy.guest.vote("Crowd", isFor = true)
        runCurrent()
        assertEquals(mapOf("Countdown" to emptyList(), "Crowd" to listOf(2)), ballot())

        bea.guestEnd.close()
        runCurrent()
        assertEquals("Cy has moved up", mapOf("Countdown" to emptyList(), "Duel" to emptyList<Int>()), ballot())
    }

    @Test
    fun aVoteTakenAfterAGamePutsItAway() = runTest {
        val bea = seated("Bea")
        room.deal()
        bea.link()

        room.takeVote(games)

        val place = bea.guest.visit.first { it.place?.ballot != null }.place
        assertNull(place?.link)
    }

    @Test
    fun aVoteIsOverOnceAGameIsChosenOrDealtAndTheNextStartsAfresh() = runTest {
        seated("Bea")
        val endings = listOf({ room.change(duel, Rules.DEFAULT) }, { room.deal() })

        for (end in endings) {
            room.takeVote(games)
            room.vote("Duel", isFor = true)
            end()
            assertNull(ballot())

            room.takeVote(games)
            assertEquals(emptyList<Int>(), ballot()?.get("Duel"))
        }
    }

    @Test
    fun aVoteCalledOffKeepsItsVotesButTakesNoMore() = runTest {
        val bea = seated("Bea")
        room.takeVote(games)
        room.vote("Duel", isFor = true)

        room.callOffVote()
        assertNull(bea.guest.visit.first { it.place?.ballot == null }.place?.ballot)
        bea.guest.vote("Duel", isFor = true)
        runCurrent()

        room.takeVote(games)
        assertEquals(listOf(0), ballot()?.get("Duel"))
    }

    @Test
    fun theGamesWithTheMostVotesLead() {
        val none = Candidate("A")
        val one = Candidate("B", setOf(Seat(0)))
        val two = Candidate("C", setOf(Seat(0), Seat(1)))

        assertEquals(emptyList<Candidate>(), listOf(none).leaders)
        assertEquals(listOf(two), listOf(none, one, two).leaders)
        assertEquals(listOf(one, one.copy("D")), listOf(none, one, one.copy("D")).leaders)
    }

    @Test
    fun aTableIsFoundByTheGameItChangedTo() = runTest {
        val neighborhood = TestNeighborhood()
        val table = HostedTable(Countdown, "Ann", Rules.DEFAULT, seeds = { 0 })
        backgroundScope.launch { table.stay(neighborhood, TestPresence()) }
        runCurrent()

        table.change(duel, Rules.DEFAULT)

        assertEquals(Sign("Ann", "Duel"), neighborhood.tables.first { it.isNotEmpty() }.single().sign)
    }
}
