package com.sqftware.gamenight.platform

import com.sqftware.gamenight.cards.Turnover
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Dwindling
import com.sqftware.gamenight.table.GamblingGame
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Hold
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.left
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.takes
import com.sqftware.gamenight.table.taking
import com.sqftware.gamenight.table.written
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** A host and its guests, each as it would be on a device of its own, with lines that have no network under them. */
class RoomTest {
    // Countdown gives the first turn to the seat its seed names, so a test chooses who starts
    private var firstTurn = Seat(0)
    private val room = Room(Countdown, host = "Ann", seeds = { firstTurn.index.toLong() })

    private fun TestScope.join(name: String, key: String? = null, through: (Connection) -> Connection = { it }) =
        backgroundScope.join(room, name, key, through)

    private suspend fun TestScope.seated(name: String, through: (Connection) -> Connection = { it }) = join(name, through = through).also { it.place() }

    /** A line that never finishes closing, as one to a phone gone out of range may not. */
    private class NeverCloses(line: Connection) : Connection by line {
        override suspend fun close() = awaitCancellation()
    }

    /** A line whose other end goes on being heard after this end closed it. */
    private class StaysOpen(line: Connection) : Connection by line {
        override suspend fun close() = Unit
    }

    /** A line whose other end has stopped listening, so that nothing sent on it gets through. */
    private class NeverSends(line: Connection) : Connection by line {
        override suspend fun send(message: String) = awaitCancellation()
    }

    private fun place(players: List<String>, seat: Seat?, link: SeatLink? = null, match: String? = null, watchers: List<String> = emptyList()) =
        Place(Countdown.name, players, seat, listOfNotNull(link), away = emptySet(), Countdown.guide(Rules.DEFAULT), match = match, watchers = watchers, free = Countdown.players.last - players.size, rules = match?.let { Countdown.options.written(Rules.DEFAULT) })

    /** The number guests are told the game on the table has. */
    private suspend fun dealt() = room.place.first().match.hashCode()

    private suspend fun SeatLink.showing(left: Int) = snapshots.first { it.left == left }

    @Test
    fun aGuestIsSeatedAfterTheHostAndEveryoneLearnsWhoIsAtTheTable() = runTest {
        val bea = join("Bea")

        assertEquals(place(listOf("Ann", "Bea"), Seat(1)), bea.place())
        assertEquals(place(listOf("Ann", "Bea"), Seat(0)), room.place.first { it.players.size == 2 })

        val cy = join("  Cy  ")

        assertEquals(Seat(2), cy.place().seat)
        assertEquals(listOf("Ann", "Bea", "Cy"), bea.guest.visit.first { it.place?.players?.size == 3 }.place?.players)
    }

    @Test
    fun aNameIsShownOnOneShortLineHoweverItArrives() = runTest {
        val grin = "\uD83D\uDE00"

        assertEquals("Bea Bee", join("  Bea\n\u2028\u2029 Bee\u0000 ").place().players[1])
        assertEquals("x".repeat(23) + grin, join("x".repeat(23) + grin + grin).place().players[2])

        assertEquals("?", Room(Countdown, host = " \n ").place.first().players.single())
    }

    @Test
    fun playersCalledTheSameAreNumberedAfterTheFirst() = runTest {
        assertEquals(listOf("Ann", "Ann 2"), join("Ann").place().players)
        assertEquals(listOf("Ann", "Ann 2", "Ann 3"), join(" Ann\n").place().players)
    }

    @Test
    fun aNumberSomeoneAlreadyGoesByIsPassedOver() = runTest {
        join("Ann 2").place()

        assertEquals(listOf("Ann", "Ann 2", "Ann 3"), join("Ann").place().players)
    }

    @Test
    fun aNumberedNameIsNoLongerThanAnyOther() = runTest {
        val grin = "\uD83D\uDE00"
        val longest = "x".repeat(21) + " " + grin + grin
        join(longest).place()

        assertEquals("x".repeat(21) + " 2", join(longest).place().players[2])
    }

    @Test
    fun aNumberedGuestComesBackAsItWasSeated() = runTest {
        val first = seated("Bea")
        val second = seated("Bea")
        room.deal()
        second.link()

        second.guestEnd.close()
        room.place.first { it.away == setOf(Seat(2)) }
        assertEquals(listOf("Ann", "Bea", "Bea 2"), join("Bea", second.guest.visit.value.key).place().players)
        assertEquals(listOf("Ann", "Bea", "Bea 2"), first.place().players)
    }

    @Test
    fun aGuestWhoLeavesBeforeTheDealGivesUpItsSeatAndThoseAfterMoveUp() = runTest {
        val bea = join("Bea")
        val cy = join("Cy")
        cy.guest.visit.first { it.place?.seat == Seat(2) }

        bea.guestEnd.close()

        assertEquals(place(listOf("Ann", "Cy"), Seat(1)), cy.guest.visit.first { it.place?.seat == Seat(1) }.place)
        assertEquals(Parting.LOST, bea.parted())
    }

    @Test
    fun aFullTableTurnsAwayAGuestWhoseAppCannotWatch() = runTest {
        join("Bea").place()
        join("Cy").place()

        assertEquals(FromHost.Parted(Parting.FULL), readFromHost(joinWith(PROTOCOL, WATCHING - 1).incoming.first()))
        assertEquals(3, room.place.first().players.size)
    }

    @Test
    fun aGuestWhoseAppCannotShowTheGameIsTurnedAway() = runTest {
        val bea = seated("Bea")

        for ((protocol, wire) in listOf(0 to TABLE_WIRE, PROTOCOL + 1 to TABLE_WIRE, PROTOCOL to Countdown.wire - 1)) {
            assertEquals(FromHost.Parted(Parting.OTHER_VERSION), readFromHost(joinWith(protocol, wire).incoming.first()))
        }
        assertEquals(listOf("Ann", "Bea"), bea.place().players)
    }

    @Test
    fun aGuestWhoseAppIsOlderOrNewerIsSeatedWhereItCanShowTheGame() = runTest {
        for (wire in listOf(Countdown.wire, TABLE_WIRE + 1)) joinWith(PROTOCOL, wire)

        assertEquals(3, room.place.first { it.players.size == 3 }.players.size)
    }

