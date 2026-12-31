package com.sqftware.gamenight

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.viewModelScope
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.GameHistory
import com.sqftware.gamenight.platform.HouseRules
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.Journals
import com.sqftware.gamenight.platform.Neighborhood
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Pace
import com.sqftware.gamenight.platform.PlayerStats
import com.sqftware.gamenight.platform.SavedCueSettings
import com.sqftware.gamenight.platform.SavedFavorites
import com.sqftware.gamenight.platform.SavedGames
import com.sqftware.gamenight.platform.SavedPremoves
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.TestCodeScanner
import com.sqftware.gamenight.platform.TestCues
import com.sqftware.gamenight.platform.TestGravity
import com.sqftware.gamenight.platform.TestInternet
import com.sqftware.gamenight.platform.TestJournals
import com.sqftware.gamenight.platform.TestMusic
import com.sqftware.gamenight.platform.TestNeighborhood
import com.sqftware.gamenight.platform.TestPresence
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.platform.TestUpdates
import com.sqftware.gamenight.platform.Visit
import com.sqftware.gamenight.platform.Visits
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.butToResign
import com.sqftware.gamenight.ui.LocalChance
import com.sqftware.gamenight.ui.SavedWording
import com.sqftware.gamenight.ui.table.HandOrders
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.theme.SavedLook
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule

/**
 * Phones at one table, in one process: the app on one of them is drawn and played by touch, and every other is driven
 * through its model, as its own screen would drive it. Between them is a neighborhood with no network under it.
 */
abstract class PhonesNearby {
    /** The app's own window, for pictures of what a player sees. */
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    protected val neighborhood = TestNeighborhood()
    protected val internet = TestInternet()
    protected val network = TestAccess()
    protected val notices = TestAccess()
    protected val updates = TestUpdates()
    protected val music = TestMusic()
    protected val given = TestCues()
    protected val scanner = TestCodeScanner()
    protected val gravity = TestGravity()
    private val phones = mutableListOf<GameNightModel>()
    private val strangers = CoroutineScope(Dispatchers.Default)

    /**
     * A phone whose player is called [name], or that is called that itself until they choose. A table it hosts deals every
     * game from [seed], and it goes on asking for its seat at one it has lost its line to for as long as [patience].
     */
    protected fun phone(
        name: String,
        seed: Long = SHORT_GAME,
        isNameChosen: Boolean = true,
        patience: Duration = 30.seconds,
        neighborhood: Neighborhood = this.neighborhood,
        favorites: SavedFavorites = SavedFavorites(TestStore()),
        seat: TestStore = TestStore(),
        journals: Journals = TestJournals(),
        games: List<Game<*>> = Catalog,
        stats: PlayerStats = PlayerStats(TestStore()),
        history: GameHistory = GameHistory(TestJournals()["games"], games),
        // At once, since a step made from another thread may reach the screen after a test has seen it
        pace: Pace = Pace { _, next -> next() },
    ) = GameNightModel(
        neighborhood,
        internet,
        playerName(name, isNameChosen),
        favorites,
        HouseRules(TestStore()),
        stats,
        history,
        SavedLook(TestStore()),
        SavedWording(TestStore()),
        SavedCueSettings(TestStore()),
        SavedPremoves(TestStore()),
        Visits(seat),
        TestPresence(),
        updates,
        HandOrders(TestStore()),
        seeds = { seed },
        patience,
        pace = pace,
        saved = SavedGames(journals, games),
        games = games,
    ).also { phones += it }

    protected val GameNightModel.name get() = player.name

    protected fun goOutOfRange() = runBlocking { neighborhood.goOutOfRange() }

    /** A table whose host answers whoever reaches it only as [serve] does, for what no real host can be made to say. */
    protected fun openTable(host: String, serve: suspend (Connection) -> Unit) {
        strangers.launch { neighborhood.open(MutableStateFlow(Sign(host, "War")), serve) { awaitCancellation() } }
    }

    @After
    fun turnEveryPhoneOff() {
        phones.forEach { it.viewModelScope.cancel() }
        strangers.cancel()
    }

