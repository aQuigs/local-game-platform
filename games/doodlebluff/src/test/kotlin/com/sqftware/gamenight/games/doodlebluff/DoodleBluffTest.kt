package com.sqftware.gamenight.games.doodlebluff

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sketch
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.imDone
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.notDone
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DoodleBluffTest : GameContract<DoodleState>(DoodleBluff) {
    override val seeds = 1L..2L

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cat = Seat(2)
    private val dee = Seat(3)

    private fun dealt(players: Int = 4, rules: Rules = Rules.DEFAULT) = DoodleBluff.start(players, rules, seed = 1)

    /** With Ann's drawing to look at. */
    private fun shown(players: Int = 4) = dealt(players).copy(stage = Stage.WRITE)

    private fun DoodleState.say(seat: Seat, move: Move) = DoodleBluff.play(this, seat, move)

    private fun DoodleState.write(seat: Seat, title: String) = say(seat, DoodleBluff.write.copy(text = title.uppercase()))

    private fun DoodleState.pick(seat: Seat, title: String) = say(seat, DoodleBluff.pick(titles.indexOfFirst { it.words == title }, ann))

    private fun DoodleState.allWritten() = write(bea, "a sad moose").write(cat, "two hats").write(dee, "my aunt")

    private val DoodleState.real get() = prompts[at].title

    /** With a title for Ann's drawing by each of seven others. */
    private fun sevenWritten() = (seats(8) - ann).fold(shown(players = 8)) { state, seat -> state.write(seat, "cow number " + "x".repeat(seat.index)) }

    private val DoodleState.added get() = titles.filter { !it.isReal && it.writers.isEmpty() }.map { it.words }

    private fun DoodleState.read() = DoodleBluff.settled(this)

    private fun DoodleState.view(seat: Seat) = DoodleBluff.view(this, seat)

    private fun DoodleState.sheet(seat: Seat) = view(seat).piles.single { it.kind == PieceKind.STRIP }

    private fun DoodleState.strips(seat: Seat) = sheet(seat).pieces.map { it as Phrase }

    private fun DoodleState.points() = scores.values.toList()

    private fun DoodleState.movers() = seats(scores.size).filter { DoodleBluff.legalMoves(this, it).isNotEmpty() }

    @Test
    fun whoeverWatchesIsNotToldTheTitleOfADrawing() {
        for (stage in listOf(Stage.TITLE, Stage.DRAW, Stage.WRITE)) {
            val dealt = dealt().copy(stage = stage)
            val (one, other) = listOf(dealt, dealt.copy(prompts = dealt.prompts.reversed())).map { DoodleBluff.watched(it, TableView(emptyList())) }

            assertEquals("$stage", one, other)
        }
    }

    @Test
    fun everyTitleIsWhatAPlayerCouldHaveTyped() {
        for (title in (Titles.everyday + Titles.adult).flatten()) {
            assertTrue(title, DoodleBluff.write.covers(DoodleBluff.write.copy(text = title.uppercase())) && title == title.lowercase())
        }
    }

    @Test
    fun noTwoTitlesAreAlikeAndEachHasThreeThatADrawingOfItCouldPassFor() {
        val families = Titles.everyday + Titles.adult

        assertEquals(emptyList<String>(), families.flatten().groupBy { it.replace(" ", "") }.values.filter { it.size > 1 }.map { "$it" })
        assertEquals(setOf(4), families.map { it.size }.toSet())
    }

    @Test
    fun titlesAreOfEveryLength() {
        for (titles in listOf(Titles.everyday, Titles.adult).map { it.flatten() }) {
            assertTrue(titles.count { it.length <= 12 } > titles.size / 5)
            assertTrue(titles.count { it.length in 13..40 } > titles.size / 5)
            assertTrue(titles.count { it.length > 40 } > titles.size / 10)
        }
    }

    @Test
    fun adultTitlesAreHalfOfThemAndOnlyWhereTheHouseRuleSaysSo() {
        val adult = Titles.adult.flatten().toSet()
        fun count(rules: Rules) = dealt(players = 8, rules).prompts.count { it.title in adult }

        assertEquals(0, count(Rules.DEFAULT))
        assertEquals(8, count(Rules.DEFAULT.with(DoodleBluff.adultOption, true)))
    }

    @Test
    fun everyoneDrawsAtOnceOnASheetOfTheirOwnThatOnlyTheySee() {
        val drawing = dealt().copy(stage = Stage.DRAW)

        assertEquals(seats(4).map { it.index }, seats(4).map { drawing.view(it).draws })
        for (seat in seats(4)) {
            assertEquals(setOf(seat.index), drawing.view(seat).sketches)
            assertEquals(listOf(drawing.prompts[seat.index].title), drawing.strips(seat).map { it.words })
        }
    }

    @Test
    fun theDrawingsAreLookedAtOnceAllAreDone() {
        val waiting = seats(3).fold(dealt().copy(stage = Stage.DRAW)) { state, seat -> state.say(seat, imDone) }
        assertNull(waiting.view(ann).draws)
        assertEquals(setOf(dee), DoodleBluff.waitingOn(waiting, waiting.movers().toSet()))

        val looking = waiting.say(dee, imDone).read()
        assertEquals(Stage.WRITE, looking.stage)
        assertEquals(listOf(listOf(Sketch(0, pens = DoodleBluff.pens))), seats(4).map { looking.view(it).piles.first().pieces }.distinct())
    }

    @Test
    fun whoeverIsDoneCanTakeItBackUntilTheDrawingsAreLookedAt() {
        for (done in listOf(listOf(ann), seats(4))) {
            val waiting = done.fold(dealt().copy(stage = Stage.DRAW)) { state, seat -> state.say(seat, imDone) }
            val again = waiting.say(ann, notDone)

            assertEquals(ann.index, again.view(ann).draws)
            assertEquals(Stage.DRAW, again.read().stage)
            assertEquals(waiting, again.say(ann, imDone))
        }
    }

    @Test
    fun allTheTimeToWriteIsLeftHoweverLongTheyDrew() {
        for (time in DoodleBluff.timeOption.choices) {
            val dealt = Match.start(DoodleBluff, players = 3, Rules.DEFAULT.with(DoodleBluff.timeOption, time), seed = 1)
            val writing = listOf(DoodleBluff.start, imDone).flatMap { move -> seats(3).map { it to move } }.fold(dealt) { match, (seat, move) -> checkNotNull(match.play(seat, move, match.version)) }.settled()

            assertEquals(Stage.WRITE, writing.state.stage)
            assertEquals("$time", writing.version, writing.timerSince)
        }
    }

    @Test
    fun whoeverWritesTheRealTitleHasToThinkAgainAndNobodyElseIsTold() {
        val state = shown()
        val close = state.write(bea, "the ${state.real}")

        assertEquals(listOf(bea, cat, dee), close.movers())
        assertTrue(checkNotNull(close.view(bea).notice).text.contains("too close"))
        assertEquals(state.view(cat), close.view(cat))
        assertEquals(setOf(bea), close.write(bea, "a sad moose").written.keys)
    }

    @Test
    fun titlesMadeUpAndTheRealOneLookAlike() {
        val picking = shown().allWritten()

        assertEquals(6, picking.titles.size)
        assertTrue(picking.titles.map { it.words }.containsAll(listOf(picking.real, "a sad moose", "two hats", "my aunt")))
        // To the artist, who wrote none of them
        assertEquals(setOf("" to picking.strips(ann).first().paper), picking.strips(ann).map { it.lead to it.paper }.toSet())
    }

    @Test
    fun theAppAlwaysAddsATitleOfItsOwn() = assertEquals(1, sevenWritten().added.size)

    @Test
    fun aLineOfTitlesComesBackOnlyOnceAllTheOthersHave() {
        val lines = Titles.everyday.map { it.first() }
        val had = lines.drop(8)

        assertEquals(lines.take(8).toSet(), DoodleBluff.drew(DoodleBluff.start(players = 4, Rules.DEFAULT, seed = 1, had)).toSet())
    }

    @Test
    fun nobodyPicksTheirOwnTitle() {
        val picking = shown().allWritten()
        val own = picking.titles.indexOfFirst { bea in it.writers }

        assertFalse(DoodleBluff.pick(own, ann) in DoodleBluff.legalMoves(picking, bea))
        assertEquals(5, DoodleBluff.legalMoves(picking, bea).count { it is Move.Play })
        assertEquals("Yours", picking.strips(bea)[own].lead)
    }

    @Test
    fun anyoneLikesAnyTitleButTheirOwnWithoutTheGameWaitingForIt() {
        val picking = shown().allWritten()
        val own = picking.titles.indexOfFirst { bea in it.writers }
        fun DoodleState.likable(seat: Seat) = DoodleBluff.legalMoves(this, seat).filterIsInstance<Move.Like>().map { it.position }

        assertEquals(picking.titles.indices.toList(), picking.likable(ann))
        assertEquals(picking.titles.indices - own, picking.likable(bea))

        val picked = picking.pick(bea, "two hats")
        assertEquals(picking.titles.indices - own, picked.likable(bea))
        assertEquals(setOf(cat, dee), DoodleBluff.waitingOn(picked, picked.movers().toSet()))
    }

    @Test
    fun likesAreToldOnceAllHavePickedAndScoreNothing() {
        val picking = shown().allWritten()
        val hats = picking.titles.indexOfFirst { it.words == "two hats" }
        fun DoodleState.like(seat: Seat, isLiked: Boolean = true) = say(seat, DoodleBluff.like(hats).copy(isLiked = isLiked))

        val liked = picking.like(ann).like(bea).like(dee).like(dee, isLiked = false)
        assertEquals(setOf(hats), liked.sheet(bea).liked)
        assertEquals("nobody else is told", picking.view(cat), liked.view(cat))

        fun DoodleState.picked() = pick(bea, real).pick(cat, real).pick(dee, real)
        assertEquals(mapOf(hats to 2), liked.picked().sheet(cat).likes)
        assertEquals(picking.picked().read().points(), liked.picked().read().points())
        assertEquals(mapOf(cat to 2), liked.picked().read().liked)
        assertEquals("as in a game from before there were likes", emptyMap<Seat, Int>(), picking.picked().read().liked)
    }

    @Test
    fun theEndSaysWhoseTitlesWereLikedMost() {
        val over = shown().copy(stage = Stage.OVER)
        fun said(vararg liked: Pair<Seat, Int>) = checkNotNull(over.copy(liked = mapOf(*liked)).view(ann).notice).text

        assertFalse("liked" in said())
        assertTrue(said(bea to 2, cat to 1).endsWith(". ${bea.named} had the best-liked titles"))
        assertTrue(said(bea to 2, cat to 2).endsWith(". ${bea.named} and ${cat.named} had the best-liked titles"))
    }

    @Test
    fun twoWhoThinkOfTheSameTitleShareItAndItsPoints() {
        val picking = shown().write(bea, "a sad moose").write(cat, "sad moose").write(dee, "my aunt")
        assertEquals(setOf(bea, cat), picking.titles.single { it.words == "a sad moose" }.writers)

        val scored = picking.pick(bea, "my aunt").pick(cat, "my aunt").pick(dee, "a sad moose").read()
        assertEquals(listOf(0, 1, 1, 2), scored.points())
    }

    @Test
    fun findingTheRealTitleIsWorthTwoPointsAndAPointToTheArtist() {
        val picking = shown().allWritten()
        val scored = picking.pick(bea, picking.real).pick(cat, picking.real).pick(dee, "two hats").read()

        assertEquals(Stage.SCORED, scored.stage)
        assertEquals(listOf(2, 2, 2 + 1, 0), scored.points())
    }

    @Test
    fun noMoreThanThreeNamesAreToldAtOnce() {
        fun found(count: Int) = (seats(8) - ann).fold(sevenWritten()) { state, seat -> state.pick(seat, if (seat.index <= count) state.real else state.added.first()) }.read().view(ann).notice?.text

        val (b, c, d) = listOf(bea, cat, dee).map { it.named }
        assertEquals(listOf("$b", "$b and $c", "$b, $c, and $d", "$b, $c, and 2 others"), (1..4).map { checkNotNull(found(it)).removeSuffix(" found the real title!") })
    }

    @Test
    fun aTitleThatTheAppAddedScoresForNobody() {
        val picking = shown().allWritten()

        assertEquals(listOf(0, 0, 0, 0), listOf(bea, cat, dee).fold(picking) { state, seat -> state.pick(seat, state.added.first()) }.read().points())
    }

    @Test
    fun whoeverTakesTooLongIsPlayedOnWithout() {
        val picking = DoodleBluff.timeUp(shown().write(bea, "a sad moose"))
        assertEquals(Stage.PICK, picking.stage)
        assertEquals(5, picking.titles.size)

        assertEquals(listOf(0, 1, 0, 0), DoodleBluff.timeUp(picking.pick(cat, "a sad moose")).read().points())
    }

    @Test
    fun theRealTitleIsReadLastAndNothingTellsOfItBefore() {
        val picking = shown().allWritten()
        val voted = picking.pick(bea, "two hats").pick(cat, picking.real).pick(dee, picking.real)
        val first = checkNotNull(DoodleBluff.onward(voted))

        assertEquals(listOf("two hats"), first.strips(ann).filter { it.lead.isNotEmpty() }.map { it.words })
        assertEquals(Stage.SCORED, checkNotNull(DoodleBluff.onward(first)).stage)
    }
}
