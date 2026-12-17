package com.sqftware.gamenight.games.balderdash

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalderdashTest : GameContract<BalderdashState>(Balderdash) {
    override val seeds = 1L..2L

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cat = Seat(2)
    private val dee = Seat(3)

    /** With Ann the Dasher, who has rolled for Weird Words. */
    private fun asked(players: Int = 4) = Balderdash.start(players, Rules.DEFAULT, seed = 1).copy(dasher = ann, stage = Stage.WRITE, drawn = 1, category = Category.WORDS)

    private fun BalderdashState.say(seat: Seat, move: Move) = Balderdash.play(this, seat, move)

    private fun BalderdashState.write(seat: Seat, answer: String) = say(seat, Balderdash.write.copy(text = answer.uppercase()))

    private fun BalderdashState.allWritten() = write(bea, "a sad moose").write(cat, "two hats").write(dee, "my aunt")

    private fun BalderdashState.read() = say(ann, Balderdash.read)

    private fun BalderdashState.vote(seat: Seat, answer: String) = say(seat, Balderdash.vote(answers.indexOfFirst { it.words == answer }))

    private val BalderdashState.real get() = clue.answer

    private fun BalderdashState.strips(seat: Seat) = Balderdash.view(this, seat).piles.single { it.id == Balderdash.papers }.pieces.map { it as Phrase }

    private fun BalderdashState.movers() = seats(players).filter { Balderdash.legalMoves(this, it).isNotEmpty() }

    /** Once everyone has seen whose each answer was. */
    private fun BalderdashState.revealed() = say(ann, Balderdash.next)

    /** Once the movers have gone on, and the next round has begun. */
    private fun BalderdashState.moved() = Balderdash.settled(revealed())

    @Test
    fun everyAnswerIsWhatAPlayerCouldHaveTyped() {
        for (answer in Cards.ours.flatMap { card -> card.clues.map { it.answer } }) {
            assertTrue(answer, Balderdash.write.covers(Balderdash.write.copy(text = answer.uppercase())))
            assertEquals(answer.lowercase(), answer)
        }
    }

    @Test
    fun noClueIsOnTwoCards() {
        val clues = Cards.ours.flatMap { card -> card.clues.map { it.asks.lowercase() } }

        assertEquals(emptyList<String>(), clues.groupBy { it }.values.filter { it.size > 1 }.map { it.first() })
        assertTrue(Cards.ours.size >= 100)
    }

    @Test
    fun theDasherRollsForTheQuestionAndChoosesOnASix() {
        val dealt = Balderdash.start(4, Rules.DEFAULT, seed = 1)
        assertEquals(listOf(dealt.dasher), dealt.movers())

        val rolls = generateSequence(dealt) { Balderdash.settled(it.say(it.dasher, Balderdash.roll)).copy(stage = Stage.ROLL) }.take(30).filter { it.drawn > 0 }
        for (rolled in rolls) {
            val after = checkNotNull(Balderdash.onward(rolled.copy(stage = Stage.ROLLED)))
            if (rolled.face == 6) {
                assertEquals(Stage.CHOOSE, after.stage)
                assertEquals(Category.entries.map { Balderdash.choose(it) }, Balderdash.legalMoves(after, after.dasher))
            } else {
                assertEquals(Category.entries[rolled.face - 1], after.category)
            }
        }
    }

    @Test
    fun theDasherSeesTheRealAnswerAndEachWriterOnlyTheirOwn() {
        val writing = asked().write(bea, "a sad moose")

        assertEquals(listOf(cat, dee), writing.movers())
        fun sheet(seat: Seat) = Balderdash.view(writing, seat).piles.singleOrNull { it.id == Balderdash.paper(seat) }?.pieces?.map { (it as Phrase).words }

        assertEquals(listOf(writing.real), sheet(ann))
        assertEquals(listOf("a sad moose"), sheet(bea))
        assertEquals(listOf(writing.clue.asks), sheet(cat))
    }

    @Test
    fun anAnswerLikeTheRealOneIsSetAsideAndEarnsThreeWithoutAVote() {
        val judging = asked().write(bea, "the ${asked().real}").write(cat, "two hats").write(dee, "my aunt")
        assertEquals(setOf(bea), judging.close)
        assertTrue(Balderdash.putBack(0) !in Balderdash.legalMoves(judging, ann))

        val voting = judging.read()
        assertEquals(setOf(cat, dee), voting.answers.flatMap { it.writers }.toSet())
        assertEquals(listOf(cat), voting.movers())

        assertEquals(listOf(3, 3, 1, 1), voting.vote(cat, "my aunt").vote(dee, "two hats").revealed().earned)
    }

    @Test
    fun theDasherJudgesWhatIsTooCloseAndCanPutItBack() {
        val judging = asked().allWritten()
        assertEquals(Stage.JUDGE, judging.stage)
        assertEquals(listOf(ann), judging.movers())

        val aside = judging.say(ann, Balderdash.setAside(1))
        assertEquals(setOf(cat), aside.close)
        assertEquals(emptySet<Seat>(), aside.say(ann, Balderdash.putBack(0)).close)
    }

    @Test
    fun twoWhoKnewTheRealAnswerStartTheRoundAgainWithANewCard() {
        val judging = asked().allWritten().say(ann, Balderdash.setAside(0)).say(ann, Balderdash.setAside(0))
        val shown = judging.read()

        assertEquals(Stage.REVEAL, shown.stage)
        assertEquals(listOf(shown.real), shown.strips(dee).map { it.words })
        val moving = shown.revealed()
        assertEquals(listOf(0, 3, 3, 0), moving.earned)
        val again = Balderdash.settled(moving)
        assertEquals(ann, again.dasher)
        assertEquals(Stage.ROLL, again.stage)
        assertEquals(listOf(0, 3, 3, 0), again.spaces)
    }

    @Test
    fun answersAlikeAreSharedAndEarnForBoth() {
        val voting = asked().write(bea, "a sad moose").write(cat, "sad moose").write(dee, "my aunt").read()
        assertEquals(setOf(bea, cat), voting.answers.single { it.words == "a sad moose" }.writers)

        val voted = voting.vote(bea, "my aunt").vote(cat, "my aunt").vote(dee, "a sad moose")
        assertEquals(listOf(3, 1, 1, 2), voted.revealed().earned)
    }

    @Test
    fun eachVotesInTurnFromTheDashersLeftSeeingTheVotesBefore() {
        val voting = asked().allWritten().read()
        assertEquals(listOf(bea), voting.movers())

        val first = voting.vote(bea, "two hats")
        assertEquals(listOf(cat), first.movers())
        assertEquals("Voted for by ${bea.named}", first.strips(dee).single { it.words == "two hats" }.lead)
    }

    @Test
    fun findingTheRealAnswerIsTwoAndEachVoteForYoursOne() {
        val voting = asked().allWritten().read()
        val voted = voting.vote(bea, voting.real).vote(cat, "my aunt").vote(dee, "two hats")

        assertEquals(Stage.REVEAL, voted.stage)
        assertEquals(listOf(0, 2, 1, 1), voted.moved().spaces)
    }

    @Test
    fun theDasherGetsThreeWhenNobodyFindsItAndYourOwnVoteEarnsNothing() {
        val voted = asked().allWritten().read().vote(bea, "a sad moose").vote(cat, "a sad moose").vote(dee, "two hats")

        assertEquals(listOf(3, 1, 1, 0), voted.moved().spaces)
    }

    @Test
    fun theMoversGoFromTheDashersLeftAndTheFirstToFinishWins() {
        val nearly = asked().allWritten().read().let { it.copy(spaces = listOf(0, FINISH - 1, FINISH - 1, FINISH - 1)) }
        val voted = nearly.vote(bea, "my aunt").vote(cat, "a sad moose").vote(dee, "two hats")
        val over = voted.moved()

        assertEquals(Stage.OVER, over.stage)
        assertEquals(listOf(0, FINISH, FINISH - 1, FINISH - 1), over.spaces)
        assertEquals(setOf(bea), checkNotNull(Balderdash.outcome(over)).places.first())
    }

    @Test
    fun theNextPlayerClockwiseIsTheDasherNext() = assertEquals(bea, asked().allWritten().read().vote(bea, "my aunt").vote(cat, "my aunt").vote(dee, "two hats").moved().dasher)

    @Test
    fun aCardComesBackOnlyOnceAllTheOthersHave() {
        val lines = Cards.ours.map { it.line }
        val had = lines.drop(Balderdash.PLAYED)

        assertEquals(lines.take(Balderdash.PLAYED).toSet(), Balderdash.drew(Balderdash.start(players = 4, Rules.DEFAULT, seed = 1, had)).toSet())
    }

    @Test
    fun theOrderOfTheAnswersTellsNothingOfTheDie() {
        val realAt = (1L..300L).map { seed ->
            val rolled = Balderdash.settled(Balderdash.start(3, Rules.DEFAULT, seed).let { it.say(it.dasher, Balderdash.roll) })
            val asked = if (rolled.stage == Stage.CHOOSE) rolled.say(rolled.dasher, Balderdash.choose(Category.WORDS)) else rolled
            val voting = asked.dasher.let { dasher -> asked.write(dasher.after(3), "a sad moose").write(dasher.after(3).after(3), "two hats") }.say(asked.dasher, Balderdash.read)

            rolled.face to voting.answers.indexOfFirst { it.isReal }
        }

        assertTrue(realAt.groupBy({ it.first }, { it.second }).values.all { it.toSet().size == 3 })
    }
}
