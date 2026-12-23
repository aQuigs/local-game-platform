package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.games.dominoes.AllFives.hand
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.DominoLine
import com.sqftware.gamenight.table.DominoLine.Companion.DOWN
import com.sqftware.gamenight.table.DominoLine.Companion.LEFT
import com.sqftware.gamenight.table.DominoLine.Companion.RIGHT
import com.sqftware.gamenight.table.DominoLine.Companion.START
import com.sqftware.gamenight.table.DominoLine.Companion.UP
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.dominoes
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Test

class AllFivesTest : DrawGameContract(AllFives) {
    private val dan = Seat(3)

    /** Ann's turn, at a line of [tiles] played from left to right. */
    private fun turn(tiles: String, vararg hands: String, undrawn: String = "", rules: Rules = Rules.DEFAULT): DominoesState {
        val state = AllFives.deal(hands.map(::dominoes), dominoes(undrawn), rules, winner = ann)

        return state.copy(line = dominoes(tiles).fold(state.line) { line, tile -> line.adding(tile, RIGHT) })
    }

    private fun DominoesState.shownScore(seat: Seat) = AllFives.view(this, seat).facts.first { it.label == "Score" && seat in it.seats }.value

    @Test
    fun everyoneGetsSevenTilesOrFiveWhereFourPlayAsPartners() {
        val dealt = AllFives.players.associateWith { players -> AllFives.start(players, Rules.DEFAULT, seed = 1) }

        assertEquals(mapOf(2 to listOf(7, 7), 3 to listOf(7, 7, 7), 4 to listOf(5, 5, 5, 5)), dealt.mapValues { (_, state) -> state.hands.values.map { it.size } })
        assertEquals(setOf(setOf(ann, cat), setOf(bob, dan)), dealt.getValue(4).scores.keys)
    }

    @Test
    fun theHighestDoubleStartsTheFirstHandAndScoresAsAnyTileDoes() {
        val state = AllFives.deal(listOf("6-5 1-1", "5-5 6-4").map(::dominoes))
        assertEquals(listOf(emptyList(), listOf(playing(bob, 0, START))), listOf(ann, bob).map { state.moves(it) })

        val started = state.play(bob, 0, START)
        assertEquals(10 to Notice("plays 5-5 for 10", bob), started.score(bob) to started.notice)
    }

    @Test
    fun whoCanPlayMayDrawFirstWhereThatIsAllowed() {
        val anyway = Rules.DEFAULT.with(AllFives.anywayOption, true)
        val state = turn("4-2", "2-1 0-0", "6-6", undrawn = "3-0", rules = anyway)
        assertEquals(listOf(playing(ann, 0, RIGHT), drawing(ann)), state.moves(ann))
        assertEquals("until none are left", listOf(playing(ann, 0, RIGHT)), state.make(ann, drawing(ann)).moves(ann))

        assertEquals("not in place of the first tile", listOf(goingOut(ann, START)), turn("", "2-1", "6-6", undrawn = "3-0", rules = anyway).moves(ann))
    }

    @Test
    fun aTileScoresTheOpenEndsOnlyWhereTheyAreAMultipleOfFive() {
        val state = turn("4-2", "2-1 3-2", "6-6", undrawn = "0-0")

        assertEquals(listOf(5, 0), listOf(state.play(ann, 0, RIGHT), state.play(ann, 1, RIGHT)).map { it.score(ann) })
        assertEquals(listOf("0 (+5)", "0"), listOf(state.play(ann, 0, RIGHT), state.play(ann, 1, RIGHT)).map { it.shownScore(ann) })
        assertEquals(Notice("plays 3-2", ann), state.play(ann, 1, RIGHT).notice)
    }

    @Test
    fun whatWasScoredIsShownUntilTheNextMove() {
        val scored = turn("4-2", "2-1 3-2", "6-6 1-0", undrawn = "0-0").play(ann, 0, RIGHT)

        assertEquals("5", scored.play(bob, 1, RIGHT).shownScore(ann))
    }

