package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Filings
import com.sqftware.gamenight.table.Dwindling
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sketch
import com.sqftware.gamenight.table.left
import com.sqftware.gamenight.table.takes
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Each [saved] knows only what is in the journal, as the app does when it is opened anew. */
class SavedGamesTest {
    private val journals = TestJournals()
    private val stands = TestJournals()
    private val names = mapOf(Seat(0) to "Ann")

    /** Writes each state at once. */
    private fun saved(game: Game<*> = Countdown) = SavedGames(journals, listOf(game), stands, CoroutineScope(Dispatchers.Unconfined), apart = Duration.ZERO)

    /** As an update has it that starts with one less, so that the same moves come to something else. */
    private val changed = object : Game<Countdown.State> by Countdown {
        override fun start(players: Int, rules: Rules, seed: Long) = Countdown.start(players, rules, seed).run { copy(left = left - 1) }
    }

    private val sketched = object : Game<Countdown.State> by Countdown {
        override fun view(state: Countdown.State, seat: Seat) =
            Countdown.view(state, seat).run { copy(piles = piles + PileView(PileId("pad"), "Pad", PileLayout.STACK, listOf(Sketch(0)), kind = PieceKind.PAD), draws = 0) }
    }

    // Seed 0 gives seat 0 the first turn
    private fun deal(game: Game<*> = Countdown, from: Int = 10, saved: SavedGames = saved(game)) =
        Deal(game, players = 2, Rules.DEFAULT.with(Countdown.startOption, from), seed = 0).let { saved.keep(it, names).hosted() }

    private fun resumed(saved: SavedGames = saved()) = saved.run { resume(unfinished().first()) }

    private fun List<SeatLink>.left() = runBlocking { first().snapshots.first() }.left

    @Test
    fun aGameGoesOnWhereItWasAndIsKeptFromThereOn() {
        val (first, second) = deal()
        first.take(2, seen = 0)
        second.take(1, seen = 1)

        val unfinished = saved().unfinished().single()
        assertEquals(names, unfinished.names)
        assertNull(unfinished.host)

        val links = checkNotNull(saved().resume(unfinished)).hosted()
        assertEquals(7, links.left())
        assertEquals("the log goes back to the deal", 3, links[0].log?.count())

        links[0].take(2, seen = 2)
        assertEquals(5, resumed()?.hosted()?.left())
    }

    @Test
    fun whatWasDrawnUpToTheLastMoveIsStillThere() = runBlocking {
        val (first, second) = deal(sketched)
        first.draw(0, listOf(1, 2))
        first.take(2, seen = 0)
        second.draw(0, listOf(3))
        second.take(1, seen = 1)

        val (again) = checkNotNull(resumed(saved(sketched))).hosted()
        assertEquals(mapOf(0 to Drawing(listOf(1, 2, 3))), again.drawings.first())

        again.draw(0, listOf(4))
        again.take(1, seen = 2)
        assertEquals(mapOf(0 to Drawing(listOf(1, 2, 3, 4))), checkNotNull(resumed(saved(sketched))).hosted().first().drawings.first())
    }

    @Test
    fun whatIsDrawnForLongWithoutAMoveIsStillThere() = runBlocking {
        val (first, second) = deal(combed)
        repeat(25) { at ->
            first.draw(1, listOf(at))
            second.draw(1, listOf(at))
        }

        val kept = checkNotNull(resumed(saved(combed))).hosted().first().drawings.first().getValue(1)
        assertEquals("all but what came in the last moment", first.drawings.first().getValue(1).done.take(kept.size), kept.done)
        assertEquals(30, kept.size)
    }