    /** Draws [phone], which is the one played by touch from then on, and on which chance always goes the same way. */
    protected fun show(phone: GameNightModel) = compose.runOnUiThread {
        val chance = Random(1)

        compose.activity.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides Refusals, LocalChance provides chance) {
                // What one phone's screens remember, as a tab or a filter, is not on another
                key(phone) { GameNightTheme(phone.look, phone.wording) { GameNightApp(phone, network, notices, given, music, scanner, gravity) } }
            }
        }
    }

    protected fun shoot(name: String, moment: Long = 500) = compose.shoot(name, moment)

    protected fun tap(text: String) = compose.tap(text)

    /** Taps what is gray until the table is found to be live. */
    protected fun rejoin(text: String) {
        await("\"$text\" to be lit") { compose.shows(hasText(text) and isEnabled()) }
        tap(text)
    }

    /** What crosses between phones takes a moment to arrive, however little. */
    protected fun await(what: String, seen: () -> Boolean) = compose.waitUntil(what, 5_000) {
        // Where a test runs on the main thread, as on the JVM, nothing arrives until it idles
        compose.waitForIdle()
        seen()
    }

    protected fun awaitText(text: String) = await("\"$text\" on screen") { compose.shows(text) }

    protected fun awaitDescribed(description: String) = await("\"$description\" on screen") { compose.shows(hasContentDescription(description)) }

    /** Opens a table of [game] on the phone that is drawn, as far as its lobby. */
    protected fun hostByTouch(game: String = "War") {
        tap(game)
        tap("Host a game")
        awaitText("Change game")
    }

    /** Finds [host]'s table from the phone that is drawn, and asks for a seat at it. */
    protected fun joinByTouch(host: String) {
        tap("Join a table")
        awaitText("$host's table")
        tap("$host's table")
    }

    /** Something done on a phone that is not drawn, on the thread its own screen would do it from. */
    protected fun GameNightModel.does(action: GameNightModel.() -> Unit) = compose.runOnUiThread { action() }

    protected fun tables(): List<OpenTable> = runBlocking { neighborhood.tables.first() }

    protected fun theTable(): OpenTable {
        await("a table") { tables().isNotEmpty() }
        return tables().single()
    }

    protected fun GameNightModel.hostsWar() = hosts(War)

    protected fun GameNightModel.hosts(game: Game<*>) = does {
        setUp(game)
        host(screen as Screen.Setup)
    }

    protected fun GameNightModel.deals() = does { (screen as Screen.Hosting).table.deal() }

    /** What the lobby of the table this phone hosts says a guest can type, which it has to say once the table is open. */
    protected fun GameNightModel.typed(): String {
        val table = (screen as Screen.Hosting).table

        await("$name's table to say how it is reached") { table.typed.value.isNotEmpty() }
        return table.typed.value.single()
    }

    protected fun GameNightModel.invites(): String {
        does { invite(screen as Screen.Hosting, address = null) }

        return inviteShown()
    }

    protected fun GameNightModel.inviteShown(): String {
        val invitation = (screen as Screen.Hosting).table.invitation

        await("an invite to $name's table") { invitation.value is Invitation.Open }
        return (invitation.value as Invitation.Open).code
    }

    protected fun GameNightModel.visit(): Visit = (screen as Screen.Visiting).visited.visit.value

    protected fun GameNightModel.joins() {
        val table = theTable()

        does { visit(table) }
        await("a seat for $name") { visit().place != null }
    }

    protected fun GameNightModel.link(): SeatLink? = when (val on = screen) {
        is Screen.Hosting -> runBlocking { on.table.place.first().link }
        is Screen.Visiting -> visit().place?.link
        else -> null
    }

    /** Turns a card on a phone that is not drawn, or collects what it has won, if its game offers that, and says whether it did. */
    protected fun GameNightModel.turnsACard(): Boolean = runBlocking {
        val link = link()
        val showing = link?.snapshots?.first()
        val move = showing?.moves?.butToResign?.firstOrNull()

        if (link != null && move != null) {
            link.play(move, showing.version)
        }

        move != null
    }

    /** A card the [other] phone turns twice over, before it hears of the first, is refused as any second tap is. */
    protected fun playsOn(here: Seat, other: GameNightModel): Boolean = compose.turnACard(here) or other.turnsACard()

    protected fun playToTheEnd(here: Seat, other: GameNightModel) = compose.playUntil { playsOn(here, other) }

    /** What a phone's own seat is shown of the game it is in, as its screen would be. */
    protected fun GameNightModel.showing(): Snapshot? = runBlocking { link()?.snapshots?.first() }

    /** Makes, on a phone that is not drawn, the move [player] would of what its seat is offered, and answers it. */
    protected fun GameNightModel.plays(player: SensiblePlayer): Move? {
        val showing = showing()

        return player.answer(showing)?.also { link()?.play(it, checkNotNull(showing).version) }
    }

    /**
     * Makes, on the phone that is drawn, the move [player] would of what its seat is offered, and answers it. The move is
     * made by touch, as [makeByTouch] makes one, and [picked] is told it once its cards are picked and nothing is yet played.
     */
    protected fun GameNightModel.touches(player: SensiblePlayer, picked: (Move) -> Unit = {}): Move? {
        val showing = showing()

        return player.answer(showing)?.also { move -> compose.makeByTouch(move) { picked(move) } }
    }

    /**
     * Plays a game with hands on until [done]: the phone that is drawn by touch, as [mine] would, and every other through
     * its model as its own player would. One move is made at a time and has reached the phone drawn before the next, so
     * that [each] sees the screen after every one. It answers the moves the phone drawn made.
     */
    protected fun playHands(
        here: GameNightModel,
        mine: SensiblePlayer,
        others: List<Pair<GameNightModel, SensiblePlayer>>,
        picked: (Move) -> Unit = {},
        each: () -> Unit = {},
        done: () -> Boolean = { compose.shows("Game over") },
    ): List<Move> = buildList {
        val drawn = {
            each()
            done()
        }

        compose.playUntil(drawn) {
            val before = here.showing()?.version
            val touched = here.touches(mine, picked)?.also { add(it) }
            val made = touched ?: others.firstNotNullOfOrNull { (phone, player) -> phone.plays(player) }

            if (made != null) {
                await("$made to reach the phone that is drawn") { here.showing()?.version != before }
            }

            made != null
        }
    }
}
