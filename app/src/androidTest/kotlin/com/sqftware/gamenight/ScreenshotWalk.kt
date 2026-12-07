package com.sqftware.gamenight

import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.platform.Seat
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Not a test: pictures, for a person to look at, of what no test of play between phones comes to. Those tests take their
 * own on the way, and all of them only when asked:
 * `./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.shots=true`
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotWalk : PhonesNearby() {
    @Before
    fun onlyWhenAsked() = assumeTrue("pictures were not asked for", shotsAskedFor)

    @Test
    fun aTableOfThreeAtShithead() = theFirstTurnsOfATableOf(3)

    @Test
    fun aTableOfFiveAtShithead() = theFirstTurnsOfATableOf(5)

    /** A table of [size] as its host sees it: choosing, waiting on the others, and its first turn. */
    private fun theFirstTurnsOfATableOf(size: Int) {
        val ann = phone("Ann")
        val guests = listOf("Bea", "Cy", "Dee", "Eve").take(size - 1).map { phone(it) }
        val players = sensiblePlayers(size)
        val shot = mutableSetOf<String>()
        show(ann)

        hostByTouch("Shithead")
        guests.forEach { it.joins() }
        awaitText(guests.last().name)
        tap("Deal")
        awaitText("Pick 3 cards to lay face up")

        playHands(
            ann,
            players[0],
            guests.mapIndexed { index, guest -> guest to players[index + 1] },
            picked = { move ->
                val state = if (move is CardMove.Play && move.to == Shithead.faceUp(Seat(0))) "shithead-$size-choosing" else "shithead-$size-turn"

                if (shot.add(state)) shoot(state)
            },
            each = {
                if (compose.shows(hasText("Waiting on", substring = true)) && shot.add("shithead-$size-waiting")) shoot("shithead-$size-waiting")
            },
            done = { "shithead-$size-turn" in shot },
        )
    }
}