    @Test
    fun theTimeAGameWasCutShortForIsNoPartOfIt() = runBlocking {
        val clock = TestTimeSource()
        val (first) = saved().keep(Deal(Countdown, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0), names).hosted(clock = clock)
        clock += 10.seconds
        first.take(2, seen = 0)
        clock += 8.hours

        val (again, second) = checkNotNull(resumed()).hosted(clock = clock)
        clock += 20.seconds
        second.take(2, seen = 1)
        clock += 30.seconds
        again.take(1, seen = 2)

        val results = checkNotNull(again.snapshots.first().results)
        assertEquals(60, results.seconds)
        assertEquals(listOf(40, 20), results.lines.last().numbers)
        assertEquals("alike for every seat", results, second.snapshots.first().results)
    }

    /**
     * The light goes on 10 s after the deal, seat 0 buzzes 50 s later and waves 5 s after that, the game is cut short 3 s later, which no log
     * keeps, and seat 1 buzzes 1 s after it goes on.
     */
    @Test
    fun aRaceIsTimedFromWhenItsMoveWasOfferedEvenWhereTheGameWasCutShortSince() = runBlocking {
        val clock = TestTimeSource()
        val (first) = saved(RaceTest.Timed).keep(Deal(RaceTest.Timed, players = 2, Rules.DEFAULT, seed = 0), names).hosted(clock = clock)
        clock += 10.seconds
        first.play(RaceTest.Buzz.light, seen = 0)
        clock += 50.seconds
        first.play(RaceTest.Buzz.buzz, seen = 1)
        clock += 5.seconds
        first.play(RaceTest.Buzz.wave, seen = 2)
        clock += 3.seconds
        clock += 8.hours

        val (again, second) = checkNotNull(resumed(saved(RaceTest.Timed))).hosted(clock = clock)
        clock += 1.seconds
        second.play(RaceTest.Buzz.buzz, seen = 3)

        assertEquals("milliseconds each took", listOf("50000", "56000"), again.snapshots.first().view.facts.map { it.label })
    }

    @Test
    fun everyGameIsKeptUntilItIsOverOrEnded() {
        fun left() = saved().unfinished().map { saved().resume(it)?.hosted()?.left() }
        assertEquals(emptyList<Int>(), left())

        deal(from = 5)
        deal(from = 10)
        deal(from = 21)
        assertEquals("the last one played first", listOf(21, 10, 5), left())

        saved().run { end(unfinished()[1]) }
        assertEquals(listOf(21, 5), left())
    }

    @Test
    fun aGameThatIsOverIsKeptNoLonger() {
        val (first, second) = deal(from = 5)
        first.take(2, seen = 0)
        second.take(2, seen = 1)
        assertEquals(1, saved().unfinished().size)

        first.take(1, seen = 2)
        assertEquals(emptyList<KeptGame>(), saved().unfinished())
    }

    @Test
    fun whatStillRunsAfterAGameWasResumedOrEndedIsKeptNoLonger() {
        val saved = saved()
        val (first) = deal(saved = saved)
        val (again) = checkNotNull(resumed(saved)).hosted()

        first.take(2, seen = 0)
        assertEquals(10, resumed(saved)?.hosted()?.left())

        saved.end(saved.unfinished().single())
        again.take(2, seen = 0)
        assertEquals(emptySet<String>(), journals.lines.keys)
    }

    @Test
    fun aGameWhoseRulesChangedGoesOnFromItsLastState() {
        deal()[0].take(2, seen = 0)

        val links = checkNotNull(resumed(saved(changed))).hosted()
        assertEquals(8, links.left())
        assertEquals("the log goes back to there", 1, links[0].log?.count())

        links[1].take(1, seen = 0)
        assertEquals("by the same version", 7, resumed(saved(changed))?.hosted()?.left())
        assertEquals("by the one after it", 7, resumed(saved())?.hosted()?.left())
    }

    @Test
    fun aMoveMadeBeforeItWasPutBackIsNoneInItSince() {
        deal()[0].take(2, seen = 0)
        val before = checkNotNull(resumed()).number

        assertNotEquals(before, resumed(saved(changed))?.number)
        assertEquals("nor is it another each time", resumed(saved(changed))?.number, resumed(saved(changed))?.number)
    }

