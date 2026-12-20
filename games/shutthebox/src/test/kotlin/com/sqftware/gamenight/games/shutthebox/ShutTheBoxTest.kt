package com.sqftware.gamenight.games.shutthebox

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Flap
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShutTheBoxTest : GameContract<ShutTheBoxState>(ShutTheBox) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val roll = Move.Roll(ShutTheBox.dice)

    private val cumulative = Rules.DEFAULT.with(ShutTheBox.cumulativeOption, true)

    private fun rounds(count: Int) = Rules.DEFAULT.with(ShutTheBox.roundsOption, count)

    /** Ann's turn, which is the first, with these tiles [up] before she rolls. */
    private fun turn(vararg up: Int, rules: Rules = Rules.DEFAULT): ShutTheBoxState {
        val start = ShutTheBox.start(2, rules, seed = 1).copy(first = ann)

        return if (up.isEmpty()) start else start.copy(up = up.toSet())
    }

    /** As it is once the dice have come to [faces]. */
    private fun ShutTheBoxState.rolling(vararg faces: Int): ShutTheBoxState =
        checkNotNull(ShutTheBox.onward(copy(dice = faces.toList() + listOf(6).drop(faces.size - 1), thrown = faces.size, shut = emptySet(), stage = Stage.THROWN)))

    /** With [seat] touching these tiles in turn. */
    private fun ShutTheBoxState.touching(vararg numbers: Int, seat: Seat = ann) = numbers.fold(this) { state, number -> ShutTheBox.play(state, seat, touch(state, number)) }

    private fun touch(state: ShutTheBoxState, number: Int) = ShutTheBox.legalMoves(state, state.turn).single { it is Move.Flip && it.from == ShutTheBox.tile(number) }

    /** The tiles that the seat in turn may shut. */
    private fun ShutTheBoxState.shuttable() = ShutTheBox.legalMoves(this, turn).filterIsInstance<Move.Flip>().map { it.from }.filter { pile -> up.any { ShutTheBox.tile(it) == pile } }.toSet()

    private fun tiles(vararg numbers: Int) = numbers.map(ShutTheBox::tile).toSet()

    private fun ShutTheBoxState.says() = ShutTheBox.legalMoves(this, turn).filterNot { it is Move.Flip }

    private fun ShutTheBoxState.dice() = ShutTheBox.view(this, ann).piles.single { it.id == ShutTheBox.dice }

    @Test
    fun aTurnStartsWithEveryTileUpAndARollOfBothDice() {
        assertEquals(listOf(roll), ShutTheBox.legalMoves(turn(), ann))
        assertEquals(emptyList<Move>(), ShutTheBox.legalMoves(turn(), bob))
        assertEquals((1..9).map { Flap(it, isUp = true) }, ShutTheBox.view(turn(), bob).piles.filter { it.id != ShutTheBox.dice }.flatMap { it.pieces })
    }

    @Test
    fun onlyTilesThatCanStillMakeTheRollMayBeShut() {
        assertEquals(tiles(1, 2, 3, 4, 5, 6, 7, 8), turn().rolling(2, 6).shuttable())
        assertEquals(tiles(1, 7), turn(1, 7, 9).rolling(2, 6).shuttable())
        assertEquals(tiles(7), turn(1, 7, 9).rolling(2, 6).touching(1).shuttable())
    }

    @Test
    fun aTileIsNotCountedTwice() = assertEquals(tiles(8), turn(4, 8).rolling(2, 6).shuttable())

    @Test
    fun whatIsLeftOfTheRollIsShownAsTilesAreShut() {
        val rolled = turn().rolling(2, 6)

        assertEquals(listOf("8", "5", ""), listOf(rolled, rolled.touching(3), rolled.touching(3, 5)).map { it.dice().tally })
    }

    @Test
    fun onceTheRollIsUsedUpTheDiceAreRolledAgain() {
        val done = turn().rolling(2, 6).touching(8)

        assertEquals(listOf(roll), done.says())
        assertEquals(emptySet<Any>(), done.shuttable())
    }

    @Test
    fun aTileCanBePutBackUpUntilTheNextRoll() {
        val done = turn().rolling(2, 6).touching(3, 5)
        assertEquals((1..9).toSet() - 3, done.touching(5).up)
        assertEquals((1..9).toSet(), done.touching(5, 3).up)

        val again = ShutTheBox.play(done, ann, roll)
        assertEquals(emptySet<Int>(), again.shut)
    }

    @Test
    fun aRollIsSeenBeforeItComesToAnything() {
        val thrown = ShutTheBox.play(turn(), ann, roll)
        assertEquals("", thrown.dice().tally)
        assertEquals(Notice("is rolling", ann), ShutTheBox.view(thrown, bob).notice)
        assertEquals(listOf(1, 1), thrown.rolls)
        assertEquals(setOf(ann), ShutTheBox.waitingOn(thrown, able = emptySet()))

        assertEquals("${thrown.dice.sum()}", checkNotNull(ShutTheBox.onward(thrown)).dice().tally)
    }

    @Test
    fun oneDieIsEnoughOnceEveryTileAboveSixIsShut() {
        assertEquals(listOf(roll), turn(1, 2, 7).says())

        val either = turn(1, 2, 6)
        assertEquals(listOf(ShutTheBox.rollOne, ShutTheBox.rollTwo), either.says())

        val one = ShutTheBox.play(either, ann, ShutTheBox.rollOne)
        assertEquals(listOf(1, 0), one.rolls)
        assertEquals(one.dice.first(), one.left)
        assertEquals(setOf(1), one.dice().faded)
        assertEquals(listOf(1, 1), ShutTheBox.play(either, ann, ShutTheBox.rollTwo).rolls)
    }

    @Test
    fun aSeatThatIsStuckScoresWhatIsUpWhichStaysUntilItIsDone() {
        val stuck = turn(1, 9).rolling(2, 6)
        assertEquals(Notice("rolls 8, is stuck, and scores 10", ann, Sound.BUST), ShutTheBox.view(stuck, bob).notice)
        assertEquals(setOf(1, 9), stuck.up)
        assertEquals(listOf<Move>(ShutTheBox.done), ShutTheBox.legalMoves(stuck, ann))
        assertEquals(emptyList<Move>(), ShutTheBox.legalMoves(stuck, bob))

        val next = ShutTheBox.play(stuck, ann, ShutTheBox.done)
        assertEquals((1..9).toSet(), next.up)
        assertEquals(emptyList<Move>(), ShutTheBox.legalMoves(next, ann))
        assertEquals(listOf(roll), ShutTheBox.legalMoves(next, bob))
        assertEquals(listOf(Fact("Score", "10", setOf(ann)), Fact("Score", "–", setOf(bob))), ShutTheBox.view(next, bob).facts)
    }

    @Test
    fun theLowestScoreWins() {
        val second = ShutTheBox.play(turn(1, 9).rolling(2, 6), ann, ShutTheBox.done)
        assertNull(ShutTheBox.outcome(second))

        val stuck = second.copy(up = setOf(2, 3)).rolling(6, 6)
        assertEquals(Notice("rolls 12, is stuck, and scores 5", bob, Sound.BUST), ShutTheBox.view(stuck, ann).notice)

        val over = checkNotNull(ShutTheBox.onward(stuck))
        assertEquals(Notice("wins the game", bob), ShutTheBox.view(over, ann).notice)
        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann))), ShutTheBox.outcome(over))
        assertEquals(setOf(2, 3), over.up)
    }

    @Test
    fun shuttingEveryTileWinsOnTheSpot() {
        val shut = turn(3, 5).rolling(2, 6).touching(3, 5)

        assertEquals(Notice("shuts the box!", ann), ShutTheBox.view(shut, bob).notice)
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), ShutTheBox.outcome(checkNotNull(ShutTheBox.onward(shut))))
    }

    @Test
    fun overSeveralRoundsAShutBoxScoresNothingAndPlayGoesOn() {
        val shut = turn(3, 5, rules = rounds(3)).rolling(2, 6).touching(3, 5)

        assertNull(ShutTheBox.outcome(shut))
        assertEquals(listOf(ann, bob), listOf(shut, ShutTheBox.play(shut, ann, ShutTheBox.done)).map { it.turn })
        assertEquals(listOf(Fact("Round", "1 of 3"), Fact("Score", "0", setOf(ann)), Fact("Score", "–", setOf(bob))), ShutTheBox.view(shut, bob).facts)
    }

    @Test
    fun anotherSeatStartsEachRound() {
        val turns = generateSequence(ShutTheBox.start(3, rounds(3), seed = 1).copy(first = ann)) { it.copy(turns = it.turns + 1) }

        assertEquals(listOf(0, 1, 2, 1, 2, 0, 2, 0, 1), turns.take(9).map { it.turn.index }.toList())
    }

    @Test
    fun aRoundLastsUntilItsLastSeatIsDone() {
        val anns = turn(1, 9, rules = rounds(3)).rolling(2, 6)
        val stuck = ShutTheBox.play(anns, ann, ShutTheBox.done).copy(up = setOf(1, 9)).rolling(2, 6)

        assertEquals(listOf("1 of 3", "2 of 3"), listOf(stuck, ShutTheBox.play(stuck, bob, ShutTheBox.done)).map { ShutTheBox.view(it, ann).facts.first().value })
    }

    @Test
    fun aSeatThatWaitsMaySetAsideTheRollItsTilesLeaveIt() {
        fun ShutTheBoxState.setAside() = listOf(ann, bob).map { seat -> ShutTheBox.premoves(this, seat).map { it.first } }

        val stuck = turn(3, 5, rules = cumulative).rolling(6, 6)
        assertEquals(listOf(emptyList(), listOf(roll)), stuck.setAside())
        assertEquals(listOf(listOf(ShutTheBox.rollOne, ShutTheBox.rollTwo), emptyList()), ShutTheBox.play(stuck, ann, ShutTheBox.done).setAside())
    }

    @Test
    fun inACumulativeGameASeatGoesOnWithTheTilesItLeftUp() {
        val bobs = ShutTheBox.play(turn(1, 9, rules = cumulative).rolling(2, 6), ann, ShutTheBox.done)
        assertEquals((1..9).toSet(), bobs.up)

        val anns = ShutTheBox.play(bobs.copy(up = setOf(2, 3)).rolling(6, 6), bob, ShutTheBox.done)
        assertEquals(setOf(1, 9), anns.up)
        assertEquals(listOf(Fact("Score", "10", setOf(ann)), Fact("Score", "5", setOf(bob))), ShutTheBox.view(anns, bob).facts)

        val again = anns.rolling(4, 5).touching(9).rolling(5)
        assertEquals(listOf(Fact("Score", "1", setOf(ann)), Fact("Score", "5", setOf(bob))), ShutTheBox.view(again, bob).facts)
    }

    @Test
    fun theFirstToShutTheirBoxWinsACumulativeGame() {
        val three = ShutTheBox.start(3, cumulative.with(ShutTheBox.roundsOption, 3), seed = 1).copy(first = ann)
        val bobs = ShutTheBox.play(three.copy(up = setOf(1, 9)).rolling(2, 6), ann, ShutTheBox.done)
        val shut = bobs.copy(up = setOf(3, 5)).rolling(2, 6).touching(3, 5, seat = bob)

        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann), setOf(Seat(2)))), ShutTheBox.outcome(checkNotNull(ShutTheBox.onward(shut))))
    }

    @Test
    fun seatsTakeTurnsInOneOrderInACumulativeGame() {
        val start = ShutTheBox.start(3, cumulative, seed = 1).copy(first = ann)

        assertEquals(listOf(0, 1, 2, 0, 1, 2), (0..5).map { start.turnAt(it).index })
    }

    @Test
    fun aPlayerAloneRollsOnInACumulativeGameUntilTheBoxIsShut() {
        val stuck = ShutTheBox.start(1, cumulative, seed = 1).copy(up = setOf(3, 5)).rolling(6, 6)
        assertEquals(setOf(3, 5), stuck.up)
        assertEquals(listOf(ShutTheBox.rollOne, ShutTheBox.rollTwo), stuck.says())

        val over = checkNotNull(ShutTheBox.onward(stuck.rolling(2, 6).touching(3, 5)))
        assertEquals(Notice("You shut the box in 2 turns!", sound = Sound.CHEER), ShutTheBox.view(over, ann).notice)
    }

    @Test
    fun aLargerBoxHasMoreTiles() = assertEquals((1..12).toSet(), turn(rules = Rules.DEFAULT.with(ShutTheBox.tilesOption, 12)).up)

    @Test
    fun aMoveIsSettledByItself() = assertEquals(Stage.SHUTTING, ShutTheBox.making(turn(), ann, roll).stage)

    @Test
    fun aPlayerAloneIsToldTheirScoreOrThatTheyShutTheBox() {
        fun ended(vararg up: Int) = checkNotNull(ShutTheBox.onward(ShutTheBox.start(1, Rules.DEFAULT, seed = 1).copy(up = up.toSet()).rolling(2, 6).run { if (stage == Stage.SHUTTING) touching(*up) else this }))

        assertEquals(listOf("You end with a score of 10", "You shut the box!"), listOf(ended(1, 9), ended(3, 5)).map { ShutTheBox.view(it, ann).notice?.text })
        assertEquals(outcomeOf(listOf(setOf(ann))), ShutTheBox.outcome(ended(1, 9)))
    }
}
