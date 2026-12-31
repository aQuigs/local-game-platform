package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.outcomeOf
import java.io.IOException
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerStatsTest {
    private val store = TestStore()
    private val stats = PlayerStats(store)
    private val now = Instant.parse("2026-12-29T20:00:00Z")
    private val told = mutableListOf<PastGame>()
    private val ended = EndedGames({ now }) {
        stats.count(it)
        told += it
    }
    private val places = MutableStateFlow<Place?>(null)

    private val won = outcomeOf(listOf(setOf(Seat(1)), setOf(Seat(0))))

    private fun link(outcome: Outcome?) = object : SeatLink {
        override val seat = Seat(1)
        override val snapshots = MutableStateFlow(Snapshot(version = 0, TableView(emptyList()), moves = emptyList(), offeredSince = 0, toAct = emptySet(), outcome))

        override fun play(move: Move, seen: Int) = Unit
    }

    /** Puts this device in seat 1 of the game called [match]. */
    private fun TestScope.sitAt(match: String, outcome: Outcome? = won, game: String = "War") = link(outcome).also {
        places.value = Place(game, listOf("Ann", "Bea"), Seat(1), listOf(it), away = emptySet(), Guide(), match = match)
        runCurrent()
    }

    private fun atATable(test: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch { ended.during(places) { awaitCancellation() } }
        runCurrent()

        test()
    }

    @Test
    fun aPlayerWhoHasPlayedNothingHasNoStats() = assertEquals(emptyMap<String, Tally>(), stats.tallies)

    @Test
    fun aGameIsCountedOnceItEnds() = atATable {
        val link = sitAt("k 1", outcome = null)
        assertEquals(emptyMap<String, Tally>(), stats.tallies)

        link.snapshots.value = link.snapshots.value.copy(outcome = won)
        runCurrent()

        assertEquals(mapOf("War" to Tally(played = 1, won = 1)), stats.tallies)
    }

    @Test
    fun eachGameIsCountedOnceHoweverOftenItsEndIsShown() = atATable {
        sitAt("k 1")
        places.value = null
        runCurrent()
        sitAt("k 1")
        sitAt("k 2")

        assertEquals(mapOf("War" to Tally(played = 2, won = 2)), stats.tallies)
    }

    @Test
    fun gamesAreCountedApartAndAreStillThereTheNextTimeTheAppRuns() = atATable {
        sitAt("k 1")
        sitAt("k 2", outcomeOf(won.places.reversed()), game = "Golf")

        assertEquals(mapOf("War" to Tally(played = 1, won = 1), "Golf" to Tally(played = 1, lost = 1)), PlayerStats(store).tallies)
    }

    @Test
    fun aGameIsToldOfWithItsPlacesAndWhatTheyCameTo() = atATable {
        val link = sitAt("k 1", outcome = null)
        link.snapshots.value = link.snapshots.value.copy(view = TableView(emptyList(), facts = listOf(Fact("Score", "41", setOf(Seat(1))))), outcome = won)
        runCurrent()

        assertEquals(listOf(PastGame("k 1", "War", now, listOf("Ann", "Bea"), won, listOf("Score 41", null), own = Seat(1))), told)
    }

    @Test
    fun aGameThatEveryonePlayedHereCountsForNobodyButIsToldOf() = runTest {
        backgroundScope.launch { ended.follow("k 1", "War", listOf("Ann", ""), own = null, link(won), rules = null) }
        runCurrent()

        assertEquals(emptyMap<String, Tally>(), stats.tallies)
        assertEquals(listOf("k 1"), told.map { it.match })
    }

    @Test
    fun aGameThatIsOnlyWatchedIsNotToldOf() = atATable {
        val watching = object : SeatLink by link(won) {
            override val seat = null
        }
        places.value = Place("War", listOf("Ann", "Bea"), seat = null, listOf(watching), away = emptySet(), Guide(), match = "k 1", watching = 0)
        runCurrent()

        assertEquals(emptyList<PastGame>(), told)
    }

    @Test
    fun statsAreReadBackAsPhonesHaveAlwaysSavedThem() =
        assertEquals(mapOf("War" to Tally(played = 3, won = 2, lost = 1)), PlayerStats(TestStore("games" to """{"War":{"played":3,"won":2,"lost":1}}""")).tallies)

    @Test
    fun whatCannotBeReadIsNoStats() = assertEquals(emptyMap<String, Tally>(), PlayerStats(TestStore("games" to "War")).tallies)

    @Test
    fun nothingIsCountedOnceTheTableIsLeft() = runTest {
        ended.during(places) { runCurrent() }
        sitAt("k 1")

        assertEquals(emptyMap<String, Tally>(), stats.tallies)
    }

    @Test
    fun nothingIsCountedOnceTheTableFails() = runTest {
        assertThrows(IOException::class.java) { runBlocking { ended.during(places) { throw IOException("it could not be opened") } } }
        sitAt("k 1")

        assertEquals(emptyMap<String, Tally>(), stats.tallies)
    }
}
