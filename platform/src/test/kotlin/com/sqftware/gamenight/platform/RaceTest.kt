package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.then
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Test

/** Who is first in a race between a host and guests whose lines take their time. */
@OptIn(ExperimentalCoroutinesApi::class)
class RaceTest {
    /** Each seat buzzes once each time the light goes on, and all are shown the order they did it in. Anyone may wave, for no reason. */
    internal object Buzz : Game<Buzz.State> {
        @Serializable
        data class State(val lit: Int = 0, val order: List<Seat> = emptyList(), val times: List<Duration> = emptyList())

        val light = Move.Say("Light")
        val wave = Move.Say("Wave")
        val buzz = Move.Say("Buzz")

        override val name = "Buzz"
        override val overview = "Buzz before anyone else does."
        override val serializer = State.serializer()
        override val traits = Countdown.traits
        override val players = 2..3
        override val options = emptyList<RuleOption<*>>()
        override val category = GameCategory.CARDS
        override val hasHands = false

        override fun howToPlay(rules: Rules) = paragraphs("Buzz first.")

        override fun start(players: Int, rules: Rules, seed: Long) = State()

        override fun choices(state: State, seat: Seat) = listOfNotNull(
            light.then { State(state.lit + 1) },
            wave.then { state },
            buzz.then(prompt = state.lit) { state.copy(order = state.order + seat) }.takeIf { seat !in state.order },
        )

        override fun view(state: State, seat: Seat) = showing(state.order.map { it.index })

        override fun outcome(state: State): Outcome? = null

        override val inPlay = MidGame(1)

        override val stats = Stats.none<State>()

        fun showing(numbers: List<Int>) = TableView(emptyList(), facts = numbers.map { Fact("$it") })
    }

    private val Snapshot.shown: List<Int> get() = view.facts.map { it.label.toInt() }

    /** As [Buzz], except that all are shown how many milliseconds each buzz took. */
    internal object Timed : Game<Buzz.State> by Buzz {
        override fun clocked(state: Buzz.State, seat: Seat, took: Duration) = state.copy(times = state.times + took)

        override fun view(state: Buzz.State, seat: Seat) = Buzz.showing(state.times.map { it.inWholeMilliseconds.toInt() })
    }

    /** As [Timed], but nobody is first: it only counts how long each took. */
    private object Alone : Game<Buzz.State> by Timed {
        override fun isContested(state: Buzz.State) = false
    }

    /** Numbers that lie about, each for whoever takes it first. All are shown those taken, in order. */
    private object Numbers : Game<List<Int>> {
        fun take(number: Int) = Move.Say("$number")

        override val name = "Numbers"
        override val overview = "Say numbers all at once."
        override val serializer = ListSerializer(Int.serializer())
        override val traits = Countdown.traits
        override val players = 2..2
        override val options = emptyList<RuleOption<*>>()
        override val category = GameCategory.CARDS
        override val hasHands = false
        override val movesStandAlone = true

        override fun howToPlay(rules: Rules) = paragraphs("Take them all.")

        override fun start(players: Int, rules: Rules, seed: Long) = emptyList<Int>()

        override fun choices(state: List<Int>, seat: Seat) = ((1..4) - state.toSet()).map { number -> take(number).then(prompt = number) { state + number } }

        override fun view(state: List<Int>, seat: Seat) = Buzz.showing(state)

        override fun outcome(state: List<Int>): Outcome? = null

        override val inPlay = MidGame(1)

        override val stats = Stats.none<List<Int>>()
    }

    /** A button that each seat presses as often as it likes, and all are shown how often each has. */
    private object Presses : Game<List<Int>> by Numbers {
        val press = Move.Say("Press")

        override fun start(players: Int, rules: Rules, seed: Long) = List(players) { 0 }

        override fun choices(state: List<Int>, seat: Seat) = listOf(press.then(prompt = press) { state.mapIndexed { at, presses -> if (at == seat.index) presses + 1 else presses } })
    }

    /** The host's end of a line that is slow both ways. */
    private class Slow(private val line: Connection, private val lag: (message: String) -> Duration) : Connection by line {
        override val incoming: Flow<String> = line.incoming.onEach { delay(lag(it)) }

        override suspend fun send(message: String) {
            delay(lag(message))
            line.send(message)
        }
    }

