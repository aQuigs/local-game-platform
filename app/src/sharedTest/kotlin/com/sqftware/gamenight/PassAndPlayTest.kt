package com.sqftware.gamenight

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.ui.pieces.spoken
import com.sqftware.gamenight.ui.table.looker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** A game on one phone, passed between its two players and played by touch. */
@RunWith(AndroidJUnit4::class)
class PassAndPlayTest : PhonesNearby() {
    private val phone by lazy { phone("Pixel 8") }

    private val playing get() = phone.screen as Screen.Playing

    private fun snapshot(seat: Seat) = runBlocking { playing.links[seat.index].snapshots.first() }

    private fun hand(seat: Seat): List<Card?> = snapshot(seat).view.piles.single { it.id == Shithead.hand(seat) }.pieces.map { it as Card? }

    private fun isSeen(card: Card?) = compose.onAllNodes(hasContentDescription(card.spoken()), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun deal(phone: GameNightModel = this.phone) {
        show(phone)
        tap("Shithead")
        tap("Pass this phone")
        tap("Player 1")
        compose.nameField().performTextInput("Ann")
        tap("Save")
        compose.awaitNoKeyboard()
        shoot("pass-setup")
        tap("Deal")
    }

    private fun press(button: String) {
        compose.settle()
        compose.onNodeWithContentDescription(button).performClick()
        compose.waitForIdle()
    }

    @Test
    fun aHandIsSeenOnlyOnceItsOwnPlayerShowsIt() {
        val players = sensiblePlayers(2)
        val lookers = mutableListOf<Seat>()
        var made: Move? = null
        deal()

        repeat(16) {
            val before = lookers.lastOrNull()
            val seat = checkNotNull(looker(before, snapshot(Seat(0)).toAct))
            val other = Seat(1 - seat.index)

            if (seat != before) {
                compose.waitForIdle()
                if (before != null) {
                    assertEquals("$other sees what came of $made", made !is Move.Say, hand(other).all(::isSeen))
                    compose.mainClock.advanceTimeBy(2_000)
                }
                await("the table to turn to $seat") { playing.looker == seat }
                assertTrue("a hand is seen before it is shown", (hand(seat) + hand(other)).none(::isSeen))
                assertTrue(compose.shows("Tap or hold to look"))
                shoot("pass-hidden-$it")
                press("Show hand")
                shoot("pass-shown-$it")
                lookers += seat
            }

            compose.waitForIdle()
            assertTrue("$seat does not see its own hand", hand(seat).all(::isSeen))
            assertTrue("$seat sees the hand of $other", hand(other).none(::isSeen))
            made = checkNotNull(players[seat.index].answer(snapshot(seat))).also { compose.makeByTouch(it) }
        }

        // Each swaps cards in turn, and then they play
        assertEquals(listOf(Seat(0), Seat(1)), lookers.take(2))
        assertTrue("$lookers", lookers.size > 2)
    }

    @Test
    fun aGameWithNothingToHideIsPassedAroundWhereEachSeatWritesOnItsSheet() {
        val players = sensiblePlayers(2)
        show(phone)
        tap("Dice")
        tap("Shut the Box")
        tap("Pass this phone")
        tap("Start")
        compose.waitForIdle()

        val first = snapshot(Seat(0)).toAct.single()
        while (first in snapshot(first).toAct) {
            compose.makeByTouch(checkNotNull(players[first.index].answer(snapshot(first))))
        }
        compose.openAtTable("Settings")
        compose.mainClock.advanceTimeBy(2_000)

        await("the table to turn to the next seat") { playing.looker == Seat(1 - first.index) }
        assertTrue("settings stay open as it does", compose.shows("My turn sound"))
        tap("Back")
        assertTrue(compose.shows("Roll"))
        assertFalse(compose.shows(hasContentDescription("Show hand")))
    }

    @Test
    fun handsThatAreTurnedUpAreSeenByEveryoneUntilTheNextAreDealt() {
        val players = sensiblePlayers(2)
        show(phone)
        tap("Tiles")
        tap("Dominoes")
        tap("Pass this phone")
        tap("Deal")

        while (nextHand !in snapshot(Seat(0)).moves) {
            val seat = snapshot(Seat(0)).toAct.single()

            compose.mainClock.advanceTimeBy(2_000)
            await("the table to turn to $seat") { playing.looker == seat }
            if (compose.shows(hasContentDescription("Show hand"))) press("Show hand")
            compose.makeByTouch(checkNotNull(players[seat.index].answer(snapshot(seat))))
            compose.waitForIdle()
        }

        assertFalse(compose.shows(hasContentDescription("Show hand")) || compose.shows(hasContentDescription("Hide hand")))
        shoot("pass-turned-up")

        compose.settle()
        tap("Next hand")
        compose.mainClock.advanceTimeBy(2_000)
        assertTrue(compose.shows(hasContentDescription("Show hand")))
    }

    @Test
    fun aGameThatStartsByItselfIsPassedToWhoeverMovesFirst() {
        show(phone)
        tap("Dice")
        tap("Liar's Dice")
        tap("Pass this phone")
        tap("Start")

        await("the dice to be rolled and the table to turn") { playing.looker in snapshot(Seat(0)).toAct }
        assertTrue(compose.shows(hasContentDescription("Show hand")))
    }

    @Test
    fun playersWhoCouldBothStartRaceToAndTheFirstToTapTheirNameDoes() {
        val phone = phone("Pixel 8", seed = generateSequence(1L) { it + 1 }.first { starters(it).size == 2 })
        deal(phone)

        repeat(2) {
            press("Show hand")
            compose.settle()
            tap("Ready")
            compose.mainClock.advanceTimeBy(2_000)
        }
        await("the race") { compose.shows("First to play a 3 starts") && compose.shows("Player 2") }
        compose.mainClock.autoAdvance = false
        shoot("pass-race-count")

        tap("Ann")
        assertEquals("a tap before the count is over counts", Seat(1), (phone.screen as Screen.Playing).looker)
        compose.mainClock.advanceTimeBy(4_000)
        compose.mainClock.autoAdvance = true
        shoot("pass-race")
        tap("Ann")

        compose.waitForIdle()
        assertEquals(Seat(0), (phone.screen as Screen.Playing).looker)
        shoot("pass-race-won")
        press("Show hand")
        assertTrue(compose.shows("Pick cards"))
    }

    /** Who may start a game of two dealt from [seed], once both are ready. */
    private fun starters(seed: Long): List<Seat> {
        val ready = seats(2).fold(Shithead.start(2, Rules.DEFAULT, seed)) { state, seat -> Shithead.play(state, seat, Move.Say("Ready")) }

        return seats(2).filter { Shithead.legalMoves(ready, it).isNotEmpty() }
    }

    @Test
    fun aCardPickedIsPutBackWhenItsHandIsHidden() {
        val picked = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Picked")
        deal()
        press("Show hand")
        compose.touchPiece(Shithead.hand(Seat(0)), 0)
        assertTrue(compose.shows(picked))

        press("Hide hand")
        assertTrue(hand(Seat(0)).none(::isSeen))

        press("Show hand")
        assertTrue(hand(Seat(0)).all(::isSeen))
        assertFalse(compose.shows(picked))
    }
}