    @Test
    fun aGuestWhoseAppCannotShowTheNextGameIsTurnedAwayAndNeitherCountedNorDealtIn() = runTest {
        val newer = object : Game<Countdown.State> by Countdown {
            override val wire = TABLE_WIRE
            override val players = 2..2
            override val usualMost = 2
        }
        val bea = seated("Bea")
        val older = joinWith(PROTOCOL, Countdown.wire)
        room.place.first { it.players.size == 3 }

        assertEquals(2, room.seatedIn(newer))
        room.change(newer, Rules.DEFAULT)
        assertTrue(room.deal())

        older.incoming.first { readFromHost(it) == FromHost.Parted(Parting.OTHER_VERSION) }
        assertEquals(listOf("Ann", "Bea"), bea.guest.visit.first { it.place?.players?.size == 2 }.place?.players)
    }

    @Test
    fun oneInLineWhoseAppCannotShowTheNextGameIsTurnedAwayAndNotSeatedInIt() = runTest {
        val newer = object : Game<Countdown.State> by Countdown {
            override val wire = WATCHING + 1
        }
        joinWith(PROTOCOL, newer.wire, "Bea")
        room.place.first { it.players.size == 2 }
        assertTrue(room.deal())
        val older = joinWith(PROTOCOL, WATCHING)
        room.place.first { it.watchers.size == 1 }

        assertEquals(2, room.seatedIn(newer))
        room.change(newer, Rules.DEFAULT)

        older.incoming.first { readFromHost(it) == FromHost.Parted(Parting.OTHER_VERSION) }
    }

    @Test
    fun aVoteIsOnlyOnGamesThatEveryGuestsAppCanShow() = runTest {
        val newer = object : Game<Countdown.State> by Countdown {
            override val name = "Newer"
            override val wire = TABLE_WIRE
        }
        joinWith(PROTOCOL, Countdown.wire)
        room.place.first { it.players.size == 2 }

        room.takeVote(listOf(Countdown, newer))

        assertEquals(listOf(Countdown.name), room.place.first { it.ballot != null }.ballot?.map { it.game })
    }

    @Test
    fun aVoteIsOnGamesForAnyNumberAndSaysHowManyEachIsForAndWhatItIsLike() = runTest {
        val larger = object : Game<Countdown.State> by Countdown {
            override val name = "Larger"
            override val players = 4..8
            override val usualMost = 8
        }
        seated("Bea")

        room.takeVote(listOf(Countdown, larger))
        val candidate = room.place.first { it.ballot != null }.ballot?.single { it.game == larger.name }

        assertEquals(listOf(false, true, true, false, true), listOf(3, 4, 8, 9, null).map { candidate?.isFor(it) })
        assertEquals(Countdown.traits, Traits(candidate?.length!!, candidate.difficulty!!))
    }

    @Test
    fun aGuestIsSentNothingItsAppCannotReadEvenFromAGameThatSaysItCan() = runTest {
        val mistaken = object : Game<Countdown.State> by Countdown {
            override fun view(state: Countdown.State, seat: Seat) = Countdown.view(state, seat).copy(signs = "!")
        }
        val older = joinWith(PROTOCOL, Countdown.wire)
        room.place.first { it.players.size == 2 }

        room.change(mistaken, Rules.DEFAULT)
        room.deal()

        val heard = older.incoming.map(::readFromHost).takeWhile { it != FromHost.Parted(Parting.OTHER_VERSION) }.toList()
        assertTrue("$heard", heard.none { it is FromHost.Showing })
    }

    /** The guest's end of a line that has asked for a seat as another version of the app does. */
    private suspend fun TestScope.joinWith(protocol: Int, wire: Int, name: String = "Old"): Connection {
        val (hostEnd, guestEnd) = connectedLines()
        backgroundScope.launch { room.serve(hostEnd) }

        guestEnd.send("""{"type":"join","protocol":$protocol,"wire":$wire,"name":"$name"}""")

        return guestEnd
    }

    @Test
    fun aLineThatWasTurnedAwayIsNotListenedToAgain() = runTest {
        val (hostEnd, guestEnd) = connectedLines()
        val serving = backgroundScope.launch { room.serve(StaysOpen(hostEnd)) }

        guestEnd.send("""{"type":"join","protocol":0,"wire":$TABLE_WIRE,"name":"Old"}""")
        guestEnd.send("""{"type":"join","protocol":$PROTOCOL,"wire":$TABLE_WIRE,"name":"Sly"}""")
        serving.join()

        assertEquals(listOf("Ann"), room.place.first().players)
    }

    @Test
    fun aLineIsSentAnExampleOnlyOnceItHasJoined() = runTest {
        val (hostEnd, guestEnd) = connectedLines()
        backgroundScope.launch { room.serve(hostEnd) }

        guestEnd.send(FromGuest.AskExample(1).written())
        guestEnd.send(FromGuest.Join(PROTOCOL, TABLE_WIRE, "Bea").written())
        guestEnd.send(FromGuest.AskExample(2).written())

        assertEquals(2, guestEnd.incoming.map(::readFromHost).filterIsInstance<FromHost.ExampleFor>().first().asked)
    }

    @Test
    fun aGuestIsToldWhatAGameIsOnlyWhereItIsVotedOn() = runTest {
        val guestEnd = joinWith(PROTOCOL, TABLE_WIRE, "Bea")
        guestEnd.send(FromGuest.AskOverview(Countdown.name).written())
        guestEnd.send(FromGuest.AskExample(1).written())
        guestEnd.incoming.map(::readFromHost).onEach { assertFalse(it is FromHost.OverviewOf) }.first { it is FromHost.ExampleFor }

        room.takeVote(listOf(Countdown))
        guestEnd.send(FromGuest.AskOverview("Another").written())
        guestEnd.send(FromGuest.AskOverview(Countdown.name).written())

        val told = guestEnd.incoming.map(::readFromHost).filterIsInstance<FromHost.OverviewOf>().first()
        assertEquals(FromHost.OverviewOf(Countdown.name, Countdown.overview, Countdown.glimpsed()), told)
    }

