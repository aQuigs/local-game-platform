package com.sqftware.gamenight.games.familyfeud

import com.sqftware.gamenight.games.familyfeud.Family.BLUE
import com.sqftware.gamenight.games.familyfeud.Family.RED
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.answer
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.begin
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.buzz
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.give
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.goes
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.keep
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.pass
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.play
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyFeudTest : GameContract<FeudState>(FamilyFeud) {
    /** Somebody who has a good idea of what most people would say. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val move = checkNotNull(snapshot.sensibleMove(random))
        val ask = snapshot.view.piles.first { it.id == FamilyFeud.asked }.pieces.single() as Panel
        val known = Survey.all.find { it.ask == ask.words }?.answers.orEmpty().randomOrNull(random)

        return if (move is Move.Write && known != null && random.nextInt(10) > 0) move.copy(text = known.name.uppercase().filter { it == ' ' || it in Move.Write.LETTERS }) else move
    }

    override fun checks(playthrough: Playthrough<FeudState>) = super.checks(playthrough) + everyTimerStartsAfresh() + ::nothingTellsWhatIsYetToOpen

    /** Two in a row that last as long would be one to a [Match]. */
    private fun everyTimerStartsAfresh(): MatchCheck<FeudState> {
        var before: Match<FeudState>? = null

        return { match, told ->
            val isSame = before?.state?.run { Triple(phase, round.turn, fast.players) } == match.state.run { Triple(phase, round.turn, fast.players) }

            if (match.timer != null) assertEquals(told, if (isSame) before?.timerSince else match.version, match.timerSince)
            before = match
        }
    }

    private fun nothingTellsWhatIsYetToOpen(match: Match<FeudState>, told: String) = match.state.run {
        val hidden = Answer(1, "?", emptyList())
        fun Survey.hiding(open: Set<Int>) = copy(answers = answers.mapIndexed { at, answer -> if (at in open) answer else hidden })

        assertAlikeWithoutAPeek(
            match,
            copy(
                rounds = rounds.mapIndexed { at, survey -> if (at > number) Survey("?", listOf(hidden)) else if (at < number) survey else survey.hiding(round.open) },
                finals = if (phase < Phase.TALLYING) finals.map { it.hiding(emptySet()) } else finals,
                round = if (phase == Phase.HEARD) round.copy(said = round.said.dropLast(1) + round.said.last().let { (by, said) -> by to said.copy(at = if (said.at == null) 0 else null) }) else round,
                fast = if (fast.opened == 0) fast.copy(said = emptyMap()) else fast,
            ),
            told,
        )
    }

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)
    private val dan = Seat(3)

    private val pets = Survey("Name a pet", listOf(Answer(50, "Dogs", listOf("dog", "puppy")), Answer(30, "Cats", listOf("cat", "kitten")), Answer(10, "Fish", emptyList())))

    /** Ann and Cat in one family, Bob and Dan in the other, who are asked about pets all night. */
    private val dealt = FamilyFeud.start(4, Rules.DEFAULT, seed = 1).run { copy(rounds = rounds.map { pets }, finals = finals.map { pets }, lines = mapOf(RED to listOf(ann, cat), BLUE to listOf(bob, dan))) }
    private val buzzing = dealt.played(ann, begin)

    /** Once someone is to act. */
    private fun FeudState.settled(): FeudState = FamilyFeud.onward(this)?.settled() ?: this
    private fun FeudState.played(seat: Seat, move: Move) = FamilyFeud.play(this, seat, move).settled()
    private fun FeudState.said(seat: Seat, text: String) = played(seat, answer.copy(text = text))
    private fun FeudState.up() = round.turn
    private fun FeudState.moves(seat: Seat) = FamilyFeud.legalMoves(this, seat)
    private fun FeudState.scored() = scores.getValue(RED) to scores.getValue(BLUE)
    private fun FeudState.panels(make: PanelMake) = FamilyFeud.view(this, ann).piles.filter { (it.pieces.single() as Panel).make == make }.map { it.pieces.single() as Panel }

    /** Red plays the board, with Cat to answer next and the top answer up. */
    private val playing = buzzing.played(ann, buzz).said(ann, "DOG").played(ann, play)

    /** Blue may steal what Red found. */
    private val stealing = playing.said(cat, "COW").said(ann, "BIRD").said(cat, "PIG")

    @Test
    fun aFamilyIsWhoeverPickedIt() {
        val picked = FamilyFeud.teamed(dealt, listOf(1, 0, 1, 1))

        assertEquals(mapOf(RED to setOf(bob), BLUE to setOf(ann, cat, dan)), picked.lines.mapValues { (_, line) -> line.toSet() })
    }

    @Test
    fun onlyThoseAtThePodiumBuzzAndTheTopAnswerWinsItAtOnce() {
        assertEquals(listOf(1, 1, 0, 0), listOf(ann, bob, cat, dan).map { buzzing.moves(it).size })
        assertTrue(FamilyFeud.isContested(buzzing))

        val faced = buzzing.played(bob, buzz).said(bob, "DOG")
        assertEquals(Phase.CHOOSING to bob, faced.phase to faced.up())
    }

    @Test
    fun anyOtherAnswerCanBeBeatenByAHigherOne() {
        val second = buzzing.played(ann, buzz).said(ann, "CAT")
        assertEquals(Phase.FACING to bob, second.phase to second.up())

        assertEquals(listOf(bob, ann, ann), listOf("DOG", "FISH", "COW").map { second.said(bob, it).run { if (phase == Phase.CHOOSING) up() else null } })
    }

    @Test
    fun onceBothMissTheNextInEachLineAnswerInTurnUntilOneIsUpThere() {
        val missed = buzzing.played(bob, buzz).said(bob, "COW").said(ann, "PIG")
        assertEquals(Phase.FACING to dan, missed.phase to missed.up())

        val first = missed.said(dan, "FISH")
        assertEquals(Phase.CHOOSING to dan, first.phase to first.up())
        assertEquals("whoever is after them plays", listOf(bob, ann), listOf(play, pass).map { first.played(dan, it).up() })

        val second = missed.said(dan, "BIRD").said(cat, "FISH")
        assertEquals(Phase.CHOOSING to cat, second.phase to second.up())
    }

    @Test
    fun aSurveyThatAllMissIsThrownOutAndTheNextInEachLineComeUp() {
        val over = buzzing.played(bob, buzz).said(bob, "COW").said(ann, "PIG").said(dan, "BIRD").said(cat, "EMU")

        assertEquals(Triple(1, 0 to 0, Phase.BUZZING), Triple(over.number, over.scored(), over.phase))
        assertEquals(listOf(0, 0, 1, 1), listOf(ann, bob, cat, dan).map { over.moves(it).size })
    }

    @Test
    fun theWinnerOfThePodiumPlaysOrPassesAndTheNextInTheirLineIsUp() {
        val choosing = buzzing.played(ann, buzz).said(ann, "DOG")

        assertEquals(listOf(cat, dan), listOf(play, pass).map { choosing.played(ann, it).up() })
    }

    @Test
    fun whatIsUpThereAlreadyCostsNothingButTheTime() {
        val again = playing.said(cat, "DOGS")

        assertEquals(listOf(Phase.PLAYING, cat, 0), listOf(again.phase, again.up(), again.round.strikes))
        assertEquals("What's your answer?" to "Already said. Try another", FamilyFeud.view(playing, cat).ask to FamilyFeud.view(again, cat).ask)
    }

    @Test
    fun theWholeBoardWinsTheBankWithNothingToSteal() {
        val found = playing.said(cat, "CAT").said(ann, "FISH")

        assertEquals(90 to 0, found.scored())
        assertEquals(1, found.number)
    }

    @Test
    fun afterThreeStrikesAnyOfTheOthersStealWhatWasFoundBefore() {
        assertEquals(listOf(Phase.STEALING to 3, false, true), listOf(stealing.phase to stealing.round.strikes, stealing.isTyping(ann), stealing.isTyping(bob) && stealing.isTyping(dan)))

        // Not what the steal itself is worth
        assertEquals(listOf(0 to 50, 50 to 0), listOf("CAT", "HORSE").map { stealing.said(dan, it).scored() })
    }

    @Test
    fun theFamilyThatMayStealTalksInPrivateFromTheSecondStrikeUntilTheStealIsJudged() {
        fun FeudState.confidants() = listOf(ann, bob, cat, dan).map { FamilyFeud.view(this, it).confides }
        val twice = playing.said(cat, "COW").said(ann, "BIRD")
        val heard = FamilyFeud.play(stealing, dan, answer.copy(text = "CAT"))
        val judged = checkNotNull(FamilyFeud.onward(heard))

        for (open in listOf(twice, stealing, heard, judged)) assertEquals("${open.phase}", listOf(emptySet(), setOf(dan), emptySet(), setOf(bob)), open.confidants())
        for (closed in listOf(playing.said(cat, "COW"), checkNotNull(FamilyFeud.onward(judged)), twice.said(cat, "CAT").said(ann, "FISH"))) assertEquals("${closed.phase}", List(4) { emptySet<Seat>() }, closed.confidants())
    }

    @Test
    fun laterRoundsCountTwiceAndThreeTimes() {
        val found = listOf(0, 1, 2, 3).map { number -> playing.copy(number = number).said(cat, "CAT") }

        assertEquals(listOf(80, 80, 110, 140), found.map { it.round.bank })
        assertEquals("from the start", 150, playing.copy(number = 3, phase = Phase.BUZZING, round = Round()).let { it.played(it.podium(RED), buzz).said(it.podium(RED), "DOG") }.round.bank)
    }

    @Test
    fun whoeverHasThePointsCanGiveThemUpIfTheOthersMissedSomething() {
        val stolen = stealing.said(dan, "CAT")
        assertEquals(listOf(emptyList(), listOf<Move>(keep, give)), listOf(ann, bob).map { stolen.moves(it) })
        assertEquals("COW, BIRD, PIG", stolen.panels(PanelMake.PLAIN).single().words)

        assertEquals(listOf(0 to 50, 50 to 0), listOf(keep, give).map { stolen.played(dan, it).scored() })
        assertEquals("with nothing missed there is nothing to ask", Phase.BUZZING, playing.said(cat, "CAT").said(ann, "FISH").phase)
    }

    @Test
    fun theFirstTo300WinsOrWhoeverIsAheadAfterTheLastRound() {
        fun wonBy(red: Int, blue: Int, number: Int = 0) = playing.copy(number = number, scores = mapOf(RED to red, BLUE to blue)).said(cat, "CAT").said(ann, "FISH")

        assertEquals(listOf(Phase.BUZZING, Phase.PAIRING, Phase.PAIRING), listOf(wonBy(209, 0), wonBy(210, 0), wonBy(0, 250, number = 3)).map { it.phase })
        assertEquals(listOf(goes[0]), wonBy(0, 250, number = 3).moves(bob))
    }

    @Test
    fun aTieIsSharedWithoutFastMoney() {
        val tied = playing.copy(number = 3, scores = mapOf(RED to 0, BLUE to 170)).said(cat, "CAT").said(ann, "FISH")

        assertEquals(170 to 170, tied.scored())
        assertEquals(outcomeOf(listOf(setOf(ann, bob, cat, dan))), FamilyFeud.outcome(tied))
    }

    private val pairing = playing.copy(scores = mapOf(RED to 210, BLUE to 0)).said(cat, "CAT").said(ann, "FISH")

    private fun FeudState.rushed(seat: Seat, vararg said: String) = said.fold(this) { state, text -> state.played(seat, answer(state.fast.left.first()).copy(text = text)) }

    /** The first of them is done. */
    private val halfway = pairing.played(cat, goes[0]).rushed(cat, "COW", "DOG", "DOG", "PIG", "DOG")

    @Test
    fun oneOfTheWinnersGoesFirstAndAnotherSecond() {
        assertEquals(listOf(1, 0, 1, 0), listOf(ann, bob, cat, dan).map { pairing.moves(it).size })
        assertEquals(listOf(Phase.PAIRING, listOf(goes[1]), emptyList<Move>()), listOf(halfway.phase, halfway.moves(ann), halfway.moves(cat)))
    }

    @Test
    fun aSurveyThatIsPassedComesBackAfterTheOthers() {
        val rushing = pairing.played(ann, goes[0])

        assertEquals(listOf(1, 2, 3, 4, 0), rushing.played(ann, pass).fast.left)
        assertFalse("the last can only be answered", pass in rushing.rushed(ann, "A", "B", "C", "D").moves(ann))
    }

    @Test
    fun theSecondCannotSayWhatTheFirstDidAndOnlyTheyAreToldSo() {
        val rushing = halfway.played(ann, goes[1])

        for ((before, same) in listOf(rushing to "THE COW", rushing.rushed(ann, "CAT") to "PUPPY")) {
            val again = before.rushed(ann, same)

            assertEquals(before.fast, again.fast)
            assertNotEquals(FamilyFeud.view(before, ann), FamilyFeud.view(again, ann))
            assertEquals(FamilyFeud.view(before, bob), FamilyFeud.view(again, bob))
        }
    }

    @Test
    fun twoHundredPointsWinFastMoneyAndTheOthersCanWaveThroughLess() {
        val won = halfway.played(ann, goes[1]).rushed(ann, "HORSE", "HORSE", "HORSE", "DOG", "BIRD")
        assertEquals(200 to "Red wins the game, and Fast Money too!", won.total to won.notice.text)

        val short = halfway.played(ann, goes[1]).rushed(ann, "HORSE", "HORSE", "HORSE", "CAT", "BIRD")
        assertEquals(listOf(180, Phase.ASKED, emptyList<Move>()), listOf(short.total, short.phase, short.moves(ann)))
        assertEquals(listOf("Red wins the game!", "Red wins the game, and Fast Money too!"), short.moves(bob).map { short.played(bob, it).notice.text })
        assertEquals(outcomeOf(listOf(setOf(ann, cat), setOf(bob, dan)), tied = emptySet()), FamilyFeud.outcome(short.played(bob, FamilyFeud.short)))
        assertEquals("a family shares its prize", listOf(listOf(10_000, 0, 10_000, 0), listOf(450, 0, 450, 0)), listOf(won, short.played(bob, FamilyFeud.short)).map { FamilyFeud.takings(it).each })

        val far = pairing.played(cat, goes[0]).rushed(cat, "COW", "DOG", "DOG", "PIG", "BIRD").played(ann, goes[1]).rushed(ann, "HORSE", "HORSE", "HORSE", "BIRD", "EMU")
        assertEquals("nobody asks whether 100 are close", 100 to Phase.DONE, far.total to far.phase)
    }

    @Test
    fun nobodyWhoIsAwayHoldsUpTheGame() {
        val over = generateSequence(buzzing) { if (it.phase == Phase.DONE) null else FamilyFeud.timeUp(it).settled() }.take(100).last()
        val ahead = generateSequence(stealing.copy(number = 3)) { if (it.phase == Phase.DONE) null else FamilyFeud.timeUp(it).settled() }.take(100).last()

        assertEquals(listOf(Phase.DONE, Phase.DONE), listOf(over.phase, ahead.phase))
    }

    @Test
    fun anAnswerIsTheOneThatItIsBeforeOneThatItIsNearly() {
        val survey = Survey("", listOf(Answer(40, "Talking", emptyList()), Answer(30, "Walking", listOf("walking their dog"))))

        assertEquals(listOf(0, 1, 0, null), listOf("TALKING", "WALKING", "TALKIGN", "SLEEPING").map(survey::find))
    }

    @Test
    fun soIsOneOfAnotherFormButNotAnotherWord() {
        val survey = Survey("", listOf(Answer(40, "Cry", emptyList()), Answer(20, "Bite their nails", listOf("scratch furniture")), Answer(10, "Desks", listOf("sit")), Answer(5, "Band-aids", listOf("boss"))))
        val forms = mapOf(0 to listOf("CRIES", "CRYING"), 1 to listOf("BITES NAILS", "BITING HIS NAILS", "SCRATCHES FURNITURE"), 2 to listOf("DESK", "SITS", "SITTING"), 3 to listOf("BANDAID", "BAND AID", "BOSSES"))

        for ((at, typed) in forms) assertEquals(typed.map { it to at }, typed.map { it to survey.find(it) })
        assertEquals(listOf(null, null, null), listOf("CRYSTAL", "BITE", "BOS").map(survey::find))
    }

    @Test
    fun whoseItIsMakesNoDifference() {
        val survey = Survey("", listOf(Answer(40, "Check their phone", emptyList()), Answer(30, "Mom", emptyList())))

        assertEquals(listOf(0, 0, 1, null), listOf("CHECK MY PHONE", "CHECK PHONE", "YOUR MOM", "HER").map(survey::find))
    }

    @Test
    fun oneThingIsOneAnswerInEitherForm() {
        val survey = Survey.all.first { it.ask == "Name something you see at a baseball game besides players" }

        assertEquals(listOf(1, 1), listOf("SECURITY GUARD", "SECURITY GUARDS").map(survey::find))
    }

    @Test
    fun everySurveyCanBeAsked() {
        for ((ask, answers) in Survey.all) {
            assertTrue(ask, ask.startsWith("Name ") && ask.length <= 90 && answers.size in 4..8 && answers.sumOf { it.points } in 85..99)
            assertEquals(ask, answers.sortedByDescending { it.points }, answers)
            assertTrue(ask, answers.all { it.name.length in 1..20 && it.points > 0 })

            for ((at, answer) in answers.withIndex()) {
                for (word in answer.words) {
                    val typed = word.uppercase().replace(Regex("[^A-Z0-9 ]"), "").replace("  ", " ")

                    assertTrue("$ask: nobody can type $word", FamilyFeud.answer.covers(FamilyFeud.answer.copy(text = typed)))
                    assertEquals("$ask: $word", at, Survey.all.first { it.ask == ask }.find(typed))
                }
            }
        }

        assertEquals(130, Survey.all.distinctBy { it.ask }.size)
    }

    @Test
    fun anAnswerIsCreditedToWhoeverGaveItAndNotToTheirFamily() {
        fun says(text: String) = answer.copy(text = text)
        fun rush(seat: Seat, text: String) = Array(5) { seat to answer(it).copy(text = text) }

        val results = FamilyFeud.results(
            buzzing.copy(number = 3),
            players = 4,
            cat to buzz, cat to says("DOG"), cat to play, ann to says("COW"), cat to says("BIRD"), ann to says("PIG"), dan to says("CAT"), dan to keep,
            bob to goes[0], *rush(bob, "DOG"), dan to goes[1], *rush(dan, "CAT"),
        )

        assertEquals(listOf(0, 0, 1, 1), results.line("Good answers"))
        assertEquals(listOf(0, 0, 1, 0), results.line("Podiums won"))
        assertEquals(listOf(2, 0, 1, 0), results.line("Strikes"))
        assertEquals(listOf(0, 0, 0, 1), results.line("Steals"))
        assertEquals(listOf(null, 250, null, 150), results.line("Fast Money"))
    }
}