    @Test
    fun theLineShowsWhatItsOpenEndsComeTo() {
        fun DominoesState.ends() = AllFives.view(this, ann).facts.filter { it.label == "Open ends" }

        assertEquals(listOf(Fact("Open ends", "6")), turn("4-2", "2-1", "6-6").ends())
        assertEquals(emptyList<Fact>(), turn("", "2-1", "6-6").ends())
    }

    /** The most that one tile can score: three doubles and a five. */
    @Test
    fun aSpinnerHasFourEndsThatCountOnceTheyHaveATile() {
        val state = turn("", "5-3 1-1", "2-2", undrawn = "0-0").copy(
            line = DominoLine(Domino(3, 3), dominoes("3-6 6-6"), dominoes("3-5 5-5"), dominoes("3-4 4-4"), spins = true),
        )

        assertEquals(35, state.play(ann, 0, DOWN).score(ann))
    }

    @Test
    fun theFirstDoubleOfTheLineIsTheSpinnerThoughOthersWerePlayedBefore() {
        val state = turn("6-4", "4-4 5-0", "6-2 4-1", "4-3 1-0", undrawn = "0-0").play(ann, 0, RIGHT)
        assertEquals(DominoLine(Domino(4, 4), left = dominoes("4-6"), spins = true), state.line)

        assertEquals(listOf(playing(bob, 0, LEFT), playing(bob, 1, RIGHT)), state.moves(bob))
        assertEquals(listOf(playing(cat, 0, UP), playing(cat, 0, DOWN), playing(cat, 1, RIGHT)), state.play(bob, 1, RIGHT).moves(cat))
    }

    @Test
    fun whoCannotPlayDrawsUntilTheBoneyardIsEmptyAndThenPasses() {
        val state = turn("6-4", "1-1 2-1", "6-5 6-6", undrawn = "0-0")
        assertEquals(listOf(drawing(ann)), state.moves(ann))

        val drawn = state.make(ann, drawing(ann))
        assertEquals(listOf(AllFives.pass), drawn.moves(ann))
        assertEquals(bob, drawn.make(ann, AllFives.pass).turn)
    }

    @Test
    fun whoGoesOutScoresTheOthersDotsToTheNearestFiveAndStartsTheNextHandWithAnyTile() {
        val state = turn("6-4", "4-1", "5-5 6-1", "1-0")
        val out = state.make(ann, goingOut(ann, RIGHT))

        assertEquals(20 to Notice("goes out and scores 20", ann), out.score(ann) to out.notice)

        val next = out.make(bob, nextHand)
        assertEquals(Notice("won the last hand and starts", ann), next.notice)
        assertEquals(List(7) { playing(ann, it, START) }, next.moves(ann))
        assertEquals(20, next.score(ann))
    }

    @Test
    fun aHandScoresNothingForFewerThanThreeDots() {
        assertEquals(listOf(0, 5, 20), listOf("1-1", "2-1", "6-6 5-5").map { others -> turn("6-4", "4-1", others).make(ann, goingOut(ann, RIGHT)).score(ann) })
    }

    @Test
    fun partnersAreMarkedAndTheirScoreIsShownOnce() {
        val view = AllFives.view(turn("6-4", "4-1", "5-5", "6-6", "3-2"), ann)

        assertEquals(setOf(cat), view.partners)
        assertEquals(listOf(setOf(ann), setOf(bob, dan)), view.facts.filter { it.label == "Score" }.map { it.seats })
    }

    @Test
    fun aTileThatScoresAndBlocksTheHandIsToldAsBoth() {
        val won = turn("2-1", "3-1 0-0", "5-5").play(ann, 0, RIGHT)
        assertEquals(15 to Notice("plays 3-1 for 5, has the fewest dots and scores 10", ann), won.score(ann) to won.notice)

        val tied = turn("2-1", "3-1 5-0", "4-1").play(ann, 0, RIGHT)
        assertEquals(5 to Notice("Nobody can play, and it's a tie for the fewest dots"), tied.score(ann) to tied.notice)
    }

