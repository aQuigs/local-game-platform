package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.LONGEST_GAME_NAME
import com.sqftware.gamenight.table.LONGEST_SAID
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.taking
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A guest against a host that says whatever a test has it say. */
class GuestTest {
    private val lines = connectedLines()
    private val host = lines.first
    private val guest = Guest()
    private val seated = FromHost.Seated("Countdown", listOf("Ann", "Bea"), Seat(1), key = "k", match = 1)
    private val hand = PileId("hand", Seat(1))
    private val heap = PileId("heap")
    private val seven = Card(Rank.SEVEN, Suit.HEARTS)
    private val laying = Move.Play(hand, listOf(0), heap)

    private fun place(players: List<String>, seat: Seat, match: String? = "k 1") =
        Place("Countdown", players, seat, links = emptyList(), away = emptySet(), Guide(), match = match)

    private fun TestScope.visiting(): Job = backgroundScope.launch { guest.join(lines.second, "Bea") }

    private fun showing(toAct: Set<Seat> = emptySet(), places: List<Set<Seat>>? = null) =
        FromHost.Showing(match = 1, version = 0, offeredSince = 0, toAct, places, TableView(emptyList()), listOf(taking(1)))

    /** A host that has [said] this leaves the guest with a table it cannot read, which to its player is an app to update. */
    private fun cannotRead(vararg said: FromHost, asSent: (String) -> String = { it }) = runTest {
        val visiting = visiting()

        said.forEach { host.send(asSent(it.written())) }
        visiting.join()

        assertEquals(Parting.OTHER_VERSION, guest.visit.value.parted)
    }

    @Test
    fun aGoodbyeIsTheLastThingItListensFor() = runTest {
        val visiting = visiting()

        host.send(FromHost.Parted(Parting.FULL).written())
        visiting.join()

        assertEquals(Parting.FULL, guest.visit.value.parted)
    }

    @Test
    fun aViewItHasNeverHeardOfIsOneItCannotRead() = cannotRead(seated, showing()) { it.replace("piles", "boards") }

    @Test
    fun aMoveItHasNeverHeardOfIsOneItCannotRead() = cannotRead(seated, showing()) { it.replace("say", "sing") }

    @Test
    fun aTableWithNobodyAtItIsOneItCannotRead() = cannotRead(seated.copy(players = emptyList()))

    @Test
    fun aSeatOfItsOwnThatNobodyAtTheTableHasIsOneItCannotRead() = cannotRead(seated.copy(seat = Seat(2)))

    @Test
    fun aSeatAwayThatNobodyAtTheTableHasIsOneItCannotRead() = cannotRead(seated.copy(away = setOf(Seat(0), Seat(2))))

    @Test
    fun aTurnForASeatNobodyAtTheTableHasIsOneItCannotRead() = cannotRead(seated, showing(toAct = setOf(Seat(1), Seat(2))))

    @Test
    fun aResultThatPlacesASeatNobodyAtTheTableHasIsOneItCannotRead() =
        cannotRead(seated, showing(places = listOf(setOf(Seat(0)), setOf(Seat(-1)))))

    @Test
    fun aNameIsShownOnOneShortLineWhateverTheHostSends() = runTest {
        visiting()

        host.send(seated.copy(players = listOf("Ann\n" + "x".repeat(40), " Bea\u0000")).written())

        assertEquals(listOf("Ann" + "x".repeat(21), "Bea"), guest.visit.first { it.place != null }.place?.players)
    }

    @Test
    fun theTablesSignAndBallotAreWhatItsHostSaysOfThemMadeFitForAScreen() = runTest {
        val game = "Count\ndown" + "x".repeat(LONGEST_GAME_NAME)
        val shown = "Countdown" + "x".repeat(LONGEST_GAME_NAME - "Countdown".length)
        visiting()
        assertEquals(null, guest.visit.value.sign)

        host.send(seated.copy(players = listOf(" Ann\u0000", "Bea"), game = game, ballot = listOf(Candidate(game))).written())

        val visit = guest.visit.first { it.place != null }
        assertEquals(Sign("Ann", shown), visit.sign)
        assertEquals(listOf(shown), visit.place?.ballot?.map { it.game })
    }

