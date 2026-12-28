package com.sqftware.gamenight.games.peggame

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PegGameContractTest : GameContract<PegGameState>(PegGame) {
    override fun checks(playthrough: Playthrough<PegGameState>): List<MatchCheck<PegGameState>> = super.checks(playthrough) + ::everyTeeIsSomewhereOnce

    private fun everyTeeIsSomewhereOnce(match: Match<PegGameState>, told: String) = match.seats.forEach { seat ->
        val shown = match.snapshot(seat).view.piles.flatMap { it.pieces }.map { (it as Token).name }

        assertEquals("$told, $seat", TEES, shown.size)
        assertEquals("$told, $seat", TEES, shown.toSet().size)
    }
}

class PegGameTest {
    private val ann = Seat(0)
    private val bob = Seat(1)

    /** From a full board down to one tee. */
    private val solved = recorded.moves.mapNotNull { it.move }

    private fun start(players: Int = 1) = PegGame.start(players, Rules.DEFAULT, seed = 1)

    private fun PegGameState.making(vararg moves: Move, seat: Seat = ann) = moves.fold(this) { state, move -> PegGame.making(state, seat, move) }

    private fun PegGameState.shown(seat: Seat = ann) = PegGame.view(this, seat)

    /** The moves of the solution as [seat] would make them on its own board. */
    private fun solvedBy(seat: Seat) = solved.map { move ->
        when (move) {
            is Move.Say -> move.copy(at = move.at.map { it.copy(seat = seat) })
            is Move.Play -> move.copy(from = move.from.copy(seat = seat), to = move.to.copy(seat = seat))
            else -> error("$move")
        }
    }.toTypedArray()

    /** With tees in these holes alone, by their numbers from the top. */
    private fun with(vararg full: Int) = Pegs(Pegs().setBut(HOLES.indices.first { it !in full }).holes.mapIndexed { hole, tee -> tee.takeIf { hole in full } })

    private fun state(vararg boards: Pegs) = PegGameState(boards.map { Hand(it) })

    @Test
    fun thereAreAsManyJumpsAsOnTheRealBoard() {
        assertEquals(15, HOLES.size)
        assertEquals(36, JUMPS.size)
        assertTrue(JUMPS.all { (from, over, to) -> Jump(to, over, from) in JUMPS })
    }

    @Test
    fun everyHoleCanBeLeftEmptyAndStillComeDownToOneTee() {
        assertEquals(List(15) { 1 }, HOLES.indices.map { Pegs().setBut(it).prospect })
    }

    @Test
    fun theTeesLieBesideTheBoardUntilAHoleIsChosen() {
        val choosing = start().shown()
        val set = start().making(PegGame.emptying(ann, 4)).shown()
        fun onBoard(hole: Int) = set.pile(PegGame.hole(ann, hole))!!.pieces.singleOrNull() as Token?

        assertEquals(HOLES.indices.map { PegGame.emptying(ann, it) }, PegGame.legalMoves(start(), ann))
        assertEquals(14, choosing.piles.count { it.id.name.startsWith("off") })
        assertEquals("Tap the hole to leave empty", choosing.ask)

        assertNull(onBoard(4))
        assertEquals("the colors go in from the top", listOf("Blue", "Blue", "White", "White", null, "White", "Yellow"), (0..6).map { onBoard(it)?.name?.substringBefore(' ') })
        assertTrue(set.piles.none { it.id.name.startsWith("off") })
    }

    @Test
    fun aJumpTakesOffTheTeeInBetween() {
        val before = start().making(PegGame.emptying(ann, 0))
        val after = before.making(PegGame.jumping(ann, from = 3, to = 0))

        assertEquals(setOf(PegGame.jumping(ann, 3, 0), PegGame.jumping(ann, 5, 0)), PegGame.legalMoves(before, ann).toSet())
        assertEquals(before.hands[0].pegs.holes[3], after.hands[0].pegs.holes[0])
        assertEquals(listOf(null, null), listOf(1, 3).map { after.hands[0].pegs.holes[it] })
        assertEquals(13, after.hands[0].pegs.left)
        assertEquals("it lies beside the board by the name it had", "Blue tee 1", (after.shown().piles.last().pieces.single() as Token).name)
    }

    @Test
    fun aWrongJumpIsToldWhy() {
        val state = start().making(PegGame.emptying(ann, 0))
        val tries = PegGame.tries(state, ann)

        assertEquals(14, tries.size)
        assertEquals("A tee jumps over the one beside it, into the hole just past that", tries.first().run { refusal(move) })
        assertTrue("not before a hole is chosen", PegGame.tries(start(), ann).isEmpty())
    }