    @Test
    fun theLastTileScoresForTheEndsAsWell() {
        val out = turn("6-4", "4-4", "5-5 6-1", "1-0").let { it.copy(line = DominoLine(Domino(4, 2), spins = true)) }.make(ann, goingOut(ann, LEFT))

        assertEquals(30 to Notice("plays 4-4 for 10, goes out and scores 20", ann), out.score(ann) to out.notice)
    }

    @Test
    fun partnersScoreTogetherForWhatTheOtherTeamHolds() {
        val out = turn("6-4", "4-1", "5-5", "6-6", "3-2").make(ann, goingOut(ann, RIGHT))

        assertEquals(listOf(15, 0, 15, 0), listOf(ann, bob, cat, dan).map { out.score(it) })
    }

    @Test
    fun aBlockedHandGoesToTheTeamWithTheFewestDotsWhosePlayerWithTheFewerStartsTheNext() {
        val blocked = turn("6-4", "4-1 3-3", "5-5", "2-0", "3-2").play(ann, 0, RIGHT)

        assertEquals(Triple(null, cat, Notice("has the fewest dots and scores 15", cat)), Triple(blocked.turn, blocked.winner, blocked.notice))
        assertEquals(listOf(15, 0), listOf(ann, bob).map { blocked.score(it) })
    }

    @Test
    fun afterATieTheHighestDoubleStartsAgain() {
        val tied = turn("6-4", "4-1 5-0", "3-2").play(ann, 0, RIGHT)
        assertEquals(null to null, tied.turn to tied.winner)

        assertEquals("has the highest double and starts", tied.make(ann, nextHand).notice?.text)
    }

    @Test
    fun theGameIsOverAsSoonAsATileReachesTheTarget() {
        val state = turn("4-2", "2-1 3-2", "6-6 5-5", undrawn = "0-0").let { it.copy(scores = mapOf(setOf(ann) to 145, setOf(bob) to 140)) }
        val won = state.play(ann, 0, RIGHT)

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), AllFives.outcome(won))
        assertEquals(listOf(150, 140), listOf(ann, bob).map { won.score(it) })
        assertEquals("150", won.shownScore(ann))
        assertEquals(null, AllFives.outcome(state.play(ann, 1, RIGHT)))
    }

    @Test
    fun aTileThatWinsTheGameWinsNoHand() {
        fun told(tiles: String, move: Move) = AllFives.results(turn("4-2", tiles, "6-6 5-5").copy(scores = mapOf(setOf(ann) to 145, setOf(bob) to 140)), players = 2, ann to move)

        val byTheEnds = told("2-1 6-2", playing(ann, 0, RIGHT))
        assertEquals(listOf(null, listOf(5, 0), listOf(5, null)), listOf("Hands won", "Points for the ends", "Best tile").map { byTheEnds.line(it) })

        assertEquals("the last tile of a hand", listOf(1, 0), told("2-1", goingOut(ann, RIGHT)).line("Hands won"))
        assertEquals(listOf(1, 0), told("3-2", goingOut(ann, RIGHT)).line("Hands won"))
    }

    /** Whether to leave a double open or not counts here, though the same numbers are left to match. */
    @Test
    fun whereMovesAreShownPlacesThatLeaveOtherTotalsAreBothOffered() {
        val state = turn("", "4-1", "5-5", rules = movesShown).copy(line = DominoLine(Domino(2, 2), left = dominoes("2-4 4-4"), right = dominoes("2-3 3-4"), spins = true))

        assertEquals(setOf(LEFT, RIGHT), state.moves(ann).mapTo(mutableSetOf()) { (it as Move.Play).to })
    }
}
