package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every offer here is numbered, and the last of them has yet to be on screen a moment unless a test says it has. */
class OfferedTest {
    private val flip = Move.Flip(PileId("deck", Seat(0)), PileId("middle"))
    private val slap = Move.Take(PileId("middle"), PileId("deck", Seat(0)))

    private val both = Offered().then(0, listOf(flip, slap))

    @Test
    fun aNewlyOfferedMoveIsHeld() {
        assertEquals(emptyList<Move>(), both.live(seen = Offered.NONE))
        assertEquals(listOf(flip, slap), both.live(seen = 0))

        val flipIsNew = Offered().then(0, listOf(slap)).then(4, listOf(flip, slap))
        assertEquals(listOf(slap), flipIsNew.live(seen = 0))
        assertEquals(listOf(flip, slap), flipIsNew.live(seen = 4))
    }

    @Test
    fun aMoveSeatsRaceToMakeIsHeldOnlyUntilItCouldHaveBeenSeen() {
        val raced = Offered().then(0, listOf(flip, slap), raced = setOf(slap))
        assertEquals(emptyList<Move>(), raced.live(seen = Offered.NONE) { Offered.NONE })
        assertEquals(listOf(slap), raced.live(seen = Offered.NONE) { 0 })

        // Made already, it is held as long as any other, even if more is offered meanwhile
        val again = raced.making(slap).then(1, listOf(slap), raced = setOf(slap)).then(2, listOf(flip, slap), raced = setOf(slap))
        assertEquals(emptyList<Move>(), again.live(seen = 0) { 2 })
    }

    @Test
    fun aPieceThatCouldOnlyBeTriedIsHeldAsNewOnceItIsRacedFor() {
        val uncovered = Offered().then(0, listOf(flip, slap), raced = setOf(flip)).then(1, listOf(slap), raced = setOf(slap))

        assertEquals(emptyList<Move>(), uncovered.live(seen = 0))
        assertEquals(listOf(slap), uncovered.live(seen = 0) { 1 })
        assertEquals("only the first time", listOf(slap), uncovered.then(2, listOf(slap, flip), raced = setOf(slap, flip)).live(seen = 0) { 1 })
    }

    @Test
    fun theSlapAfterOnesOwnFlipStaysLive() = assertEquals(listOf(slap), both.making(flip).then(1, listOf(slap)).live(seen = 0))

    @Test
    fun theWordsBesideOneThatHasGoneAreHeld() {
        val (uno, draw) = listOf("Uno!", "Draw").map { Move.Say(it) }
        val all = Offered().then(0, listOf(uno, draw, flip), raced = setOf(uno))

        assertEquals(listOf(flip), all.then(1, listOf(draw, flip)).live(seen = 0))
        assertEquals(listOf(draw, flip), all.then(1, listOf(draw, flip)).live(seen = 1))
        assertEquals("not those beside one that came", listOf(draw), Offered().then(0, listOf(draw)).then(1, listOf(uno, draw)).live(seen = 0))
    }

    @Test
    fun theWordsBesideAPlaysOwnButtonAreHeldButForARace() {
        val (done, uno) = listOf("Done", "Uno!").map { Move.Say(it) }
        val play = Move.Play(PileId("hand", Seat(0)), listOf(0), PileId("middle"))
        val played = Offered().then(0, listOf(play, done, uno)).making(play).then(1, listOf(done, uno), raced = setOf(uno))

        assertEquals(listOf(uno), played.live(seen = 0))
    }

    @Test
    fun aRepeatedFlipIsHeld() {
        val again = Offered().then(0, listOf(flip)).making(flip).then(1, listOf(flip))

        assertEquals(emptyList<Move>(), again.live(seen = 0))
        assertEquals(listOf(flip), again.live(seen = 1))
    }

    @Test
    fun aPlayOfAnyFewCardsIsHeldWhicheverWereMade() {
        val anyTwo = Move.Play(PileId("hand", Seat(0)), listOf(0, 1, 2), PileId("middle"), most = 2)
        val again = Offered().then(0, listOf(anyTwo, slap)).making(anyTwo.copy(positions = listOf(1))).then(1, listOf(anyTwo))

        assertEquals(emptyList<Move>(), again.live(seen = 0))
    }

    @Test
    fun anUnchangedListIsNeverHeld() {
        assertEquals(listOf(flip, slap), both.then(0, listOf(flip, slap)).live(seen = 0))
        assertEquals(listOf(flip, slap), both.then(3, listOf(flip, slap)).live(seen = 0))
    }

    @Test
    fun aMoveIsHeldForHavingBeenMadeOnlyTheFirstTimeItIsOfferedAgain() =
        assertEquals(listOf(flip, slap), both.making(flip).then(1, listOf(flip, slap)).then(2, listOf(flip, slap)).live(seen = 1))

    @Test
    fun aPlayIsAsItWasAfterAMomentOfItsSeatsTurnWithNothingToDo() {
        val play = Move.Play(PileId("hand", Seat(0)), listOf(0), PileId("middle"))
        val before = Offered().then(0, listOf(play, flip))

        fun Offered.afterAMoment(isWaitedOn: Boolean = true) = then(1, emptyList(), isWaitedOn = isWaitedOn).then(2, listOf(play, flip)).live(seen = 1)

        assertEquals(listOf(play), before.afterAMoment())
        assertEquals("its turn was over", emptyList<Move>(), before.afterAMoment(isWaitedOn = false))
        assertEquals("the moment came of its own play", emptyList<Move>(), before.making(play).afterAMoment())
    }

    @Test
    fun aMoveThatWasWithdrawnIsNewWhenItIsBack() = assertEquals(listOf(slap), both.then(1, listOf(slap)).then(2, listOf(flip, slap)).live(seen = 1))
}
