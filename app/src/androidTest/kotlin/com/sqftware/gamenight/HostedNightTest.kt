package com.sqftware.gamenight

import android.os.SystemClock
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.lobby.playerTag
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

/**
 * Not a test on its own: the host's half of a night played with guests on other devices, which nothing on the emulator
 * can be. `scripts/hosted-night.sh` runs it, fills the other seats from the computer over the real network adapter, and
 * checks what those guests were shown. Here the app is the one a player launches, played as a host plays it.
 *
 * It runs only when asked, since without guests it can only wait for them:
 * `-e hostedNight true` on the instrumentation, as the script passes.
 */
@RunWith(AndroidJUnit4::class)
class HostedNightTest {
    /** Before the app is launched, and not at all for a run that did not ask for this. */
    @get:Rule(order = 0)
    val asked = object : ExternalResource() {
        override fun before() {
            assumeTrue("a hosted night was not asked for", InstrumentationRegistry.getArguments().getString("hostedNight") == "true")
            allowTheLocalNetwork()
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun shows(text: String) = compose.shows(text)

    private fun await(what: String, within: Long, seen: () -> Boolean) = compose.waitUntil(what, within) { seen() }

    private fun tap(text: String) = compose.tap(text)

    /** What the lobby calls the player in [seat]. A row reads its name first, then whatever marks it. */
    private fun seated(seat: Seat): String =
        compose.onNode(hasTestTag(playerTag(seat))).fetchSemanticsNode().config[SemanticsProperties.Text].first().text

    /** Everything on the table that a card being turned changes, as it is read out. */
    private fun table(): List<String> = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
        .fetchSemanticsNodes()
        .mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() }

    /**
     * Turns the host's card whenever it is offered one, until the game is over. The guests answer at once, so a table
     * where nothing changes for [STALL_MILLIS] has stopped, and waiting longer would only hold the emulator.
     */
    private fun playToTheResult() {
        val started = SystemClock.elapsedRealtime()
        var before = table()
        var moved = started

        while (!shows("Game over")) {
            compose.turnACard(Seat(0))

            val now = SystemClock.elapsedRealtime()
            val table = table()
            if (table != before) {
                before = table
                moved = now
            }

            assertTrue("nothing has moved at the table for ${STALL_MILLIS / 1_000} s, and the game is not over: $table", now - moved < STALL_MILLIS)
            assertTrue("still playing after ${GAME_MILLIS / 60_000} min", now - started < GAME_MILLIS)
        }
    }

    private fun assertTheResultNames(players: List<String>) {
        val places = compose.onAllNodes(hasText("1st", substring = true) or hasText("2nd", substring = true) or hasText("3rd", substring = true))
            .fetchSemanticsNodes()
            .flatMap { it.config[SemanticsProperties.Text] }
            .joinToString { it.text }

        for (player in players) {
            assertTrue("$player is missing from the result: $places", player in places)
        }
    }

    @Test
    fun aHostOpensATablePlaysTwoGamesWithItsGuestsAndClosesIt() {
        tap("War")
        tap("Invite phones nearby")
        await("the lobby of a table that opened", OPEN_MILLIS) { shows("Your table") }
        await("two guests to sit down", JOIN_MILLIS) { compose.shows(hasTestTag(playerTag(Seat(2)))) }
        val players = List(3) { seated(Seat(it)) }

        tap("Deal")
        playToTheResult()
        assertTheResultNames(players)

        tap("Play again")
        await("the second game to be dealt", DEAL_MILLIS) { !shows("Game over") }
        playToTheResult()
        assertTheResultNames(players)

        tap("Back to the lobby")
        await("the lobby again", DEAL_MILLIS) { shows("Your table") }
        tap("Close table")
        compose.inDialog("Close table").performClick()
        await("home, once the table has closed", DEAL_MILLIS) { shows("Pick a game") }
    }

    private companion object {
        const val OPEN_MILLIS = 15_000L
        const val JOIN_MILLIS = 60_000L
        const val DEAL_MILLIS = 10_000L
        const val STALL_MILLIS = 30_000L
        const val GAME_MILLIS = 4 * 60_000L
    }
}
