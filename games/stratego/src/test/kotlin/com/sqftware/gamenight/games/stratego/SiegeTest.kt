package com.sqftware.gamenight.games.stratego

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Soldier
import com.sqftware.gamenight.table.SoldierRole
import com.sqftware.gamenight.table.SoldierRole.CANNON
import com.sqftware.gamenight.table.SoldierRole.CAPTAIN
import com.sqftware.gamenight.table.SoldierRole.GENERAL
import com.sqftware.gamenight.table.SoldierRole.LIEUTENANT
import com.sqftware.gamenight.table.SoldierRole.MAJOR
import com.sqftware.gamenight.table.SoldierRole.MARSHAL
import com.sqftware.gamenight.table.SoldierRole.SCOUT
import com.sqftware.gamenight.table.SoldierRole.SERGEANT
import com.sqftware.gamenight.table.SoldierRole.SPY
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.reached
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stratego 4, the house rule for more than two armies. For four, h8 is the wall of the castle and h9 its tower, and the homes around it are those of Ann below, Bob on the left, Cat above and Dan on the right. */
class SiegeTest {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)
    private val dan = Seat(3)

    private val castle = Rules.DEFAULT.with(Stratego.castleOption, true)
    private val flags = listOf("h1", "a8", "h15", "o8")

    /** Ann's turn, with these soldiers of each and one more in a corner of their homes, for everyone to have a move. */
    private fun turn(vararg soldiers: Pair<String, Man>, flags: List<String> = this.flags, wins: List<Int> = List(4) { 0 }, lost: List<List<SoldierRole>> = List(4) { listOf(SERGEANT) }, rules: Rules = castle): StrategoState {
        val spare = listOf("e1" to Man(ann, LIEUTENANT), "a11" to Man(bob, LIEUTENANT), "k15" to Man(cat, LIEUTENANT), "o5" to Man(dan, LIEUTENANT))
        val men = (spare + soldiers).associate { (name, man) -> square(name) to man }

        return StrategoState(ann, rules, men, seed = 1, ready = seats(4).toSet(), steps = List(4) { emptyList() }, lost = lost, siege = Siege(flags.map(::square), wins))
    }

    private fun StrategoState.goals(from: String) = Stratego.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.from == square(from).pile }.mapTo(mutableSetOf()) { it.to.name }

    private fun StrategoState.step(from: String, to: String) = Stratego.play(this, turn, Move.Play(square(from).pile, listOf(0), square(to).pile))

    /** Once whatever fight there is is over. */
    private fun StrategoState.go(from: String, to: String) = step(from, to).settled()

    private fun StrategoState.leaving() = Stratego.play(this, turn, Stratego.leave)

    private fun StrategoState.flag(seat: Seat) = checkNotNull(siege).flags[seat.index].name

    private fun StrategoState.wins(seat: Seat) = checkNotNull(siege).wins[seat.index]

    private fun StrategoState.recruiter() = checkNotNull(siege).recruiter

    private fun names(some: String) = some.split(' ').toSet()

    @Test
    fun eachArmyFillsItsHomeButForItsCampWithItsFlagInTheMiddleOfTheBack() {
        for (players in 3..4) {
            val start = Stratego.start(players, castle, seed = 5)
            val ground = Ground.of(players, hasCastle = true)

            for (army in 0 until players) {
                val seat = seats(players)[(start.red.index + army) % players]
                val men = start.men.filterValues { it.seat == seat }

                assertEquals(ground.home(army).toSet() - ground.camp(army), men.keys)
                assertEquals(besiegers, men.values.groupingBy { it.role }.eachCount())
                assertEquals(ground.flag(army).name, start.flag(seat))
            }
        }
    }

    @Test
    fun theWallAdjoinsTwelveSpacesWithFourArmiesAndNineWithThree() {
        for ((players, around) in listOf(3 to 9, 4 to 12)) {
            val ground = Ground.of(players, hasCastle = true)
            val (wall, tower) = square("h8") to square("h9")

            assertEquals(around + 1, ground.beside.getValue(wall).size)
            for ((space, beside) in ground.beside - tower) for (other in beside - tower) assertTrue("$space by $other", space in ground.beside.getValue(other))
            assertEquals("all can be reached", ground.spaces.toSet(), wall.reached { ground.beside[it].orEmpty() })
        }
    }

    @Test
    fun aSoldierGoesOneSpaceAndNeitherIntoALakeNorOntoTheTower() {
        assertEquals(names("g4 i4 h3"), turn("h4" to Man(ann, MAJOR)).goals("h4"))
        assertEquals(names("g6 i6 h8"), turn("h6" to Man(ann, MAJOR)).goals("h6"))
        assertEquals(names("g6 h6 i6 f7 f8 f9 j7 j8 j9 g10 h10 i10"), turn("h8" to Man(ann, MAJOR)).goals("h8"))
    }

    @Test
    fun onlyOneSoldierIsOnTheWallAtATime() {
        val held = turn("h6" to Man(ann, MAJOR), "h8" to Man(ann, GENERAL))
        assertFalse("h8" in held.goals("h6"))

        val stormed = turn("h6" to Man(ann, MAJOR), "h8" to Man(cat, CAPTAIN)).go("h6", "h8")
        assertEquals(Man(ann, MAJOR), stormed.men[square("h8")])
    }

    @Test
    fun aCaptainGoesTwoSpacesAroundACornerButNoFartherThanWhomItAttacks() {
        val state = turn("f4" to Man(ann, CAPTAIN), "f5" to Man(bob, SERGEANT), "h4" to Man(cat, SERGEANT))
        assertEquals(names("f5 e4 g4 f3 d4 e5 e3 h4 g3 f2"), state.goals("f4"))

        val after = state.go("f4", "h4")
        assertEquals(Man(ann, CAPTAIN), after.men[square("h4")])
        assertNull(after.men[square("f4")])
    }

    @Test
    fun aScoutGoesAnyDistanceInLineThenMayAttackButNeitherOverALakeNorOverTheCastle() {
        assertEquals(names("d4 d6 d7 d8 d9 d10 d11 d12 c5 b5 a5 e5 f5"), turn("d5" to Man(ann, SCOUT)).goals("d5"))
        assertEquals("and at one at the end of it", names("d4 d6 d7 d8 c5 b5 e5"), turn("d5" to Man(ann, SCOUT), "d8" to Man(bob, SPY), "a5" to Man(ann, MAJOR), "f5" to Man(ann, MAJOR)).goals("d5"))
        assertEquals("onto the wall only from beside it", names("h8 a6 b6 c6 d6 e6 f6 g6 i6 j6 k6 l6 m6 n6 o6"), turn("h6" to Man(ann, SCOUT)).goals("h6"))
    }

    @Test
    fun aCannonShootsExactlyThreeSpacesOverLakesTooAndIsGoneWithWhomeverItHits() {
        val state = turn("h4" to Man(ann, CANNON), "k4" to Man(bob, MARSHAL), "g4" to Man(bob, SPY), "e4" to Man(bob, MARSHAL), "h8" to Man(cat, MARSHAL))
        assertEquals("not at one beside it, nor past that", names("h3 i4 k4 h8"), state.goals("h4"))
        assertFalse("nor over a flag", "k4" in state.copy(siege = Siege(listOf("j4", "a8", "h15", "o8").map(::square))).goals("h4"))

        val after = state.go("h4", "k4")
        assertEquals(listOf(null, null), listOf("h4", "k4").map { after.men[square(it)] })
        assertEquals("nobody won", 0, after.wins(ann))
        assertEquals(bob, after.turn)
    }

    @Test
    fun aCannonDoesNotShootOverTheCastleOrAnyone() {
        assertEquals(names("h8"), turn("h4" to Man(ann, CANNON), "h8" to Man(bob, SPY), "h10" to Man(bob, SPY)).goals("h4") - names("g4 i4 h3"))
        assertEquals(names("d5 e4"), turn("d4" to Man(ann, CANNON), "d6" to Man(cat, SPY), "d7" to Man(bob, SPY)).goals("d4"))
    }

    @Test
    fun whoeverHasAFlagTakesItAlongOneSpaceUnlessTheyLeaveIt() {
        val state = turn("d5" to Man(ann, SCOUT), flags = listOf("d5") + flags.drop(1))
        assertEquals(names("d4 d6 c5 e5"), state.goals("d5"))
        assertEquals("d6", state.go("d5", "d6").flag(ann))

        val left = state.leaving().go("d5", "d8")
        assertEquals("d5", left.flag(ann))
        assertFalse("the next one keeps its own", checkNotNull(left.siege).isLeaving)
    }

    @Test
    fun theWinnerOfAFightHasTheFlagOfWhomeverItBeatAndBringsBackASoldier() {
        val attacked = turn("d5" to Man(ann, MAJOR), "d6" to Man(bob, CAPTAIN), flags = listOf("h1", "d6", "h15", "o8")).go("d5", "d6")
        assertEquals("d6", attacked.flag(bob))
        assertEquals(ann, attacked.recruiter())

        val defended = turn("d5" to Man(ann, CAPTAIN), "d6" to Man(bob, MAJOR), flags = listOf("d5", "a8", "h15", "o8")).go("d5", "d6")
        assertEquals("d6", defended.flag(ann))
        assertEquals(bob, defended.recruiter())
        assertEquals("in Ann's turn, so that Bob's is next all the same", bob, Stratego.play(defended, bob, Stratego.skip).turn)
    }

    @Test
    fun aFlagStaysWhereItsSoldierWasShotForWhoeverComesByButBringsNobodyBack() {
        val after = turn("d4" to Man(ann, CANNON), "d6" to Man(ann, MAJOR), "g4" to Man(bob, MAJOR), "h4" to Man(ann, MAJOR), flags = listOf("h1", "g4", "h15", "o8")).go("d4", "g4")
        assertEquals("g4", after.flag(bob))
        assertNull(after.recruiter())

        val taken = after.copy(turn = ann).go("h4", "g4")
        assertNull("nobody left it there of their own accord", taken.recruiter())
        assertEquals("f4", taken.copy(turn = ann).go("g4", "f4").flag(bob))
    }

    @Test
    fun aFlagThatARivalLeftBringsASoldierBackToWhoeverTakesIt() {
        val left = turn("d5" to Man(ann, MAJOR), "f5" to Man(cat, MAJOR), "g4" to Man(ann, MAJOR), flags = listOf("d5") + flags.drop(1)).leaving().go("d5", "d6")

        assertNull("not to whoever left it", left.copy(turn = ann).go("d6", "d5").recruiter())
        assertEquals(cat, left.copy(turn = cat, men = left.men + (square("e5") to Man(cat, MAJOR))).go("e5", "d5").recruiter())
    }

    @Test
    fun sixFightsWonBringASoldierBackToTheCamp() {
        val won = turn("d5" to Man(ann, MAJOR), "d6" to Man(bob, CAPTAIN), wins = listOf(5, 0, 0, 0), lost = listOf(listOf(SCOUT, GENERAL, SCOUT), emptyList(), emptyList(), emptyList())).go("d5", "d6")
        assertEquals(ann, won.recruiter())
        assertEquals("nobody else goes on", emptyList<Move>(), Stratego.legalMoves(won, bob))

        val back = Stratego.play(won, ann, Move.Play(Stratego.lost(ann), listOf(0), square("h2").pile))
        assertEquals(Man(ann, GENERAL), back.men[square("h2")])
        assertEquals(listOf(SCOUT, SCOUT), back.lost[0])
        assertEquals(0, back.wins(ann))
        assertEquals(bob, back.turn)
        assertEquals(Notice("brings back a General", ann), back.said)
    }

    @Test
    fun theLastWinIsNotCountedWhileTheCampIsTaken() {
        val won = turn("d5" to Man(ann, MAJOR), "d6" to Man(bob, CAPTAIN), "h2" to Man(ann, SCOUT), wins = listOf(5, 0, 0, 0)).go("d5", "d6")

        assertNull(won.recruiter())
        assertEquals(5, won.wins(ann))
        assertEquals(bob, won.turn)
    }

    @Test
    fun whoeverPutsTheirOwnFlagOnTheTowerWins() {
        val state = turn("h8" to Man(ann, SCOUT), flags = listOf("h8") + flags.drop(1))
        assertTrue("h9" in state.goals("h8"))
        assertFalse("not without it", "h9" in state.leaving().goals("h8"))
        assertFalse("nor with another", "h9" in turn("h8" to Man(ann, SCOUT), flags = listOf("h1", "h8", "h15", "o8")).goals("h8"))

        val won = state.go("h8", "h9")
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob, cat, dan))), Stratego.outcome(won))
    }

    @Test
    fun partnersWinWithEitherFlagAndNeverAttackEachOther() {
        val rules = castle.with(Stratego.teamsOption, true)
        val state = turn("h8" to Man(ann, MAJOR), "h7" to Man(cat, SCOUT), "h6" to Man(cat, SCOUT), "g6" to Man(bob, SCOUT), flags = listOf("h1", "a8", "h8", "o8"), rules = rules)
        assertEquals(names("g6 i6 f7 f8 f9 j7 j8 j9 g10 h10 i10 h9"), state.goals("h8"))

        assertEquals(listOf(setOf(ann, cat), setOf(bob, dan)), Stratego.outcome(state.go("h8", "h9"))?.places)
        assertEquals(setOf(cat), Stratego.view(state, ann).partners)
    }

    @Test
    fun whoeverHasNoSoldiersLeftIsPassedOverAndTheLastArmyWins() {
        fun with(vararg men: Pair<String, Man>) = turn().copy(men = men.associate { (name, man) -> square(name) to man })

        assertEquals(cat, with("d4" to Man(ann, SCOUT), "k15" to Man(cat, SCOUT)).go("d4", "d5").turn)

        val last = with("d4" to Man(ann, MAJOR), "d5" to Man(cat, SCOUT)).copy(lost = List(4) { emptyList() }).go("d4", "d5")
        assertEquals(setOf(ann), last.winners)
    }

    @Test
    fun aGameKeepsItsCastleThatWasDealtBeforeThatWasAHouseRule() {
        val state = turn("d4" to Man(ann, SCOUT), rules = Rules.DEFAULT).go("d4", "d5")

        assertEquals(PrintedBoard.STRATEGO_FOR_FOUR, Stratego.view(state, ann).board)
        assertTrue("h8" in Stratego.view(state, ann).piles.map { it.id.name })
    }

    @Test
    fun theLastSoldiersTakingEachOtherIsADrawOfEveryone() {
        val state = turn().copy(men = mapOf(square("d4") to Man(ann, SCOUT), square("d5") to Man(bob, SCOUT)))

        assertEquals(outcomeOf(listOf(seats(4).toSet())), Stratego.outcome(state.go("d4", "d5")))
    }

    @Test
    fun aSoldierGoesNoMoreThanFiveTimesInARowBetweenTheSameSpaces() {
        val steps = (0..4).map { if (it % 2 == 0) Step(square("d4"), square("d5")) else Step(square("d5"), square("d4")) }
        val state = turn("d5" to Man(ann, MAJOR)).copy(steps = listOf(steps, emptyList(), emptyList(), emptyList()))

        assertFalse("d4" in state.goals("d5"))
        assertTrue("d4" in state.copy(steps = listOf(steps.drop(1), emptyList(), emptyList(), emptyList())).goals("d5"))
    }

    @Test
    fun aFlagThatARivalLeftBringsASoldierBackToItsOwnerToo() {
        val left = turn("d5" to Man(bob, MAJOR), "e5" to Man(ann, MAJOR), flags = listOf("d5") + flags.drop(1)).copy(turn = bob).leaving().go("d5", "d6")

        assertEquals(ann, left.copy(turn = ann).go("e5", "d5").recruiter())
    }

    @Test
    fun manyTurnsOfEachThatIsLeftWithoutAnAttackAreADraw() {
        val state = turn("d4" to Man(ann, SCOUT)).run { copy(men = men.filterValues { it.seat != dan }) }

        assertFalse(state.copy(quiet = 3 * Stratego.QUIET - 2).go("d4", "d5").winners.isNotEmpty())
        assertEquals("those that are left", setOf(ann, bob, cat), state.copy(quiet = 3 * Stratego.QUIET - 1).go("d4", "d5").winners)
    }

    @Test
    fun whoeverHasNoSoldiersLeftIsNotWaitedForToResign() {
        val state = turn().run { copy(men = men.filterValues { it.seat == ann || it.seat == cat }) }

        assertEquals(setOf(ann, cat), Stratego.resigning.stillIn(state, of = seats(4)))
    }

    /** A board for three, where Ann goes first from the foot of it. */
    private fun three(vararg soldiers: Pair<String, Man>, flags: List<String> = listOf("d1", "l1", "t1")) =
        Stratego.start(3, castle, seed = 1).run { copy(red = ann, turn = ann, ready = seats.toSet(), men = soldiers.associate { (name, man) -> square(name) to man }, siege = Siege(flags.map(::square))) }

    @Test
    fun aScoutFightsOneBesideItFromWhereItIsThoughAnotherLineLeadsThereAllAroundTheCastle() {
        val won = three("d6" to Man(ann, SCOUT), "e6" to Man(bob, SPY), "t1" to Man(cat, SPY), flags = listOf("d6", "l1", "t1")).step("d6", "e6")

        assertEquals(Step(square("d6"), square("e6")), won.last)
        assertEquals("e6", won.settled().flag(ann))
    }

    @Test
    fun linesBendAsTheyDoOnTheBoardForThree() {
        fun goals(name: String) = three(name to Man(ann, SCOUT), "t1" to Man(cat, SPY)).goals(name)

        // Up its file past the lake at the corner, and down into the home next to it
        assertEquals(names("b1 b2 b3 b4 b5 n6 n5 n4 n3 n2 n1 c6"), goals("b6"))
        // The next row goes around all three
        assertEquals(names("a5 h5 o5 n5"), goals("b5").filterTo(mutableSetOf()) { it.endsWith("5") })
        // And that by the wall around the castle
        assertEquals(names("c6 e6 m6 l6 k6 u6 t6 s6 h8"), goals("d6"))
    }

    @Test
    fun everyoneSeesTheirOwnHomeAtTheFootOfTheBoard() {
        for (players in 3..4) {
            val start = Stratego.start(players, castle, seed = 3)

            for (seat in seats(players)) {
                val own = Stratego.view(start, seat).piles.filter { it.kind == PieceKind.SOLDIER && (it.pieces.singleOrNull() as? Soldier)?.role != null && it.place is PilePlace.Cell }
                assertEquals(20, own.size)
                assertTrue(own.all { (it.place as PilePlace.Cell).row > 140 })
            }
        }
    }
}
