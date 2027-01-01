package com.sqftware.gamenight.games.boggle

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.LetterDie
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Written
import com.sqftware.gamenight.table.imDone
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.letterDice
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoggleTest : GameContract<BoggleState>(Boggle) {
    private val ann = Seat(0)
    private val bea = Seat(1)

    override val seeds = 1L..3L

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    /** With Ann to have shaken, and the lid off. */
    private fun shaken(letters: String = "STAR EINE QTSG XZVU", rules: Rules = Rules.DEFAULT) = Boggle.start(2, rules, seed = 0).copy(shakes = 1, isShaken = true, tray = letterDice(letters))

    private fun BoggleState.write(seat: Seat, vararg words: String) = words.fold(this) { state, word -> Boggle.play(state, seat, Boggle.write.copy(text = word)) }

    private fun BoggleState.say(seat: Seat, move: Move) = Boggle.play(this, seat, move)

    /** Every moment of the words being read out, from when time is up until all of them have been. */
    private fun BoggleState.reading() = generateSequence(Boggle.timeUp(this), Boggle::onward).toList()

    private fun BoggleState.readOut() = reading().last()

    private fun BoggleState.paper(seat: Seat) = Boggle.view(this, seat).pile(Boggle.paper)?.pieces

    private fun BoggleState.strip() = Boggle.view(this, ann).pile(Boggle.readOut)?.pieces?.single()

    private fun BoggleState.points() = Boggle.view(this, ann).facts.filter { it.label == "Points" }.map { it.value }

    @Test
    fun theLettersAreSeenOnceTheTrayHasBeenShakenAndItsLidIsOff() {
        val dealt = Boggle.start(2, Rules.DEFAULT, seed = 0)
        assertEquals(listOf(listOf(Boggle.shake), emptyList()), listOf(ann, bea).map { Boggle.legalMoves(dealt, it) })

        val shaken = dealt.say(ann, Boggle.shake).say(ann, Boggle.shake)
        assertTrue(Boggle.view(shaken, ann).piles.first().pieces.all { it == null })
        assertNull(Boggle.timer(shaken))

        val lifted = shaken.say(ann, Boggle.lift)
        assertEquals(16, Boggle.view(lifted, bea).piles.first().pieces.filterIsInstance<LetterDie>().size)
        assertEquals(3.minutes, Boggle.timer(lifted))
    }

    @Test
    fun everyoneSeesTheLettersTurnedAlikeOrAllRightSideUp() {
        fun turns(rules: Rules): Set<Int> {
            val lifted = Boggle.start(2, rules, seed = 0).say(ann, Boggle.shake).say(ann, Boggle.lift)
            val (anns, beas) = listOf(ann, bea).map { Boggle.view(lifted, it).pile(Boggle.tray)?.pieces }

            assertEquals(anns, beas)
            return lifted.tray.mapTo(mutableSetOf()) { it.turns }
        }

        assertEquals(setOf(0, 1, 2, 3), turns(Rules.DEFAULT))
        assertEquals(setOf(0), turns(Rules.DEFAULT.with(Boggle.uprightOption, true)))
    }

    /** With the lid off since version 2, and [words] written by Ann who has yet to see any of them on her list. */
    private fun written(vararg words: String) = checkNotNull(words.fold(Match.start(Boggle, players = 2, Rules.DEFAULT, seed = 0).play(ann, Boggle.shake, seen = 0)?.play(ann, Boggle.lift, seen = 1)) { match, word -> match?.play(ann, Boggle.write.copy(text = word), seen = 2) })

    @Test
    fun aWordIsTakenOffItsPlayersListAloneAndIsNotReadOut() {
        val removed = shaken().write(ann, "STAR", "STA", "TIN").write(bea, "STAR").say(ann, Boggle.remove(0))

        assertEquals(listOf(Written("STA"), Written("TIN")), removed.paper(ann))
        assertEquals(listOf(Written("STAR")), removed.paper(bea))
        assertEquals(listOf("0 (+1)", "0 (+1)"), removed.readOut().points())
        assertEquals(listOf(Written("STA"), Written("TIN"), Written("STAR")), removed.write(ann, "STAR").paper(ann))
    }

    @Test
    fun aSecondTapOnRemoveTakesNoOtherWordOff() {
        val listed = written("STAR", "TIN", "RAT")
        val removed = checkNotNull(listed.play(ann, Boggle.remove(0), listed.version))

        assertNull(removed.play(ann, Boggle.remove(0), listed.version))
        assertEquals(listOf("TIN", "RAT"), removed.state.found[ann])
    }

    @Test
    fun wordsAreWrittenAndTakenOffFasterThanTheirPlayerSeesTheList() {
        val listed = written("STAR", "TIN")
        val written = listed.play(ann, Boggle.remove(1), listed.version)?.play(ann, Boggle.write.copy(text = "RAT"), listed.version)
        val done = written?.play(ann, imDone, listed.version)

        assertEquals(listOf("STAR", "RAT"), done?.state?.found?.get(ann))
        assertEquals(setOf(ann), done?.state?.done)
    }

    @Test
    fun aMadeUpWordCostsAllWhoWroteItWhatTheRulesSay() {
        val reading = shaken(rules = Rules.DEFAULT.with(Boggle.penaltyOption, 2)).write(ann, "STA", "TIN").write(bea, "STA", "RAT", "TAR", "RATS").reading()

        assertEquals(Phrase("STA", "{0} and {1}: not a word, −2 points", Paper.RED, isCrossed = true), reading[3].strip())
        assertEquals(listOf("0 (−1)", "0 (+1)"), reading.last().points())
        assertEquals(listOf("−1", "1"), reading.last().say(ann, nextRound).points())
    }

    @Test
    fun whereOnlyRealWordsStayAMadeUpOneIsCrossedOffAtOnceAndGoneWithTheNext() {
        val rules = Rules.DEFAULT.with(Boggle.realOption, true)
        val tried = shaken(rules = rules).write(ann, "STAR", "STA")

        assertEquals(listOf(Written("STAR"), Written("STA", isCrossed = true)), tried.paper(ann))
        assertEquals(Notice("STA isn't a word", sound = Sound.KNOCK), Boggle.view(tried, ann).notice)
        assertNull("nobody else is told", Boggle.view(tried, bea).notice)
        assertEquals("no time is lost for it", Duration.ZERO, Boggle.timeLost(tried, ann))
        assertEquals("ATLAS isn't in the tray", Boggle.view(tried.write(ann, "ATLAS"), ann).notice?.text)

        val next = tried.write(ann, "TIN")
        assertEquals(listOf(Written("STAR"), Written("TIN")), next.paper(ann))
        assertNull(Boggle.view(next, ann).notice)
        assertEquals("one that is there as time is up is not read out", listOf("STAR"), tried.readOut().finds?.map { it.word })
    }

    @Test
    fun aMadeUpWordCostsItsPlayerAloneTimeAndOnlyOnce() {
        val rules = Rules.DEFAULT.with(Boggle.secondsOption, 5)
        val tried = shaken(rules = rules).write(ann, "STAR", "STA")

        assertEquals("STA isn't a word: 5 seconds lost", Boggle.view(tried, ann).notice?.text)
        assertEquals(listOf(5.seconds, Duration.ZERO), listOf(ann, bea).map { Boggle.timeLost(tried, it) })
        assertEquals(listOf("STA isn't a word", 5.seconds), tried.write(ann, "STA").let { listOf(Boggle.view(it, ann).notice?.text, Boggle.timeLost(it, ann)) })
        assertEquals(10.seconds, Boggle.timeLost(tried.write(ann, "TAS"), ann))
        assertEquals("it is read out, as not only real words are", listOf("STA", "STAR"), tried.readOut().finds?.map { it.word })
    }

    @Test
    fun whatIsKnownToBeNoWordStaysOnTheListAndIsToldOfNoMore() {
        val tried = shaken(rules = Rules.DEFAULT.with(Boggle.secondsOption, 5)).write(ann, "STA", "TIN")
        assertEquals(listOf(Boggle.remove(1), Boggle.write, imDone), Boggle.legalMoves(tried, ann))

        val removed = tried.say(ann, Boggle.remove(1))
        assertEquals(listOf(Written("STA", isCrossed = true)), removed.paper(ann))
        assertNull(Boggle.view(removed, ann).notice)
    }

    @Test
    fun whoeverWatchesIsNotToldThatEveryoneMadeUpTheSameWord() {
        val told = shaken(rules = Rules.DEFAULT.with(Boggle.realOption, true)).write(ann, "STA").write(bea, "STA")

        assertNull(Boggle.matchFrom(told, players = 2).watching.view.notice)
    }

    @Test
    fun whoseverTimeIsUpFirstWatchesUntilEveryoneElsesIsOrTheyAreDone() {
        val tried = shaken(rules = Rules.DEFAULT.with(Boggle.secondsOption, 5)).write(ann, "TIN", "STA")
        val out = Boggle.timeUpFor(tried, ann)

        assertEquals(emptyList<Move>(), Boggle.legalMoves(out, ann))
        assertEquals(Notice("Your time is up", sound = Sound.TIME_UP), Boggle.view(out, ann).notice)
        assertEquals(listOf(false, true), listOf(ann, bea).map { Boggle.showsTimerTo(out, it) })
        assertEquals(3.minutes, Boggle.timer(out))

        assertEquals(Duration.ZERO, Boggle.timer(out.write(bea, "TAR").say(bea, imDone)))
        assertEquals(Duration.ZERO, Boggle.timer(Boggle.timeUpFor(out, bea)))
        assertEquals("with the time of everyone else starting over", listOf(Boggle.remove(0), Boggle.write, imDone), Boggle.legalMoves(Boggle.resumed(out), ann))
    }

    @Test
    fun nobodyHasTheMostWhereMadeUpWordsCostMoreThanTheRestScore() {
        val round = shaken(rules = Rules.DEFAULT.with(Boggle.penaltyOption, 1)).write(ann, "STA").write(bea, "STA").readOut()

        assertEquals("Nobody scores this round", Boggle.view(round, ann).notice?.text)
    }

    @Test
    fun eachSeatSeesItsOwnListAloneAndAWordIsOnItOnce() {
        val written = shaken().write(ann, "STAR", "TIN", "STAR").write(bea, "TAR")

        assertEquals(listOf(Written("STAR"), Written("TIN")), written.paper(ann))
        assertEquals(listOf(Written("TAR")), written.paper(bea))
    }

    @Test
    fun everyWordComesUpWithWhoFoundItAndIsThenScoredOrCrossedOut() {
        val reading = shaken().write(ann, "STAR", "TIN", "STA").write(bea, "TAR", "STAR").reading()

        assertEquals(
            listOf(
                Phrase("STA", "{0}", Paper.YELLOW),
                Phrase("STA", "{0}: not a word", Paper.RED, isCrossed = true),
                Phrase("TAR", "{1}", Paper.YELLOW),
                Phrase("TAR", "{1}: 1 point", Paper.GREEN),
                Phrase("TIN", "{0}", Paper.YELLOW),
                Phrase("TIN", "{0}: 1 point", Paper.GREEN),
                Phrase("STAR", "{0} and {1}", Paper.YELLOW),
                Phrase("STAR", "{0} and {1} both have it", Paper.WHITE, isCrossed = true),
                Phrase("ANGSTIEST", "Everyone missed this one", Paper.BLUE),
            ),
            reading.map { it.strip() },
        )
        for (moment in reading) assertEquals((moment.strip() as Phrase).words, Boggle.view(moment, bea).pile(Boggle.tray)?.tally)
    }

    @Test
    fun aRoundIsAddedUpAsItIsReadOutAndToTheScoresOnceItIsOver() {
        val reading = shaken().write(ann, "TIN").write(bea, "TAR").reading()

        assertEquals(listOf(listOf("0 (+0)", "0 (+0)"), listOf("0 (+0)", "0 (+1)"), listOf("0 (+0)", "0 (+1)"), listOf("0 (+1)", "0 (+1)"), listOf("0 (+1)", "0 (+1)")), reading.map { it.points() })
        assertEquals("{0} and {1} have the most this round: 1", Boggle.view(reading.last(), ann).notice?.text)
        assertEquals(listOf("1", "1"), reading.last().say(ann, nextRound).points())
    }

    @Test
    fun eachPlayersOwnWordsAreCrossedOffTheirListAsTheyAreReadOut() {
        val reading = shaken().write(ann, "STAR", "STA").write(bea, "STAR", "TAR").reading()

        assertEquals(listOf(Written("STAR"), Written("STA")), reading.first().paper(ann))
        assertEquals(listOf(Written("STAR"), Written("STA", isCrossed = true)), reading[1].paper(ann))
        assertEquals(listOf(Written("STAR", isCrossed = true), Written("STA", isCrossed = true)), reading.last().paper(ann))
        assertEquals(listOf(Written("STAR", isCrossed = true), Written("TAR")), reading.last().paper(bea))
    }

    @Test
    fun onlyWhatIsNoWordIsJeeredAt() {
        // There is but the one A, so ATLAS is not in the tray
        val reading = shaken().write(ann, "STA", "TIN", "ATLAS").write(bea, "TIN").reading()
        val jeers = reading.mapNotNull { Boggle.view(it, bea).notice?.takeIf { said -> said.sound == Sound.JEER }?.text }

        assertEquals(listOf("STA?", "ATLAS?"), jeers.map { it.substringBefore(' ') })
        assertEquals(listOf("0 (+0)", "0 (+0)"), reading.last().points())
    }

    @Test
    fun aLongRoundIsReadOutFasterAndNothingIsTouchedUntilItIsOver() {
        val few = shaken().write(ann, "TIN").reading()
        val many = shaken().write(ann, *('A'..'Z').flatMap { one -> listOf("${one}AB", "${one}CD") }.toTypedArray()).reading()

        assertTrue(Boggle.pause(many[2]) < Boggle.pause(few[1]))
        assertTrue(many.dropLast(1).fold(Duration.ZERO) { sum, moment -> sum + Boggle.pause(moment) } < 2.minutes)
        assertEquals(listOf(nextRound), Boggle.legalMoves(few.last(), bea))
    }

    @Test
    fun theLongestWordThatNobodyFoundIsToldLast() {
        val round = shaken("STRA REGN SXXX XXXX").write(ann, "STRANGERS", "RAN").write(bea, "RAN")

        assertEquals(Phrase("STRANGER", "Everyone missed this one", Paper.BLUE), round.readOut().strip())
    }

    @Test
    fun longerWordsScoreMore() {
        for ((word, points) in mapOf("RAN" to 1, "STAR" to 0, "RANG" to 1, "RANGE" to 2, "RANGER" to 3, "STRANGE" to 5, "STRANGER" to 11, "STRANGERS" to 11)) {
            assertEquals(word, "0 (+$points)", shaken("STRA REGN SXXX XXXX").write(ann, word).readOut().points().first())
        }
    }

    @Test
    fun aQIsAQu() = assertEquals("0 (+2)", shaken("QIXX XETX XXXX XXXX").write(ann, "QUIET").readOut().points().first())

    @Test
    fun whoeverIsDoneMayStillFindAWordAndOnceAllAreDoneTimeIsUp() {
        val done = shaken().say(ann, imDone).write(ann, "TIN")
        assertEquals(listOf(Boggle.remove(0), Boggle.write), Boggle.legalMoves(done, ann))
        assertEquals(setOf(bea), Boggle.waitingOn(done, setOf(ann, bea)))

        val over = done.say(bea, imDone)
        assertEquals(emptyList<Move>(), Boggle.legalMoves(over, ann))
        assertEquals(Duration.ZERO, Boggle.timer(over))
        assertEquals("0 (+1)", over.readOut().points().first())
    }

    @Test
    fun aRoundWithNoWordsIsFollowedByAnother() {
        val none = shaken().reading().single()
        assertEquals(Notice("Time's up! Nobody found a word", sound = Sound.TIME_UP), Boggle.view(none, bea).notice)
        assertEquals(Phrase("ANGSTIEST", "Everyone missed this one", Paper.BLUE), none.strip())

        val next = none.say(ann, nextRound)
        assertEquals(listOf(Boggle.shake), Boggle.legalMoves(next, bea))
        assertNull(Boggle.timer(next))
    }

    @Test
    fun theFirstToEnoughPointsWinsOnceEveryWordIsReadOut() {
        val near = shaken().copy(scores = mapOf(setOf(ann) to 49, setOf(bea) to 50)).write(ann, "STAR", "TIN").write(bea, "RAT").readOut()
        val over = near.say(ann, Boggle.finish)

        assertEquals(listOf(setOf(ann, bea)), Boggle.outcome(over)?.places)
    }

    @Test
    fun oneRoundMayBeAll() {
        val over = shaken(rules = Rules.DEFAULT.with(Boggle.pointsOption, 0)).write(ann, "TIN").readOut().say(ann, Boggle.finish)

        assertEquals(listOf(setOf(ann), setOf(bea)), Boggle.outcome(over)?.places)
    }

    @Test
    fun oneRoundIsAllThoughNobodyScoresInIt() {
        val rules = Rules.DEFAULT.with(Boggle.pointsOption, Boggle.ONE_ROUND).with(Boggle.penaltyOption, 1)
        val over = shaken(rules = rules).write(ann, "STA").write(bea, "STA", "XZV").readOut().say(ann, Boggle.finish)

        assertEquals(listOf(setOf(ann), setOf(bea)), Boggle.outcome(over)?.places)
        assertEquals("Points −1", Boggle.view(over, bea).scoreOf(setOf(ann)))
    }

    @Test
    fun theStatsCountEveryWordOnce() {
        val oneRound = Rules.DEFAULT.with(Boggle.pointsOption, Boggle.ONE_ROUND)
        val results = Boggle.results(shaken(rules = oneRound).write(ann, "TIN", "STAR", "STA").write(bea, "STAR"), players = 2, null, ann to Boggle.finish, bea to Boggle.finish, rules = oneRound)

        assertEquals(listOf(3, 1), results.line("Words found"))
        assertEquals(listOf(1, 0), results.line("Words that count"))
        assertEquals(listOf(1, 0), results.line("Not words"))
        assertEquals(listOf(3, null), results.line("Longest word"))
        assertEquals(listOf(1, null), results.line("Best round"))
    }

    @Test
    fun aWordWrittenAsTimeRunsOutIsTooLate() {
        val match = generateSequence(Match.start(Boggle, 2, Rules.DEFAULT, seed = 0)) { it.play(ann, if (it.version == 0) Boggle.shake else Boggle.lift, it.version) }.elementAt(2)
        val found = checkNotNull(match.play(ann, Boggle.write.copy(text = "TIN"), match.version))

        assertFalse(found.timeUp().accepts(bea, Boggle.write.copy(text = "TIN"), found.version))
    }

    @Test
    fun aPlayerAloneScoresEveryWordAndIsToldInHowManyRounds() {
        val alone = shaken().copy(scores = mapOf(setOf(ann) to 48), shaker = ann)
        val first = alone.write(ann, "TIN").readOut()
        assertEquals(Phrase("ANGSTIEST", "You missed this one", Paper.BLUE), first.strip())
        assertEquals("{0} scores 1", Boggle.view(first, ann).notice?.text)

        val over = first.say(ann, nextRound).copy(tray = alone.tray).write(ann, "STAR").readOut().say(ann, Boggle.finish)
        assertEquals(Notice("You end with a score of 50 after 2 rounds"), Boggle.view(over, ann).notice)
        assertEquals(listOf(setOf(ann)), Boggle.outcome(over)?.places)
    }
}