    @Test
    fun aGuideIsCutToFitWhateverTheHostSends() = runTest {
        val rules = listOf(HouseRule.Switch("A\n" + "x".repeat(100), on = true), HouseRule.Pick(" B\u2028 ", "\u0000" + "y".repeat(100)))
        val worths = List(100) { Worth("C\n" + "x".repeat(100), " D\u2028 ", PieceKind.DIE, List(50) { Die(1) }) }
        visiting()

        host.send(seated.copy(guide = Guide(List(100) { "Play\n" + "z".repeat(5_000) }, rules + List(100) { rules.first() }, worths, notes = mapOf("FLUSH" to List(9) { "One\n" + "s".repeat(200) }))).written())

        val guide = guest.visit.first { it.place != null }.place!!.guide
        assertEquals(List(60) { "Play" + "z".repeat(996) }, guide.howToPlay)
        assertEquals(60, guide.rules.size)
        assertEquals(listOf(HouseRule.Switch("A" + "x".repeat(79), on = true), HouseRule.Pick("B", "y".repeat(24))), guide.rules.take(2))
        assertEquals(List(60) { Worth("C" + "x".repeat(79), "D", PieceKind.DIE, List(6) { Die(1) }) }, guide.worths)
        assertEquals(mapOf("FLUSH" to List(3) { "One" + "s".repeat(67) }), guide.notes)
    }

    @Test
    fun anExampleOfTheTableTooLargeForAScreenIsLeftOut() = runTest {
        fun example(piles: Int) = Example(TableView(List(piles) { PileView(PileId("$it"), "", PileLayout.STACK, listOf(Card(Rank.ACE, Suit.SPADES))) }), listOf(" You\u0000", "Bea"))
        visiting()
        host.send(seated.copy(guide = Guide(listOf("Play."), hasExample = true)).written())
        guest.visit.first { it.place != null }

        val fits = async(start = CoroutineStart.UNDISPATCHED) { guest.example() }
        host.send(FromHost.ExampleFor(asked = 1, example(MOST_EXAMPLE_PILES)).written())
        assertEquals(listOf("You", "Bea"), fits.await()?.players)

        host.send(seated.copy("War", guide = Guide(listOf("Play."), hasExample = true)).written())
        guest.visit.first { it.place?.game == "War" }
        val tooLarge = async(start = CoroutineStart.UNDISPATCHED) { guest.example() }
        host.send(FromHost.ExampleFor(asked = 2, example(MOST_EXAMPLE_PILES + 1)).written())
        assertNull(tooLarge.await())
    }

    @Test
    fun aSmallMessageThatUnpacksToFarTooManyTablesIsLeftOut() = runTest {
        val table = TableView(List(20_000) { PileView(PileId("p"), "", PileLayout.STACK, emptyList()) })
        val packed = Example(table, listOf("Ann"), List(MOST_STEPS) { ExampleStep(TableView(emptyList()), after = 0) }).packed()
        visiting()
        host.send(seated.copy(guide = Guide(listOf("Play."), hasExample = true)).written())
        guest.visit.first { it.place != null }

        val shown = async(start = CoroutineStart.UNDISPATCHED) { guest.example() }
        host.send(FromHost.ExampleFor(asked = 1, example = null, packed).written())

        assertTrue("${packed.length} letters", packed.length < 20_000)
        assertNull(shown.await())
    }

    @Test
    fun anExampleIsAskedForOnceForAsLongAsTheTableIsTheSame() = runTest {
        val table = TableView(listOf(PileView(PileId("pile"), "", PileLayout.STACK, listOf(Card(Rank.ACE, Suit.SPADES)))))
        visiting()
        host.send(seated.copy(guide = Guide(listOf("Play."), hasExample = true)).written())
        guest.visit.first { it.place != null }

        val first = async(start = CoroutineStart.UNDISPATCHED) { guest.example() }
        host.send(FromHost.ExampleFor(asked = 1, Example(table, listOf("Ann", "Bea"))).written())
        first.await()

        assertEquals(listOf("Ann", "Bea"), guest.example()?.players)
        assertEquals(1, lines.second.sent.count { readFromGuest(it) is FromGuest.AskExample })
    }