    /** The host's end of a line to a device that never says it has heard. */
    private class NeverAnswers(line: Connection) : Connection by line {
        override val incoming: Flow<String> = line.incoming.filterNot { "heard" in it }
    }

    private val TestScope.paced get() = Pace { pause, next -> backgroundScope.launch { delay(pause); next() } }

    private fun TestScope.room(pace: Pace = Pace.UNHURRIED) = Room(Buzz, host = "Ann", clock = testTimeSource, pace = pace)

    private suspend fun TestScope.seated(room: Room, name: String, through: (Connection) -> Connection) =
        backgroundScope.join(room, name, through = through, clock = testTimeSource).also { it.place() }

    /** Buzzes [after] being shown the game, at [version] of it or later. */
    private suspend fun SeatLink.buzz(after: Duration, version: Int = 0) {
        snapshots.first { it.version >= version }
        delay(after)
        play(Buzz.buzz, snapshots.first().version)
    }

    /** Ann hosts, and buzzes 300 ms after being shown the game. Bea, on a line with such a [lag], is a little quicker, and then in another game a little slower. */
    private fun assertTheQuickerIsFirst(lag: (message: String) -> Duration) {
        for ((bea, first) in listOf(280 to 1, 320 to 0)) {
            runTest {
                val room = room()
                val guest = seated(room, "Bea") { Slow(it, lag) }
                room.deal()
                launch { room.hostLink().buzz(300.milliseconds) }
                launch { guest.link().buzz(bea.milliseconds) }

                assertEquals(first, room.hostLink().snapshots.first { it.shown.size == 2 }.shown.first())
            }
        }
    }

    @Test
    fun theQuickerOfAHostAndAGuestIsFirstHoweverLongTheLineTakes() {
        for (lag in listOf(0, 5, 50, 70)) {
            assertTheQuickerIsFirst { lag.milliseconds }
        }
    }

    @Test
    fun aMoveThatIsNoRaceIsTimedByItsPlayersOwnScreenTooHoweverLongTheLineTakes() = runTest {
        val room = Room(Alone, host = "Ann", clock = testTimeSource)
        val guest = seated(room, "Bea") { line -> Slow(line) { 100.milliseconds } }
        room.deal()

        guest.link().buzz(300.milliseconds)

        assertEquals(listOf(300), room.hostLink().snapshots.first { it.shown.isNotEmpty() }.shown)
    }

    @Test
    fun whereMovesStandAloneASeatMakesOneAfterAnotherBeforeItIsShownWhatCameOfTheFirst() = runTest {
        val room = Room(Numbers, host = "Ann", clock = testTimeSource)
        val bea = seated(room, "Bea") { line -> Slow(line) { 100.milliseconds } }
        room.deal()

        val link = bea.link()
        val seen = link.snapshots.first().version
        for (number in listOf(3, 3, 1)) {
            link.play(Numbers.take(number), seen)
            delay(20.milliseconds)
        }
        delay(1_000.milliseconds)

        assertEquals(listOf(3, 1), room.hostLink().snapshots.first().shown)
    }

    @Test
    fun aMoveThatStandsAloneAndIsStillOfferedIsPlayedAsOftenAsItIsMadeWhileTheFirstIsHeld() = runTest {
        val room = Room(Presses, host = "Ann", clock = testTimeSource)
        seated(room, "Bea") { line -> Slow(line) { 100.milliseconds } }
        room.deal()

        val ann = room.hostLink()
        val seen = ann.snapshots.first().version
        repeat(3) {
            ann.play(Presses.press, seen)
            delay(20.milliseconds)
        }
        delay(1_000.milliseconds)

        assertEquals(listOf(3, 0), ann.snapshots.first().shown)
    }

    @Test
    fun aGuestShownTheGameLateHasAsLongToAnswerItAsTheHostHad() {
        // The call reaches it at once, when by its own clock there is time left to be quicker
        assertTheQuickerIsFirst { message -> if ("showing" in message) 150.milliseconds else 1.milliseconds }
    }

