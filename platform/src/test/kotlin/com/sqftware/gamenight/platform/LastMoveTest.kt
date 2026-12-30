package com.sqftware.gamenight.platform

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Hold
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** From where the host has a last move played again, and what a device then shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class LastMoveTest {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val row = PileId("row")

    /** The [cards] on a table, and how many of what has yet to come of the last move by itself is [left]. */
    @Serializable
    private data class Laid(val cards: Int = 0, val left: Int = 0, val words: Int = 0)

    private val lay = Move.Say("Lay")
    private val done = Move.Say("Done")
    private val toy = Move.Hold(row)
    private val okay = Move.Say("OK")

    /** Either seat may lay a card, which two more follow by themselves, the last one slowly, say something that changes nothing on the table, or move a toy or let things go on, each of which is one card more. */
    private val laying = object : Game<Laid> {
        override val name = "Laying"
        override val serializer = Laid.serializer()
        override val overview = Countdown.overview
        override val players = 2..2
        override val options = Countdown.options
        override val category = Countdown.category
        override val traits = Countdown.traits
        override val hasHands = false
        override val inPlay = Countdown.inPlay
        override val stats = Stats.none<Laid>()

        override fun howToPlay(rules: Rules) = Countdown.howToPlay(rules)
        override fun start(players: Int, rules: Rules, seed: Long) = Laid()
        override fun outcome(state: Laid) = null
        override fun view(state: Laid, seat: Seat) = TableView(listOf(PileView(row, "Row", PileLayout.SPREAD, List(state.cards) { null })))
        override fun onward(state: Laid) = if (state.left > 0) state.copy(cards = state.cards + 1, left = state.left - 1) else null
        override fun pause(state: Laid) = if (state.left == 1) 4.seconds else 1.seconds

        override fun choices(state: Laid, seat: Seat) = listOf(
            lay.then { state.copy(cards = state.cards + 1, left = 2) },
            done.then { state.copy(words = state.words + 1) },
            toy.then { state.copy(cards = state.cards + 1) },
            okay.then(isPassing = true) { state.copy(cards = state.cards + 1) },
        )
    }

    /** A match whose time only a test moves on, and what happens by itself with it. */
    private inner class Hosted(game: Game<Laid> = laying) {
        private val clock = TestTimeSource()
        private val waiting = ArrayDeque<Pair<Duration, () -> Unit>>()
        private val links = HostedMatch(Match.start(game, 2, Rules.DEFAULT, seed = 0), clock, pace = { wait, next -> waiting += wait to next }).links

        val shown get() = runBlocking { links[1].snapshots.first() }

        fun play(seat: Seat, move: Move, after: Int = 3_000) {
            clock += after.milliseconds
            links[seat.index].play(move, shown.version)
        }

        fun goOn(steps: Int = 2) = repeat(steps) {
            val (wait, next) = waiting.removeFirst()
            clock += wait
            next()
        }
    }

    @Test
    fun itIsSeenFromJustBeforeItWithAllThatCameOfIt() {
        val match = Hosted()
        match.play(ann, lay)
        match.goOn()
        assertEquals(3 to 0, match.shown.run { version to replaysFrom })

        match.play(bea, lay)
        assertEquals(4 to 3, match.shown.run { version to replaysFrom })
    }

    @Test
    fun aMoveThatChangesNothingSeenLeavesTheOneBeforeIt() {
        val match = Hosted()
        match.play(ann, lay)
        match.goOn()
        match.play(ann, done)

        assertEquals(4 to 0, match.shown.run { version to replaysFrom })
    }

    @Test
    fun whoeverLetsThingsGoOnHasNoMoveOfTheirOwn() {
        val match = Hosted()
        match.play(ann, done)
        match.play(ann, lay)
        match.goOn()
        match.play(bea, okay)
        assertEquals(5 to 1, match.shown.run { version to replaysFrom })

        match.play(ann, done)
        match.play(bea, okay)
        assertEquals("what was let go on is seen only now", 7 to 5, match.shown.run { version to replaysFrom })
    }

    @Test
    fun aTryThatIsRefusedLeavesTheMoveBeforeIt() {
        val cheat = Move.Say("Cheat")
        val match = Hosted(object : Game<Laid> by laying {
            override fun tries(state: Laid, seat: Seat) = listOf(Try(cheat, always = true))
        })
        match.play(ann, lay)
        match.goOn()
        match.play(ann, cheat)
        match.play(ann, okay)

        assertEquals(5 to 0, match.shown.run { version to replaysFrom })
    }

    @Test
    fun itGoesAsItWentButForHowLongItsPlayersTook() {
        val match = Hosted()
        match.play(ann, lay)
        match.goOn()
        assertEquals("a second before the move, and what came of it as long as the game shows it", 1.seconds + 1.seconds + 4.seconds, match.shown.replaysAt)

        match.play(bea, toy, after = 100)
        assertEquals("a quick move", 6.1.seconds, match.shown.replaysAt)
    }

    @Test
    fun timeThatRunsOutIsPartOfTheMoveBeforeIt() {
        val match = Hosted(object : Game<Laid> by laying {
            override fun timer(state: Laid) = 20.seconds.takeIf { state.cards == 1 }
            override fun timeUp(state: Laid) = state.copy(cards = 2)
        })
        match.play(ann, toy)
        match.goOn(steps = 1)

        assertEquals(Triple(2, 0, 2.seconds), match.shown.run { Triple(version, replaysFrom, replaysAt) })
    }

    @Test
    fun aToyThatIsHandledForAWhileIsOneMoveButForWhatWasLongAgo() {
        val match = Hosted()
        match.play(ann, done)
        repeat(20) { match.play(ann, toy, after = 100) }
        assertEquals("all of it", 1, match.shown.replaysFrom)

        repeat(100) { match.play(ann, toy, after = 100) }
        assertEquals("its last five seconds", 121 - 50, match.shown.replaysFrom)

        match.play(ann, toy, after = 2_000)
        assertEquals("another, as it lay still", 121, match.shown.replaysFrom)
        match.play(bea, toy, after = 100)
        assertEquals("another, by someone else", 122, match.shown.replaysFrom)
    }

    @Test
    fun aGameThatIsNotReplayedNeverSaysFromWhere() {
        val match = Hosted(object : Game<Laid> by laying {
            override val isReplayed get() = false
        })
        match.play(ann, lay)

        assertNull(match.shown.replaysFrom)
    }

    private fun showing(version: Int, cards: String, from: Int, at: Int = version * 1_000, offeredSince: Int = 0, hold: Hold? = null, secret: String = "", outcome: Outcome? = null) = Snapshot(
        version, TableView(listOf(PileView(row, "Row", PileLayout.SPREAD, cards(cards), secret = cards(secret)))), listOf(done), offeredSince, setOf(bea), outcome, hold = hold, replaysFrom = from, replaysAt = at.milliseconds,
    )

    /** The table of a [seat] on a device, which a test has the host show something else, and what it [saw] when. */
    private inner class Table(private val scope: TestScope, val lastMove: LastMove = LastMove(scope.testTimeSource), private val seat: Seat = bea) {
        private val host = MutableStateFlow(showing(1, "2C", from = 0))
        val saw = mutableListOf<Pair<Long, Snapshot>>()
        val now get() = saw.last().second

        init {
            scope.backgroundScope.launch { lastMove.over(seat, host).collect { saw += scope.currentTime to it } }
            scope.runCurrent()
        }

        fun show(snapshot: Snapshot, after: Long = 100) {
            scope.advanceTimeBy(after)
            host.value = snapshot
            scope.runCurrent()
        }

        /** Shows a card laid by someone, with two more that followed by themselves, the last one slowly. */
        fun layThree() {
            show(showing(2, "2C 3C", from = 1, at = 2_000))
            show(showing(3, "2C 3C 4C", from = 1, at = 2_400))
            show(showing(4, "2C 3C 4C 5C", from = 1, at = 4_900))
        }

        /** Plays it again, and answers how many cards lay there as it went on, and for how long. */
        fun replay(): List<Pair<Int, Long>> {
            val (from, began) = saw.size to scope.currentTime
            scope.backgroundScope.launch { lastMove.play(seat) }
            scope.advanceTimeBy(60_000)

            val seen = saw.drop(from).distinctBy { it.first to it.second.cards }
            return seen.map { it.second.cards }.zip(seen.zipWithNext { (at), (next) -> next - at }).also { assertEquals(began, seen.first().first) }
        }
    }

    private val Snapshot.cards get() = view.piles.single().pieces.size

    @Test
    fun itIsPlayedAtThePaceTheHostSays() = runTest {
        val table = Table(this)
        table.layThree()
        assertEquals(true, table.now.hasLastMove)

        assertEquals(listOf(1 to 1_000L, 2 to 400L, 3 to 2_500L), table.replay())
        assertEquals("what the host shows, with what can be done", showing(4, "2C 3C 4C 5C", from = 1).copy(replaysFrom = null, replaysAt = Duration.ZERO, hasLastMove = true, replays = 1), table.now)
        assertEquals("as often as its player likes", 3, table.replay().size)
    }

    @Test
    fun nothingCanBeDoneMeanwhileAndASecretStaysOne() = runTest {
        val table = Table(this)
        table.show(showing(2, "2C 3C", from = 1, secret = "9S 9H"))
        table.show(showing(3, "2C 3C 4C", from = 1, secret = "9S 9H 9D"))
        table.replay()

        val replayed = table.saw.map { it.second }.filter { it.isReplay }
        assertTrue(replayed.isNotEmpty() && replayed.all { it.moves.isEmpty() && !it.view.hasSecrets && it.toAct == setOf(bea) })
    }

    @Test
    fun itEndsAsSoonAsItsPlayerSaysOrMustPlay() = runTest {
        val table = Table(this)

        fun assertEndsBy(why: String, end: () -> Unit) {
            table.lastMove.run { backgroundScope.launch { play(bea) } }
            advanceTimeBy(800)
            assertTrue(why, table.now.isReplay)
            end()
            runCurrent()
            assertFalse(why, table.now.isReplay)
            advanceTimeBy(5_000)
            assertFalse("$why, for good", table.now.isReplay)
        }

        table.layThree()
        assertEndsBy("stopped") { table.lastMove.stop() }
        assertEndsBy("held") { table.show(showing(4, "2C 3C 4C 5C", from = 1, hold = Hold(setOf(ann)))) }
        table.show(showing(4, "2C 3C 4C 5C", from = 1))
        assertEndsBy("offered") { table.show(showing(5, "2C 3C 4C 5C 6C", from = 4, offeredSince = 5)) }
        assertEndsBy("over") { table.show(showing(6, "2C 3C 4C 5C 6C 7C", from = 5, offeredSince = 5, outcome = wonBy(setOf(ann)))) }
    }

    /** Which has the table and the sounds go back at once, rather than as if all since then happened now. */
    @Test
    fun onlyAsItsPlayerStopsItIsItCutShort() = runTest {
        val table = Table(this)
        table.layThree()
        table.replay()
        assertEquals(1, table.now.replays)

        backgroundScope.launch { table.lastMove.play(bea) }
        advanceTimeBy(800)
        table.lastMove.stop()
        runCurrent()
        assertEquals(3, table.now.replays)
    }

    @Test
    fun everySeatOnTheDeviceSeesItTogether() = runTest {
        val bea = Table(this)
        val ann = Table(this, bea.lastMove, ann)
        for (table in listOf(bea, ann)) table.show(showing(2, "2C 3C", from = 1))
        // Of which only Ann sees anything
        bea.show(showing(3, "2C 3C", from = 1))
        ann.show(showing(3, "2C 3C 4C", from = 2))

        backgroundScope.launch { bea.lastMove.play(this@LastMoveTest.bea) }
        advanceTimeBy(500)
        assertEquals(listOf(1 to true, 1 to true), listOf(bea, ann).map { it.now.run { cards to isReplay } })
        advanceTimeBy(5.seconds)
        assertEquals(listOf(2 to false, 3 to false), listOf(bea, ann).map { it.now.run { cards to isReplay } })
        assertEquals(listOf(2 to 1_000L), ann.replay())
    }

    @Test
    fun whatOthersDoMeanwhileFollowsIt() = runTest {
        val table = Table(this)
        table.layThree()
        backgroundScope.launch { table.lastMove.play(bea) }
        table.show(showing(5, "2C 3C 4C 5C 6C", from = 4, at = 5_900))
        assertEquals(1, table.now.cards)

        advanceTimeBy(1_000 + 400 + 2_500 - 100 + 1)
        assertEquals(4 to true, table.now.run { cards to isReplay })
        advanceTimeBy(5.seconds)
        assertEquals(5 to false, table.now.run { cards to isReplay })
    }

    @Test
    fun thereIsNoneUntilSomethingIsSeenToChangeHere() = runTest {
        val table = Table(this)
        assertEquals(false, table.now.hasLastMove)

        table.show(showing(2, "2C", from = 0))
        assertEquals("what nobody sees", false, table.now.hasLastMove)
        table.show(showing(3, "2C 3C", from = 2))
        assertEquals(true, table.now.hasLastMove)
    }
}
