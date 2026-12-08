package com.sqftware.gamenight

import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.platform.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Whole games of Shithead between two phones. The phone that is drawn is played only by touching what its screen offers,
 * so a move the table could not offer, or offered wrongly, would leave the game unfinished.
 */
@RunWith(AndroidJUnit4::class)
class ShitheadNearbyTest : PhonesNearby() {
    /** What there is to picture of a game once [move]'s cards are picked. */
    private fun pictured(move: CardMove) = when {
        move is CardMove.Take -> "take"
        move is CardMove.Swap -> "swap"
        move !is CardMove.Play -> "pick"
        move.from.name == Shithead.blind(HOST).name -> "blind"
        move.positions.size > 1 -> "pick-several"
        else -> "pick"
    }

    /** Leaves the cards as they were dealt. */
    private fun swapsThereAndBack(here: GameNightModel) {
        fun piles() = here.showing()?.view?.piles
        val dealt = piles()
        val swap = here.showing()?.moves?.first { it is CardMove.Swap }!!

        compose.makeByTouch(swap)
        await("the cards to be swapped") { piles() != dealt }
        compose.makeByTouch(swap)
        await("them to be swapped back") { piles() == dealt }
    }

    /**
     * Plays the game just dealt to its end, with the phone that is drawn in [seat], and checks that everything a player
     * does was done there by touch: the shuffle is one that asks for all of it.
     */
    private fun playedThrough(seat: Seat, here: GameNightModel, other: GameNightModel) {
        val players = sensiblePlayers(2)
        val shot = mutableSetOf<String>()
        var burned = false

        // Each kind of thing a player does is pictured once, as the host does it
        fun shootOnce(state: String) {
            if (seat == HOST && shot.add(state)) shoot("shithead-$state")
        }

        awaitText("Swap cards, then tap Ready")
        swapsThereAndBack(here)
        val touched = playHands(
            here,
            players[seat.index],
            listOf(other to players[1 - seat.index]),
            picked = { shootOnce(pictured(it)) },
            each = {
                // Waited for once the game has said it, since the next move takes it off the screen
                if (BURNS in here.showing()?.view?.notice?.text.orEmpty()) {
                    await("the burn to be drawn") { compose.shows(hasText(BURNS, substring = true)) }
                    burned = true
                    shootOnce("burn")
                }
            },
        )

        assertTrue("it took the pile", touched.any { it is CardMove.Take })
        assertTrue("it played a card it could not see", touched.any { it is CardMove.Play && it.from == Shithead.blind(seat) })
        assertTrue("it saw the pile burned", burned)

        assertTrue(compose.shows(hasText("is the Shithead", substring = true)))
        assertTrue(compose.shows(hasText("1st", substring = true)))
        shootOnce("over")
        assertNotNull(here.showing()?.outcome)
        await("both phones to know how it ended") { other.showing()?.outcome == here.showing()?.outcome }
    }

    @Test
    fun aHostPlaysAWholeGameByTouch() {
        val ann = phone("Ann", seed = aShuffleThatShowsEverything(HOST))
        val bea = phone("Bea")
        show(ann)

        tap("Shithead")
        shoot("shithead-setup")
        tap("How to play")
        shoot("setup-how-to-play")
        tap("Close")
        tap("Open a table")
        awaitText("Your table")
        assertEquals("Shithead", theTable().sign?.game)
        bea.joins()
        awaitText("Bea")
        tap("Deal")

        playedThrough(HOST, here = ann, other = bea)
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
        val HOST = Seat(0)
        const val BURNS = "burns the pile"
    }
}