    @Test
    fun theClockRunsFromWhatAMoveAnswersAndNotFromWhatAnotherSeatDidSince() {
        // Bea sees Cy wave late, which makes her no quicker to have seen the light
        val late = { message: String -> if (""""version":2""" in message) 150.milliseconds else 5.milliseconds }

        for ((bea, first) in listOf(280 to 1, 320 to 0)) {
            runTest {
                val room = room()
                val beas = seated(room, "Bea") { Slow(it, late) }
                val cys = seated(room, "Cy") { Slow(it) { 60.milliseconds } }
                room.deal()
                val links = listOf(room.hostLink(), beas.link(), cys.link())

                launch { links[0].buzz(300.milliseconds, version = 1) }
                launch { links[1].buzz(bea.milliseconds, version = 1) }
                launch {
                    links[2].snapshots.first { it.version == 1 }
                    links[2].play(Buzz.wave, seen = 1)
                }
                links[0].play(Buzz.light, seen = 0)

                assertEquals(first, links[0].snapshots.first { it.shown.size == 2 }.shown.first())
            }
        }
    }

    @Test
    fun aGuestThatComesBackIsNotTakenToHaveBeenQuickAtWhatCameUpWhileItWasAway() = runTest {
        val room = room(pace = { _, next -> next() })
        val bea = seated(room, "Bea") { it }
        room.deal()
        bea.link()
        val ann = room.hostLink()
        bea.guestEnd.close()
        bea.parted()
        // Which only the host can have happen, by going on without them
        room.goOnWithout(ann.snapshots.mapNotNull { it.hold }.first().awaiting)
        ann.play(Buzz.light, seen = 0)
        delay(1_000.milliseconds)

        val back = backgroundScope.join(room, "Bea", bea.guest.visit.value.key, clock = testTimeSource).link()
        delay(200.milliseconds)
        ann.play(Buzz.buzz, seen = 1)
        back.buzz(after = 20.milliseconds)

        assertEquals(listOf(0, 1), ann.snapshots.first { it.shown.size == 2 }.shown)
    }

    @Test
    fun aRaceThatHeldForASeatIsTimedFromWhenItWentOn() = runTest {
        val room = room(paced)
        val bea = seated(room, "Bea") { Slow(it) { 100.milliseconds } }
        val cy = seated(room, "Cy") { it }
        room.deal()
        val beas = bea.link()
        cy.link()
        val ann = room.hostLink()
        delay(1_000.milliseconds)

        cy.guestEnd.close()
        cy.parted()
        delay(5_000.milliseconds)
        backgroundScope.join(room, "Cy", cy.guest.visit.value.key, clock = testTimeSource).link()
        launch { ann.buzzOnceItGoesOn(320.milliseconds) }
        launch { beas.buzzOnceItGoesOn(300.milliseconds) }

        assertEquals(1, ann.snapshots.first { it.shown.isNotEmpty() }.shown.first())
    }

    /** Bea's line drops 300 ms after the light goes on, and she comes back on one that takes 100 ms each way. */
    private suspend fun TestScope.backOnASlowLine(room: Room): SeatLink {
        val bea = seated(room, "Bea") { it }
        room.deal()
        room.hostLink().play(Buzz.light, seen = 0)
        bea.link()
        delay(300.milliseconds)

        bea.guestEnd.close()
        bea.parted()
        delay(5_000.milliseconds)

        return backgroundScope.join(room, "Bea", bea.guest.visit.value.key, through = { Slow(it) { 100.milliseconds } }, clock = testTimeSource).link()
    }

    @Test
    fun aGuestThatComesBackIsAsQuickInARaceAsItWasOnItsOwnScreen() {
        for ((bea, first) in listOf(300 to 1, 340 to 0)) {
            runTest {
                val room = room(paced)
                val back = backOnASlowLine(room)
                launch { room.hostLink().buzzOnceItGoesOn(320.milliseconds) }
                launch { back.buzzOnceItGoesOn(bea.milliseconds) }

                assertEquals("buzzing after $bea ms", first, room.hostLink().snapshots.first { it.shown.isNotEmpty() }.shown.first())
            }
        }
    }

    /** Buzzes [after] the game goes on from a hold. */
    private suspend fun SeatLink.buzzOnceItGoesOn(after: Duration) {
        snapshots.first { it.hold?.goesOn != null }
        snapshots.first { it.hold == null }
        delay(after)
        play(Buzz.buzz, snapshots.first().version)
    }