    @Test
    fun theBoardSaysWhatWhoeverLeavesSoManyIs() {
        fun said(vararg full: Int) = state(with(*full)).shown().notice

        assertNull(start().shown().notice)
        assertEquals("You leave 1: you're genius" to Sound.CHEER, said(0)!!.run { text to sound })
        assertEquals("You leave 2: you're purty smart" to null, said(0, 14)!!.run { text to sound })
        assertEquals("You leave 3: you're just plain dumb" to null, said(0, 10, 14)!!.run { text to sound })
        assertEquals("You leave 4: you're just plain “eg-no-ra-moose”" to Sound.JEER, said(0, 4, 10, 14)!!.run { text to sound })
    }

    @Test
    fun whoeverLeavesTheFewestWinsAndAsManyIsATie() {
        fun outcome(vararg boards: Pegs) = PegGame.outcome(state(*boards))

        assertNull("one still plays", outcome(with(0), with(0, 1)))
        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann))), outcome(with(0, 14), with(4)))
        assertEquals(outcomeOf(listOf(setOf(ann, bob))), outcome(with(0, 14), with(0, 10)))
    }

    @Test
    fun onlyWhoeverIsDoneLooksAtAnothersBoard() {
        val done = start(players = 2).making(*solvedBy(ann))
        val looking = done.making(Move.Point(bob))

        assertTrue(PegGame.legalMoves(start(players = 2), ann).none { it is Move.Point })
        assertEquals(listOf(Move.Point(bob)), PegGame.legalMoves(done, ann))
        assertEquals("This is {1}'s board", looking.shown().notice?.text)
        assertTrue(looking.shown().piles.all { it.id.seat == bob })
        assertEquals(done, looking.making(Move.Say("Back to your board")))
    }

    @Test
    fun jumpsThatPutFewerTeesOutOfReachAreCounted() {
        fun results(moves: List<Move>) = PegGame.results(start(), players = 1, *moves.map { ann to it }.toTypedArray())
        // Each jump the worst there is
        val careless = generateSequence(Pegs().setBut(0)) { pegs -> pegs.jumps.map(pegs::after).maxByOrNull { it.prospect } }.toList()
        val jumps = careless.zipWithNext { pegs, next -> pegs.jumps.first { pegs.after(it) == next } }.map { PegGame.jumping(ann, it.from, it.to) }

        assertEquals(listOf(1), results(solved).line("Tees left"))
        assertNull("one that nobody has any of is left out", results(solved).line("Jumps that cost a tee"))
        assertEquals(listOf(careless.last().left), results(listOf(PegGame.emptying(ann, 0)) + jumps).line("Tees left"))
        assertEquals(listOf(careless.zipWithNext().count { (pegs, next) -> next.prospect > pegs.prospect }), results(listOf(PegGame.emptying(ann, 0)) + jumps).line("Jumps that cost a tee"))
        assertTrue(careless.last().left > 1)
    }

    @Test
    fun aTeeStandsInItsHoleAndHidesNoOther() {
        val outlines = PrintedBoard.PEGGAME.outlines
        val cells = start().making(PegGame.emptying(ann, 0)).shown().piles.associate { it.id.name to it.place as PilePlace.Cell }

        assertEquals(outlines.keys, cells.keys)
        for ((name, cell) in cells) {
            val (x, foot) = (cell.column + cell.columns / 2f) * 5 to (cell.row + 47) * 5f

            assertEquals(name, 0f, outlines.getValue(name).far(x, foot))
            assertTrue("$name is on the board", cell.row >= 0 && cell.row + cell.rows <= PrintedBoard.PEGGAME.rows)
            // Its head, which is wider than the rest of it
            for ((other, outline) in outlines - name) assertTrue("the head of $name is over the middle of $other", outline.corners.let { corners -> corners.map { it.x }.average() to corners.map { it.y }.average() }.let { (left, down) -> left !in x - 50..x + 50 || down !in foot - 220..foot - 90 })
        }
    }

    @Test
    fun noTeeBesideTheBoardLiesOverOneThatStandsOnIt() {
        fun Pegs.tees() = piles(ann).filter { it.pieces.isNotEmpty() }.map { it.place as PilePlace.Cell }
        fun PilePlace.Cell.isClearOf(other: PilePlace.Cell) = column + columns <= other.column || other.column + other.columns <= column || row + rows <= other.row || other.row + other.rows <= row

        val standing = HOLES.indices.flatMap { Pegs().setBut(it).tees() }.toSet()
        val over = Pegs().tees().flatMap { lying -> standing.filterNot(lying::isClearOf).map { lying to it } }
        assertEquals(emptyList<Pair<PilePlace.Cell, PilePlace.Cell>>(), over)
    }
}
