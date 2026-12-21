package com.sqftware.gamenight.games.scattergories

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Form
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScattergoriesTest : GameContract<ScattergoriesState>(Scattergories) {
    override val seeds = 1L..2L

    // A clock shows how long a round is, but not what is dealt
    override val beyondRandomPlay = Scattergories.time.run { choices - default }.map { "${Scattergories.time.key}=$it" }.toSet()

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cy = Seat(2)
    private val dee = Seat(3)

    /** The first line asks for a thing and the second for a name, as many players as wrote something, and time is up. */
    private fun read(vararg sheets: List<String>, letter: Char = 'B', rules: Rules = Rules.DEFAULT): ScattergoriesState {
        val list = listOf(Category("A thing"), Category("A name", isName = true)) + List(Category.PER_LIST - 2) { Category("Something else $it") }
        val dealt = Scattergories.start(sheets.size, rules, seed = 1)

        return dealt.copy(lists = dealt.lists.map { list }, letters = dealt.letters.map { letter }, stage = Stage.READ, sheets = sheets.map { sheet -> List(Category.PER_LIST) { sheet.getOrElse(it) { "" } } })
    }

    private fun faults(state: ScattergoriesState, line: Int = 0) = state.entries(line).map(state::faultOf)

    private fun ScattergoriesState.say(seat: Seat, move: Move) = Scattergories.play(this, seat, move)

    private fun ScattergoriesState.doubt(entry: Entry) = Scattergories.doubt(entry.line, writers.indexOf(entry.seat))

    private fun ScattergoriesState.vote(by: Seat, entry: Entry, vararg votes: Pair<Seat, Boolean>) =
        votes.fold(say(by, doubt(entry))) { state, (seat, vote) -> state.say(seat, if (vote) Scattergories.counts else Scattergories.fails) }

    private fun ScattergoriesState.points() = Scattergories.view(this, ann).facts.filter { it.label == "Points" }.map(Fact::value)

    /** Once everyone has said so together. */
    private fun ScattergoriesState.goneOn() = Scattergories.choices(this, ann).last().run { effect(move) }

    /** Whoever was to roll has, and time runs. */
    private fun writing(players: Int = 2): ScattergoriesState {
        val dealt = Scattergories.start(players, Rules.DEFAULT, seed = 1)

        return Scattergories.settled(dealt.say(dealt.roller, Scattergories.roll))
    }

    private fun ScattergoriesState.write(seat: Seat, line: Int, text: String) = say(seat, Scattergories.fill(this, seat).copy(line = line, text = text))

    @Test
    fun anAnswerNobodyElseHasScoresAPoint() = assertEquals(listOf(null, null, Fault.EMPTY), faults(read(listOf("BOWL"), listOf("BUS"), listOf(""))))

    @Test
    fun theSameAnswerScoresForNobody() = assertEquals(listOf(Fault.SAME, Fault.SAME, null), faults(read(listOf("BOWL"), listOf("A BOWL"), listOf("BUS"))))

    @Test
    fun anAnswerIsTheSameButForArticlesSpacesAndAPlural() {
        for ((one, other) in listOf("A BOWL" to "THE BOWLS", "BEAN BAG" to "BEANBAG", "BERRY" to "BERRIES", "BUS" to "BUSES", "BEAT A RUG" to "BEAT THE RUGS", "BONGO" to "BONGOES")) {
            assertEquals("$one, $other", listOf(Fault.SAME, Fault.SAME), faults(read(listOf(one), listOf(other))))
            assertEquals("$other, $one", listOf(Fault.SAME, Fault.SAME), faults(read(listOf(other), listOf(one))))
        }
    }

    /** Which friends settle, where it is a slip. */
    @Test
    fun anAnswerThatIsOnlyNearlyTheSameIsAnother() {
        for ((one, other) in listOf("BASEBALL" to "BASKETBALL", "BAKER" to "BANKER", "BROWN" to "BROWNIES", "BRAS" to "BRASS")) {
            assertEquals("$one, $other", listOf(null, null), faults(read(listOf(one), listOf(other))))
        }
        assertEquals(listOf(null, null), faults(read(listOf("IRELAND"), listOf("ICELAND"), letter = 'I')))
    }

    @Test
    fun anArticleIsNotTheFirstWordUnlessItIsTheOnlyOne() {
        assertEquals(listOf(null, null, Fault.LETTER), faults(read(listOf("A BOWL"), listOf("THE BUS"), listOf("RED BUS"))))
        assertEquals(listOf(Fault.LETTER, null, null, null), faults(read(listOf("A CAR"), listOf("AN APPLE"), listOf("A A MILNE"), listOf("A"), letter = 'A')))
        assertEquals(listOf(Fault.LETTER, null), faults(read(listOf("THE BUS"), listOf("THE THE"), letter = 'T')))
    }

    @Test
    fun aLastNameCountsWhereItIsWrittenFirst() = assertEquals(listOf(Fault.LETTER, null), faults(read(listOf("", "LUCY BELL"), listOf("", "BELL LUCY")), line = 1))

    /** The one higher up counts, whichever was written first. */
    @Test
    fun anAnswerIsUsedOnceARound() {
        val state = read(listOf("BELL", "BELL"), listOf("BUS", "BO"))

        assertEquals(listOf(null, null), faults(state))
        assertEquals(listOf(Fault.AGAIN, null), faults(state, line = 1))
    }

    @Test
    fun everyWordOfANameWithTheLetterScoresWhereAlliterationDoes() {
        val state = read(listOf("BIG BLUE BOAT", "THE BRADY BUNCH"), listOf("BUS", "BO"), rules = Rules.DEFAULT.with(Scattergories.alliteration, true))

        assertEquals(listOf(1, 1), state.entries(0).map(state::worth))
        assertEquals(listOf(2, 1), state.entries(1).map(state::worth))
        // One that a vote let count, though it has no such word
        assertEquals(1, read(listOf("", "RED LEE"), listOf("", "BO"), rules = state.rules).copy(at = 1).vote(ann, Entry(ann, 1), bea to true).worth(Entry(ann, 1)))
    }

    @Test
    fun mostOfThemSettleADoubt() {
        val state = read(listOf("BOWL"), listOf("BUS"), listOf("BAG"))

        assertEquals(Fault.VOTED_OUT, state.vote(bea, Entry(ann, 0), ann to true, bea to false, cy to false).faultOf(Entry(ann, 0)))
        assertNull(state.vote(bea, Entry(ann, 0), ann to true, bea to false, cy to true).faultOf(Entry(ann, 0)))
    }

    /** With every vote that each who is left may yet cast, or none by the time they are due, it would come to the same, and until it is over it would not. */
    @Test
    fun aVoteIsOverOnceWhoeverIsLeftCannotChangeIt() {
        val state = read(listOf("BOWL"), listOf("BUS"), listOf("BAG"), listOf("BELL"))
        val cast = listOf(true, false, null)
        fun counts(votes: Map<Seat, Boolean>) = Scattergories.timeUp(state.copy(stage = Stage.VOTE, doubted = Entry(ann, 0), votes = votes)).verdicts.values.single()

        for (first in cast) for (second in cast) for (third in cast) for (last in cast) {
            val votes = listOf(ann, bea, cy, dee).zip(listOf(first, second, third, last)).mapNotNull { (seat, vote) -> vote?.let { seat to it } }
            val (seat, vote) = votes.lastOrNull() ?: continue
            val before = state.copy(stage = Stage.VOTE, doubted = Entry(ann, 0), votes = votes.dropLast(1).toMap())
            val left = state.seats - votes.map { it.first }.toSet()
            val ends = left.fold(listOf(votes.toMap())) { all, each -> all.flatMap { so -> cast.map { if (it == null) so else so + (each to it) } } }.map(::counts).distinct()

            assertEquals("$votes", ends.size == 1, before.say(seat, if (vote) Scattergories.counts else Scattergories.fails).stage == Stage.READ)
        }
    }

    /** So between two players, whoever did not write it decides. */
    @Test
    fun inATieTheWritersVoteIsDropped() {
        assertEquals(Fault.VOTED_OUT, read(listOf("BOWL"), listOf("BUS")).vote(bea, Entry(ann, 0), ann to true, bea to false).faultOf(Entry(ann, 0)))
        assertNull(read(listOf("RED BOWL"), listOf("BUS")).vote(ann, Entry(ann, 0), ann to false, bea to true).faultOf(Entry(ann, 0)))
    }

    /** With no votes by the time they are due, or as many each way without the writer's. */
    @Test
    fun aVoteThatSettlesNothingLeavesItAsItWas() {
        val state = read(listOf("BOWL"), listOf("RED BUS"), listOf("BAG"))

        assertNull(Scattergories.timeUp(state.vote(bea, Entry(ann, 0))).faultOf(Entry(ann, 0)))
        assertEquals(Fault.LETTER, Scattergories.timeUp(state.vote(bea, Entry(bea, 0))).faultOf(Entry(bea, 0)))
        assertNull(Scattergories.timeUp(state.vote(bea, Entry(ann, 0), bea to false, cy to true)).faultOf(Entry(ann, 0)))
    }

    /** With one freed of two that the app took for the same, the other is too. */
    @Test
    fun aVoteSetsRightWhatTheAppGotWrong() {
        val freed = read(listOf("BASKETBALL"), listOf("BASKETBALLS")).vote(ann, Entry(ann, 0), bea to true)

        assertEquals(listOf(null, null), faults(freed))
    }

    @Test
    fun anAnswerIsVotedOnOnce() {
        val state = read(listOf("BOWL"), listOf("BUS")).vote(bea, Entry(ann, 0), bea to true)

        assertEquals(listOf(state.doubt(Entry(bea, 0))), Scattergories.legalMoves(state, ann).filterIsInstance<Move.PointAt>())
    }

    @Test
    fun howAnyoneVotesIsSecretUntilAllHave() {
        val doubted = read(listOf("BOWL"), listOf("BUS"), listOf("BAG")).vote(bea, Entry(ann, 0))
        val (yes, no) = listOf(Scattergories.counts, Scattergories.fails).map { doubted.say(bea, it) }

        assertEquals(Scattergories.view(yes, cy), Scattergories.view(no, cy))
        assertEquals(listOf(setOf(bea)), Scattergories.view(yes, cy).facts.filter { it.label == "Voted" }.map { it.seats })
    }

    @Test
    fun whatTheRoundAddsIsKeptApartUntilItIsOver() {
        var state = read(listOf("BOWL", "BO"), listOf("BUS", "LEE"))
        assertEquals(listOf("0 (+1)", "0 (+1)"), state.points())

        state = state.say(bea, Scattergories.goOn(0))
        assertEquals(listOf("0 (+2)", "0 (+1)"), state.points())

        repeat(Category.PER_LIST - 1) { state = Scattergories.timeUp(state) }
        assertEquals(Stage.MARKED, state.stage)

        state = state.goneOn()
        assertEquals(listOf("2", "1"), state.points())
        assertEquals(Stage.ROLL, state.stage)
    }

    /** Or a second tap would skip the next. */
    @Test
    fun twoWhoGoOnAtTheSameTimeGoOnOnce() {
        val state = read(listOf("BOWL"), listOf("BUS")).say(ann, Scattergories.goOn(0))

        assertTrue(Scattergories.goOn(0) !in Scattergories.legalMoves(state, bea))
    }

    @Test
    fun aRoundIsAsLongAsTheRulesSay() {
        for (choice in Scattergories.time.choices) {
            assertEquals(choice.seconds, Scattergories.timer(writing().copy(rules = Rules.DEFAULT.with(Scattergories.time, choice))))
        }
    }

    @Test
    fun whatIsWrittenWhenTimeIsUpCounts() {
        val state = Scattergories.timeUp(writing().write(ann, 3, "RAM").write(bea, 3, "R"))

        assertEquals(Stage.READ, state.stage)
        assertEquals(listOf("RAM", "R"), state.entries(3).map(state::text))
    }

    @Test
    fun aLineIsWrittenAnewAsOftenAsItsPlayerLikes() {
        assertEquals("RAKE", writing().write(ann, 0, "RUG").write(ann, 0, "").write(ann, 0, "RAKE").text(Entry(ann, 0)))
    }

    /** Or the last to say so would cut them off in the middle of a word. */
    @Test
    fun whoeverWritesAgainAfterTheyWereDoneIsNotDone() {
        val done = writing().write(ann, 0, "RUG").say(ann, Scattergories.stop)
        val writing = done.write(ann, 0, "RAKE").say(bea, Scattergories.stop)

        assertTrue(!writing.isEveryoneDone)
        assertTrue(writing.say(ann, Scattergories.stop).isEveryoneDone)
        // As one whose answer was slow to come back is sent again
        assertTrue(done.write(ann, 0, "RUG").say(bea, Scattergories.stop).isEveryoneDone)
    }

    /** With what is still on its way by then, which does not have the round go on. */
    @Test
    fun timeIsUpAtOnceWhenEveryoneIsDone() {
        val done = writing().say(ann, Scattergories.stop).say(bea, Scattergories.stop)
        val late = done.write(ann, 0, "RUG")

        assertEquals(listOf(Duration.ZERO, Duration.ZERO), listOf(done, late).map(Scattergories::timer))
        assertEquals("RUG", Scattergories.timeUp(late).apply { assertEquals(Stage.READ, stage) }.text(Entry(ann, 0)))
    }

    /** Or the game would stand still for good with them gone. */
    @Test
    fun theDieRollsByItselfWhereItsRollerDoesNot() {
        val dealt = Scattergories.start(2, Rules.DEFAULT, seed = 1)

        assertEquals(20.seconds, Scattergories.timer(dealt))
        assertEquals(dealt.say(dealt.roller, Scattergories.roll), Scattergories.timeUp(dealt))
    }

    /** Not even that there is something. */
    @Test
    fun nobodySeesWhatAnotherWrites() {
        val state = writing(3)
        val written = state.write(ann, 0, "RUG").write(ann, 1, "ROB")

        assertEquals(Scattergories.view(state, bea), Scattergories.view(written, bea))
        assertEquals("RUG", (Scattergories.view(written, ann).piles.single().pieces.single() as Form).lines.first().text)
    }

    @Test
    fun theCategoriesAreSeenOnlyOnceTimeStarts() {
        val dealt = Scattergories.start(2, Rules.DEFAULT, seed = 1)

        for (state in listOf(dealt, dealt.say(dealt.roller, Scattergories.roll))) {
            assertTrue("$state", state.list.none { it.asks in "${Scattergories.view(state, ann)}" })
        }
        assertTrue(writing().run { list.first().asks in "${Scattergories.view(this, ann)}" })
    }

    @Test
    fun noLetterComesUpTwice() {
        for (seed in 1L..200L) {
            assertEquals(6, Scattergories.start(6, Rules.DEFAULT.with(Scattergories.rounds, 5), seed).letters.toSet().size)
        }
    }

    @Test
    fun everyRoundHasTheSameListUnlessTheRulesGiveItANewOne() {
        for ((newLists, lists) in listOf(false to 1, true to 3)) {
            val dealt = Scattergories.start(2, Rules.DEFAULT.with(Scattergories.newLists, newLists), seed = 1)

            assertEquals(lists, (0 until 3).map { dealt.copy(round = it).list }.toSet().size)
            assertEquals(lists, Scattergories.drew(dealt).size)
        }
    }

    @Test
    fun theMostPointsWins() {
        val last = read(listOf("BOWL", "BO"), listOf("BUS"), listOf(""), listOf("RED"), rules = oneRound).copy(stage = Stage.MARKED)

        assertEquals(listOf(setOf(ann), setOf(bea), setOf(cy, dee)), checkNotNull(Scattergories.outcome(last.goneOn())).places)
    }

    private val oneRound = Rules.DEFAULT.with(Scattergories.rounds, 1)

    /** Ann and Bea have a point each, and Cy none. */
    private fun playoff() = read(listOf("BOWL"), listOf("BUS"), listOf(""), rules = oneRound).copy(stage = Stage.MARKED).goneOn()

    @Test
    fun thoseWhoTieForTheMostPlayOneMoreRoundWithTheSameListAndANewLetter() {
        val tied = playoff()
        val writing = Scattergories.settled(Scattergories.timeUp(tied))

        assertEquals(Stage.ROLL to 1, tied.stage to tied.round)
        assertTrue(tied.roller in listOf(ann, bea))
        assertEquals(tied.lists.single(), tied.list)
        assertEquals(listOf(true, true, false), listOf(ann, bea, cy).map { Scattergories.legalMoves(writing, it).isNotEmpty() })
        assertTrue(writing.say(ann, Scattergories.stop).say(bea, Scattergories.stop).isEveryoneDone)
    }

    /** With the points of the game as they were. */
    @Test
    fun theMostInThatRoundWins() {
        val last = playoff().copy(stage = Stage.MARKED, letters = listOf('B', 'R'), sheets = listOf("", "RUG", "").map { listOf(it) + List(Category.PER_LIST - 1) { "" } })
        val outcome = checkNotNull(Scattergories.outcome(last.goneOn()))

        assertEquals(listOf(setOf(bea), setOf(ann), setOf(cy)), outcome.places)
        assertEquals("playoff", outcome.tiebreaks.values.single())
        assertEquals(listOf(1, 1, 0), last.goneOn().scores.values.toList())
    }

    @Test
    fun aTieInThatRoundTooIsShared() {
        val last = playoff().copy(stage = Stage.MARKED)

        assertEquals(listOf(setOf(ann, bea), setOf(cy)), checkNotNull(Scattergories.outcome(last.goneOn())).places)
    }

    /** Whoever does not play for the tie has as good an eye for an answer as anyone. */
    @Test
    fun everyoneVotesInAPlayoff() {
        val doubted = playoff().copy(stage = Stage.READ, letters = listOf('B', 'R'), sheets = listOf("RED", "RUG", "").map { listOf(it) + List(Category.PER_LIST - 1) { "" } }).run { say(cy, doubt(Entry(ann, 0))) }

        assertEquals(setOf(ann, bea, cy), Scattergories.waitingOn(doubted, doubted.seats.filter { Scattergories.legalMoves(doubted, it).isNotEmpty() }.toSet()))
    }

    @Test
    fun noListAsksForLessThanTwelveOrForWhatAnotherDoes() {
        val asked = Category.lists.flatten().groupingBy { it.asks.lowercase() }.eachCount()

        assertTrue(Category.lists.all { list -> list.size == Category.PER_LIST && list.any { it.isName } })
        assertEquals(emptySet<String>(), asked.filterValues { it > 1 }.keys)
        assertTrue("${Category.lists.size}", Category.lists.size >= 16)
    }
}
