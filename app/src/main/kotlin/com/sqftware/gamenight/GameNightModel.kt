package com.sqftware.gamenight

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Guest
import com.sqftware.gamenight.platform.HostedMatch
import com.sqftware.gamenight.platform.Match
import com.sqftware.gamenight.platform.Neighborhood
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.Visit
import com.sqftware.gamenight.platform.seats
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch

/** Every game the app offers. A new game is added here and nowhere else in the app. */
val Catalog: List<CardGame<*>> = listOf(Shithead, War)

/** How long a search that failed waits before it looks again. */
private const val LOOK_AGAIN_MILLIS = 3_000L

/**
 * Whether every seat sees the same of the table [this] deals. A game that deals a seat cards of its own, such as a hand,
 * does not, and so has no way to be played on a screen that all its players look at.
 */
private fun <S> CardGame<S>.dealsEverySeatTheSameView(players: Int, rules: Rules): Boolean {
    val table = table(start(players, rules, seed = 0))

    return seats(players).map(table::viewFor).distinct().size == 1
}

sealed interface Screen {
    data object Home : Screen

    /** [unopened] says the table this set up could not be opened to phones nearby. */
    data class Setup(val game: CardGame<*>, val players: Int, val rules: Rules, val unopened: Boolean = false) : Screen {
        /** Whether the game can be played with every seat at this phone, whose one screen shows everyone the same. */
        val sharesOnePhone: Boolean = game.dealsEverySeatTheSameView(players, rules)
    }

    /** A game under way on this phone, with a link for each seat played here. */
    class Playing(val setup: Setup, val links: List<SeatLink<CardMove, TableView>>) : Screen

    /**
     * A table this phone hosts, open to phones nearby. Where [room] places the host says what to show: its lobby, or
     * the game once one is dealt. [typed] is what a guest whose phone does not find the table can type to reach it,
     * known once the table is open.
     */
    class Hosting(val setup: Setup, val room: Room<*, CardMove, TableView>, val typed: StateFlow<List<String>>) : Screen

    /** Looking for a table to join. [tables] are looked for only while they are being collected. */
    class Finding(val tables: Flow<List<OpenTable>>) : Screen {
        /** What was last typed to say where a table is, so that a slip in it can be put right rather than typed again. */
        var typed: String by mutableStateOf("")
    }

    /**
     * A visit to [table], hosted on another phone, from asking for a seat until [visit] says this phone has parted from
     * it. [from] is the search it came of.
     */
    class Visiting(val table: OpenTable, val visit: StateFlow<Visit<CardMove, TableView>>, val from: Finding) : Screen
}

/**
 * Where the app is, kept across a rotation. It reaches phones nearby only through [neighborhood], and stays at a table
 * of theirs while it is out of sight through [presence]. [names] and [houseRules] outlast it. [seeds] gives each new
 * game its shuffle. [patience] is how long it goes on asking for its seat at a table whose line dropped.
 */
