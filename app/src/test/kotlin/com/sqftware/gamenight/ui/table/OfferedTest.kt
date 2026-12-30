package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every offer here is numbered, and the last of them has yet to be on screen a moment unless a test says it has. */
class OfferedTest {
    private val flip = Move.Flip(PileId("deck", Seat(0)), PileId("middle"))
    private val slap = Move.Take(PileId("middle"), PileId("deck", Seat(0)))
    private val draw = Move.Flip(PileId("deck", Seat(0)), PileId("hand", Seat(0)))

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
    fun aMoveListedTwiceStaysSoToBeShownAsLegal() = assertEquals(listOf(draw, slap, draw), both.then(1, listOf(draw, slap, draw)).moves)

    @Test
    fun aMoveSeatsRaceToMakeIsHeldOnlyUntilItCouldHaveBeenSeen() {
        val raced = Offered().then(0, listOf(draw, slap), raced = mapOf(slap to 0))
        assertEquals(emptyList<Move>(), raced.live(seen = Offered.NONE) { Offered.NONE })
        assertEquals(listOf(slap), raced.live(seen = Offered.NONE) { 0 })

        // Made already, it is held as long as any other, even if more is offered meanwhile
        val again = raced.making(slap).then(1, listOf(slap), raced = mapOf(slap to 0)).then(2, listOf(draw, slap), raced = mapOf(slap to 0))
        assertEquals(emptyList<Move>(), again.live(seen = 0) { 2 })
    }

    @Test
    fun aPieceThatCouldOnlyBeTriedIsHeldAsNewOnceItIsRacedFor() {
        val uncovered = Offered().then(0, listOf(draw, slap), raced = mapOf(draw to 0)).then(1, listOf(slap), raced = mapOf(slap to 0))

        assertEquals(emptyList<Move>(), uncovered.live(seen = 0))
        assertEquals(listOf(slap), uncovered.live(seen = 0) { 1 })
        assertEquals("only the first time", listOf(slap), uncovered.then(2, listOf(slap, draw), raced = mapOf(slap to 0, draw to 0)).live(seen = 0) { 1 })
    }

    @Test
    fun theSlapAfterOnesOwnFlipStaysLive() = assertEquals(listOf(slap), both.making(flip).then(1, listOf(slap)).live(seen = 0))

    @Test
    fun aWordIsWrittenRightAfterAnotherThoughThatIsNewOnTheList() {
        val write = Move.Write("Write it", least = 3, most = 17)
        val remove = Move.PointAt(PileId("paper"), 0, "Remove")
        val written = Offered().then(0, listOf(write), raced = mapOf(write to 0)).making(write.copy(text = "STAR")).then(1, listOf(remove, write), raced = mapOf(remove to 1, write to 0))

        assertEquals(listOf(write), written.live(seen = 0))
    }

    @Test
    fun theWordsBesideOneThatHasGoneAreHeld() {
        val (call, draw) = listOf("Last card!", "Draw").map { Move.Say(it) }
        val all = Offered().then(0, listOf(call, draw, flip), raced = mapOf(call to 0))

        assertEquals(listOf(flip), all.then(1, listOf(draw, flip)).live(seen = 0))
        assertEquals(listOf(draw, flip), all.then(1, listOf(draw, flip)).live(seen = 1))
        assertEquals("not those beside one that came", listOf(draw), Offered().then(0, listOf(draw)).then(1, listOf(call, draw)).live(seen = 0))
    }

    @Test
    fun theWordsBesideAPlaysOwnButtonAreHeldButForARace() {
        val (done, call) = listOf("Done", "Last card!").map { Move.Say(it) }
        val play = Move.Play(PileId("hand", Seat(0)), listOf(0), PileId("middle"))
        val played = Offered().then(0, listOf(play, done, call)).making(play).then(1, listOf(done, call), raced = mapOf(call to 0))

        assertEquals(listOf(call), played.live(seen = 0))
    }

    @Test
    fun aWordRacedForIsNewOnceSomethingElsePromptsIt() {
        val ok = Move.Say("OK")
        val asked = Offered().then(0, listOf(ok), raced = mapOf(ok to 0))

        assertEquals("while others answer", listOf(ok), asked.then(1, listOf(ok), raced = mapOf(ok to 0)).live(seen = 0))
        assertEquals("to what came since", emptyList<Move>(), asked.then(1, listOf(ok), raced = mapOf(ok to 1)).live(seen = 0))
        assertEquals("only until it could have been seen", listOf(ok), asked.then(1, listOf(ok), raced = mapOf(ok to 1)).live(seen = 0) { 1 })
    }

