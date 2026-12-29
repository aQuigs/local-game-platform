package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.left
import com.sqftware.gamenight.table.teamsAcross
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
    private class Named(override val name: String, override val players: IntRange, override val usualMost: Int = players.last) : Game<Countdown.State> by Countdown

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

        room.change(crowd, Rules.DEFAULT.with(Countdown.startOption, 21))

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
    fun friendsSitDownAndVoteBeforeAnyGameIsPickedAndAreDealtTheFirst() = runTest {
        val open = Room(game = null, host = "Ann", seeds = { 0 })
        val bea = backgroundScope.join(open, "Bea")
        val cy = backgroundScope.join(open, "Cy")

        val place = bea.place()
        assertNull(place.game)
        assertEquals(Seat(1), place.seat)
        assertEquals(Guide(), place.guide)
        assertNull("no game to show", open.example())
        assertFalse("no game to deal", open.deal())

        open.takeVote(games)
        bea.guest.visit.first { it.place?.ballot != null }
        bea.guest.vote("Duel", isFor = true)
        assertEquals("Duel", open.place.first { it.ballot?.leaders?.isNotEmpty() == true }.ballot?.leaders?.single()?.game)

        open.change(duel, Rules.DEFAULT)
        assertEquals(listOf("Cy"), cy.guest.visit.first { it.place?.game == "Duel" }.place?.waiting)
        assertTrue(open.deal())
        assertEquals(10, bea.link().snapshots.first().left)
    }

    @Test
    fun aTableWithNoGameYetSeatsAsManyAsAnyGameTakesAndTheRestWaitInLine() = runTest {
        val open = Room(game = null, host = "Ann")
        val guests = List(MOST_SEATED) { backgroundScope.join(open, "Guest $it").also { joined -> joined.place() } }

        assertNull(guests.last().place().seat)
        assertEquals(Seat(MOST_SEATED - 1), guests[guests.lastIndex - 1].place().seat)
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
    fun aGameForFewerThanAreAtTheTableSeatsThoseWhoSatFirstAndTheRestWaitAtTheFrontOfTheLine() = runTest {
        seated("Bea")
        val cy = seated("Cy")
        val dee = backgroundScope.join(room, "Dee").also { it.place() }

        room.change(duel, Rules.DEFAULT)

        val waiting = dee.guest.visit.first { it.place?.game == "Duel" }.place!!
        assertEquals(listOf(listOf("Ann", "Bea"), listOf("Cy", "Dee")), listOf(waiting.players, waiting.watchers))
        assertNull(cy.guest.visit.first { it.place?.game == "Duel" }.place?.seat)
        assertTrue(room.deal())
    }

    @Test
    fun aGameSeatsNoMoreThanItIsMeantForUnlessTheHostHasMorePlayAndSoDoesTheNext() = runTest {
        seated("Bea")
        val cy = seated("Cy")
        room.change(Named("Pair", 2..8, usualMost = 2), Rules.DEFAULT)
        assertEquals(listOf("Cy"), cy.guest.visit.first { it.place?.game == "Pair" }.place?.waiting)

        room.seatMore(true)
        assertEquals(5, cy.guest.visit.first { it.place?.seat == Seat(2) }.place?.free)
        room.change(Named("Couple", 2..3, usualMost = 2), Rules.DEFAULT)
        assertEquals(Seat(2), cy.guest.visit.first { it.place?.game == "Couple" }.place?.seat)

        room.seatMore(false)
        assertEquals(listOf("Cy"), cy.guest.visit.first { it.place?.seat == null }.place?.waiting)
        assertTrue(room.deal())
    }

    @Test
    fun aGuestTheHostSitsOutGivesTheirSeatToTheFirstInLineAndIsDealtNothingUntilCheckedAgain() = runTest {
        val bea = seated("Bea")
        seated("Cy")
        room.change(duel, Rules.DEFAULT)

        room.pick("Bea", Pick(sitsOut = true))
        val out = bea.guest.visit.first { it.place?.sitsOut == true }.place!!
        assertEquals(listOf("Ann", "Cy"), out.players)
        assertFalse(out.isNext)

        room.deal()
        room.pick("Cy", Pick(sitsOut = true))
        room.gather()
        room.deal()
        assertEquals(listOf("Ann", "Cy"), room.place.first().players)

        room.gather()
        room.pick("Cy", Pick(sitsOut = true))
        assertEquals(listOf("Ann"), room.place.first().players)
        room.pick("Bea", Pick(sitsOut = false))
        assertEquals(listOf("Ann", "Bea"), room.place.first().players)
        assertEquals(Seat(1), bea.guest.visit.first { it.place?.seat != null }.place?.seat)
    }

    @Test
    fun aHostWhoSitsOutWatchesTheirGuestsPlayAndThenTakesTheFirstSeatAgain() = runTest {
        val bea = seated("Bea")
        room.pick("Ann", Pick(sitsOut = true))
        seated("Cy")
        assertTrue(room.deal())

        val place = room.place.first()
        assertEquals(listOf("Bea", "Cy") to listOf("Ann"), place.players to place.watchers)
        assertTrue(place.sitsOut)
        assertNull(place.links.single().seat)

        bea.link().take(1, seen = 0)
        assertEquals(9, place.links.single().snapshots.first { it.version == 1 }.left)
        val told = bea.place()
        assertEquals(listOf(Seat(0), "Ann"), listOf(told.seat, told.host))

        room.gather()
        room.pick("Ann", Pick())
        assertEquals(listOf("Ann", "Bea", "Cy"), room.place.first().players)
    }

    @Test
    fun aHostWhoSitsOutIsBackInForAVote() = runTest {
        seated("Bea")
        room.pick("Ann", Pick(sitsOut = true))

        room.takeVote(games)
        room.vote("Duel", isFor = true)

        assertEquals(listOf(1), ballot()?.get("Duel"))
        room.change(duel, Rules.DEFAULT)
        assertEquals(listOf("Ann", "Bea"), room.place.first().players)
    }

    @Test
    fun aVoteThatIsCalledOffCostsNobodyTheirSeatToAHostWhoSatOut() = runTest {
        room.change(duel, Rules.DEFAULT)
        for (name in listOf("Bea", "Cy")) seated(name)
        room.pick("Ann", Pick(sitsOut = true))
        assertEquals(listOf("Bea", "Cy"), room.place.first().players)

        room.takeVote(games)
        room.callOffVote()

        assertEquals(listOf("Bea", "Cy"), room.place.first().players)
    }

    @Test
    fun aTableWhereNobodyPlaysStaysOpenAndDealsNothing() = runTest {
        val bea = seated("Bea")
        for (name in listOf("Ann", "Bea")) room.pick(name, Pick(sitsOut = true))

        val place = bea.guest.visit.first { it.place?.sitsOut == true }.place!!
        assertEquals(listOf(emptyList<String>(), listOf("Ann", "Bea"), "Ann"), listOf(place.players, place.watchers, place.host))
        assertFalse(room.deal())

        room.close()
        assertEquals("Ann", room.place.first().me)
    }

    /** Four play in pairs across from each other, as [paired] tells, and three play alone. */
    private inner class Pairs(override val name: String = "Pairs") : Game<Countdown.State> by Countdown {
        val paired = mutableListOf<List<Int>>()

        override val players = 3..4
        override val usualMost = 4

        override fun teams(players: Int, rules: Rules) = if (players == 4) teamsAcross(2, each = 2) else null

        override fun teamed(state: Countdown.State, teams: List<Int>) = state.also { paired += teams }
    }

    @Test
    fun whoeverPicksATeamIsDealtInAcrossFromTheirPartnerAndTheRestFillTheOther() = runTest {
        val pairs = Pairs()
        val bea = seated("Bea")
        seated("Cy")
        seated("Dee")
        room.change(pairs, Rules.DEFAULT)
        assertEquals(pairs.teams(4, Rules.DEFAULT), bea.guest.visit.first { it.place?.game == "Pairs" }.place?.teams)

        room.pick("Ann", Pick(team = 1))
        bea.guest.pick("Pairs", Pick(team = 1))
        assertEquals(listOf(1, 1, null, null), bea.guest.visit.first { it.place?.picks?.filterNotNull()?.size == 2 }.place?.picks)

        assertTrue(room.deal())
        val place = room.place.first()
        assertEquals(listOf("Ann", "Bea"), listOf(place.players[0], place.players[2]))
        assertEquals(Seat(2), bea.guest.visit.first { it.place?.match != null }.place?.seat)
        room.hostLink()
        assertEquals(listOf(listOf(1, 0, 1, 0)), pairs.paired)
    }

    @Test
    fun noGameIsDealtUntilAsManySitOutAsTheTeamsHaveNoPlaceFor() = runTest {
        val even = object : Game<Countdown.State> by Countdown {
            override val name = "Even"
            override val players = 4..5
            override val usualMost = 5

            override fun teams(players: Int, rules: Rules) = teamsAcross(2, each = 2)
        }
        for (name in listOf("Bea", "Cy", "Dee", "Eve")) seated(name)
        room.change(even, Rules.DEFAULT)

        assertFalse(room.deal())
        assertEquals(1, room.place.first().leftOver)

        room.pick("Eve", Pick(sitsOut = true))
        assertTrue(room.deal())
    }

    @Test
    fun noGameIsDealtWhileMorePickATeamThanMayBeOnIt() = runTest {
        for (name in listOf("Bea", "Cy", "Dee")) seated(name)
        room.change(Pairs(), Rules.DEFAULT)
        for (name in listOf("Ann", "Bea", "Cy")) room.pick(name, Pick(team = 0))

        assertFalse(room.deal())
        assertEquals("Team 1", room.place.first().overfull)

        room.pick("Cy", Pick())
        assertTrue(room.deal())
    }

    @Test
    fun aGuestWhoSitsOutAGameWithTeamsMakesRoomAndPicksOneToComeBack() = runTest {
        val bea = seated("Bea")
        for (name in listOf("Cy", "Dee", "Eve")) seated(name)
        room.change(Pairs(), Rules.DEFAULT)

        bea.guest.pick("Pairs", Pick(sitsOut = true))
        bea.guest.visit.first { it.place?.sitsOut == true }
        assertEquals(listOf("Ann", "Cy", "Dee", "Eve"), room.place.first().players)

        room.pick("Eve", Pick(sitsOut = true))
        bea.guest.visit.first { it.place?.teams == null }
        bea.guest.pick("Pairs", Pick(team = 1))
        bea.guest.visit.first { it.place?.seat != null }
        assertEquals(listOf("Ann", "Cy", "Dee", "Bea") to listOf(null, null, null, 1), room.place.first().run { players to picks })
    }

    @Test
    fun picksLastFromGameToGameButNotForAnother() = runTest {
        for (name in listOf("Bea", "Cy", "Dee")) seated(name)
        room.change(Pairs(), Rules.DEFAULT)
        room.pick("Bea", Pick(team = 0))
        room.deal()
        room.gather()
        assertEquals(0, room.place.first().run { picks[players.indexOf("Bea")] })

        room.change(Pairs("Other pairs"), Rules.DEFAULT)
        assertEquals(List(4) { null }, room.place.first().picks)
    }

    @Test
    fun aPickForAGameNoLongerOnTheTableChangesNothing() = runTest {
        val bea = seated("Bea")
        for (name in listOf("Cy", "Dee")) seated(name)
        room.change(Pairs(), Rules.DEFAULT)

        bea.guest.pick("Countdown", Pick(sitsOut = true))
        bea.guest.pick("Pairs", Pick(team = 1))
        bea.guest.visit.first { it.place?.picks?.contains(1) == true }

        assertEquals("or she would be back in the last seat", listOf("Ann", "Bea", "Cy", "Dee"), room.place.first().players)
    }

    @Test
    fun aNightGoesOnWhileThoseWhoPlayedItSitOut() = runTest {
        val bea = seated("Bea")
        room.deal()
        winOneGame(bea.link())
        room.gather()
        seated("Cy")

        room.pick("Bea", Pick(sitsOut = true))
        room.deal()

        assertEquals(listOf("Ann", "Bea"), room.place.first().standings.map { it.player }.sorted())
    }

    @Test
    fun everyoneWhoSatOutIsBackInOnceTheGameChangesButNotForItsHouseRules() = runTest {
        seated("Bea")
        seated("Cy")
        room.pick("Bea", Pick(sitsOut = true))

        room.change(Countdown, Rules.DEFAULT.with(Countdown.startOption, 21))
        assertEquals(setOf("Bea"), room.place.first().out)

        room.change(crowd, Rules.DEFAULT)
        assertEquals(listOf("Ann", "Cy", "Bea"), room.place.first().players)
    }

    @Test
    fun theGameChangedToSaysHowManyMaySit() = runTest {
        seated("Bea")
        room.change(duel, Rules.DEFAULT)
        val cy = seated("Cy")
        assertNull(cy.place().seat)

        room.change(crowd, Rules.DEFAULT)
        assertEquals(Seat(2), cy.guest.visit.first { it.place?.players?.size == 3 }.place?.seat)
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

        assertEquals(mapOf("Countdown" to listOf(1), "Duel" to listOf(0, 1), "Crowd" to emptyList()), ballot())
        assertEquals(room.place.first().ballot, bea.place().ballot)

        bea.guest.vote("Duel", isFor = false)
        bea.guest.vote("No such game", isFor = true)
        runCurrent()
        assertEquals(mapOf("Countdown" to listOf(1), "Duel" to listOf(0), "Crowd" to emptyList()), ballot())
    }

    @Test
    fun aVoteGoesWithWhoeverCastItAsOthersLeave() = runTest {
        val bea = seated("Bea")
        val cy = seated("Cy")
        room.takeVote(games)
        cy.guest.vote("Crowd", isFor = true)
        runCurrent()
        assertEquals(listOf(2), ballot()?.get("Crowd"))

        bea.guestEnd.close()
        runCurrent()
        assertEquals("Cy has moved up", listOf(1), ballot()?.get("Crowd"))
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