    @Test
    fun theStepsOfAnExampleAreCutToFitAScreen() = runTest {
        val table = TableView(listOf(PileView(PileId("pile"), "", PileLayout.STACK, listOf(Card(Rank.ACE, Suit.SPADES)))))
        visiting()
        host.send(seated.copy(guide = Guide(listOf("Play."), hasExample = true)).written())
        guest.visit.first { it.place != null }

        val shown = async(start = CoroutineStart.UNDISPATCHED) { guest.example() }
        host.send(FromHost.ExampleFor(asked = 1, Example(table, listOf("You"), List(1_100) { ExampleStep(table, after = 99_999, said = "x".repeat(200)) })).written())

        val steps = checkNotNull(shown.await()).steps
        assertEquals(1_000, steps.size)
        assertEquals(setOf(10_000 to "x".repeat(LONGEST_SAID)), steps.map { it.after to it.said }.toSet())
    }

    @Test
    fun theLessonsOfAnExampleAreCutToFitAScreen() = runTest {
        val table = laid(listOf(Card(Rank.ACE, Suit.SPADES)))
        val long = "Play" + "z".repeat(2_000)
        visiting()
        host.send(seated.copy(guide = Guide(listOf("Play."), hasExample = true)).written())
        guest.visit.first { it.place != null }

        val shown = async(start = CoroutineStart.UNDISPATCHED) { guest.example() }
        host.send(FromHost.ExampleFor(asked = 1, Example(table, listOf("You"), lessons = List(100) { Lesson(long, title = long, Illustration(listOf(Scene(table, long)), long)) })).written())

        val cut = long.take(1_000)
        assertEquals(List(60) { Lesson(cut, long.take(80), Illustration(listOf(Scene(table, cut)), cut)) }, checkNotNull(shown.await()).lessons)
    }

    @Test
    fun aLessonIsLeftWithoutATitleACaptionOrAPictureWhereItHasNone() = runTest {
        val table = laid(listOf(Card(Rank.ACE, Suit.SPADES)))
        val plain = Lesson("Play.")
        val uncaptioned = Lesson("Win.", shows = Illustration(listOf(Scene(table)), "An ace."))
        visiting()
        host.send(seated.copy(guide = Guide(listOf("Play."), hasExample = true)).written())
        guest.visit.first { it.place != null }

        val shown = async(start = CoroutineStart.UNDISPATCHED) { guest.example() }
        host.send(FromHost.ExampleFor(asked = 1, Example(table, listOf("You"), lessons = listOf(plain, uncaptioned, plain.copy(shows = Illustration(emptyList(), ""))))).written())

        assertEquals(listOf(plain, uncaptioned, plain), checkNotNull(shown.await()).lessons)
    }

    @Test
    fun aHostWhoseGuideSaysNothingOfAnExampleIsNotAskedForOne() = runTest {
        visiting()
        host.send(seated.written())
        guest.visit.first { it.place != null }

        assertNull(guest.example())
    }

    @Test
    fun standingsAreCutToFitWhateverTheHostSends() = runTest {
        visiting()

        host.send(seated.copy(standings = List(100) { Standing("Bea\n" + "x".repeat(50), Tally(played = 1)) }).written())

        assertEquals(List(80) { Standing("Bea" + "x".repeat(21), Tally(played = 1)) }, guest.visit.first { it.place != null }.place!!.standings)
    }

    @Test
    fun anOlderHostSaysNothingOfWhoIsAwayOrHowToPlay() = runTest {
        visiting()

        host.send("""{"type":"seated","game":"Countdown","players":["Ann","Bea"],"seat":1,"key":"k","match":null}""")

        assertEquals(place(listOf("Ann", "Bea"), Seat(1), match = null), guest.visit.first { it.place != null }.place)
    }

    @Test
    fun aGameIsFollowedOnOnlyFromTheSameSeatAtATableOfAsMany() = runTest {
        visiting()

        host.send(seated.written())
        host.send(showing().written())
        host.send(seated.copy(seat = Seat(0)).written())
        assertEquals(place(listOf("Ann", "Bea"), Seat(0)), guest.visit.first { it.place?.seat == Seat(0) }.place)

        val joined = seated.copy(seat = Seat(0), players = listOf("Ann", "Bea", "Cy"))
        host.send(showing().written())
        host.send(joined.written())
        assertEquals(place(joined.players, Seat(0)), guest.visit.first { it.place?.players == joined.players }.place)
    }