    @Test
    fun whatCameSinceTheLastStateWasWrittenIsPlayedOnFromIt() {
        val (first, second) = deal()
        first.take(2, seen = 0)
        val behind = stands.lines.values.single().toList()
        second.take(1, seen = 1)
        stands.lines.values.single().run { clear(); addAll(behind) }

        assertEquals(7, resumed(saved(changed))?.hosted()?.left())
    }

    @Test
    fun aGameGoesOnWhereAMoveItCameByIsKnownNoLonger() {
        deal()[0].take(2, seen = 0)
        journals.lines.values.single().run { this[2] = this[2].replace(Regex(""""move":\{"type":"\w+""""), """"move":{"type":"forgotten"""") }
        assertTrue("forgotten" in journals.lines.values.single()[2])

        assertEquals(8, resumed()?.hosted()?.left())
    }

    @Test
    fun aStateThatIsOnlyWrittenAnotherWayKeepsAllThatLedToIt() {
        deal()[0].take(2, seen = 0)
        journals.lines.values.single().run { this[2] = this[2].replace(Regex(""""state":-?\d+"""), """"state":1""") }

        repeat(2) { assertEquals("the log goes back to the deal", 2, resumed()?.hosted()?.first()?.log?.count()) }
    }

    @Test
    fun ofStatesThatComeSoonAfterEachOtherOnlyTheLastIsWritten() = runTest {
        val written = mutableListOf<List<String>>()
        val counted = object : Journals by stands {
            override fun get(name: String) = object : Journal by stands[name] {
                override fun replace(lines: List<String>) = stands[name].replace(lines).also { written += lines }
            }
        }
        val (first, second) = deal(saved = SavedGames(journals, listOf(Countdown), counted, backgroundScope, apart = 1.seconds))
        runCurrent()
        first.take(2, seen = 0)
        second.take(1, seen = 1)
        runCurrent()
        assertEquals("but the first", 1, written.size)

        advanceTimeBy(2.seconds)
        assertEquals(2, written.size)
        assertEquals(7, resumed(saved(changed))?.hosted()?.left())
    }

    @Test
    fun aStepThatCouldNotBeWrittenIsNotGoneBackOver() {
        val full = object : Journals by journals {
            override fun get(name: String) = object : Journal by journals[name] {
                override fun add(line: String) = """"seat":1""" !in line && journals[name].add(line)
            }
        }
        val (first, second) = deal(saved = SavedGames(full, listOf(Countdown), stands, CoroutineScope(Dispatchers.Unconfined), Duration.ZERO))
        first.take(2, seen = 0)
        second.take(1, seen = 1)
        assertEquals(3, journals.lines.values.single().size)

        assertEquals("as its last step", 7, resumed()?.hosted()?.left())
    }

    @Test
    fun aStepThatWasLostAsThePhoneWentOffIsNotGoneBackOver() {
        val (first, second) = deal()
        first.take(2, seen = 0)
        second.take(1, seen = 1)
        journals.lines.values.single().removeLast()

        repeat(2) { assertEquals(7, resumed()?.hosted()?.left()) }
    }

    @Test
    fun aStateFromBeforeAnUpdatePutTheGameBackIsNotGoneBackTo() {
        deal()
        val dealt = stands.lines.values.single().toList()
        SavedGames(journals, listOf(Countdown)).run { resume(unfinished().single()) }?.hosted()?.first()?.take(2, seen = 0)
        stands.lines.values.single().run { clear(); addAll(dealt) }
        resumed(saved(changed))
        // As though the app was killed just then
        stands.lines.values.single().run { clear(); addAll(dealt) }

        assertEquals(8, resumed(saved(changed))?.hosted()?.left())
    }

    @Test
    fun aGameThatThisVersionCannotGoOnWithIsKeptAsItWas() {
        val unreadable = object : Game<Countdown.State> by changed {
            override val serializer get() = error("Written another way")
        }
        deal()[0].take(2, seen = 0)
        val kept = journals.lines.values.single().toList() to stands.lines.values.single().toList()
        assertEquals("while its game is missing", emptyList<KeptGame>(), SavedGames(journals).unfinished())

        assertNull(resumed(saved(unreadable)))
        assertEquals(kept, journals.lines.values.single().toList() to stands.lines.values.single().toList())
        assertEquals("by a version that can", 8, resumed(saved(changed))?.hosted()?.left())
    }

    @Test
    fun aGameThatWasPutBackIsNotGoneBackOverWhereItsLastStateCannotBeRead() {
        deal()[0].take(2, seen = 0)
        checkNotNull(resumed(saved(changed))).hosted()[1].take(1, seen = 0)
        journals.lines.values.single().run { this[lastIndex] = last().replace(Regex(""""state":-?\d+"""), """"state":1""") }
        val unreadable = object : Game<Countdown.State> by Countdown {
            override fun view(state: Countdown.State, seat: Seat) = if (state.left == 7) error("Read another way") else Countdown.view(state, seat)
        }

        assertNull(resumed(saved(unreadable)))
        assertEquals("by a version that can", 7, resumed(saved(changed))?.hosted()?.left())
    }

    @Test
    fun aGameWhoseStateCannotBeReadIsNeverDealtAnew() {
        deal()[0].take(2, seen = 0)
        resumed(saved(changed))
        stands.lines.clear()
        journals.lines.values.single().run {
            removeAll { "\"came\"" in it }
            replaceAll { it.replace("\"stand\"", "\"unknown\"") }
        }

        assertNull(resumed(saved(changed)))
    }

    @Test
    fun aGameThatAnUpdateTakesToBeOverIsKeptRatherThanWonAgainEachTime() {
        deal()[0].take(2, seen = 0)
        val shorter = object : Game<Countdown.State> by changed {
            override fun outcome(state: Countdown.State) = Countdown.outcome(if (state.left == 8) state.copy(left = 0, winner = Seat(0)) else state)
        }

        assertNull(resumed(saved(shorter)))
        assertEquals("by a version that goes on", 8, resumed(saved(changed))?.hosted()?.left())
    }

    @Test
    fun aGameThatCannotBeWrittenAnewIsLeftAsItWas() {
        deal()[0].take(2, seen = 0)
        val full = object : Journals by journals {
            override fun get(name: String) = object : Journal by journals[name] {
                override fun replace(lines: List<String>) = false
            }
        }

        assertNull(resumed(SavedGames(full, listOf(changed), stands)))
        assertEquals(8, resumed(saved(changed))?.hosted()?.left())
    }

    @Test
    fun aGameThatWasJustDealtGoesOnAsItWasDealt() {
        deal()

        assertEquals(10, resumed(saved(changed))?.hosted()?.left())
    }

    @Test
    fun whatWasDrawnIsStillThereInAGameThatWasPutBack() = runBlocking {
        val sketchedAndChanged = object : Game<Countdown.State> by sketched {
            override fun start(players: Int, rules: Rules, seed: Long) = changed.start(players, rules, seed)
        }
        val (first) = deal(sketched)
        first.draw(0, listOf(1, 2, 3))
        first.take(2, seen = 0)

        repeat(2) { assertEquals(listOf(1, 2, 3), resumed(saved(sketchedAndChanged))?.hosted()?.first()?.drawings?.first()?.get(0)?.done) }
    }

    @Test
    fun nothingIsLeftOfAGameThatEnded() {
        deal()[0].take(2, seen = 0)
        saved().run { end(unfinished().single()) }

        assertEquals(emptySet<String>(), journals.lines.keys + stands.lines.keys)
    }

    @Test
    fun aGamePausedUnderItsFormerNameGoesOn() {
        deal().first().take(2, seen = 0)
        val renamed = object : Game<Countdown.State> by Countdown {
            override val name = "Renamed"
            override val formerName = Countdown.name
        }

        assertEquals(8, resumed(saved(renamed))?.hosted()?.left())
    }

    @Test
    fun aGameDealtBeforeAHouseRuleGoesOnAsTheRuleSaysItWas() {
        fun jokers(before: Before<Boolean>) = RuleOption.Switch("jokers", "Jokers", default = true, before = before).let { jokers ->
            saved(object : Game<Countdown.State> by Countdown {
                override val options = Countdown.options + jokers
            }).unfinished().single().run { rules[jokers] to played["jokers"] }
        }
        deal()

        assertEquals(false to "false", jokers(Before.As(false)))
        assertEquals("by the default, which it is not said to have been played by", true to null, jokers(Before.Omitted))
    }

    @Test
    fun aGameIsSaidToHaveBeenPlayedByAChoiceThatWasTakenOutSince() {
        val start = Countdown.startOption
        deal(from = 21)

        val kept = saved(object : Game<Countdown.State> by Countdown {
            override val options = listOf(start.copy(choices = start.choices - 21))
        }).unfinished().single()

        assertEquals(10 to mapOf(start.key to "21"), kept.rules[start] to kept.played)
    }

    @Test
    fun aGameGoesOnWithTheTeamsItWasDealtTo() {
        val teamed = object : Game<Countdown.State> by Countdown {
            override fun teamed(state: Countdown.State, teams: List<Int>) = state.copy(left = teams.sum())
        }
        saved(teamed).keep(Deal(teamed, players = 2, Rules.DEFAULT, seed = 0, teams = listOf(3, 4)), names)

        assertEquals(7, resumed(saved(teamed))?.hosted()?.left())
    }

    @Test
    fun aGameThatCannotBeReadIsNoneToGoOnWith() {
        deal()
        deal()
        journals.lines.values.first()[1] = "{}"

        assertEquals(1, saved().unfinished().size)
    }

    @Test
    fun aTimerStartsOverWhenTheGameGoesOn() {
        deal(Dwindling)[0].take(2, seen = 0)

        val due = mutableListOf<Pair<Duration, () -> Unit>>()
        val links = checkNotNull(resumed(saved(Dwindling))).hosted({ pause, next -> due += pause to next })
        assertEquals(listOf(1.minutes), due.map { it.first })

        due.single().second()
        assertEquals(7, links.left())
    }

    @Test
    fun aGameThatIsAnotherOnceResumedGoesOnFromThatEachTime() {
        val changing = object : Game<Countdown.State> by Countdown {
            override fun resumed(state: Countdown.State) = state.copy(left = state.left - 1)
        }
        deal(changing)[0].take(2, seen = 0)

        assertEquals(listOf(7, 6), List(2) { resumed(saved(changing))?.hosted()?.left() })
    }

    @Test
    fun aGameOfMoreThanItIsMeantForIsResumedAtATableThatStillSeatsThemAll() = runTest {
        val small = object : Game<Countdown.State> by Countdown {
            override val usualMost = 2
        }
        val room = Room(small, host = "Ann", seeds = { 0 }, saved = saved(small)).apply { seatMore(true) }
        listOf("Bea", "Cy").forEach { backgroundScope.join(room, it).place() }
        assertTrue(room.deal())

        val reopened = Room(small, host = "Ann", seeds = { 0 }, saved = saved(small))
        assertTrue(reopened.resume(checkNotNull(resumed(saved(small)))))
        listOf("Bea", "Cy").forEach { name -> backgroundScope.join(reopened, name).place() }
        reopened.gather()

        assertEquals(listOf("Ann", "Bea", "Cy"), reopened.place.first { it.match == null }.players)
        assertTrue(reopened.deal())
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

        val live = checkNotNull(resumed())
        assertEquals("Ann", live.kept.host)

        val reopened = Room(Dwindling, host = "Ann", seeds = { 0 }, saved = saved())
        assertTrue(reopened.resume(live))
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
    fun aPausedGameGoesOnAtTheSameTableAfterAnother() = runTest {
        val saved = saved(Dwindling)
        val due = mutableListOf<() -> Unit>()
        val room = Room(Dwindling, host = "Ann", seeds = { 0 }, pace = { _, next -> due += next }, saved = saved)
        val bea = backgroundScope.join(room, "Bea").also { it.place() }
        room.deal()
        room.hostLink().take(2, seen = 0)
        val paused = room.place.first().match
        room.pause()
        assertNull("in the lobby", bea.guest.visit.first { it.place?.match == null }.place?.link)

        room.deal()
        assertTrue(room.place.first().match != paused)
        room.gather()
        assertEquals("one was ended", 1, saved.unfinished().size)

        due.forEach { it() }
        assertTrue(room.resume(checkNotNull(resumed(saved))))
        assertEquals("as the same game", paused, room.place.first().match)
        due.dropLast(1).forEach { it() }
        assertEquals("its clock ran only while it was played", 8, room.hostLink().snapshots.first().left)
        bea.link().take(1, seen = 1)
        assertEquals(7, room.hostLink().snapshots.first { it.version == 2 }.left)
    }

    @Test
    fun aGuestWhoseNameWasNumberedIsKnownByItUnlessAnotherMayBeMeant() = runTest {
        val room = Room(Countdown, host = "Bea", seeds = { 0 }, saved = saved())
        repeat(2) { backgroundScope.join(room, "Bea").place() }
        room.deal()
        val (name, pass) = room.passes.first()
        assertEquals("Bea 2", name)
        room.close()

        val reopened = Room(Countdown, host = "Bea", seeds = { 0 }, saved = saved())
        assertTrue(reopened.resume(checkNotNull(resumed())))
        assertEquals("either of two", Parting.UNDER_WAY, backgroundScope.join(reopened, "Bea").parted())
        assertEquals(Seat(1), backgroundScope.join(reopened, "Bea", pass = pass).link().seat)
        assertEquals("the only one left", Seat(2), backgroundScope.join(reopened, "Bea").link().seat)
    }

    @Test
    fun aGuestAtTheTableKeepsTheirKeyToItWhenAGameFromAnotherIsResumed() = runTest {
        val room = Room(Countdown, host = "Ann", seeds = { 0 }, saved = saved())
        backgroundScope.join(room, "Bea").place()
        room.deal()
        room.close()

        val another = Room(Countdown, host = "Ann", seeds = { 0 }, saved = saved())
        val bea = backgroundScope.join(another, "Bea").also { it.place() }
        val key = bea.guest.visit.value.key
        assertTrue(another.resume(checkNotNull(resumed())))
        bea.link()

        assertEquals(key, bea.guest.visit.value.key)
    }

    @Test
    fun aGameDealtOverIsNotKept() = runTest {
        val saved = saved()
        val room = Room(Countdown, host = "Ann", seeds = { 0 }, saved = saved)
        backgroundScope.join(room, "Bea").place()

        repeat(2) { assertTrue(room.deal()) }

        assertEquals(room.place.first().match, saved.unfinished().single().id)
    }

    @Test
    fun aResumedGameSeatsItsGuestsByNameAndAnyoneElseWatches() = runTest {
        val room = Room(Countdown, host = "Ann", seeds = { 0 }, saved = saved())
        listOf("Bea", "Cy").forEach { backgroundScope.join(room, it).place() }
        room.deal()
        room.close()

        val another = Room(Dwindling, host = "Ann", saved = saved())
        val cy = backgroundScope.join(another, "Cy").also { it.place() }
        val dee = backgroundScope.join(another, "Dee").also { it.place() }
        assertTrue(another.resume(checkNotNull(resumed())))

        val place = another.place.first()
        assertEquals(listOf("Ann", "Bea", "Cy"), place.players)
        assertEquals(setOf(Seat(1)), place.away)
        assertEquals(Seat(2), cy.link().seat)
        assertNull(dee.link().seat)

        val bea = backgroundScope.join(another, "Bea", key = "to another table")
        assertEquals(Seat(1), bea.link().seat)
        bea.guestEnd.close()
        another.place.first { it.away == setOf(Seat(1)) }
        assertEquals("once back, only by the key", Parting.UNDER_WAY, backgroundScope.join(another, "Bea").parted())
    }

    @Test
    fun aHostWhoSatOutAGameWatchesItOnceItIsResumedToo() = runTest {
        val room = Room(Countdown, host = "Ann", seeds = { 0 }, saved = saved())
        listOf("Bea", "Cy").forEach { backgroundScope.join(room, it).place() }
        room.pick("Ann", Pick(sitsOut = true))
        room.deal()
        room.close()

        val live = checkNotNull(resumed())
        assertEquals("Ann" to listOf("Bea", "Cy"), live.kept.host to live.kept.guests)

        val another = Room(Dwindling, host = "Ann", saved = saved())
        val cy = backgroundScope.join(another, "Cy").also { it.place() }
        assertTrue(another.resume(live))

        val place = another.place.first()
        assertEquals(listOf("Bea", "Cy") to listOf("Ann"), place.players to place.watchers)
        assertNull(place.links.single().seat)
        assertEquals(Seat(1), cy.link().seat)
    }

    @Test
    fun aSeatInAResumedGameWaitsForItsGuestWhereTheyWatchedButAreGone() = runTest {
        val room = Room(Countdown, host = "Ann", seeds = { 0 }, saved = saved())
        backgroundScope.join(room, "Bea").place()
        room.deal()
        room.close()

        val another = Room(Dwindling, host = "Ann", saved = saved())
        another.deal()
        backgroundScope.join(another, "Bea").run {
            link()
            guestEnd.close()
        }
        another.place.first { it.watchers.isEmpty() }
        assertTrue(another.resume(checkNotNull(saved().run { resume(unfinished().first { it.guests == listOf("Bea") }) })))

        assertEquals(Seat(1), backgroundScope.join(another, "Bea", key = "to another table").link().seat)
    }

    @Test
    fun aTableCutShortKeepsTheLastInviteToIt() = runTest {
        suspend fun inviteAfter(happens: Room.() -> Unit): String? {
            val room = Room(Countdown, host = "Ann", saved = saved())
            backgroundScope.join(room, "Bea").place()
            room.happens()

            return saved().unfinished().first().invite
        }

        assertNull(inviteAfter { deal() })
        assertEquals("from the lobby", "first", inviteAfter { invited("first"); deal() })
        assertEquals("in the middle of the game", "second", inviteAfter { invited("first"); deal(); invited("second") })
    }

    @Test
    fun aResumedGameBringsItsNightToATableThatHasNoneYet() = runTest {
        val room = Room(Countdown, host = "Ann", seeds = { 0 }, saved = saved())
        val bea = backgroundScope.join(room, "Bea")
        bea.place()
        room.playFor(Goal(Prize.WINS))
        room.deal()
        repeat(5) { turn -> (if (turn % 2 == 0) room.hostLink() else bea.link()).run { snapshots.first { it.version == turn }.let { take(2, seen = turn) } } }
        val before = room.place.first { it.standings.isNotEmpty() }
        room.deal()
        room.pause()

        suspend fun Room.scoresOnceResumed(): Pair<List<Standing>, Goal?> {
            assertTrue(resume(checkNotNull(resumed())))
            return place.first().run { standings to goal }
        }

        val reopened = Room(Countdown, host = "Ann", saved = saved())
        assertEquals(before.standings to before.goal, reopened.scoresOnceResumed())
        reopened.pause()

        val another = Room(Countdown, host = "Ann", saved = saved())
        another.playFor(Goal(Prize.PLACES))
        assertEquals("a night of its own", emptyList<Standing>() to Goal(Prize.PLACES), another.scoresOnceResumed())

        another.pause()
        another.clearBoard()
        assertEquals("cleared since it was paused there", emptyList<Standing>() to null, another.scoresOnceResumed())
    }
}