    @Test
    fun anOlderAppThatCannotReplayAGameIsSentOnlyThePictureItOpensWith() = runTest {
        val recorded = object : Game<Countdown.State> by Countdown {
            override val inPlay = Recording(seats = 2, seed = 0, still = 1, "", listOf(Recorded(Seat(0), taking(1), ""), Recorded(Seat(1), taking(2), "")))
        }
        room.change(recorded, Rules.DEFAULT)
        val older = joinWith(PROTOCOL, REPLAYING - 1)
        older.send(FromGuest.AskExample(1).written())

        val sent = older.incoming.map(::readFromHost).filterIsInstance<FromHost.ExampleFor>().first().example
        val whole = checkNotNull(recorded.example(Rules.DEFAULT))
        assertEquals(whole.copy(view = whole.views[whole.still], steps = emptyList(), said = null, still = 0), sent)
    }

    @Test
    fun aDealNeedsAsManyPlayersAsTheGameTakes() = runTest {
        assertFalse(room.deal())

        join("Bea").place()

        assertTrue(room.deal())
    }

    @Test
    fun aHostMayPlayAloneButNotWhileAGuestMayStillBeOnItsWayBack() = runTest {
        val solo = object : Game<Countdown.State> by Countdown {
            override val players = 1..4
            override val usualMost = 4
        }
        val room = Room(solo, host = "Ann")
        val bea = backgroundScope.join(room, "Bea").also { it.place() }
        room.deal()
        bea.link()

        bea.guestEnd.close()
        room.place.first { it.away == setOf(Seat(1)) }
        assertFalse(room.deal())

        room.gather()
        assertTrue(room.deal())
    }

    @Test
    fun aDealReachesEveryGuestAndAMoveByAnyoneIsSeenByAll() = runTest {
        val bea = seated("Bea")
        room.deal()
        val ann = room.hostLink()
        val beas = bea.link()
        assertEquals(emptyList<Int>(), beas.showing(10).takes)

        ann.take(2, seen = 0)
        assertEquals(listOf(1, 2), beas.showing(8).takes)

        beas.take(1, seen = beas.showing(8).version)
        assertEquals(setOf(Seat(0)), ann.showing(7).toAct)
    }