    @Test
    fun aGameIsFollowedOnOnlyWithTheSameKey() = runTest {
        visiting()

        host.send(seated.written())
        host.send(showing().written())
        host.send(seated.copy(key = "another").written())

        assertNull(guest.visit.first { it.key == "another" }.place?.link)
    }

    @Test
    fun whatALaterHostSaysThatItHasNotLearnedIsPassedOver() = runTest {
        visiting()

        host.send(showing().written().replace("piles", "boards"))
        for (seated in listOf(seated, seated.copy(seat = Seat(0)))) {
            host.send("""{"type":"dealing soon"}""")
            host.send(seated.written())

            assertNull(guest.visit.first { it.parted != null || it.place?.seat == seated.seat }.parted)
        }
    }

    @Test
    fun aLineThatGoesDownWithNothingSaidIsLost() = runTest {
        val visiting = visiting()

        host.send(seated.written())
        host.close()
        visiting.join()

        assertEquals(Visit(place(listOf("Ann", "Bea"), Seat(1)), key = "k", parted = Parting.LOST), guest.visit.value)
    }

    /** Bea's seven, which she may lay on the heap, and which the host says her screen may show laid at once. */
    private fun dealt(version: Int = 0, inHand: List<Card> = listOf(seven), onHeap: List<Card> = emptyList()) =
        FromHost.Showing(match = 1, version, offeredSince = version, setOf(Seat(1)), places = null, TableView(listOf(PileView(hand, "Hand", PileLayout.SPREAD, inHand), PileView(heap, "Heap", PileLayout.STACK, onHeap))), listOf(laying), atOnce = listOf(0))

    /** Everything a guest's screen is shown, from its first view, once [then] has happened. */
    private suspend fun TestScope.shownAfter(then: suspend (SeatLink) -> Unit): List<Snapshot> {
        val guest = Guest(testScheduler.timeSource)
        val shown = mutableListOf<Snapshot>()

        backgroundScope.launch { guest.join(lines.second, "Bea") }
        host.send(seated.written())
        host.send(dealt().written())
        val link = guest.link()
        backgroundScope.launch { link.snapshots.toList(shown) }
        runCurrent()

        then(link)
        runCurrent()
        return shown
    }

    /** Everything a guest's screen is shown, as it lays the seven. */
    private suspend fun TestScope.laid() = shownAfter { it.play(laying, seen = 0) }

    /** Everything a guest's screen is shown, as the host sends [these] at once. */
    private suspend fun TestScope.shownOf(vararg these: FromHost.Showing) = shownAfter { these.forEach { host.send(it.written()) } }

    @Test
    fun aMoveShowsAtOnceUntilTheHostAnswersIt() = runTest {
        val shown = laid()

        assertEquals(listOf(seven), shown.last().view.piles.last().pieces)
        assertEquals("nothing more is to be done meanwhile", emptyList<Move>(), shown.last().moves)

        host.send(dealt(version = 1, inHand = emptyList(), onHeap = listOf(seven)).written())
        runCurrent()
        assertEquals(dealt(version = 1, inHand = emptyList(), onHeap = listOf(seven)).snapshot(), shown.last())
    }

    /** Bea's two cards, of which she likes those at [liked], and may like either. */
    private fun likable(version: Int, liked: Set<Int> = emptySet()) = dealt(version, inHand = listOf(seven, seven)).run {
        copy(offeredSince = 1, view = view.copy(piles = view.piles.map { if (it.id == hand) it.copy(liked = liked) else it }), moves = listOf(laying, Move.Like(hand, 0), Move.Like(hand, 1)), atOnce = listOf(0, 1, 2))
    }

    @Test
    fun likesMadeBeforeTheHostAnswersAllShowWithNothingHeldBack() = runTest {
        lateinit var link: SeatLink
        val shown = shownAfter {
            link = it
            host.send(likable(version = 1).written())
            runCurrent()
        }
        fun like(position: Int, isLiked: Boolean = true) = link.play(Move.Like(hand, position, isLiked), seen = 1).also { runCurrent() }

        like(0)
        like(1)
        assertEquals(likable(version = 1, liked = setOf(0, 1)).snapshot(), shown.last())

        like(0, isLiked = false)
        host.send(likable(version = 2, liked = setOf(0)).written())
        runCurrent()
        assertEquals("once only the first is answered", likable(version = 2, liked = setOf(1)).snapshot(), shown.last())

        advanceTimeBy(6.seconds)
        assertEquals("once the others never are", likable(version = 2, liked = setOf(0)).snapshot(), shown.last())
    }

