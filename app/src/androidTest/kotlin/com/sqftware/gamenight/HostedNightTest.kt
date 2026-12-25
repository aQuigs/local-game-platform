package com.sqftware.gamenight

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.device.Preferences
import com.sqftware.gamenight.games.dominoes.Dominoes
import com.sqftware.gamenight.games.flip7.Flip7
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.games.indianpoker.IndianPoker
import com.sqftware.gamenight.games.mexicantrain.MexicanTrain
import com.sqftware.gamenight.games.phase10.Phase10
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.ui.lobby.playerTag
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
            // So that the app does not stop to ask
            allowTheLocalNetwork()
            allowNotifications()
            Preferences(InstrumentationRegistry.getInstrumentation().targetContext, "player")["name"] = "Ann"
        }
    }

    /** The v2 rule, since the first one redraws on whichever thread brings the news, which here may be the network's. */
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

    /** What the host's own seat is shown of its game: the cards a player looks at before touching one. */
    private fun showing(): Snapshot? = runBlocking {
        val model = ViewModelProvider(compose.activity)[GameNightModel::class.java]

        (model.screen as? Screen.Hosting)?.table?.place?.first()?.link?.snapshots?.first()
    }

    /**
     * Has a game dealt by tapping [dealing], and makes each of the host's moves in it by touching its cards and the control
     * that plays them. The guests answer at once, so a table where nothing changes for long has stopped.
     */
    private fun playsByTouch(dealing: String = "Deal") {
        val host = SensiblePlayer(seed = 0)

        tap(dealing)
        await("the game to be dealt", DEAL_MILLIS) { !shows("Game over") }
        var before = table()

        compose.playUntil(stall = STALL) {
            // What a newcomer is told of a game stays over the table until it is put away
            if (compose.shows(hasContentDescription("Dismiss"))) tap("Dismiss")
            host.answer(showing())?.let { compose.makeByTouch(it) }
            val now = table()

            (now != before).also { before = now }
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

    /**
     * Opens a table of [game] by the house rules chosen, a [choice] and the [switches] turned on, and waits for two guests to sit down
     * at it. It answers who is at the table.
     */
    private fun opensATableOf(game: String, choice: Pair<RuleOption.Pick, Int>? = null, vararg switches: String): List<String> {
        tap(game)
        choice?.let { (option, chosen) -> compose.choose(option.key, chosen) }
        // A switch may be on already, from the game before
        switches.filterNot { compose.shows(hasText(it) and isOn()) }.forEach(::tap)
        tap("Host a game")
        await("the lobby of a table that opened", OPEN_MILLIS) { shows("Change game") }
        await("two guests to sit down", JOIN_MILLIS) { compose.shows(hasTestTag(playerTag(Seat(2)))) }

        return List(3) { seated(Seat(it)) }
    }

    private fun closesTheTable() {
        tap("Back to the lobby")
        await("the lobby again", DEAL_MILLIS) { shows("Change game") }
        tap("Back")
        compose.inDialog("Close table").performClick()
        await("home, once the table has closed", DEAL_MILLIS) { compose.shows(hasContentDescription("Your stats")) }
    }

    private fun playsToItsEnd(game: String, choice: Pair<RuleOption.Pick, Int>? = null, vararg switches: String) {
        val players = opensATableOf(game, choice, *switches)

        playsByTouch()
        assertTheResultNames(players)

        closesTheTable()
    }

    /** One that is soon over, with few chips to lose. */
    @Test
    fun aHostOpensATablePlaysTwoGamesWithItsGuestsAndClosesIt() {
        tap("Gambling")
        val players = opensATableOf("Indian Poker", IndianPoker.chipsOption to 10)

        playsByTouch()
        assertTheResultNames(players)

        playsByTouch(dealing = "Play again")
        assertTheResultNames(players)

        closesTheTable()
    }

    /**
     * A game with hands: plays of several cards, cards nobody has seen and a pile taken all cross to the guests and
     * back.
     */
    @Test
    fun aHostPlaysAGameOfShitheadToItsEndWithItsGuests() {
        val players = opensATableOf("Shithead")

        playsByTouch()
        assertTheResultNames(players)
        assertTrue(compose.shows(hasText("is the Shithead", substring = true)))

        closesTheTable()
    }

    /** A long hand, passes of three cards and one hand after another. */
    @Test
    fun aHostPlaysAGameOfHeartsToItsEndWithItsGuests() = playsToItsEnd("Hearts", Hearts.targetOption to 50)

    /** Pieces that are no cards, and piles that are touched by any of theirs. */
    @Test
    fun aHostPlaysAGameOfDominoesToItsEndWithItsGuests() {
        tap("Tiles")
        playsToItsEnd("Dominoes", Dominoes.targetOption to 50, showMoves.label)
    }

    @Test
    fun aHostPlaysAGameOfMexicanTrainToItsEndWithItsGuests() {
        tap("Tiles")
        playsToItsEnd("Mexican Train", MexicanTrain.roundsOption to 3, showMoves.label)
    }

    /** Calls that race each other. */
    @Test
    fun aHostPlaysAGameOfUnoToItsEndWithItsGuests() = playsToItsEnd("Uno")

    /** Rows of everyone's in the middle of the table, which any hand adds to. */
    @Test
    fun aHostPlaysAGameOfPhase10ToItsEndWithItsGuests() = playsToItsEnd("Phase 10", Phase10.phasesOption to 5, showMoves.label)

    /** Cards given to others by touching theirs. */
    @Test
    fun aHostPlaysAGameOfFlip7ToItsEndWithItsGuests() = playsToItsEnd("Flip 7", Flip7.targetOption to 100, "With a Vengeance")

    private companion object {
        const val OPEN_MILLIS = 15_000L
        const val JOIN_MILLIS = 60_000L
        const val DEAL_MILLIS = 10_000L
        val STALL = 30.seconds
    }
}
