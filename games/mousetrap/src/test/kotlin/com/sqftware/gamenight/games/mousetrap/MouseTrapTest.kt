package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.Placement
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MouseTrapTest : GameContract<MouseTrapState>(MouseTrap) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cy = Seat(2)

    /** The trap is yet to be told how it is held. */
    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)

    private val whole = Contraption(built = Contraption.PARTS)

    /** For Ann to roll. */
    private fun state(spaces: List<Int>, cheese: List<Int> = spaces.map { 0 }, trap: Contraption = Contraption()) =
        MouseTrapState(seed = 1, ann, Contenders(spaces.size), spaces, cheese, trap, said = Notice(""))

    /** Once a die that shows [face] has been rolled for a mouse, up to what a player does next. */
    private fun MouseTrapState.rolling(face: Int, mouse: Seat = turn) = copy(face = face, phase = Phase.Rolling(mouse)).settling()

    private fun MouseTrapState.settling() = MouseTrap.settled(this)

    private fun MouseTrapState.making(move: Move) = MouseTrap.play(this, turn, move).settling()

    /** Once Ann has put on a loose piece so, and let go of it. */
    private fun MouseTrapState.putting(piece: LoosePiece, lying: Placement = piece.set): MouseTrapState {
        val held = trap.copy(held = piece, lies = trap.lies + (piece to lying), told = trap.told + 1)

        return making(Move.Hold(MouseTrap.trap, held)).let { it.making(Move.Hold(MouseTrap.trap, it.trap.copy(held = null, told = it.trap.told + 1))) }
    }

    private fun MouseTrapState.cranking(jolt: Int = 100) = making(Move.Hold(MouseTrap.trap, trap.copy(turned = Contraption.SNAPS, jolt = jolt, told = trap.told + 1)))

    /** With Ann on Turn Crank and the others where they are. */
    private fun atTheCrank(vararg rivals: Int, cheese: List<Int> = List(rivals.size + 1) { 0 }) = state(listOf(CRANK) + rivals.toList(), cheese, whole).copy(phase = Phase.Cranking())

    @Test
    fun theTrackIsAsPrinted() {
        fun Space.printed() = when (this) {
            is Space.Build -> if (parts == 2) "build 2" else players.joinToString("-")
            is Space.Cheese -> if (pieces > 0) "+$pieces" else "$pieces"
            is Space.Go -> ">$to"
            Space.Rob -> "rob"
            Space.Crank -> "crank"
            Space.Safe -> "safe"
            Space.Nothing -> "."
        }

        assertEquals(
            ". 2 +2 2-3-4 2 >3 2-3-4 +1 2-3-4 2-3 >14 2-3-4 2 >0 2-3-4 >9 2 2-3-4 2-3 2 2-3-4 . 2-3-4 2 -2 2 2-3-4 >21 2-3-4 2-3 " +
                ">49 2 2-3-4 >29 2 2-3-4 2-3 rob 2-3-4 -3 2-3-4 2-3 >36 2 safe build 2 crank build 2 +2 +2",
            TRACK.joinToString(" ") { it.printed() },
        )
        assertEquals(SAFE, next(WHEEL))
    }

    @Test
    fun aPartIsAddedOnlyWithSoManyInTheGame() {
        val two = state(listOf(0, 0)).rolling(1)
        val three = state(listOf(0, 0, 0)).rolling(1)

        assertEquals(Phase.Building(1), two.phase)
        assertEquals(bob, three.turn)

        val built = two.making(MouseTrap.build)
        assertEquals(1, built.trap.built)
        assertEquals(listOf(1, 0), built.cheese)
        assertEquals(bob, built.turn)
    }

    @Test
    fun twoPartsAreAddedForTwoCheesesOrTheLastOneForOne() {
        val pair = state(listOf(SAFE, 0)).rolling(1)
        assertEquals(listOf(2, 0), pair.making(MouseTrap.build).making(MouseTrap.build).cheese)

        val last = state(listOf(SAFE, 0), trap = Contraption(built = Contraption.PARTS - 1)).rolling(1).making(MouseTrap.build)
        assertEquals(listOf(1, 0), last.cheese)
        assertTrue(last.trap.isBuilt)
        assertEquals(bob, last.turn)

        assertEquals(bob, state(listOf(SAFE, 0), trap = whole).rolling(1).turn)
    }

    @Test
    fun aMouseThatIsSentOnDoesNothingWhereItComesTo() {
        val ahead = state(listOf(29, 0)).rolling(1)

        assertEquals(listOf(WHEEL, 0), ahead.spaces)
        assertEquals(listOf(0, 0), ahead.cheese)
        assertEquals(bob, ahead.turn)
    }

    @Test
    fun cheeseComesFromThePileAndThenFromWhoeverHasTheMost() {
        assertEquals(listOf(2, 0), state(listOf(0, 0)).rolling(2).cheese)
        assertEquals(listOf(0, 5, 0), state(listOf(23, 0, 0), listOf(1, 5, 0)).rolling(1).cheese)

        assertEquals(listOf(4, 27, 21), state(listOf(0, 0, 0), listOf(2, 29, 21)).rolling(2).cheese)
        assertEquals(listOf(3, 1, 0), state(listOf(36, 0, 0), listOf(0, 4, 0)).rolling(1).cheese)
        assertEquals(listOf(2, 0, 0), state(listOf(36, 0, 0), listOf(0, 2, 0)).rolling(1).cheese)

        val tied = state(listOf(36, 0, 0), listOf(0, 4, 4)).rolling(1)
        assertEquals(setOf(Move.Point(bob), Move.Point(cy)), MouseTrap.choices(tied, ann).map { it.move }.toSet())
        assertEquals(listOf(3, 4, 1), tied.making(Move.Point(cy)).cheese)
    }

    @Test
    fun aPartIsPaidForByTheRichestOnceThePileIsEmpty() {
        val built = state(listOf(3, 0, 0), listOf(2, 30, 20)).rolling(3).making(MouseTrap.build)

        assertEquals(listOf(3, 29, 20), built.cheese)
        assertEquals(1, built.trap.built)
    }

    @Test
    fun nobodyLosesMoreThanTheyHave() {
        assertEquals(listOf(0, 3), state(listOf(38, 0), listOf(2, 3)).rolling(1).cheese)

        val none = state(listOf(38, 0), listOf(0, 3)).rolling(1)
        assertEquals(listOf(0, 3), none.cheese)
        assertEquals("rolls 1", none.said.text)
    }

    /** Or the second of two that end the same would not be seen. */
    @Test
    fun everyLaunchIsPlayedOnItsOwn() {
        fun again(state: MouseTrapState) = LoosePiece.entries.filter { it !in state.trap.lies }.fold(state) { before, piece -> before.putting(piece) }
        val first = again(atTheCrank(WHEEL)).cranking(jolt = 1_800)
        val second = again(first.copy(turn = ann, spaces = listOf(CRANK, WHEEL), phase = Phase.Cranking())).cranking(jolt = 1_800)

        assertTrue(second.trap.told > first.trap.told)
    }

    @Test
    fun aCheeseRollsForARivalWhoDoesNothingWhereTheyComeTo() {
        val aimed = atTheCrank(41, SAFE, cheese = listOf(2, 0, 0)).making(Move.Point(bob))
        assertTrue(MouseTrap.choices(aimed, ann).none { it.move == Move.Point(cy) })

        val rolled = aimed.making(MouseTrap.roll)
        assertEquals(1, rolled.cheese[0])
        assertEquals(generateSequence(41, ::next).elementAt(rolled.face), rolled.spaces[1])
        assertEquals(ann, rolled.turn)
        assertEquals(bob, atTheCrank(41).making(MouseTrap.done).turn)
    }

    @Test
    fun aTurnAtTheCrankWithNobodyToCatchOrMoveIsOver() {
        fun after(rival: Int, cheese: Int) = state(listOf(CRANK - 1, rival), listOf(cheese, 0), whole).rolling(1).turn

        assertEquals("a mouse on Safe is not to be moved", bob, after(SAFE, cheese = 5))
        assertEquals("nor is any without cheese", bob, after(41, cheese = 0))
        assertEquals(ann, after(41, cheese = 5))
        assertEquals(ann, after(WHEEL, cheese = 0))
    }

    @Test
    fun aPieceStaysWhereItIsPutUnlessItLiesTooLightly() {
        val loose = atTheCrank(WHEEL)

        assertEquals(LoosePiece.CAGE.set, loose.putting(LoosePiece.CAGE).trap.lies[LoosePiece.CAGE])
        assertFalse(LoosePiece.CAGE in loose.putting(LoosePiece.CAGE, Placement(950)).trap.lies)
        assertFalse(LoosePiece.DIVER in loose.putting(LoosePiece.DIVER, Placement(5_000)).trap.lies)
        assertFalse(LoosePiece.BUCKET in loose.putting(LoosePiece.BUCKET, Placement(700)).trap.lies)
    }

    @Test
    fun aPieceSetTooQuicklyToBeSeenInHandStaysLikeAnyOther() {
        fun MouseTrapState.flicking(vararg set: Pair<LoosePiece, Placement>) = making(Move.Hold(MouseTrap.trap, trap.copy(lies = trap.lies + set, told = trap.told + 1))).trap.lies.keys
        val loose = atTheCrank(WHEEL)

        assertEquals(setOf(LoosePiece.CAGE), loose.flicking(LoosePiece.CAGE to LoosePiece.CAGE.set))
        assertEquals(emptySet<LoosePiece>(), loose.flicking(LoosePiece.CAGE to Placement(950)))
        assertEquals("a hand holds one at a time", emptySet<LoosePiece>(), loose.flicking(LoosePiece.CAGE to LoosePiece.CAGE.set, LoosePiece.BOOT to LoosePiece.BOOT.set))
    }

    @Test
    fun theCrankTurnsOnlyOnceEveryPieceIsSet() {
        val unset = atTheCrank(WHEEL).putting(LoosePiece.BOOT)

        assertEquals(unset.trap, unset.cranking().trap)
    }

    @Test
    fun aCageOverAMouseWinsItsCheese() {
        val caught = LoosePiece.entries.fold(atTheCrank(WHEEL, 3, cheese = listOf(1, 5, 0))) { state, piece -> state.putting(piece) }.cranking()

        assertEquals(setOf(bob), (caught.phase as Phase.Caught).mice)
        assertEquals(setOf(LoosePiece.BOOT), caught.trap.lies.keys)

        val won = caught.making(MouseTrap.pickUp)
        assertEquals(listOf(6, 0, 0), won.cheese)
        assertEquals(setOf(ann, cy), won.contenders.stillIn)
        assertEquals(null, MouseTrap.outcome(won))
    }

    @Test
    fun aTrapThatStallsLetsEveryMouseUnderItRunToSafety() {
        val jerked = LoosePiece.entries.fold(atTheCrank(WHEEL, WHEEL)) { state, piece -> state.putting(piece) }.cranking(jolt = 1_800)

        assertEquals(listOf(CRANK, SAFE, SAFE), jerked.spaces)
        assertEquals("with nobody left to catch or move", bob, jerked.turn)
        assertEquals(1, jerked.launches)
    }

    @Test
    fun theLastMouseLeftWins() {
        val over = LoosePiece.entries.fold(atTheCrank(WHEEL)) { state, piece -> state.putting(piece) }.cranking().making(MouseTrap.pickUp)

        assertEquals(listOf(setOf(ann), setOf(bob)), MouseTrap.outcome(over)?.places)
    }

    /** Nobody is to read the end of a launch in anything but the launch itself. */
    @Test
    fun aLaunchTellsNothingOfHowItEndsBeforeItHas() {
        fun told(jolt: Int) = LoosePiece.entries.fold(atTheCrank(WHEEL)) { state, piece -> state.putting(piece) }.let {
            MouseTrap.play(it, ann, Move.Hold(MouseTrap.trap, it.trap.copy(turned = Contraption.SNAPS, jolt = jolt, told = it.trap.told + 1)))
        }.let { MouseTrap.view(it, bob) }.let { view -> view.copy(piles = view.piles.map { it.copy(pieces = emptyList()) }) }

        assertEquals(told(jolt = 100), told(jolt = 1_800))
    }
}
