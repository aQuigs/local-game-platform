package com.sqftware.gamenight.games.boggle

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.LetterDie
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Written
import com.sqftware.gamenight.table.imDone
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.letterDice
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoggleTest : GameContract<BoggleState>(Boggle) {
    private val ann = Seat(0)
    private val bea = Seat(1)

    override val seeds = 1L..2L

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    /** With Ann to have shaken, and the lid off. */
    private fun shaken(letters: String = "STAR EINE QTSG XZVU", rules: Rules = Rules.DEFAULT) = Boggle.start(2, rules, seed = 0).copy(shakes = 1, isShaken = true, tray = letterDice(letters))

    private fun BoggleState.write(seat: Seat, vararg words: String) = words.fold(this) { state, word -> Boggle.play(state, seat, Boggle.write.copy(text = word)) }

    private fun BoggleState.say(seat: Seat, move: Move) = Boggle.play(this, seat, move)

    private fun BoggleState.timeUp() = Boggle.timeUp(this)

    private fun BoggleState.paper(seat: Seat) = Boggle.view(this, seat).piles.single { it.id == Boggle.paper }.pieces

    /** It without the word that nobody found, which comes under the last one read. */
    private fun BoggleState.list(seat: Seat) = paper(seat).filterNot { (it as Written).text.startsWith("ALL MISSED") }

    private val BoggleState.points get() = scores.mapKeys { it.key.single() }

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

    @Test
    fun wordsAreWrittenFasterThanTheirPlayerSeesThemOnTheList() {
        val lifted = Match.start(Boggle, players = 2, Rules.DEFAULT, seed = 0).play(ann, Boggle.shake, seen = 0)?.play(ann, Boggle.lift, seen = 1)
        val written = lifted?.play(ann, Boggle.write.copy(text = "STAR"), seen = 2)?.play(ann, Boggle.write.copy(text = "TIN"), seen = 2)

        assertEquals(listOf("STAR", "TIN"), written?.state?.found?.get(ann))
    }

    @Test
    fun eachSeatSeesItsOwnListAloneAndAWordIsOnItOnce() {
        val written = shaken().write(ann, "STAR", "TIN", "STAR").write(bea, "TAR")

        assertEquals(listOf(Written("STAR"), Written("TIN")), written.paper(ann))
        assertEquals(listOf(Written("TAR")), written.paper(bea))
    }

    @Test
    fun everyListIsReadOutInTurnOnceTimeIsUp() {
        val read = shaken().write(ann, "STAR", "TIN").write(bea, "TAR", "STAR").timeUp()

        for (seat in listOf(ann, bea)) {
            assertEquals(listOf(Written("TAR"), Written("STAR", isCrossed = true)), read.paper(seat))
        }
        assertEquals(setOf(bea), Boggle.waitingOn(read, setOf(ann, bea)))
        assertEquals(mapOf(ann to 0, bea to 1), read.points)

        // Bea may have gone, so anyone can go on
        val next = read.say(ann, Boggle.goOnTo(ann))
        assertEquals(listOf(Written("STAR", isCrossed = true), Written("TIN")), next.list(bea))
        assertEquals(mapOf(ann to 1, bea to 1), next.points)
        assertEquals(listOf(nextRound), Boggle.legalMoves(next, ann))
    }

    @Test
    fun noListIsSkippedByTwoWhoGoOnAtOnce() {
        val cal = Seat(2)
        val looking = checkNotNull(Match.start(Boggle, players = 3, Rules.DEFAULT, seed = 0).play(ann, Boggle.shake, seen = 0)?.play(ann, Boggle.lift, seen = 1))
        val read = listOf(ann, bea, cal).fold(looking) { match, seat -> checkNotNull(match.play(seat, Boggle.write.copy(text = "TIN"), match.version)) }.timeUp()
        val next = checkNotNull(read.play(ann, Boggle.goOnTo(cal), read.version))

        assertNull(next.play(bea, Boggle.goOnTo(cal), read.version))
    }

    @Test
    fun whatIsNoWordOrNotInTheTrayIsCrossedOff() {
        // There is but the one A
        val read = shaken().write(ann, "TIN", "STA", "RAT", "ATLAS").timeUp()

        assertEquals(listOf(false, true, false, true), read.list(ann).map { (it as Written).isCrossed })
        assertEquals("Time's up! {0} scores 2. Not words: STA, ATLAS", Boggle.view(read, bea).notice?.text)
        assertEquals(2, read.points[ann])
    }

    @Test
    fun theLongestWordThatNobodyFoundIsToldOnceEveryListIsRead() {
        val read = shaken("STRA REGN SXXX XXXX").write(ann, "STRANGERS", "RAN").write(bea, "RAN").timeUp()

        assertEquals("Time's up! {1} scores 0. Others had RAN", Boggle.view(read, ann).notice?.text)
        assertEquals(listOf(Written("RAN", isCrossed = true)), read.paper(ann))

        assertEquals(listOf(Written("STRANGERS"), Written("RAN", isCrossed = true), Written("ALL MISSED STRANGER")), read.say(ann, Boggle.goOnTo(ann)).paper(bea))
    }

    @Test
    fun longerWordsScoreMore() {
        for ((word, points) in mapOf("RAN" to 1, "STAR" to 0, "RANG" to 1, "RANGE" to 2, "RANGER" to 3, "STRANGE" to 5, "STRANGER" to 11, "STRANGERS" to 11)) {
            assertEquals(word, points, shaken("STRA REGN SXXX XXXX").write(ann, word).timeUp().points[ann])
        }
    }

    @Test
    fun aQIsAQu() = assertEquals(2, shaken("QIXX XETX XXXX XXXX").write(ann, "QUIET").timeUp().points[ann])

    @Test
    fun whoeverIsDoneMayStillFindAWordAndOnceAllAreDoneTimeIsUp() {
        val done = shaken().say(ann, imDone).write(ann, "TIN")
        assertEquals(listOf(Boggle.write), Boggle.legalMoves(done, ann))
        assertEquals(setOf(bea), Boggle.waitingOn(done, setOf(ann, bea)))

        val over = done.say(bea, imDone)
        assertEquals(emptyList<Move>(), Boggle.legalMoves(over, ann))
        assertEquals(Duration.ZERO, Boggle.timer(over))
        assertEquals(1, over.timeUp().points[ann])
    }

    @Test
    fun aRoundWithNoWordsIsFollowedByAnother() {
        val none = shaken().timeUp()
        assertEquals(Notice("Time's up! Nobody found a word", sound = Sound.TIME_UP), Boggle.view(none, bea).notice)
        assertEquals(listOf(Written("ALL MISSED ANGSTIEST")), none.paper(bea))

        val next = none.say(ann, nextRound)
        assertEquals(listOf(Boggle.shake), Boggle.legalMoves(next, bea))
        assertNull(Boggle.timer(next))
    }

    @Test
    fun theFirstToEnoughPointsWinsOnceEveryListIsRead() {
        val near = shaken().copy(scores = mapOf(setOf(ann) to 49, setOf(bea) to 50)).write(ann, "STAR", "TIN").write(bea, "RAT").timeUp()
        val over = near.say(bea, Boggle.goOnTo(ann)).say(ann, Boggle.finish)

        assertEquals(listOf(setOf(ann, bea)), Boggle.outcome(over)?.places)
    }

    @Test
    fun oneRoundMayBeAll() {
        val over = shaken(rules = Rules.DEFAULT.with(Boggle.pointsOption, 0)).write(ann, "TIN").timeUp().say(ann, Boggle.finish)

        assertEquals(listOf(setOf(ann), setOf(bea)), Boggle.outcome(over)?.places)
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
        val first = alone.write(ann, "TIN").timeUp()
        assertEquals(listOf(Written("TIN"), Written("YOU MISSED ANGSTIEST")), first.paper(ann))
        assertEquals("", Boggle.view(first, ann).ask)

        val over = first.say(ann, nextRound).copy(tray = alone.tray).write(ann, "STAR").timeUp().say(ann, Boggle.finish)
        assertEquals(Notice("You end with a score of 50 after 2 rounds"), Boggle.view(over, ann).notice)
        assertEquals(listOf(setOf(ann)), Boggle.outcome(over)?.places)
    }
}
