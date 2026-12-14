package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Dwindling
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.left
import com.sqftware.gamenight.table.takes
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Each [saved] knows only what is in the journal, as the app does when it is opened anew. */
class SavedGameTest {
    private val journal = TestJournal()
    private val names = mapOf(Seat(0) to "Ann")

    private fun saved(game: Game<*> = Countdown) = SavedGame(journal, listOf(game))

    // Seed 0 gives seat 0 the first turn
    private fun deal(game: Game<*> = Countdown, from: Int = 10, saved: SavedGame = saved(game)) =
        Deal(game, players = 2, Rules.DEFAULT.with(Countdown.startOption, from), seed = 0).let { saved.keep(it, names).hosted() }

    private fun List<SeatLink>.left() = runBlocking { first().snapshots.first() }.left

    @Test
    fun aGameGoesOnWhereItWasAndIsKeptFromThereOn() {
        val (first, second) = deal()
        first.take(2, seen = 0)
        second.take(1, seen = 1)

        val unfinished = checkNotNull(saved().unfinished())
        assertEquals(names, unfinished.names)
        assertNull(unfinished.host)

        val links = unfinished.hosted()
        assertEquals(7, links.left())
        assertEquals("the log goes back to the deal", 3, links[0].log?.count())

        links[0].take(2, seen = 2)
        assertEquals(5, saved().unfinished()?.hosted()?.left())
    }

    @Test
    fun theTimeAGameWasCutShortForIsNoPartOfIt() = runBlocking {
        val clock = TestTimeSource()
        val (first) = saved().keep(Deal(Countdown, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0), names).hosted(clock = clock)
        clock += 10.seconds
        first.take(2, seen = 0)
        clock += 8.hours

        val (again, second) = checkNotNull(saved().unfinished()).hosted(clock = clock)
        clock += 20.seconds
        second.take(2, seen = 1)
        clock += 30.seconds
        again.take(1, seen = 2)

        val results = checkNotNull(again.snapshots.first().results)
        assertEquals(60, results.seconds)
        assertEquals(listOf(40, 20), results.lines.last().numbers)
        assertEquals("alike for every seat", results, second.snapshots.first().results)
    }

    @Test
    fun aGameIsKeptUntilItIsOverOrAnotherIsDealt() {
        assertNull(saved().unfinished())

        val (first, second) = deal(from = 5)
        first.take(2, seen = 0)
        second.take(2, seen = 1)
        assertNotNull(saved().unfinished())

        first.take(1, seen = 2)
        assertNull(saved().unfinished())

        deal(from = 5)
        deal()
        assertEquals(10, saved().unfinished()?.hosted()?.left())
    }

    @Test
    fun whatStillRunsAfterItWasReadIsKeptNoLonger() {
        val saved = saved()
        val (first) = deal(saved = saved)
        saved.unfinished()

        first.take(2, seen = 0)

        assertEquals(10, saved.unfinished()?.hosted()?.left())
    }

    @Test
    fun aGameThatNoLongerComesToTheSameStateIsGivenUp() {
        val changed = object : Game<Countdown.State> by Countdown {
            override fun start(players: Int, rules: Rules, seed: Long) = Countdown.start(players, rules, seed).run { copy(left = left - 1) }
        }
        deal()[0].take(2, seen = 0)

        assertNull(saved(changed).unfinished())
        assertNull(SavedGame(journal).unfinished())
        assertNotNull(saved().unfinished())

        journal.lines[1] = "{}"
        assertNull(saved().unfinished())
    }

    @Test
    fun aTimerStartsOverWhenTheGameGoesOn() {
        deal(Dwindling)[0].take(2, seen = 0)

        val due = mutableListOf<Pair<Duration, () -> Unit>>()
        val links = checkNotNull(saved(Dwindling).unfinished()).hosted({ pause, next -> due += pause to next })
        assertEquals(listOf(1.minutes), due.map { it.first })

        due.single().second()
        assertEquals(7, links.left())
    }

    @Test
    fun guestsComeBackToTheirSeatsAtATableThatWasCutShort() = runTest {
        val room = Room(Countdown, host = "Ann", seeds = { 0 }, saved = saved())
        backgroundScope.join(room, "Bea").place()
        room.deal()
        room.hostLink().take(2, seen = 0)
        // On another device, which is given a key of its own in the middle of the game
        val bea = backgroundScope.join(room, "Bea", pass = room.passes.single().second)
        bea.link { it.seat == Seat(1) }.take(1, seen = 1)
        room.hostLink().snapshots.first { it.left == 7 }

        val unfinished = checkNotNull(saved().unfinished())
        assertEquals("Ann", unfinished.host)

        val reopened = Room(unfinished.game, host = "Renamed", unfinished.rules, seeds = { 0 }, saved = saved(), unfinished = unfinished)
        val place = reopened.place.first()
        assertEquals(listOf("Ann", "Bea"), place.players)
        assertEquals(setOf(Seat(1)), place.away)
        assertEquals("as the same game", room.place.first().match, place.match)

        val back = backgroundScope.join(reopened, "Bea", bea.guest.visit.value.key)
        assertEquals(bea.place().match, back.link().let { back.place().match })
        reopened.hostLink().take(1, seen = 2)
        assertEquals(listOf(1, 2), back.link().snapshots.first { it.left == 6 }.takes)

        reopened.deal()
        assertEquals(10, reopened.hostLink().snapshots.first().left)
        assertTrue("as another game", reopened.place.first().match != place.match)
    }

    @Test
    fun aTableCutShortKeepsTheLastInviteToIt() = runTest {
        suspend fun inviteAfter(happens: Room.() -> Unit): String? {
            val room = Room(Countdown, host = "Ann", saved = saved())
            backgroundScope.join(room, "Bea").place()
            room.happens()

            return checkNotNull(saved().unfinished()).invite
        }

        assertNull(inviteAfter { deal() })
        assertEquals("from the lobby", "first", inviteAfter { invited("first"); deal() })
        assertEquals("in the middle of the game", "second", inviteAfter { invited("first"); deal(); invited("second") })
    }

    @Test
    fun aTableCutShortKeepsTheScoresOfItsNight() = runTest {
        val room = Room(Countdown, host = "Ann", seeds = { 0 }, saved = saved())
        val bea = backgroundScope.join(room, "Bea")
        bea.place()
        room.playFor(Goal(Prize.WINS))
        room.deal()
        repeat(5) { turn -> (if (turn % 2 == 0) room.hostLink() else bea.link()).run { snapshots.first { it.version == turn }.let { take(2, seen = turn) } } }
        val before = room.place.first { it.standings.isNotEmpty() }
        room.deal()

        val unfinished = checkNotNull(saved().unfinished())
        val place = Room(unfinished.game, host = "Ann", unfinished.rules, saved = saved(), unfinished = unfinished).place.first()

        assertEquals(listOf(1, 0), place.standings.map { it.score })
        assertEquals(before.standings to before.goal, place.standings to place.goal)
    }
}