    @Test
    fun aGuestThatDoesNotAnswerHoldsTheRaceUpOnlySoLong() = runTest {
        val room = room()
        seated(room, "Bea", ::NeverAnswers).also { room.deal() }.link()
        val ann = room.hostLink()
        ann.play(Buzz.buzz, seen = 0)

        advanceTimeBy(LONGEST_WAIT)
        assertEquals(emptyList<Int>(), ann.snapshots.first().shown)

        runCurrent()
        assertEquals(listOf(0), ann.snapshots.first().shown)
    }

    @Test
    fun aGuestWhoseLineDropsIsWaitedForNoLonger() = runTest {
        val room = room()
        val bea = seated(room, "Bea", ::NeverAnswers)
        room.deal()
        bea.link()
        val ann = room.hostLink()
        ann.play(Buzz.buzz, seen = 0)
        runCurrent()

        bea.guestEnd.close()
        runCurrent()

        assertEquals(listOf(0), ann.snapshots.first().shown)
    }

    // What follows is a host's match alone, with the other seats heard out when a test says so
    private val clock = TestTimeSource()
    private val hearings = mutableListOf<Pair<Map<Seat, Moment>, CompletableJob>>()
    private var away = emptySet<Seat>()
    private val match = hosted(Buzz)
    private val ann = match.links[0]
    private val bea = match.links[1]
    private val cy = match.links[2]

    private fun hosted(game: Game<Buzz.State>, pace: Pace = Pace.UNHURRIED) =
        HostedMatch(Match.start(game, players = 3, Rules.DEFAULT, seed = 0), clock, hearOut = { upTo, _ -> Job().also { hearings += upTo to it }.join() }, pace, away = { away })

    private fun order() = runBlocking { ann.snapshots.first().shown }

    private fun hears(seat: Seat, after: Long) = match.play(seat, Buzz.buzz, seen = 0, after)

    private fun heardOut(hearing: Int) = hearings[hearing].second.complete()

    @Test
    fun aRaceIsNeverToldWhenItWasMadeSoThatNobodyIsSlowerToItThanTheirLine() {
        // The light goes on by itself
        val lit = object : Game<Buzz.State> by Buzz {
            override fun onward(state: Buzz.State) = Buzz.State(lit = 1).takeIf { state.lit == 0 }
        }
        val uncontested = object : Game<Buzz.State> by lit {
            override fun isContested(state: Buzz.State) = false
        }

        fun isTimed(game: Game<Buzz.State>): Boolean {
            val due = ArrayDeque<() -> Unit>()
            val hosted = HostedMatch(Match.start(game, players = 2, Rules.DEFAULT, seed = 0), clock, pace = { _, next -> due += next })
            due.removeFirst()()
            return hosted.madeAt(runBlocking { hosted.links[1].snapshots.first() }) != null
        }

        assertEquals("in a race", false, isTimed(lit))
        assertEquals("in none", true, isTimed(uncontested))
    }

    @Test
    fun onlyASeatThatCouldHaveMovedAndHasNotBeenHeardFromIsHeardOut() {
        ann.play(Buzz.buzz, seen = 0)
        bea.play(Buzz.buzz, seen = 0)

        assertEquals(listOf(setOf(bea.seat!!, cy.seat!!), setOf(cy.seat!!)), hearings.map { it.first.keys })
    }

    @Test
    fun movesArePlayedInTheOrderTheyWereMadeAndNotHeardOf() {
        clock += 300.milliseconds
        ann.play(Buzz.buzz, seen = 0)
        clock += 100.milliseconds
        hears(bea.seat!!, after = 290)
        hears(cy.seat!!, after = 310)

        heardOut(0)
        assertEquals("Cy may yet be beaten", listOf(1, 0), order())

        heardOut(1)
        heardOut(2)
        assertEquals(listOf(1, 0, 2), order())
    }

    @Test
    fun theGameIsToldHowLongEachMoveOfARaceTookByItsSeatsOwnClock() {
        val timed = hosted(Timed)
        clock += 100.milliseconds
        timed.play(cy.seat!!, Buzz.buzz, seen = 0, after = -50)
        timed.links[0].play(Buzz.wave, seen = 0)
        clock += 200.milliseconds
        timed.play(bea.seat!!, Buzz.buzz, seen = 0, after = 250)
        hearings.forEach { it.second.complete() }

        assertEquals(listOf(0, 250), runBlocking { timed.links[0].snapshots.first().shown })
    }

