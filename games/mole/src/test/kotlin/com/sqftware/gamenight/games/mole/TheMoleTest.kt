package com.sqftware.gamenight.games.mole

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.tables
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TheMoleTest : GameContract<MoleState>(TheMole) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)
    private val dan = Seat(3)
    private val all = seats(4)

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private fun start(players: Int = 4, seed: Long = 1) = TheMole.start(players, Rules.DEFAULT, seed)

    private fun MoleState.played(seat: Seat, move: Move) = TheMole.play(this, seat, move)

    private fun MoleState.watched() = TheMole.watched(this, TableView(emptyList()))

    private fun MoleState.able() = seats(players).filter { TheMole.legalMoves(this, it).isNotEmpty() }

    private fun MoleState.any(seat: Seat, random: Random) = TheMole.legalMoves(this, seat).random(random).let { if (it is Move.Write) it.copy(text = "BCDEG") else it }

    /** What happens next where [seats] are those who do anything: by itself, by one of them, or once time is up. */
    private fun MoleState.next(random: Random, seats: Collection<Seat> = seats(players)): MoleState {
        TheMole.onward(this)?.let { return it }
        val able = able().filter { it in seats }

        return if (able.isEmpty() || TheMole.timer(this) != null && random.nextInt(20) == 0) TheMole.timeUp(this) else able.random(random).let { played(it, any(it, random)) }
    }

    private fun MoleState.until(phase: Phase, random: Random = Random(1)) = generateSequence(this) { it.next(random) }.first { it.phase == phase }

    /** A quiz in which everyone has answered with these, in this order. */
    private fun quiz(vararg given: Pair<Seat, List<Int>>): Quiz {
        val questions = List(given.first().second.size) { Question("?", listOf("Yes", "No"), all.associateWith { seat -> if (seat == ann) 0 else 1 }) }

        return Quiz(questions, given.toMap(), given.map { it.first })
    }

    @Test
    fun aMistakeCostsLessTheMoreThereAreToMakeThemButAlwaysSomething() {
        val costs = TheMole.players.map(::mistakeAmong)

        assertEquals(costs.sortedDescending(), costs)
        assertTrue("$costs", costs.last() > 1_000)
    }

    /**
     * The same moves with two different Moles. Everyone answers every quiz alike, in time, and those two finish first, so that the rules send the same
     * players home, whichever of the two it is.
     */
    @Test
    fun nobodyElseCanTellWhichOfTwoIsTheMole() {
        for (players in usualSizes) {
            for (seed in 1L..20L) {
                val random = Random(seed)
                var state = start(players, seed)
                val suspects = listOf(state.mole, (seats(players) - state.mole).random(random))
                var other = state.copy(mole = suspects.last())
                assertNotEquals(TheMole.view(state, state.mole), TheMole.view(other, state.mole))

                while (state.phase != Phase.CONFESSING) {
                    assertAlikeBut(suspects, state, other, "$players players, seed $seed, ${state.phase}")
                    assertEquals("$players players, seed $seed, ${state.phase}, as watched", state.watched(), other.watched())

                    val able = state.able()
                    val quiz = state.quizzes.lastOrNull()?.takeIf { state.phase == Phase.QUIZ }
                    val isTimeUp = able.isEmpty() || quiz == null && TheMole.timer(state) != null && random.nextInt(15) == 0
                    val seat = able.firstOrNull { quiz != null && it in suspects } ?: able.randomOrNull(random)
                    val move = seat?.let { if (quiz != null) TheMole.legalMoves(state, it).first() else state.any(it, random) }

                    fun MoleState.stepped() = TheMole.onward(this) ?: if (isTimeUp || seat == null || move == null) TheMole.timeUp(this) else played(seat, move)
                    state = state.stepped()
                    other = other.stepped()
                }
                assertEquals(suspects.toSet(), state.left.toSet())
            }
        }
    }

    /**
     * One of two suspects never does anything, whether that one is the Mole or not. Nothing shows which until the rules send someone home, and as often as
     * not whoever does nothing stays in without being the Mole.
     */
    @Test
    fun whoeverNeverAnswersAQuizMayStayInWithoutBeingTheMole() {
        for (players in usualSizes) {
            val stayed = (1L..100L).count { seed ->
                val random = Random(seed)
                var isIt = start(players, seed)
                val gone = isIt.mole
                val another = (seats(players) - gone).random(random)
                var isNot = isIt.copy(mole = another)

                while (isIt.phase != Phase.PRINTS) {
                    assertAlikeBut(listOf(gone, another), isIt, isNot, "$players players, seed $seed, ${isIt.phase}")

                    val seat = (isIt.able() - gone).randomOrNull(random)
                    val move = seat?.let { isIt.any(it, random) }

                    fun MoleState.stepped() = TheMole.onward(this) ?: if (seat == null || move == null) TheMole.timeUp(this) else played(seat, move)
                    isIt = isIt.stepped()
                    isNot = isNot.stepped()
                }
                assertFalse(gone in isIt.leaving)
                gone !in isNot.leaving
            }

            assertTrue("$players players: stayed $stayed times in 100", stayed in 30..95)
        }
    }

    private fun assertAlikeBut(suspects: List<Seat>, state: MoleState, other: MoleState, told: String) {
        for (seat in seats(state.players)) {
            val (view, instead) = listOf(state, other).map { TheMole.view(it, seat) }.map { if (seat in suspects) it.copy(piles = it.piles.map { pile -> pile.copy(secret = emptyList()) }) else it }
            assertEquals(told, view, instead)

            val (choices, others) = listOf(state, other).map { each -> TheMole.choices(each, seat).map { it.move to it.prompt } }
            assertEquals(told, choices, others)
        }
        assertEquals(told, timing(state), timing(other))
    }

    @Test
    fun noJournalSaysWhoIsTheMoleWhileItHasSomethingElseToSay() {
        fun MoleState.page(seat: Seat) = TheMole.view(this, seat).piles.single { it.id.name.startsWith("journal") && it.id.seat == seat }.secret.single()

        for (seed in 1L..20L) {
            val random = Random(seed)

            for (state in generateSequence(start(5, seed)) { it.next(random) }.takeWhile { it.phase != Phase.DONE }.filter { it.phase in setOf(Phase.CHALLENGE, Phase.TALK) }) {
                val other = state.copy(mole = (state.left - state.mole).first())
                val isOffer = state.challenges.last() is TheOffer

                assertEquals("$seed, ${state.challenges.last()}", !isOffer, state.page(state.mole) == other.page(state.mole))
            }
        }
    }

    @Test
    fun noScreenTellsWhetherItsPlayerIsTheMoleUntilTheyPeek() = everyMatch { match, told ->
        if (match.state.phase < Phase.CONFESSING) assertAlikeWithoutAPeek(match, match.state.copy(mole = match.state.left.first { it != match.state.mole }), told)
    }

    private fun timing(state: MoleState) = listOf(TheMole.waitingOn(state, state.able().toSet()), TheMole.timer(state), TheMole.showsTimer(state), TheMole.pause(state), TheMole.onward(state) == null, TheMole.isContested(state))

    @Test
    fun itEndsWithoutAnyOneOfThem() {
        for (players in TheMole.tables) {
            for (gone in seats(players)) {
                val random = Random(gone.index)
                val others = seats(players) - gone

                val end = generateSequence(start(players, seed = 2)) { state -> state.next(random, others) }.take(5_000).firstOrNull { it.phase == Phase.DONE }
                assertTrue("$players players without $gone", end != null)
            }
        }
    }

    @Test
    fun oneIsLeftWithTheMoleAfterTheLastQuizWhateverTheNumberOfPlayers() {
        val rounds = TheMole.players.map { players -> start(players).until(Phase.DONE).run { challenges.size to quizzes.size } }

        assertEquals(listOf(3 to 2, 4 to 3, 5 to 4) + List(TheMole.players.last - 6) { 6 to 5 }, rounds)
    }

    @Test
    fun theOfferComesOnceAndNeverBeforeTheLastQuizAndNothingIsPlayedTwiceInARow() {
        for (kinds in TheMole.players.flatMap { players -> (1L..50L).map { start(players, it).kinds } }) {
            assertEquals(1, kinds.count { it == Kind.THE_OFFER })
            assertNotEquals(Kind.THE_OFFER, kinds.last())
            assertTrue("$kinds", (kinds - Kind.THE_OFFER).zipWithNext().all { (one, next) -> one != next })
        }
    }

    @Test
    fun whoeverKnowsTheLeastGoesHomeAndOfThoseWhoKnowAsMuchTheSlowest() {
        val quiz = quiz(bob to listOf(0, 1), cat to listOf(0, 0), dan to listOf(1, 0), ann to listOf(1, 1))

        assertEquals(listOf(dan, bob, cat), quiz.fromTheLowest(listOf(bob, cat, dan), mole = ann))
    }

    @Test
    fun whoeverRunsOutOfTimeIsTheSlowest() {
        val quiz = quiz(bob to listOf(0, 1), cat to listOf(0, 1)).copy(finished = listOf(bob))

        assertEquals(listOf(cat, bob), quiz.fromTheLowest(listOf(bob, cat), mole = ann))
    }

    @Test
    fun onceUnmaskedTheMoleIsSeenToHaveDoneWhatTheLastQuizAsked() {
        val state = start().until(Phase.CONFESSING)
        val shown = generateSequence(state) { TheMole.onward(it) }.takeWhile { it.phase == Phase.CONFESSING }.toList()
        fun MoleState.words(pile: String) = TheMole.view(this, ann).piles.filter { it.id.name == pile }.map { (it.pieces.single() as Panel).words }

        assertEquals("the last question is who it is", listOf(state.mole.named), state.words("name"))
        assertEquals(state.quizzes.last().questions.dropLast(1).map { listOf(it.words, it.answers[it.of.getValue(state.mole)]) }, shown.drop(1).map { it.words("question") + it.words("answer") })
    }

    @Test
    fun neitherTheMoleNorWhoeverIsSafeGoesHome() {
        for (seed in 1L..30L) {
            val quiz = start(5, seed).until(Phase.QUIZ, Random(seed))
            val safe = (quiz.left - quiz.mole).first()
            val prints = quiz.copy(safe = safe).until(Phase.PRINTS, Random(seed))

            assertTrue(prints.leaving.single() !in setOf(safe, quiz.mole))
            assertEquals(prints.leaving.single(), prints.prints.last())
            assertNull(prints.safe)
        }
    }

    @Test
    fun aQuizHasAllOfItsQuestionsEvenIfNobodySaidAnythingOfThemselves() {
        for (players in usualSizes) {
            for (seed in 1L..50L) {
                val random = Random(seed)

                for (quiz in TheMole.timeUp(start(players, seed)).until(Phase.DONE, random).quizzes + start(players, seed).until(Phase.DONE, random).quizzes) {
                    assertEquals(5, quiz.questions.distinct().size)
                    assertEquals("Who is the Mole?", quiz.questions.last().words)
                    assertEquals("those that tell come first", quiz.questions.dropLast(1).sortedBy { !it.isTelling }, quiz.questions.dropLast(1))
                }
            }
        }
    }

    @Test
    fun aQuizAsksOnlyWhatEveryoneStillInSaidOfThemselves() {
        val silent = start(5).let { state -> state.copy(about = state.about.mapValues { (seat, _) -> if (seat == bob) listOf(0) else List(5) { seat.index % 2 } }) }
        val asked = generateSequence(silent.copy(phase = Phase.ABOUT).let(TheMole::timeUp)) { it.next(Random(3), seats(5)) }.first { it.phase == Phase.QUIZ }.quizzes.single().questions

        assertTrue(asked.filter { it.about == "About the Mole" }.all { it.words == silent.traits.first().ofTheMole })
    }

    @Test
    fun moreThanHalfOfThemAreEnoughToGoOn() {
        val briefing = start().until(Phase.BRIEFING).copy(ready = emptySet())
        val two = briefing.played(ann, TheMole.iAmReady).played(bob, TheMole.iAmReady)

        assertEquals(Phase.BRIEFING, two.phase)
        assertEquals(Phase.CHALLENGE, two.played(dan, TheMole.iAmReady).phase)
        assertNotEquals("a late tap would count for the next", TheMole.moveOn, TheMole.iAmReady)

        val three = briefing.copy(out = listOf(briefing.left.last { it != briefing.mole }))
        assertEquals(three.left, three.able())
        assertEquals(Phase.CHALLENGE, three.left.take(2).fold(three) { state, seat -> state.played(seat, TheMole.iAmReady) }.phase)
    }

    @Test
    fun ofTwoWhoGoHomeTogetherWhoeverKnewTheLeastComesLast() {
        for (seed in 1L..20L) {
            val state = start(8, seed).until(Phase.PRINTS, Random(seed))
            val home = state.next(Random(seed)).let { generateSequence(it) { each -> each.next(Random(seed)) }.first { each -> each.phase != Phase.PRINTS } }

            assertEquals(2, home.out.size)
            assertEquals(state.leaving, home.out)
        }
    }

    @Test
    fun everyMistakeGivesTheMoleMoneyUntilThereIsNoneLeft() {
        val wrong = BadLine(all, all.associateWith { "BCDEG" })

        assertEquals(listOf(0, 20_000), listOf(wrong.copy(typed = wrong.codes), wrong.timeUp(Random(1))).map { it.cost })
        assertEquals(20_000, BadLine(seats(6), seats(6).associateWith { "BCDEG" }).timeUp(Random(1)).cost)
    }

    @Test
    fun thePotWinsOnlyIfItIsMoreThanTheMoleHas() {
        val even = start().copy(mole = ann, out = listOf(cat, bob), phase = Phase.DONE, challenges = listOf(TheOffer(all, cost = 10_000, safe = ann)))
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(dan), setOf(bob), setOf(cat))), TheMole.outcome(even))

        val found = even.copy(quizzes = listOf(quiz(ann to listOf(1), bob to listOf(0), dan to listOf(1), cat to listOf(0))))
        assertEquals(BONUS, found.bonus)
        assertEquals(outcomeOf(listOf(setOf(dan), setOf(bob), setOf(cat), setOf(ann))), TheMole.outcome(found))
    }

    @Test
    fun onlyOnesOwnJournalTellsOfTraps() {
        val doors = Trapdoors(turns = listOf(bob, ann, dan, cat), traps = all.associateWith { listOf(it.index * 3 + 1, it.index * 3 + 2) })
        assertEquals("Your traps: 4 and 5", doors.secret(bob))
        assertEquals(doors.piles(bob), doors.piles(ann))

        fun Trapdoors.opening(door: Int) = (choices(turns[opened.size]).single { (it.move as Move.Flip).from.name == "door$door" }.run { effect(move) } as Trapdoors).onward() as Trapdoors
        val over = doors.opening(3).opening(4).opening(6).opening(9)
        assertEquals(5_000, over.cost)
        assertTrue(over.isOver)
        assertEquals("who opened a trap", listOf(0, 1, 1, 1), over.questions(all).first().of.values.toList())
    }

    @Test
    fun aCodeIsWrongUnlessItIsTypedAsItWasInTheJournal() {
        val codes = all.associateWith { "BCDE${"GPTV"[it.index]}" }
        val line = BadLine(ring = all, codes)

        val over = line.copy(typed = mapOf(bob to "BCDEG", cat to "BCDEP", dan to "BCDET", ann to "BCDET"))
        assertEquals(5_000, over.cost)
        assertEquals("the one that Dan read", listOf(dan), over.questions(all).single { "come out wrong" in it.words }.of.filterValues { it == 0 }.keys.toList())
        assertEquals("the one that Ann typed", listOf(ann), over.questions(all).single { "type a wrong" in it.words }.of.filterValues { it == 0 }.keys.toList())
    }

    @Test
    fun aNumberThatAHigherOnePassesIsAMistakeAndTheLastOnesGoDownByThemselves() {
        val state = InOrder(mistake = 5_000, mapOf(ann to listOf(10, 60), bob to listOf(20, 70), cat to listOf(30)))

        fun InOrder.now(seat: Seat) = choices(seat).single().run { effect(move) } as InOrder
        val passed = state.now(cat)
        assertEquals(listOf(Down(10, ann, isPassed = true), Down(20, bob, isPassed = true), Down(30, cat)), passed.down)
        assertEquals("wrong prompt", 60, passed.choices(ann).single().prompt)

        assertEquals(Notice("went to 30 too soon!", cat, Sound.BUST), passed.notice)

        val over = passed.now(ann)
        assertTrue(over.isOver)
        assertEquals(Down(70, bob), over.down.last())
        assertEquals(10_000, over.cost)
        assertEquals("about the last that went down by itself", Notice("is at 60", ann), over.notice)
        assertEquals(Notice("Time's up!", sound = Sound.BUST), passed.timeUp(Random(1)).notice)
    }

    @Test
    fun theOfferGetsCheaperUntilItIsGone() {
        val offers = generateSequence(TheOffer(listOf(ann, bob))) { it.timeUp(Random(1)) }.take(5).toList()

        assertEquals(listOf(20_000, 15_000, 10_000, 5_000, 0), offers.map { it.cost })
        assertTrue(offers.last().isOver)
        assertEquals(emptyList<Any>(), offers.first().choices(cat))

        val taken = offers[1].choices(bob).single().run { effect(move) }
        assertEquals(bob to 15_000, taken.safe to taken.cost)
    }

    @Test
    fun everyQuestionHasTwoToFourShortAnswers() {
        assertTrue(Trait.all.size >= 60)
        assertEquals(emptyList<Trait>(), Trait.all.filterNot { trait -> trait.answers.size in 2..4 && trait.answers.all { it.length <= 16 } && "Mole" in trait.ofTheMole })
        assertFalse(Trait.all.groupBy { it.ofYou }.any { it.value.size > 1 })
    }
}
