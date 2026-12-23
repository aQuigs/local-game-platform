package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.games.dominoes.Dominoes.boneyard
import com.sqftware.gamenight.games.dominoes.Dominoes.hand
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.DominoLine
import com.sqftware.gamenight.table.DominoLine.Companion.DOWN
import com.sqftware.gamenight.table.DominoLine.Companion.LEFT
import com.sqftware.gamenight.table.DominoLine.Companion.RIGHT
import com.sqftware.gamenight.table.DominoLine.Companion.START
import com.sqftware.gamenight.table.DominoLine.Companion.UP
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.counted
import com.sqftware.gamenight.table.dominoes
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DominoesTest : GameContract<DominoesState>(Dominoes) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)

    private val block = Rules.DEFAULT.with(Dominoes.drawOption, false)
    private val spinning = Rules.DEFAULT.with(Dominoes.spinnerOption, true)

    private fun deal(vararg hands: String, undrawn: String = "", rules: Rules = Rules.DEFAULT) = Dominoes.deal(hands.map(::dominoes), dominoes(undrawn), rules)

    /** Ann's turn, at a double six with [line] to the right of it. */
    private fun turn(line: String, vararg hands: String, undrawn: String = "", rules: Rules = Rules.DEFAULT) =
        deal(*hands, undrawn = undrawn, rules = rules).let { it.copy(line = it.line.copy(first = Domino(6, 6), right = dominoes(line)), turn = ann) }

    private fun DominoesState.moves(seat: Seat) = Dominoes.legalMoves(this, seat)

    private fun DominoesState.make(seat: Seat, move: Move) = Dominoes.making(this, seat, move)

    private fun DominoesState.play(seat: Seat, position: Int, to: PileId) = make(seat, playing(seat, position, to))

    private fun DominoesState.score(seat: Seat) = scores.getValue(setOf(seat))

    private fun playing(seat: Seat, position: Int, to: PileId, word: String? = null) = Move.Play(hand(seat), listOf(position), to, word = word)

    private fun goingOut(seat: Seat, to: PileId) = playing(seat, 0, to, word = "Domino!")

    private fun drawing(seat: Seat) = Move.Flip(boneyard, hand(seat), "Draw a tile")

    private fun DominoesState.allTiles() = hands.values.flatten() + boneyard + line.tiles

    @Test
    fun theTableAlwaysHoldsExactlyTheSet() = everyMatch { match, told -> assertEquals(told, Domino.set(6).counted(), match.state.allTiles().counted()) }

    @Test
    fun theHalvesThatTouchAlwaysMatch() = everyMatch { match, told ->
        val line = match.state.line
        val first = line.first ?: return@everyMatch

        for ((half, side) in listOf(first.first to line.left, first.second to line.right, first.first to line.up, first.first to line.down)) {
            val touching = side.fold(listOf(half)) { halves, tile -> halves + tile.first + tile.second }.chunked(2).filter { it.size == 2 }
            assertTrue("$told: $touching", touching.all { (one, other) -> one == other })
        }
    }

    @Test
    fun everyoneGetsSevenTilesOrSixWhereFourPlay() {
        val dealt = Dominoes.players.associateWith { players -> Dominoes.start(players, Rules.DEFAULT, seed = 1) }

        assertEquals(mapOf(2 to listOf(7, 7), 3 to listOf(7, 7, 7), 4 to listOf(6, 6, 6, 6)), dealt.mapValues { (_, state) -> state.hands.values.map { it.size } })
        assertEquals(mapOf(2 to 14, 3 to 7, 4 to 4), dealt.mapValues { it.value.boneyard.size })
    }

    @Test
    fun theHighestDoubleStartsAndNothingElseMay() {
        val state = deal("6-5 1-1", "4-4 6-4", "2-2 3-0")

        assertEquals(Notice("has the highest double and starts", bob), state.notice)
        assertEquals(listOf(emptyList(), listOf(playing(bob, 0, START)), emptyList()), listOf(ann, bob, cat).map { state.moves(it) })
        assertEquals(cat, state.play(bob, 0, START).turn)
    }

    @Test
    fun someoneIsAlwaysDealtADouble() = (1L..2000).forEach { seed -> assertTrue("$seed", Dominoes.start(2, Rules.DEFAULT, seed).hands.values.flatten().any { it.isDouble }) }

    @Test
    fun aTileGoesOnEitherEndItMatches() {
        val state = turn("6-4", "6-1 4-2 6-4 3-3", "5-5")

        assertEquals(listOf(playing(ann, 0, LEFT), playing(ann, 1, RIGHT), playing(ann, 2, LEFT), playing(ann, 2, RIGHT)), state.moves(ann))
    }

    @Test
    fun aTileIsTurnedToTouchWhatItMatchesAndLeavesItsOtherHalfOpen() {
        val state = turn("6-4", "1-6 2-4 5-0", "1-3 2-5").play(ann, 0, LEFT)
        assertEquals(dominoes("6-1"), state.line[LEFT])
        assertEquals(Notice("plays 6-1", ann), state.notice)

        assertEquals(listOf(playing(bob, 0, LEFT)), state.moves(bob))
        assertEquals(dominoes("6-1 1-3"), state.play(bob, 0, LEFT).line[LEFT])
    }

    @Test
    fun betweenEndsThatAreAlikeATileGoesToTheShorterSideUnlessItsPlayerHasToFindThem() {
        assertEquals(listOf(playing(ann, 0, LEFT)), turn("6-4 4-6", "6-1 3-3", "5-5", rules = movesShown).moves(ann))
        assertEquals(listOf(playing(ann, 0, LEFT)), turn("", "6-1 3-3", "5-5", rules = movesShown).moves(ann))
        assertEquals(listOf(playing(ann, 0, LEFT), playing(ann, 0, RIGHT)), turn("", "6-1 3-3", "5-5").moves(ann))
    }

    @Test
    fun aSpinnerIsPlayedOnAboveAndBelowOnceItsSidesAreCovered() {
        val state = turn("6-4", "6-1 6-2 5-5", "6-3 6-5", "3-3", rules = spinning)
        assertEquals(listOf(playing(ann, 0, LEFT), playing(ann, 1, LEFT)), state.moves(ann))

        val covered = state.play(ann, 0, LEFT)
        assertEquals(listOf(playing(bob, 0, UP), playing(bob, 0, DOWN), playing(bob, 1, UP), playing(bob, 1, DOWN)), covered.moves(bob))
        assertEquals(dominoes("6-3"), covered.play(bob, 0, DOWN).line.down)
    }

    @Test
    fun onlyADoubleThatIsASpinnerIsPlayedOnAboveAndBelow() = assertEquals(listOf(Dominoes.pass), turn("6-4", "6-1 4-2", "6-3", rules = block).play(ann, 0, LEFT).moves(bob))

    @Test
    fun whereMovesAreShownASideThatOpensTheSpinnerIsNotLikeAnotherWithTheSameNumber() {
        fun shown(line: String) = turn(line, "6-1 3-3", "5-5", rules = movesShown.with(Dominoes.spinnerOption, true)).moves(ann)

        assertEquals(listOf(playing(ann, 0, LEFT)), shown(""))
        assertEquals(listOf(playing(ann, 0, LEFT), playing(ann, 0, RIGHT)), shown("6-4 4-6"))
    }

    @Test
    fun whoCanPlayHasTo() = assertEquals(listOf(playing(ann, 0, RIGHT)), turn("6-4", "4-1 2-2", "5-5", undrawn = "0-0 1-0 2-0").moves(ann))

    @Test
    fun whoCannotPlayDrawsOneByOneUntilTheyCan() {
        val state = turn("6-4", "1-1", "5-5 6-5", undrawn = "0-0 1-0 6-2 2-0")
        assertEquals(listOf(drawing(ann)), state.moves(ann))

        val once = state.make(ann, drawing(ann))
        assertEquals(dominoes("1-1 2-0"), once.hands[ann])
        assertEquals(listOf(drawing(ann)), once.moves(ann))

        assertEquals(listOf(playing(ann, 2, LEFT)), once.make(ann, drawing(ann)).moves(ann))
    }

    @Test
    fun theLastTwoTilesAreNeverDrawn() {
        val state = turn("6-4", "1-1", "5-5 6-5", undrawn = "6-1 6-2")
        assertEquals(listOf(Dominoes.pass), state.moves(ann))

        val passed = state.make(ann, Dominoes.pass)
        assertEquals(bob to Notice("passes", ann), passed.turn to passed.notice)
    }

    @Test
    fun nobodyDrawsInBlock() = assertEquals(listOf(Dominoes.pass), turn("6-4", "1-1", "6-5", undrawn = "6-1 6-2 6-3", rules = block).moves(ann))

    @Test
    fun whoGoesOutScoresTheDotsTheOthersHold() {
        val out = turn("6-4", "4-1", "5-5 6-5", "1-0").make(ann, goingOut(ann, RIGHT))

        assertEquals(null to Notice("goes out and scores 22", ann), out.turn to out.notice)
        assertEquals(listOf(22, 0, 0), listOf(ann, bob, cat).map { out.score(it) })
    }

    @Test
    fun onceNobodyCanPlayTheFewestDotsScoreTheOthersLessTheirOwn() {
        val blocked = turn("6-4", "4-1 3-3", "5-5", "2-0", rules = block).play(ann, 0, RIGHT)

        assertEquals(null to Notice("has the fewest dots and scores 14", cat), blocked.turn to blocked.notice)
        assertEquals(listOf(0, 0, 14), listOf(ann, bob, cat).map { blocked.score(it) })
    }

    @Test
    fun theHandIsOverOnceTheLastTileThatMayBeDrawnHelpsNobody() = assertEquals(null, turn("6-4", "1-1", "5-5", undrawn = "0-0 1-0 2-0").make(ann, drawing(ann)).turn)

    @Test
    fun aTieForTheFewestDotsScoresNothing() {
        val tied = turn("6-4", "4-1 5-0", "3-2", "5-5", rules = block).play(ann, 0, RIGHT)

        assertEquals(Notice("Nobody can play, and nobody scores: it's a tie"), tied.notice)
        assertEquals(setOf(0), tied.scores.values.toSet())
    }

    @Test
    fun aSeatSeesOnlyItsOwnTilesUntilTheHandIsOver() {
        fun DominoesState.seen(by: Seat) = Dominoes.view(this, by).piles.filter { it.id.name == "hand" || it.id == Dominoes.boneyard }.map { it.pieces }

        val state = turn("6-4", "4-1", "5-5 6-5", undrawn = "0-0")
        assertEquals(listOf(listOf(null), dominoes("5-5 6-5"), listOf(null)), state.seen(bob))

        assertEquals(listOf(emptyList(), dominoes("5-5 6-5"), listOf(null)), state.make(ann, goingOut(ann, RIGHT)).seen(ann))
    }

    @Test
    fun onceTheHandIsOverEveryoneSeesTheSameTilesAndAllAreCounted() {
        val over = turn("6-4", "4-1", "5-5 6-5").make(ann, goingOut(ann, RIGHT))
        val view = Dominoes.view(over, ann)

        // Where they are the same piles too, or a phone that is passed around would go on hiding them
        assertEquals(view.piles.map { it.id to it.pieces }, Dominoes.view(over, bob).piles.map { it.id to it.pieces })
        assertEquals(listOf(Fact("Dots", "0", setOf(ann)), Fact("Dots", "21", setOf(bob))), view.facts.filter { it.label == "Dots" })
    }

    @Test
    fun anyoneDealsTheNextHandAndTheScoresStand() {
        val over = turn("6-4", "4-1", "5-5 6-5").make(ann, goingOut(ann, RIGHT))
        val next = over.make(bob, nextHand)

        assertEquals(listOf(7, 7), next.hands.values.map { it.size })
        assertEquals(21 to 0, next.score(ann) to next.line.tiles.size)
    }

    @Test
    fun theFirstToReachTheTargetWins() {
        val state = turn("6-4", "4-1", "5-5 6-5").let { it.copy(scores = mapOf(setOf(ann) to 79, setOf(bob) to 90)) }
        val won = state.make(ann, goingOut(ann, RIGHT))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Dominoes.outcome(won))
        assertEquals(Notice("wins the game", ann), Dominoes.view(won, bob).notice)
        assertEquals(null, Dominoes.outcome(state.copy(scores = mapOf(setOf(ann) to 78, setOf(bob) to 90)).make(ann, goingOut(ann, RIGHT))))
    }
}