    @Test
    fun aMoveTheHostRefusesGoesBack() = runTest {
        val shown = laid()

        host.send(dealt(version = 1).written())
        runCurrent()
        assertEquals(dealt(version = 1).snapshot(), shown.last())
    }

    @Test
    fun aMoveTheHostNeverAnswersGoesBackAfterAWhile() = runTest {
        val shown = laid()

        advanceTimeBy(4.seconds)
        assertTrue(shown.last().isAhead)

        advanceTimeBy(2.seconds)
        assertEquals(dealt().snapshot(), shown.last())
    }

    @Test
    fun aMoveSetAsideShowsAtOnceLikeAnyOtherWhenItIsMade() = runTest {
        val guest = Guest(testScheduler.timeSource)
        val shown = mutableListOf<Snapshot>()

        backgroundScope.launch { guest.join(lines.second, "Bea") }
        host.send(seated.written())
        host.send(dealt().copy(toAct = setOf(Seat(0)), moves = emptyList(), atOnce = emptyList(), premoves = listOf(Premove(laying))).written())
        val link = Premoving(guest.link(), backgroundScope)
        backgroundScope.launch { link.snapshots.toList(shown) }
        runCurrent()

        link.premove(Premove(laying))
        host.send(dealt(version = 1).written())
        runCurrent()
        assertEquals("until its player has seen their turn come", Premove(laying), shown.last().queued)

        advanceTimeBy(1.seconds)
        assertTrue(shown.last().isAhead)
        assertEquals(listOf(seven), shown.last().view.piles.last().pieces)
        assertNull(shown.last().queued)
    }

    @Test
    fun whatItsSeatCannotActOnIsShownAtThePaceTheHostMadeItHoweverTogetherItComes() = runTest {
        fun watched(version: Int, made: Long) = dealt(version).copy(moves = emptyList(), made = made)
        val shown = shownOf(watched(version = 1, made = 1_000), watched(version = 2, made = 1_100), watched(version = 3, made = 1_200), dealt(version = 4))

        assertEquals(1, shown.last().version)
        advanceTimeBy(99.milliseconds)
        assertEquals(1, shown.last().version)
        advanceTimeBy(2.milliseconds)
        assertEquals(2, shown.last().version)
        advanceTimeBy(98.milliseconds)
        assertEquals("and what was answered meanwhile waits behind it", 2, shown.last().version)
        advanceTimeBy(2.milliseconds)
        assertEquals(4, shown.last().version)
    }

    @Test
    fun whatItsSeatCanActOnIsHeldNoLongerAfterItComesThanItWasMadeAfterTheOneBefore() = runTest {
        val shown = shownOf(dealt(version = 1).copy(made = 1_000), dealt(version = 2).copy(made = 1_100), dealt(version = 3).copy(made = 1_300))

        advanceTimeBy(101.milliseconds)
        assertEquals(2, shown.last().version)
        advanceTimeBy(98.milliseconds)
        assertEquals(2, shown.last().version)
        advanceTimeBy(2.milliseconds)
        assertEquals("not 300 after the first, as for a seat that cannot act on it", 3, shown.last().version)
    }

    @Test
    fun aRaceIsShownAsItComesWithAllThatWaitedBeforeIt() = runTest {
        val shown = shownOf(dealt(version = 1).copy(moves = emptyList(), made = 1_000), dealt(version = 2).copy(moves = emptyList(), made = 1_100))

        advanceTimeBy(50.milliseconds)
        host.send(dealt(version = 3).copy(promptedSince = listOf(2)).written())
        runCurrent()

        assertEquals(3, shown.last().version)
    }

    @Test
    fun whatGetsHereLaterThanAnyIsShownAtOnce() = runTest {
        val shown = shownOf()

        advanceTimeBy(1.seconds)
        host.send(dealt(version = 1).copy(made = 500).written())
        runCurrent()

        assertEquals(1, shown.last().version)
    }
}