    @Test
    fun onlyALegalMoveInTheGameBeingPlayedChangesAnything() = runTest {
        val bea = seated("Bea")
        firstTurn = Seat(1)
        room.deal()
        val ann = room.hostLink()
        val beas = bea.link()
        val start = beas.snapshots.first { it.moves.isNotEmpty() }

        bea.guestEnd.send("not a message at all")
        bea.guestEnd.send("""{"type":"play","match":7,"seen":${start.version},"move":{"type":"say","word":"1"}}""")
        bea.guestEnd.send("""{"type":"play","match":${dealt()},"seen":${start.version},"move":"two"}""")
        bea.guestEnd.send("""{"type":"play","match":${dealt()},"seen":${start.version},"move":{"type":"say","word":"3"}}""")
        beas.take(2, seen = start.version)

        // Messages are read in the order sent, and the count can only have gone from 10 to 8 in one move if the four before
        // the last were turned down
        assertEquals(1, ann.showing(8).version)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aGuestCannotMoveForAnotherSeat() = runTest {
        val bea = seated("Bea")
        room.deal()

        // It is the host's turn, and a move the host could make arrives on a guest's line
        bea.link().take(1, seen = 0)
        runCurrent()

        assertEquals(0, room.hostLink().snapshots.first().version)
    }

    @Test
    fun nothingSentToAGuestNamesACardItsSeatMayNotSee() = runTest {
        val room = Room(Turnover, host = "Ann")
        val bea = backgroundScope.join(room, "Bea").also { it.place() }
        room.deal()
        val annSees = room.hostLink().snapshots.first().view.piles.associate { it.id to it.pieces }
        val beaSees = bea.link().snapshots.first().view.piles.associate { it.id to it.pieces }

        fun written(piece: Piece) = Json.encodeToString(Piece.serializer(), piece)
        assertNotNull(bea.guest.example())
        // But for the guide's example, which is a deal of its own, the same at every table
        val sent = bea.hostEnd.sent.filterNot { readFromHost(it) is FromHost.ExampleFor }
        val sentToBea = sent.joinToString("\n")
        val annsHand = annSees.getValue(Turnover.hand(Seat(0))).filterNotNull()
        val beasHand = beaSees.getValue(Turnover.hand(Seat(1))).filterNotNull()

        // The host's device holds every card, so this is the whole of what a guest's device could ever learn
        assertEquals(2, annsHand.size)
        assertEquals(emptyList<Piece>(), annsHand.filter { written(it) in sentToBea })
        assertEquals("a guest is sent its own hand", beasHand, beasHand.filter { written(it) in sentToBea })
        assertEquals(2, beasHand.size)
        assertEquals("the deal names two cards to a guest, and they are its own hand", 2, Regex(""""rank":""").findAll(sent.last { readFromHost(it) is FromHost.Showing }).count())
    }

    @Test
    fun aGuestIsShownTheSameExampleAtTablesDealtFromDifferentSeeds() = runTest {
        val (dealt, examples) = listOf(1L, 2L).map { seed ->
            val room = Room(Turnover, host = "Ann", seeds = { seed })
            val bea = backgroundScope.join(room, "Bea").also { it.place() }
            room.deal()

            room.hostLink().snapshots.first().view to bea.guest.example()
        }.unzip()

        assertNotEquals(dealt[0], dealt[1])
        assertNotNull(examples[0])
        assertEquals(examples[0], examples[1])
    }

    @Test
    fun aGuestWhoseLineDropsMidGameKeepsItsSeatAndComesBackToItWithItsKey() = runTest {
        val bea = seated("Bea")
        val key = bea.guest.visit.value.key
        room.deal()
        val ann = room.hostLink()
        bea.link()

        bea.guestEnd.close()
        bea.parted()
        ann.take(2, seen = 0)

        assertNull(join("Stranger").place().seat)
        assertEquals(Parting.UNDER_WAY, join("Bea", key = "a guess").parted())

        val back = join("Bea again", key)

        assertEquals(place(listOf("Ann", "Bea"), Seat(1), back.link(), "$key ${dealt()}", watchers = listOf("Stranger")), back.place())
        assertEquals(listOf(1, 2), back.link().showing(8).takes)
    }

    @Test
    fun aGuestComesBackOnAnotherDeviceByThePassTheHostGivesIt() = runTest {
        val bea = seated("Bea")
        val key = bea.guest.visit.value.key
        val (name, pass) = room.passes.single()
        room.deal()
        bea.link()

        val back = backgroundScope.join(room, "Bea", pass = pass)

        assertEquals("Bea", name)
        assertEquals(Seat(1), back.link().seat)
        assertEquals("the device it was at", Parting.UNDER_WAY, join("Bea", key).parted())
        assertEquals("as often as it is used", Seat(1), backgroundScope.join(room, "Bea", pass = pass).link().seat)
    }

    /** As one who taps their own link on the device they played on, which keeps what it knows of the game by its key. */
    @Test
    fun aGuestWhoHasItsKeyKeepsItWhateverPassItBrings() = runTest {
        val bea = seated("Bea")
        val key = bea.guest.visit.value.key
        room.deal()

        val back = backgroundScope.join(room, "Bea", key, pass = room.passes.single().second)

        back.link()
        assertEquals(key, back.guest.visit.value.key)
    }

    @Test
    fun aPassTakesNobodysSeatBetweenGames() = runTest {
        seated("Bea")

        backgroundScope.join(room, "Bea", pass = room.passes.single().second)

        assertEquals(listOf("Ann", "Bea", "Bea 2"), room.place.first { it.players.size == 3 }.players)
    }

    @Test
    fun aGuestWhoseLineDropsMidGameIsAwayToEveryoneElseUntilItComesBack() = runTest {
        val bea = seated("Bea")
        val cy = seated("Cy")
        val key = cy.guest.visit.value.key
        firstTurn = Seat(1)
        room.deal()
        val ann = room.hostLink()
        val beas = bea.link()
        val offer = beas.snapshots.first { it.moves.isNotEmpty() }
        cy.link()

        suspend fun assertEveryoneSeesAway(away: Set<Seat>) {
            val hosts = room.place.first { it.away == away }
            val guests = bea.guest.visit.first { it.place?.away == away }.place

            assertSame("the host's game goes on", ann, hosts.link)
            assertSame("a guest's game goes on", beas, guests?.link)
        }

        cy.guestEnd.close()
        assertEveryoneSeesAway(setOf(Seat(2)))

        // A move chosen before the line dropped still counts
        beas.take(2, offer.version)
        assertEquals(setOf(Seat(2)), ann.showing(8).toAct)

        val back = join("Cy", key)
        assertEveryoneSeesAway(emptySet())
        assertEquals(listOf(1, 2), back.link().showing(8).takes)
        assertEquals(emptySet<Seat>(), back.place().away)
    }

    @Test
    fun aGuestComingBackIsToldWhoElseIsAway() = runTest {
        val bea = seated("Bea")
        val cy = seated("Cy")
        val key = bea.guest.visit.value.key
        room.deal()

        bea.guestEnd.close()
        cy.guestEnd.close()
        room.place.first { it.away == setOf(Seat(1), Seat(2)) }

        assertEquals(setOf(Seat(2)), join("Bea", key).place().away)
    }

    @Test
    fun nobodyIsAwayOnceTheGameTheyLeftIsOver() = runTest {
        for (moveOn in listOf<() -> Unit>({ room.gather() }, { room.deal() })) {
            val bea = seated("Bea")
            val cy = seated("Cy")
            room.deal()
            cy.guestEnd.close()
            bea.guest.visit.first { it.place?.away == setOf(Seat(2)) }

            moveOn()

            val without = bea.guest.visit.first { it.place?.players == listOf("Ann", "Bea") }.place
            assertEquals(emptySet<Seat>(), without?.away)
            assertEquals(emptySet<Seat>(), room.place.first().away)

            room.gather()
            bea.guestEnd.close()
            room.place.first { it.players == listOf("Ann") }
        }
    }

    @Test
    fun everyoneIsToldHowTheHostLikesTheTableToLook() = runTest {
        val look = mapOf("felt" to "BLUE")
        val room = Room(Countdown, host = "Ann", look = look)

        assertEquals(look, backgroundScope.join(room, "Bea").place().look)
        assertEquals(look, room.place.first().look)
    }

    @Test
    fun aLookTheHostTurnsToDuringAGameReachesEveryoneInIt() = runTest {
        val look = mapOf("felt" to "BLUE")
        val bea = seated("Bea")
        room.deal()
        val link = bea.link()

        room.wear(look)

        val now = bea.guest.visit.first { it.place?.look == look }.place
        assertSame(link, now?.link)
        assertEquals(look, room.place.first().look)
    }

    @Test
    fun everyoneIsToldTheRuleThatTakesOverOnceTheyAreTooManyForTheOneChosen() = runTest {
        val game = object : Game<Countdown.State> by Countdown {
            override val options = listOf(RuleOption.Pick("decks", "Decks", choices = listOf(1, 2), default = 1, most = mapOf(1 to 2)))
        }
        fun decks(place: Place) = place.guide.rules.single()
        val room = Room(game, host = "Ann")
        val bea = backgroundScope.join(room, "Bea")
        assertEquals(HouseRule.Pick("Decks", "1"), decks(bea.place()))

        val cal = backgroundScope.join(room, "Cal")

        assertEquals(List(2) { HouseRule.Pick("Decks", "2") }, listOf(cal.place(), room.place.first()).map(::decks))

        room.deal()
        cal.link()

        assertEquals("for past games", List(2) { mapOf("decks" to "2") }, listOf(cal.place(), room.place.first()).map { it.rules })
    }

    @Test
    fun aRuleForMorePlayersStandsWhileTheyAreTooFewToStart() = runTest {
        val teams = RuleOption.Pick("teams", "Teams", choices = listOf(2, 3), default = 2, least = mapOf(3 to 3))
        val game = object : Game<Countdown.State> by Countdown {
            override val options = listOf(teams)
        }
        val room = Room(game, host = "Ann", rules = Rules.DEFAULT.with(teams, 3))
        suspend fun played() = room.place.first().guide.rules.single()
        assertEquals(HouseRule.Pick("Teams", "3"), played())

        backgroundScope.join(room, "Bea").place()
        assertEquals(HouseRule.Pick("Teams", "2"), played())

        backgroundScope.join(room, "Cal").place()
        assertEquals(HouseRule.Pick("Teams", "3"), played())
    }

    @Test
    fun aTableIsPlayedByTheRulesItWasMadeWithAndEveryoneIsToldThemFromTheStart() = runTest {
        for (rules in listOf(Rules.DEFAULT, Rules.DEFAULT.with(Countdown.startOption, 5))) {
            val room = Room(Countdown, host = "Ann", rules)
            val bea = backgroundScope.join(room, "Bea")
            val guide = Countdown.guide(rules)

            assertEquals(guide, bea.place().guide)
            assertEquals(guide, room.place.first().guide)

            room.deal()

            assertEquals(rules[Countdown.startOption], bea.link().snapshots.first().left)
            assertEquals(guide, bea.place().guide)
            assertEquals(guide, room.place.first().guide)
            assertEquals("for past games", List(2) { Countdown.options.written(rules) }, listOf(bea.place(), room.place.first()).map { it.rules })
        }
    }

    @Test
    fun aGuestComesBackAtOnceThoughItsOldLineNeverFinishesClosing() = runTest {
        val bea = seated("Bea", through = ::NeverCloses)
        val key = bea.guest.visit.value.key
        room.deal()
        bea.link()

        val back = join("Bea", key)
        assertEquals(10, back.link().snapshots.first().left)

        // The old line's end, however it comes, takes nothing from the guest who is back
        bea.serving.cancelAndJoin()
        room.hostLink().take(2, seen = 0)
        assertEquals(listOf(1, 2), back.link().showing(8).takes)

        // And the seat is still the guest's to give up, when the line it is on now goes too
        back.guestEnd.close()
        back.serving.join()
        room.gather()
        assertEquals(listOf("Ann"), room.place.first().players)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aLineThatLosesItsSeatToANewOneIsClosedEvenIfTheNewOneGoesDownAtOnce() = runTest {
        val bea = seated("Bea")
        room.deal()

        val (hostEnd, guestEnd) = connectedLines()
        guestEnd.send(FromGuest.Join(PROTOCOL, TABLE_WIRE, "Bea", bea.guest.visit.value.key).written())
        guestEnd.close()
        room.serve(hostEnd)
        runCurrent()

        assertEquals(Parting.LOST, bea.guest.visit.value.parted)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aLineThatHasLostItsSeatToANewOneCannotMoveForIt() = runTest {
        val bea = seated("Bea", through = ::StaysOpen)
        firstTurn = Seat(1)
        room.deal()
        val old = bea.link()
        join("Bea", bea.guest.visit.value.key).link()

        old.take(1, seen = 0)
        runCurrent()

        assertEquals(0, room.hostLink().snapshots.first().version)
    }

    @Test
    fun aGuestWhoHasStoppedListeningHoldsNobodyElseUp() = runTest {
        join("Bea", through = ::NeverSends)
        val cy = join("Cy")
        assertEquals(listOf("Ann", "Bea", "Cy"), cy.guest.visit.first { it.place?.players?.size == 3 }.place?.players)

        room.deal()
        room.hostLink().take(2, seen = 0)
        assertEquals(setOf(Seat(1)), cy.link().showing(8).toAct)

        room.close()
        assertEquals(Parting.ENDED, cy.parted())
    }

    @Test
    fun aMoveMadeInAnEarlierGameCannotTouchTheNextOne() = runTest {
        val bea = seated("Bea")
        firstTurn = Seat(1)
        room.deal()

        for (putAway in listOf<() -> Unit>({ room.gather() }, {})) {
            val old = bea.link()

            putAway()
            room.deal()
            val new = bea.link { it !== old }
            old.take(1, seen = 0)
            new.take(2, seen = 0)

            // Had the move on the old game's line been played, the count would have passed through 9
            assertEquals(1, room.hostLink().showing(8).version)
        }
    }

    @Test
    fun aGuestMovedUpASeatBetweenGamesPlaysTheNextFromItsNewSeat() = runTest {
        val bea = seated("Bea")
        val cy = seated("Cy")
        room.deal()
        val old = cy.link()
        bea.guestEnd.close()
        bea.serving.join()

        // Put away and dealt in one breath, so that a guest hears only of the new game and never of the table between
        room.gather()
        room.deal()
        val new = cy.link { it !== old }

        assertEquals(Seat(1), new.seat)
        assertEquals(place(listOf("Ann", "Cy"), Seat(1), new, "${cy.guest.visit.value.key} ${dealt()}"), cy.guest.visit.value.place)
    }

    @Test
    fun aGameAgainstTheClockHoldsWhileAGuestsLineIsDownAndGoesOnOnceItIsBack() = runTest {
        val due = ArrayDeque<() -> Unit>()
        val room = Room(Dwindling, host = "Ann", seeds = { 1 }, pace = { _, next -> due += next })
        val bea = backgroundScope.join(room, "Bea").also { it.place() }
        val key = bea.guest.visit.value.key
        room.deal()
        val ann = room.hostLink()

        bea.guestEnd.close()
        assertEquals(Hold(setOf(Seat(1))), ann.snapshots.first { it.hold != null }.hold)

        val back = backgroundScope.join(room, "Bea", key)
        assertEquals(emptySet<Seat>(), back.link().snapshots.first { it.hold?.goesOn != null }.hold?.awaiting)
        due.removeLast()()
        assertEquals(listOf(1, 2), back.link().snapshots.first { it.hold == null }.takes)
    }

    @Test
    fun aGameThatIsPutAwayHasItsTimeRunNoMore() = runTest {
        for (putAway in listOf(Room::gather, Room::close, Room::deal)) {
            val due = ArrayDeque<() -> Unit>()
            val room = Room(Dwindling, host = "Ann", pace = { _, next -> due += next })

            room.deal()
            due.removeFirst()()
            assertEquals(9, room.place.first().link?.snapshots?.first()?.left)

            val running = due.removeFirst()
            putAway(room)
            due.clear()
            running()
            assertEquals(0, due.size)
        }
    }

    @Test
    fun gatheringPutsTheGameAwayAndLetsTheTableChange() = runTest {
        val bea = seated("Bea")
        room.deal()
        bea.link()

        room.gather()

        assertNull(bea.guest.visit.first { it.place?.link == null }.place?.link)
        assertEquals(Seat(2), join("Cy").place().seat)
    }

    @Test
    fun closingTheTableClosesALineThatNeverAskedForASeat() = runTest {
        val (hostEnd, _) = connectedLines()
        val serving = backgroundScope.launch { room.serve(hostEnd) }

        room.close()

        serving.join()
    }

    @Test
    fun closingTheTableSendsEveryoneHomeAndLetsNobodyIn() = runTest {
        val bea = seated("Bea")

        room.close()

        assertEquals(Parting.ENDED, bea.parted())
        assertEquals(Parting.ENDED, join("Cy").parted())
        assertEquals(listOf("Ann"), room.place.first().players)
    }

    /** Two from the ten there are, each turn, as far as [left], which at 0 is the first player's win. */
    private suspend fun takeTurns(first: SeatLink, second: SeatLink, left: Int = 0) =
        (10 downTo left + 2 step 2).forEachIndexed { turn, view -> (if (turn % 2 == 0) first else second).run { take(2, showing(view).version) } }

    @Test
    fun everyoneIsToldHowTheNightStandsOnceAGameEndsAndAGuestWhoComesBackIsToldAgain() = runTest {
        val annAhead = listOf(Standing("Ann", Tally(played = 1, won = 1)), Standing("Bea", Tally(played = 1, lost = 1)))
        val bea = seated("Bea")
        room.deal()

        takeTurns(room.hostLink(), bea.link())

        assertEquals(annAhead, room.place.first { it.standings.isNotEmpty() }.standings)
        bea.guest.visit.first { it.place?.standings == annAhead }

        bea.guestEnd.close()
        room.place.first { it.away.isNotEmpty() }
        val back = join("Bea", bea.guest.visit.value.key).place()
        assertEquals(annAhead, back.standings)
        assertEquals("the same game, come back to", bea.place().match, back.match)

        room.gather()
        assertEquals(annAhead, room.place.first { it.link == null }.standings)
    }

    @Test
    fun aTableOpenedAfterAnotherStartsANightOfItsOwn() = runTest {
        val bea = seated("Bea")
        room.deal()
        takeTurns(room.hostLink(), bea.link())
        val first = room.place.first().match
        room.close()

        val next = Room(Countdown, host = "Ann", seeds = { 1 })
        val back = backgroundScope.join(next, "Bea").also { it.place() }
        next.deal()
        assertNotEquals("the first game at each table, told apart", first, next.place.first().match)
        takeTurns(back.link(), next.hostLink())

        back.guest.visit.first { it.place?.standings == listOf(Standing("Bea", Tally(played = 1, won = 1)), Standing("Ann", Tally(played = 1, lost = 1))) }
    }

    /** As [Countdown], but as a show that pays its winner. */
    private object PaidCountdown : Game<Countdown.State> by Countdown {
        override fun takings(state: Countdown.State) = Takings(seats(state.players).map { if (it == state.winner) 64_000 else 0 })
    }

    @Test
    fun aNightForMoneyIsPaidWhatItsGamesPay() = runTest {
        val table = Room(PaidCountdown, host = "Ann", seeds = { 0 })
        val bea = backgroundScope.join(table, "Bea").also { it.place() }
        table.playFor(Goal(Prize.MONEY))
        table.deal()
        takeTurns(table.hostLink(), bea.link())

        val standings = bea.guest.visit.first { it.place?.standings?.size == 2 }.place!!.standings
        assertEquals(listOf(Triple("Ann", 164_000, 64_000), Triple("Bea", 100_000, 0)), standings.map { Triple(it.player, it.score, it.gained) })
    }

    /** As [Countdown], but bought into for at least $110,000, for which each gets it back. */
    private class DearCountdown : GamblingGame<Countdown.State>, Game<Countdown.State> by Countdown {
        var boughtIn = emptyList<Int>()

        override val category = GameCategory.GAMBLING

        override fun leastToPlay(rules: Rules) = 110_000

        override fun boughtInto(state: Countdown.State, has: List<Int>) = state.also { boughtIn = has }

        override fun takings(state: Countdown.State) = Takings(boughtIn)
    }

    @Test
    fun whoeverIsTooBrokeToBetIsWaitedForUntilEveryoneIsToppedUp() = runTest {
        val game = DearCountdown()
        val table = Room(game, host = "Ann", seeds = { 0 })
        backgroundScope.join(table, "Bea").place()
        assertEquals("on a night for no money", emptyList<String>(), table.place.first().broke)

        table.playFor(Goal(Prize.MONEY))
        assertEquals(listOf("Ann", "Bea"), table.place.first().broke)
        assertFalse(table.deal())

        table.topUp(20_000)
        assertEquals(emptyList<String>(), table.place.first().broke)
        assertTrue(table.deal())
        assertEquals(listOf(120_000, 120_000), game.boughtIn)
    }

    @Test
    fun aTopUpOnceTheNightIsWonIsForTheNext() = runTest {
        val bea = seated("Bea")
        val goal = Goal(Prize.MONEY, target = 110_000)
        room.playFor(goal)
        room.deal()
        takeTurns(room.hostLink(), bea.link())
        assertEquals("Ann", bea.guest.visit.first { it.place?.standings?.size == 2 }.place!!.run { this.goal?.winner(standings) })
        room.gather()

        room.topUp(50_000)

        assertEquals(goal.copy(target = 160_000, start = 150_000) to emptyList<Standing>(), room.place.first().run { this.goal to standings })
    }

    @Test
    fun friendsWhoMakeWayForOthersLeaveThemNoScores() = runTest {
        val bea = seated("Bea")
        val goal = Goal(Prize.MONEY)
        room.playFor(goal)
        room.topUp(10_000)
        room.deal()
        takeTurns(room.hostLink(), bea.link())
        room.gather()
        bea.guestEnd.close()
        assertEquals("with nobody else there yet", 2, room.place.first { it.players.size == 1 }.standings.size)

        val cy = seated("Cy").place()
        assertEquals(emptyList<Standing>(), cy.standings)
        assertEquals(goal, cy.goal)

        seated("Bea")
        assertEquals("once one of them is back", 2, room.place.first { it.players.size == 3 }.standings.size)
    }

    @Test
    fun aBoardTheHostClearsIsEmptyForEveryoneAndPlayedForNothing() = runTest {
        val bea = seated("Bea")
        room.deal()
        takeTurns(room.hostLink(), bea.link())
        bea.guest.visit.first { it.place?.standings?.size == 2 }
        room.gather()
        room.playFor(Goal())

        room.clearBoard()

        bea.guest.visit.first { it.place?.standings?.isEmpty() == true }
        assertEquals(emptyList<Standing>(), room.place.first().standings)
        assertNull(room.place.first().goal)
    }

    @Test
    fun aNightIsPlayedForAGoalUntilItIsWonAndThenStartsAgain() = runTest {
        val bea = seated("Bea")
        val goal = Goal(Prize.WINS, target = 1)
        room.playFor(goal)
        room.deal()
        takeTurns(room.hostLink(), bea.link())

        val won = bea.guest.visit.first { it.place?.standings?.size == 2 }.place!!
        assertEquals(goal, won.goal)
        assertEquals("Ann", goal.winner(won.standings))

        room.deal()
        assertEquals(goal to emptyList<Standing>(), room.place.first().run { this.goal to standings })
    }

    @Test
    fun aGamePutAwayBeforeItsLastMoveIsNotCounted() = runTest {
        val bea = seated("Bea")
        room.deal()
        val anns = room.hostLink()
        takeTurns(anns, bea.link(), left = 2)
        val last = anns.showing(2)
        room.gather()

        anns.take(2, last.version)

        assertEquals(emptyList<Standing>(), room.place.first().standings)
    }

    @Test
    fun eachGameDealtGoesByANameOfItsOwn() = runTest {
        val bea = seated("Bea")
        room.deal()
        bea.link()
        val first = listOf(room.place.first().match, bea.place().match)
        room.deal()
        val second = listOf(room.place.first().match, bea.guest.visit.first { it.place?.match != first[1] }.place?.match)

        assertEquals(4, (first + second).filterNotNull().distinct().size)
    }

    @Test
    fun someoneWhoComesDuringAGameWatchesWhatEverySeatSeesAndMovesNothing() = runTest {
        val bea = seated("Bea")
        room.deal()
        val ann = room.hostLink()
        bea.link()

        val cy = join("Cy")
        val watching = cy.link()

        assertEquals(place(listOf("Ann", "Bea"), seat = null, watching, "${cy.guest.visit.value.key} ${dealt()}", watchers = listOf("Cy")).copy(watching = 0), cy.place())
        assertEquals(listOf("Cy"), room.place.first { it.watchers.isNotEmpty() }.watchers)
        assertEquals(emptyList<Move>(), watching.showing(10).moves)

        watching.play(taking(1), seen = 0)
        runCurrent()
        assertEquals(10, ann.snapshots.first().left)

        ann.take(2, seen = 0)
        watching.showing(8)
    }

    @Test
    fun thoseWatchingAreDealtIntoTheNextGameInTurnWhileItHasSeats() = runTest {
        val bea = seated("Bea")
        room.deal()
        val cy = join("Cy").also { it.link() }
        val dee = join("Dee").also { it.link() }

        assertEquals(listOf(true, false), listOf(cy, dee).map { it.guest.visit.first { visit -> visit.place?.watchers?.size == 2 }.place?.isNext })
        takeTurns(room.hostLink(), bea.link())
        assertTrue(room.deal())

        assertEquals(listOf("Ann", "Bea", "Cy"), room.place.first { it.players.size == 3 }.players)
        assertEquals(Seat(2), cy.link { it.seat != null }.seat)
        assertEquals(listOf(null, listOf("Dee"), 0, 0), dee.guest.visit.first { it.place?.players?.size == 3 }.place?.run { listOf(seat, watchers, watching, free) })
    }

    @Test
    fun aSeatGivenUpBeforeTheDealGoesToTheFirstInLine() = runTest {
        val bea = seated("Bea")
        seated("Cy")
        val dee = join("Dee")
        assertNull(dee.place().seat)

        bea.guestEnd.close()

        assertEquals(Seat(2), dee.guest.visit.first { it.place?.seat != null }.place?.seat)
    }

    @Test
    fun aVoteSeatsEveryoneWatchingAndCallingItOffSendsThoseTheGameHasNoSeatForBackToTheFrontOfTheLine() = runTest {
        seated("Bea")
        seated("Cy")
        room.deal()
        listOf("Dee", "Eve").forEach { join(it).link() }
        room.place.first { it.watchers.size == 2 }

        room.takeVote(listOf(Countdown))
        assertEquals(listOf("Ann", "Bea", "Cy", "Dee", "Eve"), room.place.first { it.ballot != null }.players)

        room.callOffVote()
        assertEquals(listOf("Dee", "Eve"), room.place.first { it.ballot == null }.watchers)
    }

    @Test
    fun aHouseRuleChangedKeepsTheVotesOfAVoteCalledOff() = runTest {
        seated("Bea")
        room.takeVote(listOf(Countdown))
        room.vote(Countdown.name, isFor = true)
        room.callOffVote()

        assertTrue(room.rule(Countdown, Rules.DEFAULT.with(Countdown.startOption, 5)))
        assertTrue(HouseRule.Pick("Count to start from", "5") in room.place.first().guide.rules)

        room.takeVote(listOf(Countdown))
        assertEquals(setOf(Seat(0)), room.place.first { it.ballot != null }.ballot?.single()?.votes?.toSet())
    }

    @Test
    fun aHouseRuleIsChangedOnlyForTheGameOnTheTableBeforeItIsDealt() = runTest {
        seated("Bea")
        val faster = Rules.DEFAULT.with(Countdown.startOption, 5)

        assertFalse(room.rule(Dwindling, faster))
        room.deal()
        assertFalse(room.rule(Countdown, faster))
        assertTrue(HouseRule.Pick("Count to start from", "10") in room.place.first().guide.rules)
    }

    @Test
    fun anAppThatCannotWatchAPlayersOwnNameAndOneWatcherTooManyAreTurnedAwayDuringAGame() = runTest {
        seated("Bea")
        room.deal()

        assertEquals(FromHost.Parted(Parting.UNDER_WAY), readFromHost(joinWith(PROTOCOL, WATCHING - 1).incoming.first()))
        assertEquals(Parting.UNDER_WAY, join("Bea").parted())

        repeat(MOST_WATCHERS) { join("Eve").link() }
        assertEquals(Parting.UNDER_WAY, join("Eve").parted())
    }

    @Test
    fun anAppThatCannotWatchIsTurnedAwayRatherThanSitOut() = runTest {
        val older = joinWith(PROTOCOL, WATCHING - 1)
        room.place.first { it.players.size == 2 }

        room.pick("Old", Pick(sitsOut = true))

        assertEquals(FromHost.Parted(Parting.OTHER_VERSION), older.incoming.map(::readFromHost).first { it is FromHost.Parted })
    }

    @Test
    fun anAppFromBeforeAHostCouldSitOutTakesThemForAPlayerWhereNobodyPlays() = runTest {
        val older = joinWith(PROTOCOL, HOST_TOLD - 1)
        room.place.first { it.players.size == 2 }

        for (name in listOf("Ann", "Old")) room.pick(name, Pick(sitsOut = true))

        val told = older.incoming.map(::readFromHost).filterIsInstance<FromHost.Seated>().first { it.watchers.size == 2 }
        assertEquals(listOf("Ann"), told.players)
    }

    private fun pausedWith(game: Game<*> = Countdown, guest: String = "Bea") =
        KeptGame("paused", game, players = 2, Rules.DEFAULT, emptyMap(), KeptTable("elsewhere", listOf(KeptMember("Ann", key = null, "pass"), KeptMember(guest, "key", "pass"))))

    @Test
    fun aPausedGameCannotGoOnWhereSomeoneHereHasAnAppThatCannotShowItOrWithNoSeatCannotWatch() = runTest {
        val newer = object : Game<Countdown.State> by Countdown {
            override val wire = WATCHING
        }
        joinWith(PROTOCOL, WATCHING - 1, name = "Bea")
        joinWith(PROTOCOL, WATCHING - 1)
        room.place.first { it.players.size == 3 }
        seated("Cy")

        assertEquals(listOf("Old"), room.resumption(pausedWith()).inTheWay)
        assertEquals(listOf("Bea", "Old"), room.resumption(pausedWith(newer)).inTheWay)
    }

    @Test
    fun aPausedGameCannotGoOnWhereMoreWouldWatchItThanMay() = runTest {
        val here = List(2 + MOST_WATCHERS) { "G$it" }
        here.forEach { seated(it) }

        assertEquals(here.takeLast(1), room.resumption(pausedWith(guest = "G0")).inTheWay)
        assertEquals(here.takeLast(2), room.resumption(pausedWith()).inTheWay)
    }

    @Test
    fun aPausedGameWouldSeatItsGuestsHereAndEveryoneElseHereWouldWatchItThoseInLineToo() = runTest {
        listOf("Bea", "Cy", "Dee").forEach { seated(it) }

        assertEquals(Resumption(seated = listOf("Bea"), watching = listOf("Cy", "Dee")), room.resumption(pausedWith()))
    }

    @Test
    fun watchersWhoseLinesAreGoneLeaveRoomForOthersAndOnlyTheLastOfThemKeepTheirPlaceInLine() = runTest {
        seated("Bea")
        room.deal()

        val keys = List(MOST_WATCHERS + 1) {
            join("Eve").run {
                link()
                val key = guest.visit.value.key
                guestEnd.close()
                room.place.first { it.watchers.isEmpty() }
                key
            }
        }
        assertNull(join("Dee").link().seat)

        assertEquals("forgotten", 1, join("Eve", keys.first()).place().watching)
        assertEquals(0, join("Eve", keys[1]).place().watching)
    }

    @Test
    fun aWatcherComingBackFindsNoPlaceWhileAsManyWatchAsMay() = runTest {
        seated("Bea")
        room.deal()
        val first = join("Eve").also { it.link() }
        val key = first.guest.visit.value.key
        repeat(MOST_WATCHERS - 1) { join("Eve").link() }

        first.guestEnd.close()
        room.place.first { it.watchers.size == MOST_WATCHERS - 1 }
        join("Fay").link()

        assertEquals(Parting.UNDER_WAY, join("Eve", key).parted())
    }

    @Test
    fun aWatcherWhoseLineDropsKeepsTheirPlaceInLineUntilTheNextDeal() = runTest {
        val bea = seated("Bea")
        room.deal()
        val cy = join("Cy").also { it.link() }
        val dee = join("Dee").also { it.link() }
        val key = cy.guest.visit.value.key

        cy.guestEnd.close()
        assertEquals(0, dee.guest.visit.first { it.place?.watchers == listOf("Dee") }.place?.watching)

        val back = join("Cy", key)
        assertEquals(0, back.place().watching)
        back.guestEnd.close()
        dee.guest.visit.first { it.place?.watchers == listOf("Dee") }

        takeTurns(room.hostLink(), bea.link())
        assertTrue(room.deal())
        assertEquals(listOf("Ann", "Bea", "Dee"), room.place.first { it.players.size == 3 }.players)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun theHostHoldsEverySeatOfAGamePlayedOnItsScreenWhileAGuestOnlyWatchesItsOwn() = runTest {
        val onTheHost = object : Game<Countdown.State> by Countdown {
            override fun isPlayedOnTheHost(rules: Rules) = true
        }
        // Bea's turn first
        val room = Room(onTheHost, host = "Ann", seeds = { 1 })
        val bea = backgroundScope.join(room, "Bea").also { it.place() }
        room.deal()
        val beas = bea.link()
        val links = room.place.first { it.links.isNotEmpty() }.links

        beas.take(1, seen = 0)
        runCurrent()
        links[1].take(2, seen = 0)

        assertEquals(listOf(Seat(0), Seat(1)), links.map { it.seat })
        assertEquals("made on the host alone", 8, links[1].snapshots.first().left)
        assertEquals(emptyList<Move>(), beas.showing(8).moves)
    }
}