    @Test
    fun aMoveCannotBeSaidToHaveBeenMadeLongAgoOrInTimeToCome() {
        clock += 1_000.milliseconds
        ann.play(Buzz.buzz, seen = 0)
        clock += LONGEST_WAIT + 1.milliseconds
        hears(bea.seat!!, after = Long.MIN_VALUE)
        hears(cy.seat!!, after = Long.MAX_VALUE)

        heardOut(2)
        assertEquals(listOf(0, 1, 2), order())
    }

    @Test
    fun whileBeingFirstWinsNothingNobodyIsWaitedFor() {
        val uncontested = object : Game<Buzz.State> by Buzz {
            override fun isContested(state: Buzz.State) = false
        }
        val link = hosted(uncontested).links[0]
        link.play(Buzz.wave, seen = 0)

        assertEquals(1, runBlocking { link.snapshots.first().version })
        assertEquals(0, hearings.size)
    }

    @Test
    fun aSecondTapBeforeTheFirstIsPlayedIsNothing() {
        ann.play(Buzz.buzz, seen = 0)
        ann.play(Buzz.buzz, seen = 0)

        assertEquals(1, hearings.size)
    }

    @Test
    fun aHeldMoveThatHasGoneStaleNeitherCountsNorKeepsItsSeatFromMoving() {
        bea.play(Buzz.light, seen = 0)
        clock += 10.milliseconds
        ann.play(Buzz.buzz, seen = 0)
        heardOut(0)

        ann.play(Buzz.buzz, seen = 1)
        heardOut(1)
        assertEquals("at the light before", emptyList<Int>(), order())

        heardOut(2)
        assertEquals(listOf(0), order())
    }

    private val due = ArrayDeque<() -> Unit>()

    /** One that gives a second to buzz in. */
    private fun brief(): HostedMatch {
        val brief = object : Game<Buzz.State> by Buzz {
            override fun timer(state: Buzz.State) = 1_000.milliseconds.takeIf { state.order.isEmpty() }
            override fun timeUp(state: Buzz.State) = Buzz.State(order = listOf(cy.seat!!))
        }

        return hosted(brief) { _, next -> due += next }
    }

    @Test
    fun asTimeRunsOutTheRaceStillGoesToWhoeverMovedFirst() {
        val brief = brief()
        clock += 990.milliseconds
        brief.links[0].play(Buzz.buzz, seen = 0)

        clock += 10.milliseconds
        due.removeFirst()()
        clock += 100.milliseconds
        brief.play(bea.seat!!, Buzz.buzz, seen = 0, after = 980)
        hearings.forEach { it.second.complete() }
        due.removeFirst()()

        assertEquals(listOf(1, 0), runBlocking { brief.links[0].snapshots.first().shown })
    }

    /** How long a race waits as a timer that leaves the race as it was runs out, and then until the next, where that is [isDeadline]. */
    private fun waitsWhere(isDeadline: Boolean): List<Duration> {
        val ticking = object : Game<Buzz.State> by Buzz {
            override fun timer(state: Buzz.State) = 100.milliseconds
            override fun timeUp(state: Buzz.State) = state.copy(times = state.times + 100.milliseconds)
            override fun isDeadline(state: Buzz.State) = isDeadline
        }
        val pauses = mutableListOf<Duration>()
        hosted(ticking) { pause, next -> pauses += pause; due += next }
        due.removeFirst()()
        due.clear()

        return pauses
    }

    @Test
    fun aMoveStillOnItsWayIsWaitedForAtADeadlineEvenOneThatChangesNothingItAnswers() =
        assertEquals(listOf(100.milliseconds, LONGEST_WAIT * 2), waitsWhere(isDeadline = true))

    @Test
    fun timeThatOnlyGoesByGoesOnWithoutWaitingForMovesOnTheirWay() =
        assertEquals(listOf(100.milliseconds, 100.milliseconds), waitsWhere(isDeadline = false))

