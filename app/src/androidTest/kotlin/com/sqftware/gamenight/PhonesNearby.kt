package com.sqftware.gamenight

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.lifecycle.viewModelScope
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.TestNeighborhood
import com.sqftware.gamenight.platform.Visit
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue

/**
 * Phones at one table, in one process: the app on one of them is drawn and played by touch, and every other is driven
 * through its model, as its own screen would drive it. Between them is a neighborhood with no network under it.
 */
abstract class PhonesNearby {
    abstract val compose: ComposeTestRule

    protected val neighborhood = TestNeighborhood()
    private val phones = mutableListOf<GameNightModel>()

    protected fun phone(name: String, presence: Presence = TestPresence()) =
        GameNightModel(neighborhood, TestPlayerName(name), presence, seeds = { SHORT_GAME }).also { phones += it }

    @After
    fun turnEveryPhoneOff() = phones.forEach { it.viewModelScope.cancel() }

    protected fun tap(text: String) = compose.tap(text)

    /** What crosses between phones takes a moment to arrive, however little. */
    protected fun await(what: String, seen: () -> Boolean) = compose.waitUntil(what, 5_000) { seen() }

    protected fun awaitText(text: String) = await("\"$text\" on screen") { compose.shows(text) }

    protected fun awaitDescribed(description: String) = await("\"$description\" on screen") { compose.shows(hasContentDescription(description)) }

    /** Opens a table of War on the phone that is drawn, as far as its lobby. */
    protected fun hostByTouch() {
        tap("War")
        tap("Invite phones nearby")
        awaitText("Your table")
    }

    /** Finds [host]'s table from the phone that is drawn, and asks for a seat at it. */
    protected fun joinByTouch(host: String) {
        tap("Join a table nearby")
        awaitText("$host's table")
        tap("$host's table")
    }

    /** A game under way at [host]'s table, with [guest] in it on the phone that is drawn, one card turned. */
    protected fun midGame(host: GameNightModel, guest: GameNightModel) {
        host.hostsWar()
        joinByTouch(host.name)
        awaitText("Waiting for ${host.name} to deal")
        host.deals()
        awaitDescribed("${guest.name}: Deck, 26 cards")

        assertTrue(compose.turnACard(Seat(1)))
        awaitDescribed("${guest.name}: Deck, 25 cards")
    }

    /** Something done on a phone that is not drawn, on the thread its own screen would do it from. */
    protected fun GameNightModel.does(action: GameNightModel.() -> Unit) = compose.runOnUiThread { action() }

    protected fun theTable(): OpenTable = runBlocking { neighborhood.tables.first { it.isNotEmpty() }.single() }

    protected fun GameNightModel.hostsWar() = does {
        setUp(War)
        host(screen as Screen.Setup)
    }

    protected fun GameNightModel.deals() = does { deal(screen as Screen.Hosting) }

    protected fun GameNightModel.visit(): Visit<CardMove, TableView> = (screen as Screen.Visiting).visit.value

    protected fun GameNightModel.joins() {
        val table = theTable()

        does { visit(table) }
        await("a seat for $name") { visit().place != null }
    }

    protected fun GameNightModel.link(): SeatLink<CardMove, TableView>? = when (val on = screen) {
        is Screen.Hosting -> runBlocking { on.room.place.first().link }
        is Screen.Visiting -> on.visit.value.place?.link
        else -> null
    }

    /** Turns a card on a phone that is not drawn, if its game offers one, and says whether it did. */
    protected fun GameNightModel.turnsACard(): Boolean = runBlocking {
        val link = link()
        val showing = link?.snapshots?.first()
        val move = showing?.moves?.firstOrNull()

        if (link != null && move != null) {
            link.play(move, showing.version)
        }

        move != null
    }

    protected fun playToTheEnd(here: Seat, other: GameNightModel) {
        var turns = 0
        var waits = 0

        while (!compose.shows("Game over")) {
            // A card the other phone turns twice over, before it hears of the first, is refused as any second tap is
            val played = compose.turnACard(here) or other.turnsACard()

            if (played) {
                waits = 0
            } else {
                Thread.sleep(20)
                assertTrue("nothing to turn for some seconds, yet the game is not over", ++waits < 250)
            }
            assertTrue("still playing after $turns turns of a game known to be short", ++turns < 1_000)
        }
    }
}