    @Test
    fun soIsAPlayOrAUseThatHasAButton() {
        val hand = PileId("hand", Seat(0))
        val worded = listOf(Move.Play(hand, listOf(0), PileId("stack"), word = "Play"), Move.PointAt(hand, 0, "Use"))
        val asked = Offered().then(0, worded, raced = worded.associateWith { 0 })

        assertEquals(emptyList<Move>(), asked.then(1, worded, raced = worded.associateWith { 1 }).live(seen = 0))
    }

    @Test
    fun aRepeatedFlipIsHeld() {
        val again = Offered().then(0, listOf(flip)).making(flip).then(1, listOf(flip))

        assertEquals(emptyList<Move>(), again.live(seen = 0))
        assertEquals(listOf(flip), again.live(seen = 1))
    }

    @Test
    fun aCardToTurnOntoAPileThatSeatsRaceToTakeIsNeverHeldThoughASecondSlapIs() {
        val racing = mapOf<Move, Int>(slap to 0)
        val turned = Offered().then(0, listOf(flip, slap), raced = racing)

        assertEquals("once it is their turn", listOf(flip), turned.live(seen = Offered.NONE))
        assertEquals("again", listOf(flip, slap), turned.making(flip).then(1, listOf(flip, slap), raced = racing).live(seen = 0))
        assertEquals("not a second slap", listOf(flip), turned.making(slap).then(1, listOf(flip, slap), raced = racing).live(seen = 0))
        assertEquals("nor one onto another pile", emptyList<Move>(), Offered().then(0, listOf(draw, slap), raced = racing).live(seen = Offered.NONE))
    }

    @Test
    fun aPlayOfAnyFewCardsIsHeldWhicheverWereMade() {
        val anyTwo = Move.Play(PileId("hand", Seat(0)), listOf(0, 1, 2), PileId("middle"), most = 2)
        val again = Offered().then(0, listOf(anyTwo, slap)).making(anyTwo.copy(positions = listOf(1))).then(1, listOf(anyTwo))

        assertEquals(emptyList<Move>(), again.live(seen = 0))
    }

    @Test
    fun whatThereIsToArrangeIsHeldOnlyWhereThereWasNothingBefore() {
        val (rack, spots) = PileId("rack") to listOf(PileId("red"), PileId("black"))
        fun spread(vararg pieces: Int) = Move.Arrange(pieces.map { PiecePlace(rack, it) }, spots)
        val first = Offered().then(0, listOf(spread(0, 1)))

        assertEquals(listOf(spread(0)), first.making(Move.Play(rack, listOf(0), spots[0], most = 1)).then(1, listOf(spread(0))).live(seen = 0))
        assertEquals(emptyList<Move>(), first.then(1, emptyList()).then(2, listOf(spread(0, 1))).live(seen = 1))
    }

    @Test
    fun anUnchangedListIsNeverHeld() {
        assertEquals(listOf(flip, slap), both.then(0, listOf(flip, slap)).live(seen = 0))
        assertEquals(listOf(flip, slap), both.then(3, listOf(flip, slap)).live(seen = 0))
    }

    @Test
    fun aMoveIsHeldForHavingBeenMadeOnlyTheFirstTimeItIsOfferedAgain() =
        assertEquals(listOf(flip, slap), both.making(flip).then(1, listOf(flip, slap)).then(2, listOf(flip, slap)).live(seen = 1))

    /** As a card that is offered again as another of its seat's is seen. */
    @Test
    fun aPlayIsHeldAfterAMomentOfItsSeatsTurnWithNothingToDo() {
        val guess = Move.Play(PileId("word"), listOf(0), PileId("guess"))

        assertEquals(emptyList<Move>(), Offered().then(0, listOf(guess)).then(1, emptyList()).then(2, listOf(guess)).live(seen = 1))
    }

    @Test
    fun aMoveThatWasWithdrawnIsNewWhenItIsBack() = assertEquals(listOf(slap), both.then(1, listOf(slap)).then(2, listOf(flip, slap)).live(seen = 1))
}
