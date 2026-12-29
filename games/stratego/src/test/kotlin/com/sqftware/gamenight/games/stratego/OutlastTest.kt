package com.sqftware.gamenight.games.stratego

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.SoldierRole
import com.sqftware.gamenight.table.SoldierRole.BOMB
import com.sqftware.gamenight.table.SoldierRole.CAPTAIN
import com.sqftware.gamenight.table.SoldierRole.FLAG
import com.sqftware.gamenight.table.SoldierRole.MAJOR
import com.sqftware.gamenight.table.SoldierRole.MARSHAL
import com.sqftware.gamenight.table.SoldierRole.MINER
import com.sqftware.gamenight.table.SoldierRole.SCOUT
import com.sqftware.gamenight.table.SoldierRole.SERGEANT
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The usual Stratego with more than two armies, whose homes for four are those of Ann below, Bob on the left, Cat above and Dan on the right. */
class OutlastTest {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)
    private val dan = Seat(3)

    private val teams = Rules.DEFAULT.with(Stratego.teamsOption, true)

    /** Ann's turn, with these soldiers of each, a flag in each home and a lieutenant for everyone to have a move, but for those [without] one. */
    private fun turn(vararg soldiers: Pair<String, Man>, without: Set<Seat> = emptySet(), rules: Rules = Rules.DEFAULT): StrategoState {
        val flags = listOf("e1" to Man(ann, FLAG), "a8" to Man(bob, FLAG), "h15" to Man(cat, FLAG), "o8" to Man(dan, FLAG))
        val spare = listOf("k1", "a11", "k15", "o5").zip(seats(4)).filter { (_, seat) -> seat !in without }.map { (name, seat) -> name to Man(seat, SoldierRole.LIEUTENANT) }
        val men = (flags + spare + soldiers).associate { (name, man) -> square(name) to man }

        return StrategoState(ann, rules, men, seed = 1, ready = seats(4).toSet(), steps = List(4) { emptyList() }, lost = List(4) { emptyList() })
    }

    private fun StrategoState.goals(from: String) = Stratego.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.from == square(from).pile }.mapTo(mutableSetOf()) { it.to.name }

    /** Once whatever fight there is is over. */
    private fun StrategoState.go(from: String, to: String) = Stratego.play(this, turn, Move.Play(square(from).pile, listOf(0), square(to).pile)).settled()

    private fun StrategoState.faded() = Stratego.view(this, ann).piles.filter { it.faded.isNotEmpty() }.mapTo(mutableSetOf()) { it.id.name }

    private val takingBobsFlag = turn("a7" to Man(ann, SERGEANT), "b8" to Man(bob, BOMB), "c8" to Man(bob, CAPTAIN))

    @Test
    fun eachArmyFillsItsHomeWithItsFlagAtTheBackAndALakeLiesInTheMiddle() {
        for (players in 3..4) {
            val start = Stratego.start(players, Rules.DEFAULT, seed = 5)
            val ground = Ground.of(players, hasCastle = false)

            for (army in 0 until players) {
                val seat = seats(players)[(start.red.index + army) % players]
                val men = start.men.filterValues { it.seat == seat }

                assertEquals(ground.home(army).toSet(), men.keys)
                assertEquals(smallArmy, men.values.groupingBy { it.role }.eachCount())
                assertTrue(men.entries.single { it.value.role == FLAG }.key in ground.home(army).take(FILES))
            }

            assertNull(start.siege)
            assertEquals(emptySet<String>(), setOf("h8", "h9") intersect Stratego.view(start, ann).piles.map { it.id.name }.toSet())
        }

        assertEquals(PrintedBoard.STRATEGO_LAKE_FOR_THREE, Stratego.view(Stratego.start(3, Rules.DEFAULT, seed = 1), ann).board)
        assertEquals(PrintedBoard.STRATEGO_LAKE_FOR_FOUR, Stratego.view(Stratego.start(4, Rules.DEFAULT, seed = 1), ann).board)
    }

    @Test
    fun whoeverLosesTheirFlagIsOutAndTheirPiecesStay() {
        val after = takingBobsFlag.go("a7", "a8")

        assertEquals(listOf(bob), after.out)
        assertEquals(Notice("captures the green flag!", ann, Sound.CHEER), after.said)
        assertEquals(Man(ann, SERGEANT), after.men[square("a8")])
        assertEquals(setOf("b8", "c8", "a11"), after.faded())
        assertTrue(Fact("Out", seats = setOf(bob)) in Stratego.view(after, ann).facts)

        assertNull(Stratego.outcome(after))
        assertEquals("Bob is passed over", cat, after.turn)
        assertEquals(emptyList<Move>(), Stratego.legalMoves(after, bob))
        assertEquals(setOf(ann, cat, dan), Stratego.resigning.stillIn(after, of = seats(4)))
    }

    @Test
    fun thePiecesOfSomeoneWhoIsOutCanStillBeAttackedAndDefendThemselves() {
        val after = takingBobsFlag.go("a7", "a8").copy(turn = ann)
        assertTrue("b8" in after.goals("a8"))

        val bombed = after.go("a8", "b8")
        assertEquals(Man(bob, BOMB) to listOf(SERGEANT), bombed.men[square("b8")] to bombed.lost[0])

        val beaten = after.copy(men = after.men + (square("d8") to Man(ann, MAJOR))).go("d8", "c8")
        assertEquals(Man(ann, MAJOR) to listOf(bob), beaten.men[square("c8")] to beaten.out)
    }

    @Test
    fun whoeverCannotMoveInTheirTurnIsOutToo() {
        val state = turn("d5" to Man(ann, MAJOR), "a7" to Man(bob, BOMB), without = setOf(bob))
        val after = state.go("d5", "d6")

        assertEquals(listOf(bob), after.out)
        assertEquals(Notice("can't move, and is out", bob), after.said)
        assertEquals(cat, after.turn)

        val captured = after.copy(turn = ann, men = after.men + (square("a9") to Man(ann, MAJOR))).go("a9", "a8")
        assertEquals("only once", listOf(bob), captured.out)
        assertEquals(Notice("loses a Flag to a Major", bob), captured.said)
    }

    @Test
    fun aCaptureIsToldBeforeTheNextOneToGoOutIs() {
        val flagless = turn("a7" to Man(ann, SERGEANT), without = setOf(cat))
        val captured = generateSequence(Stratego.play(flagless, ann, Move.Play(square("a7").pile, listOf(0), square("a8").pile))) { Stratego.onward(it) }.mapNotNull { it.said?.text }.toList()

        assertEquals(listOf("captures the green flag!", "can't move, and is out"), captured.takeLast(2))
    }

    @Test
    fun whenNobodyCanMoveThoseStillInDraw() {
        val state = turn("d5" to Man(ann, SERGEANT), "d6" to Man(bob, SERGEANT), without = seats(4).toSet()).copy(out = listOf(dan))

        assertEquals(outcomeOf(listOf(setOf(ann, bob, cat), setOf(dan))), Stratego.outcome(state.go("d5", "d6")))
    }

    @Test
    fun aDefusedBombCountsForWhoeverDefusedItAlone() {
        fun going(seat: Seat, from: String, to: String) = seat to Move.Play(square(from).pile, listOf(0), square(to).pile)

        val last = turn("a6" to Man(ann, MINER), "a7" to Man(bob, BOMB)).copy(out = listOf(cat, dan))
        val results = Stratego.results(last, players = 4, going(ann, "a6", "a7"), going(bob, "a11", "b11"), going(ann, "a7", "a8"))

        assertEquals(listOf(1, 0, 0, 0), results.line("Bombs defused"))
    }

    @Test
    fun theLastArmyWinsAndTheOthersArePlacedByWhenTheyWentOut() {
        val state = turn("o7" to Man(ann, SERGEANT)).copy(out = listOf(cat, bob))
        assertNull(Stratego.outcome(state))

        val won = state.go("o7", "o8")
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(dan), setOf(bob), setOf(cat))), Stratego.outcome(won))
        assertEquals(Notice("wins, with the others out", ann, Sound.CHEER), won.said)
    }

    @Test
    fun partnersWinOnceBothOthersAreOutThoughOneOfThemIsToo() {
        val state = turn("o7" to Man(ann, SERGEANT), "k14" to Man(ann, MARSHAL), rules = teams).copy(out = listOf(cat, bob))
        assertTrue("k15" !in state.goals("k14"))

        assertEquals(listOf(setOf(ann, cat), setOf(bob, dan)), Stratego.outcome(state.go("o7", "o8"))?.places)
        assertNull("one of them is not enough", Stratego.outcome(state.copy(out = emptyList()).go("o7", "o8")))
    }

    @Test
    fun manyTurnsWithoutAnAttackAreADrawAmongThoseStillIn() {
        val state = turn("d5" to Man(ann, MAJOR)).copy(out = listOf(dan))

        assertNull(Stratego.outcome(state.copy(quiet = 3 * Stratego.QUIET - 2).go("d5", "d6")))
        assertEquals(outcomeOf(listOf(setOf(ann, bob, cat), setOf(dan))), Stratego.outcome(state.copy(quiet = 3 * Stratego.QUIET - 1).go("d5", "d6")))
    }

    @Test
    fun aScoutBetweenTwoLakesGoesAlongItsRowAlone() {
        assertEquals(('a'..'o').filter { it != 'h' }.mapTo(mutableSetOf()) { "${it}6" }, turn("h6" to Man(ann, SCOUT)).goals("h6"))
    }
}