    /** As [Buzz], but not a race, nor prompted, with a second to buzz, after which time is up for all, shown as a 9. */
    private object Brief : Game<Buzz.State> by Buzz {
        override fun choices(state: Buzz.State, seat: Seat) =
            listOfNotNull(Buzz.light.then { Buzz.State(state.lit + 1) }, Buzz.buzz.then { state.copy(order = state.order + seat) }.takeIf { seat !in state.order })

        override fun isContested(state: Buzz.State) = false
        override fun timer(state: Buzz.State) = 1.seconds.takeIf { state.order.isEmpty() }
        override fun timeUp(state: Buzz.State) = state.copy(order = listOf(Seat(9)))
    }

    private fun TestScope.brief(saved: SavedGames = SavedGames()) = Room(Brief, host = "Ann", clock = testTimeSource, pace = paced, saved = saved)

    @Test
    fun aGuestHasAllOfItsTimeByItsOwnClockThoughItWasShownItLate() {
        // The end of her second comes as much after the host's as her line takes, and her buzz takes as long to get there
        for (lag in listOf(0, 100, 200, 500, 1_000)) {
            for ((bea, shown) in listOf(990 to listOf(1), 1_010 to listOf(9))) {
                runTest {
                    val room = brief()
                    val guest = seated(room, "Bea") { FarLine(it, backgroundScope, lag.milliseconds) }
                    room.deal()
                    launch { guest.link().buzz(bea.milliseconds) }

                    assertEquals("buzzing after $bea ms, $lag ms away", shown, room.hostLink().snapshots.first { it.shown.isNotEmpty() }.shown)
                }
            }
        }
    }

    @Test
    fun aGuestHasAllOfItsTimeOnceAGameIsResumedOnTheLineItHas() {
        for ((bea, shown) in listOf(950 to listOf(1), 1_050 to listOf(9))) {
            runTest {
                val saved = SavedGames(TestJournals(), listOf(Brief))
                val room = brief(saved)
                val guest = seated(room, "Bea") { Slow(it) { 100.milliseconds } }
                room.deal()
                room.hostLink().play(Buzz.light, seen = 0)
                guest.link()
                room.pause()
                guest.guest.visit.first { it.place?.match == null }

                room.resume(checkNotNull(saved.run { resume(unfinished().single()) }))
                launch { guest.link().buzz(bea.milliseconds) }

                assertEquals("buzzing after $bea ms", shown, room.hostLink().snapshots.first { it.shown.isNotEmpty() }.shown)
            }
        }
    }

    @Test
    fun aGuestThatComesBackHasAllThatIsLeftOfItsTimeByItsOwnClock() {
        for ((bea, shown) in listOf(650 to listOf(1), 750 to listOf(9))) {
            runTest {
                val room = brief()
                val back = backOnASlowLine(room)
                launch { back.buzzOnceItGoesOn(bea.milliseconds) }

                assertEquals("buzzing after $bea ms", shown, room.hostLink().snapshots.first { it.shown.isNotEmpty() }.shown)
            }
        }
    }

    @Test
    fun whatTheHostDoesOnceItsOwnTimeIsUpWhileAGuestIsHeardOutComesAfterIt() = runTest {
        val room = brief()
        seated(room, "Bea") { Slow(it) { 100.milliseconds } }.also { room.deal() }.link()
        val ann = room.hostLink()

        ann.buzz(1_050.milliseconds)

        assertEquals(listOf(9, 0), ann.snapshots.first { it.shown.size == 2 }.shown)
    }

    @Test
    fun timeThatIsUpGoesOnThoughASeatIsNeverHeardFrom() {
        val timed = hosted(Brief) { _, next -> due += next }

        repeat(2) { due.removeFirst()() }

        assertEquals(listOf(9), runBlocking { timed.links[0].snapshots.first() }.shown)
    }

    @Test
    fun aSeatIsHeardOutFromWhatItWasLastShownWhereTheTimeStartedWithWhatItDoesNotSee() {
        val unseen = object : Game<Buzz.State> by Brief {
            override fun choices(state: Buzz.State, seat: Seat) = Brief.choices(state, seat) + Buzz.wave.then { state.copy(times = state.times + Duration.ZERO) }
            override fun timer(state: Buzz.State) = 1.seconds
            override fun timerFrom(state: Buzz.State) = state.times
        }
        val timed = hosted(unseen) { _, next -> due += next }
        runBlocking { timed.links[1].snapshots.first() }

        clock += 200.milliseconds
        timed.links[0].play(Buzz.wave, seen = 0)
        clock += 1.seconds
        repeat(2) { due.removeFirst()() }

        assertEquals(Moment(since = 0, after = 1_200), hearings.single().first[bea.seat!!])
    }

