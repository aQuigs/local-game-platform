package com.sqftware.gamenight

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Whole games of Shithead between two phones. The phone that is drawn is played only by touching what its screen offers,
 * so a move the table could not offer, or offered wrongly, would leave the game unfinished.
 */
@RunWith(AndroidJUnit4::class)
class ShitheadNearbyTest : PhonesNearby() {
    @get:Rule
    override val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(phone: GameNightModel) {
        compose.setContent { GameNightTheme { GameNightApp(phone, TestAccess()) } }
    }

    /**
     * Plays the game just dealt to its end, with the phone that is drawn in [seat], and checks that everything a player
     * does was done there by touch: the shuffle is one that asks for all of it.
     */
    private fun playedThrough(seat: Seat, here: GameNightModel, other: GameNightModel) {
        val players = sensiblePlayers(2)
        var burned = false

        awaitText("Pick 3 cards to lay face up")
        val touched = playHands(
            here,
            players[seat.index],
            listOf(other to players[1 - seat.index]),
            each = {
                // Waited for once the game has said it, since the next move takes it off the screen
                if (BURNS in here.showing()?.view?.notice?.text.orEmpty()) {
                    await("the burn to be drawn") { compose.shows(hasText(BURNS, substring = true)) }
                    burned = true
                }
            },
        )

        assertTrue("it chose its face-up cards", touched.first().let { it is CardMove.Play && it.to == Shithead.faceUp(seat) })
        assertTrue("it took the pile", touched.any { it is CardMove.Take })
        assertTrue("it played a card it could not see", touched.any { it is CardMove.Play && it.from == Shithead.blind(seat) })
        assertTrue("it saw the pile burned", burned)

        assertTrue(compose.shows(hasText("is the Shithead", substring = true)))
        assertTrue(compose.shows(hasText("1st", substring = true)))
        assertNotNull(here.showing()?.outcome)
        await("both phones to know how it ended") { other.showing()?.outcome == here.showing()?.outcome }
    }

    @Test
    fun aHostPlaysAWholeGameByTouch() {
        val ann = phone("Ann", seed = aShuffleThatShowsEverything(Seat(0)))
        val bea = phone("Bea")
        show(ann)

        hostByTouch("Shithead")
        assertEquals("Shithead", theTable().sign?.game)
        bea.joins()
        awaitText("Bea")
        tap("Deal")

        playedThrough(Seat(0), here = ann, other = bea)
    }

    @Test
    fun aGuestPlaysAWholeGameByTouch() {
        val ann = phone("Ann", seed = aShuffleThatShowsEverything(Seat(1)))
        val bea = phone("Bea")
        show(bea)

        ann.hosts(Shithead)
        joinByTouch("Ann")
        awaitText("Waiting for Ann to deal")
        ann.deals()

        playedThrough(Seat(1), here = bea, other = ann)
    }

    private companion object {
        const val BURNS = "burns the pile"
    }
}
