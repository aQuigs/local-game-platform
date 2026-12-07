package com.sqftware.gamenight

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.visit.ADDRESS_TAG
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Not a test: a walk through every screen of play between phones, saving a picture of each for a person to look at. One
 * emulator cannot reach those screens by hand, since most need a second phone. Here they are the real screens over real
 * models, in the app's own window, with the other phones driven through their models.
 *
 * It runs only when asked, and the pictures land with the build's other test output:
 * `./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.shots=true`
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotWalk : PhonesNearby() {
    @get:Rule
    override val compose = createAndroidComposeRule<MainActivity>()

    private val arguments = InstrumentationRegistry.getArguments()
    private val others = CoroutineScope(Dispatchers.Default)

    private val access = TestAccess()

    @Before
    fun onlyWhenAsked() = assumeTrue("pictures were not asked for", arguments.getString("shots") == "true")

    @After
    fun closeOtherTables() = others.cancel()

    private fun show(phone: GameNightModel) = compose.runOnUiThread {
        compose.activity.setContent {
            GameNightTheme {
                Surface(Modifier.fillMaxSize()) {
                    GameNightApp(phone, access)
                }
            }
        }
    }

    private fun shoot(name: String) = compose.shoot(name)

    private fun shootWithKeyboard(name: String) {
        compose.waitForIdle()
        // The keyboard is still sliding up
        Thread.sleep(1_500)
        shoot(name)
    }

    /** A table whose host answers whoever reaches it only as [serve] does, for what no real host can be made to say. */
    private fun openTable(host: String, serve: suspend (Connection) -> Unit) {
        others.launch { neighborhood.open(Sign(host, "War"), serve) { awaitCancellation() } }
    }

    @Test
    fun aHostsNight() {
        val ann = phone("Pixel 8", isNameChosen = false)
        val bea = phone("Bea")
        show(ann)
        shoot("home-before-a-name")

        tap("War")
        shootWithKeyboard("home-asks-name")
        compose.onNodeWithTag("name").performTextInput("Ann")
        tap("Save")
        shoot("setup")

        tap("Back")
        shoot("home")
        tap("Change")
        shootWithKeyboard("home-name")
        tap("Cancel")
        tap("War")

        access.allowed = false
        tap("Open a table")
        awaitText("Allow nearby devices")
        shoot("permission-refused")
        tap("Not now")
        access.allowed = true

        neighborhood.cannotOpen = true
        tap("Open a table")
        awaitText("Could not open a table. Connect this phone to Wi-Fi or turn on its hotspot, then try again.")
        shoot("setup-could-not-open")
        neighborhood.cannotOpen = false

        tap("Open a table")
        awaitText("Your table")
        shoot("host-lobby-alone")

        bea.joins()
        awaitText("Bea")
        shoot("host-lobby-one-guest")
        tap("Deal")
        awaitDescribed("Ann: Deck, 26 cards")
        repeat(3) {
            compose.turnACard(Seat(0))
            bea.turnsACard()
        }
        awaitText("Turn a card")
        shoot("host-turn")
        compose.turnACard(Seat(0))
        shoot("host-table")

        Espresso.pressBack()
        shoot("host-leave-game")
        tap("Keep playing")

        playToTheEnd(here = Seat(0), other = bea)
        shoot("host-game-over")

        tap("Back to the lobby")
        awaitText("Your table")
        phone("Bartholomew Fitzgerald").joins()
        phone("Cy").joins()
        awaitText("Cy")
        shoot("host-lobby-full")

        tap("Close table")
        shoot("host-close-table")
        compose.inDialog("Stay").performClick()

        tap("Deal")
        awaitDescribed("Ann: Deck, 13 cards")
        shoot("host-table-of-four")
    }

    /** Shithead from the deal to the result, as its host plays it: one picture of each kind of thing a player does. */
    @Test
    fun aGameOfShithead() {
        val host = Seat(0)
        val ann = phone("Ann", seed = aShuffleThatShowsEverything(host))
        val bea = phone("Bea")
        val players = sensiblePlayers(2)
        val shot = mutableSetOf<String>()
        show(ann)

        tap("Shithead")
        shoot("shithead-setup")
        tap("How to play")
        shoot("setup-how-to-play")
        tap("Close")
        tap("Open a table")
        awaitText("Your table")
        bea.joins()
        awaitText("Bea")
        tap("Deal")
        awaitText("Pick 3 cards to lay face up")

        playHands(
            ann,
            players[0],
            listOf(bea to players[1]),
            picked = { move ->
                val state = when {
                    move is CardMove.Take -> "shithead-take"
                    move is CardMove.Play && move.to == Shithead.faceUp(host) -> "shithead-choosing"
                    move is CardMove.Play && move.from == Shithead.blind(host) -> "shithead-blind"
                    move is CardMove.Play && move.positions.size > 1 -> "shithead-pick-several"
                    else -> "shithead-pick"
                }

                if (shot.add(state)) shoot(state)
            },
            each = {
                if ("burns the pile" in ann.showing()?.view?.notice?.text.orEmpty() && shot.add("shithead-burn")) {
                    await("the burn to be drawn") { compose.shows(hasText("burns the pile", substring = true)) }
                    shoot("shithead-burn")
                }
            },
        )
        shoot("shithead-over")
    }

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

    @Test
    fun aGuestsNight() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)

        tap("Join a table nearby")
        shoot("find-looking")

        compose.mainClock.advanceTimeBy(10_000)
        shoot("find-nothing-yet")

        tap("Enter an address")
        compose.onNodeWithTag(ADDRESS_TAG).performTextInput("192.168.1")
        // The keyboard is still sliding up
        Thread.sleep(1_500)
        shoot("find-address")
        tap("Join")
        shoot("find-address-unread")

        compose.onNodeWithTag(ADDRESS_TAG).performTextReplacement("10.0.0.9")
        tap("Join")
        awaitText("Could not reach the table at 10.0.0.9.")
        shoot("parted-unreachable-typed")
        tap("OK")

        ann.hostsWar()
        openTable("Bartholomew Fitzgerald") { awaitCancellation() }
        awaitText("Ann's table")
        awaitText("Bartholomew Fitzgerald's table")
        shoot("find-tables")

        tap("Bartholomew Fitzgerald's table")
        shoot("joining")
        tap("Cancel")

        joinByTouch("Ann")
        awaitText("Waiting for Ann to deal")
        shoot("guest-lobby")

        tap("Leave")
        shoot("guest-leave-lobby")
        tap("Stay")

        ann.deals()
        awaitDescribed("Bea: Deck, 26 cards")
        repeat(3) {
            compose.turnACard(Seat(1))
            ann.turnsACard()
        }
        compose.turnACard(Seat(1))
        shoot("guest-table")

        Espresso.pressBack()
        shoot("guest-leave-game")
        tap("Keep playing")

        playToTheEnd(here = Seat(1), other = ann)
        shoot("guest-game-over")

        ann.does { home() }
        awaitText("Ann closed the table.")
        shoot("parted-ended")
    }

    @Test
    fun everyWayOfBeingTurnedAway() {
        val ann = phone("Ann")
        val eve = phone("Eve")
        show(eve)
        ann.hostsWar()
        listOf("Bea", "Cy", "Dee").forEach { phone(it).joins() }
        // What a host says to a phone whose app is too old or too new for it, which two copies of one app never are
        openTable("Flo") { line -> line.send("""{"type":"parted","why":"OTHER_VERSION"}""") }

        joinByTouch("Ann")
        awaitText("Ann's table is full.")
        shoot("parted-full")
        tap("OK")

        ann.deals()
        awaitText("Ann's table")
        tap("Ann's table")
        awaitText("A game is under way at Ann's table.")
        shoot("parted-under-way")
        tap("OK")

        awaitText("Flo's table")
        tap("Flo's table")
        awaitText("Update Game Night on both phones.")
        shoot("parted-other-version")
        tap("OK")

        awaitText("Ann's table")
        neighborhood.cannotReach = true
        tap("Ann's table")
        awaitText("Could not reach Ann's table.")
        shoot("parted-unreachable")
    }

    @Test
    fun aLineThatDrops() {
        val ann = phone("Ann")
        val bea = phone("Bea", patience = 8.seconds)
        show(bea)
        ann.hostsWar()
        joinByTouch("Ann")
        awaitText("Waiting for Ann to deal")

        goOutOfRange()
        awaitText("Reconnecting…")
        shoot("guest-lobby-reconnecting")
        neighborhood.cannotReach = false
        awaitText("Waiting for Ann to deal")

        tap("How to play")
        shoot("lobby-how-to-play")
        tap("Close")

        ann.deals()
        awaitDescribed("Bea: Deck, 26 cards")
        goOutOfRange()
        awaitText("Reconnecting…")
        shoot("guest-reconnecting")

        compose.waitUntil("Bea to give up", 15_000) { compose.shows("Lost the connection to Ann's table.") }
        shoot("parted-lost")
    }

    /** A guest gone from a full table, as its host sees it and as another guest does. */
    @Test
    fun aPlayerWhoIsAway() {
        val ann = phone("Ann")
        val guests = listOf("Bea", "Cy", "Dee", "Eve").map { phone(it) }
        ann.hosts(Shithead)
        guests.forEach { it.joins() }
        ann.deals()
        guests.forEach { guest -> await("a game for ${guest.name}") { guest.link() != null } }

        // All choose their cards at once, and Dee is gone before choosing
        guests[2].does { home() }
        val players = sensiblePlayers(5)
        await("everyone else to choose") {
            (listOf(ann) + guests).withIndex().filter { it.value !== guests[2] }.forEach { (seat, phone) -> phone.plays(players[seat]) }
            ann.showing()?.toAct == setOf(Seat(3))
        }

        show(ann)
        awaitText("Dee is offline")
        shoot("host-table-away")

        show(guests[0])
        awaitText("Dee is offline")
        shoot("guest-table-away")

        compose.onNodeWithContentDescription("How to play").performClick()
        shoot("table-how-to-play")
    }
}