    /** As [Brief], but every move has the second start again. */
    private object Restarting : Game<Buzz.State> by Brief {
        override fun timer(state: Buzz.State) = 1.seconds
        override fun timerFrom(state: Buzz.State) = state
    }

    @Test
    fun aSeatWhoseMoveStartedTheTimeIsHeardOutOnlyWhereItHasToBeShownSomethingNewToMoveAgain() {
        val everyone = setOf(ann.seat!!, bea.seat!!, cy.seat!!)

        // The light leaves Bea her moves as they were, and her buzz does not
        for ((move, heard) in listOf(Buzz.light to everyone - bea.seat!!, Buzz.buzz to everyone)) {
            hearings.clear()
            due.clear()
            val timed = hosted(Restarting) { _, next -> due += next }
            timed.play(bea.seat!!, move, seen = 0, after = 10)
            repeat(2) { due.removeFirst()() }

            assertEquals(heard, hearings.flatMap { it.first.keys }.toSet())
        }
    }

    @Test
    fun aSeatWhoseMoveStartedTheTimeIsHeardOutOnceItHasToBeShownTheGameGoOn() {
        val cameBack = { timed: HostedMatch -> timed.comesBack(bea.seat!!) }
        val held = { timed: HostedMatch ->
            for (gone in listOf(setOf(cy.seat!!), emptySet())) {
                away = gone
                timed.awayChanged()
            }
        }

        for (broken in listOf(cameBack, held)) {
            hearings.clear()
            due.clear()
            val timed = hosted(Restarting) { _, next -> due += next }
            timed.play(bea.seat!!, Buzz.light, seen = 0, after = 10)
            broken(timed)
            while (hearings.isEmpty()) due.removeFirst()()

            assertEquals(setOf(ann.seat!!, bea.seat!!, cy.seat!!), hearings.single().first.keys)
        }
    }

    @Test
    fun aPauseCanBeStoppedForAsLongByEachSeatsOwnClock() {
        // Cy's buzz comes by itself, unless someone else does first
        val stoppable = object : Game<Buzz.State> by Buzz {
            override fun isContested(state: Buzz.State) = false

            override fun onward(state: Buzz.State) = state.copy(order = listOf(cy.seat!!)).takeIf { state.order.isEmpty() }

            override fun canBeStopped(state: Buzz.State) = true
        }

        fun first(after: Long): Int {
            hearings.clear()
            due.clear()
            val paused = hosted(stoppable) { _, next -> due += next }
            clock += 1_000.milliseconds
            due.removeFirst()()
            clock += 200.milliseconds
            paused.links[0].play(Buzz.buzz, seen = 0)
            paused.play(bea.seat!!, Buzz.buzz, seen = 0, after)
            hearings.single().second.complete()

            return runBlocking { paused.links[0].snapshots.first().shown.first() }
        }

        assertEquals("in time, and before the host, who was not", 1, first(after = 900))
        assertEquals("too late", 2, first(after = 1_100))
    }

    @Test
    fun theTimeOfARaceThatNobodyEntersRunsOut() {
        val brief = brief()
        repeat(2) { due.removeFirst()() }

        assertEquals(listOf(2), runBlocking { brief.links[0].snapshots.first().shown })
    }

    @Test
    fun whatIsWrittenInARaceIsPlayedOnceAndItsSeatMayGoOn() {
        val guess = Move.Write("Guess", least = 1, most = 3)
        val writing = object : Game<Buzz.State> by Buzz {
            override fun choices(state: Buzz.State, seat: Seat) = Buzz.choices(state, seat) + guess.then { state.copy(order = state.order + cy.seat!!) }
        }
        val written = hosted(writing)
        repeat(2) { turn ->
            written.links[0].play(guess.copy(text = "CAT"), seen = 0)
            heardOut(turn)
        }

        assertEquals(listOf(2, 2), runBlocking { written.links[0].snapshots.first().shown })
    }
}
