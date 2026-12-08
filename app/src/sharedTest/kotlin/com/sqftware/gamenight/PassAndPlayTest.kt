package com.sqftware.gamenight

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import com.sqftware.gamenight.ui.cards.spoken
import com.sqftware.gamenight.ui.table.looker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** A game with hands on one phone, passed between its two players and played by touch. */
@RunWith(AndroidJUnit4::class)
class PassAndPlayTest : PhonesNearby() {
    private val names = listOf("Ann", "Player 2")
    private val phone by lazy { phone("Pixel 8") }

    private val playing get() = phone.screen as Screen.Playing

    private fun snapshot(seat: Seat) = runBlocking { playing.links[seat.index].snapshots.first() }

    private fun hand(seat: Seat): List<Card?> = snapshot(seat).view.piles.single { it.id == Shithead.hand(seat) }.cards

    private fun isSeen(card: Card?) = compose.onAllNodes(hasContentDescription(card.spoken()), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun deal(phone: GameNightModel = this.phone) {
        show(phone)
        tap("Shithead")
        tap("Player 1")
        compose.nameField().performTextInput("Ann")
        tap("Save")
        compose.awaitNoKeyboard()
        shoot("pass-setup")
        tap("Deal")
    }

    /** Lets the moment pass before a curtain can be lifted. */
    private fun lift(name: String) {
        compose.settle()
        tap("I'm $name")
    }

    @Test
    fun aHandIsSeenOnlyOnceItsOwnPlayerSaysThePhoneIsTheirs() {
        val players = sensiblePlayers(2)
        val lookers = mutableListOf<Seat>()
        deal()

        repeat(16) {
            val seat = checkNotNull(looker(playing.looker, snapshot(Seat(0)).toAct))
            val other = Seat(1 - seat.index)

            if (seat != playing.looker) {
                compose.waitForIdle()
                if (playing.looker != null) {
                    assertTrue("$other does not see what came of its move", hand(other).all(::isSeen))
                    assertFalse(compose.shows("Pass the phone to ${names[seat.index]}"))
                    compose.mainClock.advanceTimeBy(2_000)
                }
                assertTrue(compose.shows("Pass the phone to ${names[seat.index]}"))
                assertTrue("a hand shows through the curtain", (hand(seat) + hand(other)).none(::isSeen))
                shoot("pass-curtain-$it")
                lift(names[seat.index])
                lookers += seat
            }

            compose.waitForIdle()
            assertTrue("$seat does not see its own hand", hand(seat).all(::isSeen))
            assertTrue("$seat sees the hand of $other", hand(other).none(::isSeen))
            compose.makeByTouch(checkNotNull(players[seat.index].answer(snapshot(seat))))
        }

        // Each swaps cards in turn, and then they play
        assertEquals(listOf(Seat(0), Seat(1)), lookers.take(2))
        assertTrue("$lookers", lookers.size > 2)
    }

    /** Who may start a game of two dealt from [seed], once both are ready. */
    private fun starters(rules: Rules, seed: Long): List<Seat> {
        val ready = seats(2).fold(Shithead.start(2, rules, seed)) { state, seat -> Shithead.play(state, seat, CardMove.Say("Ready")) }

        return seats(2).filter { Shithead.legalMoves(ready, it).isNotEmpty() }
    }

    @Test
    fun whoStartsIsPickedRatherThanGoingToWhoeverHasThePhone() {
        val seed = generateSequence(1L) { it + 1 }.first { starters(Rules.DEFAULT, it).size == 2 && starters(Rules.DEFAULT.withoutRaces(), it) == listOf(Seat(0)) }
        deal(phone("Pixel 8", seed))

        for (name in names) {
            lift(name)
            compose.settle()
            tap("Ready")
            compose.mainClock.advanceTimeBy(2_000)
        }
        shoot("pass-starter")

        compose.waitForIdle()
        assertTrue(compose.shows("Pass the phone to Ann"))
        assertTrue(compose.shows(hasText("Ann starts with", substring = true)))
    }

    @Test
    fun theCurtainOffersAWayOut() {
        deal()
        compose.back()
        tap("Keep playing")
        assertTrue(compose.shows("Pass the phone to Ann"))

        compose.back()
        tap("Leave")
        assertEquals(Screen.Home, phone.screen)
    }

    @Test
    fun aCardPickedIsPutBackWhenThePhoneMovesOn() {
        val picked = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Picked")
        deal()
        lift("Ann")
        compose.settle()
        compose.touchCard(Shithead.hand(Seat(0)), 0)
        assertTrue(compose.shows(picked))

        for (seat in listOf(Seat(1), Seat(0))) {
            compose.runOnUiThread { playing.looker = seat }
            compose.waitForIdle()
            assertTrue(hand(seat).all(::isSeen))
            assertFalse(compose.shows(picked))
        }
    }
}