class GameNightModel(
    private val neighborhood: Neighborhood,
    private val names: PlayerName,
    private val houseRules: HouseRules,
    private val presence: Presence,
    private val seeds: () -> Long = Random::nextLong,
    private val patience: Duration = 30.seconds,
) : ViewModel() {
    var screen: Screen by mutableStateOf(Screen.Home)
        private set

    /** What this phone's player is called at any table. */
    var name: String by mutableStateOf(names.name)
        private set

    /** Whether that is a name they chose. */
    var isNameChosen: Boolean by mutableStateOf(names.isChosen)
        private set

    /** Whether they are still to be asked for one: once each time the app runs, until they give it. */
    var asksName: Boolean by mutableStateOf(!names.isChosen)
        private set

    /** Whether this phone can reach phones nearby at all, asked only while it is being collected. */
    val reachable: Flow<Boolean> = neighborhood.reachable

    // Ends the table this phone hosts or is visiting, if it has one
    private var leaveTable: () -> Unit = {}

    // The key to this phone's seat at each table it has sat at, by the table's id, so that it asks for that seat back
    // however it comes back: by rejoining, or by leaving and finding the table again. Kept only while the app runs. A
    // key that no longer opens a seat is harmless, since a host seats its bearer as a newcomer. Safe to write from
    // wherever a visit is told of its seat.
    private val keys = ConcurrentHashMap<String, String>()

    fun rename(chosen: String) {
        names.name = chosen
        name = names.name
        isNameChosen = names.isChosen
        asksName = false
    }

    /** Back to the list of games, closing a table hosted here or leaving one being visited. */
    fun home() {
        leaveTable()
        leaveTable = {}
        screen = Screen.Home
    }

    fun setUp(game: CardGame<*>, players: Int = game.players.first, rules: Rules = houseRules[game]) {
        screen = Screen.Setup(game, players, rules)
    }

    /** Deals a game with every seat played on this phone. */
    fun deal(setup: Screen.Setup) {
        check(setup.sharesOnePhone) { "${setup.game.name} deals a seat cards of its own, which one screen cannot keep from the others" }

        houseRules[setup.game] = setup.rules
        screen = Screen.Playing(setup, setup.game.hostedHere(setup.players, setup.rules, seeds()))
    }

    /** Opens a table for [setup]'s game to phones nearby, until this phone leaves it. */
    fun host(setup: Screen.Setup) {
        val room = setup.game.room(name, setup.rules)
        val typed = MutableStateFlow(emptyList<String>())
        val hosting = Screen.Hosting(setup, room, typed)
        val left = Job()

        houseRules[setup.game] = setup.rules
        leaveTable()
        leaveTable = { left.complete() }
        screen = hosting

        viewModelScope.launch {
            try {
                presence.during(Stay.Hosting(setup.game.name)) {
                    neighborhood.open(Sign(name, setup.game.name), room::serve) { reachedBy ->
                        typed.value = reachedBy

                        try {
                            left.join()
                        } finally {
                            // Only a table still open can tell its guests it has ended. So it is closed here, however
                            // this phone leaves it: by a touch, or by the app being put away, which cancels this.
                            room.close()
                        }
                    }
                }
            } catch (unopened: IOException) {
                if (screen === hosting) {
                    leaveTable = {}
                    screen = setup.copy(unopened = true)
                }
            }
        }
    }

    /**
     * Deals to everyone at the table. When the game does not take that many, as when a guest has gone since the last
     * game, the cards are put away instead and the lobby says how many it needs.
     */
    fun deal(hosting: Screen.Hosting) {
        if (!hosting.room.deal()) {
            hosting.room.gather()
        }
    }

    /** Puts the game away, finished or not, and shows the lobby, where guests can come and go again. */
    fun gather(hosting: Screen.Hosting) = hosting.room.gather()

    fun find() {
        screen = search()
    }

    /** Back to the search that [turnedAway] came of, for another table or the same one again. */
    fun findAnother(turnedAway: Screen.Visiting) {
        leaveTable()
        leaveTable = {}
        screen = turnedAway.from
    }

    private fun search(): Screen.Finding {
        // A search that fails has found nothing, and is started again after a pause: the screen says it is looking for
        // as long as it shows, so something has to be
        val tables = neighborhood.tables.retryWhen { failed, _ ->
            if (failed is IOException) {
                emit(emptyList())
                delay(LOOK_AGAIN_MILLIS)
            }

            failed is IOException
        }

        return Screen.Finding(tables)
    }

    /**
     * The table that [typed] says where to find, as its host's screen shows it, or null when that could not be where a
     * table is. Whether one is there is learned by a [visit].
     */
    fun tableAt(typed: String): OpenTable? = neighborhood.tableAt(typed)

    /** Whether this phone has held a seat at [table], which is then worth asking to have back. */
    fun hasSatAt(table: OpenTable) = keys.containsKey(table.id)

    /**
     * Asks for a seat at [table]: the one this phone held there before, where its host still keeps it. Should its line
     * then drop, it asks again by itself before it gives the table up.
     */
    fun visit(table: OpenTable) {
        val from = when (val now = screen) {
            is Screen.Finding -> now
            is Screen.Visiting -> now.from
            else -> search()
        }
        val key = keys[table.id]
        val seen = MutableStateFlow(Visit<CardMove, TableView>())

        leaveTable()
        leaveTable = viewModelScope.launch {
            presence.during(Stay.Visiting(table.sign)) {
                val guest = Guest(CardWire)

                coroutineScope {
                    launch { guest.stay(name, key, patience) { neighborhood.visit(table, it) } }
                    guest.visit
                        .onEach { now ->
                            now.key?.let { keys[table.id] = it }
                            seen.value = now
                        }
                        .first { it.parted != null }
                }
            }
        }::cancel
        screen = Screen.Visiting(table, seen, from)
    }

    // Each its own function so the game's state type has a name while the match or room is made; nothing after needs to know it
    private fun <S> CardGame<S>.hostedHere(players: Int, rules: Rules, seed: Long): List<SeatLink<CardMove, TableView>> {
        val hosted = HostedMatch(Match.start(this, players, rules, seed))

        return hosted.seats.map(hosted::link)
    }

    private fun <S> CardGame<S>.room(host: String, rules: Rules): Room<S, CardMove, TableView> = Room(this, CardWire, host, rules, seeds)
}
