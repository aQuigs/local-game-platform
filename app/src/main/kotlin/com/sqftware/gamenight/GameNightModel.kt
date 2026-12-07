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
import com.sqftware.gamenight.platform.HostedMatch
import com.sqftware.gamenight.platform.HostedTable
import com.sqftware.gamenight.platform.HouseRules
import com.sqftware.gamenight.platform.Match
import com.sqftware.gamenight.platform.Neighborhood
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.PlayerName
import com.sqftware.gamenight.platform.Presence
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.SavedPlayerName
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.VisitedTable
import com.sqftware.gamenight.platform.Visits
import com.sqftware.gamenight.platform.search
import com.sqftware.gamenight.platform.seats
import java.io.IOException
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Every game the app offers. A new game is added here and nowhere else in the app. */
val Catalog: List<CardGame<*>> = listOf(Shithead, War)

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

    class Hosting(val setup: Setup, val table: HostedTable<*, CardMove, TableView>) : Screen

    class Finding(val tables: Flow<List<OpenTable>>) : Screen {
        /** What was last typed to say where a table is, so that a slip in it can be put right rather than typed again. */
        var typed: String by mutableStateOf("")
    }

    /** [from] is the search the visit came of. */
    class Visiting(val visited: VisitedTable<CardMove, TableView>, val from: Finding) : Screen
}

/** What a player sets out to do from home. */
sealed interface Errand {
    data class SetUp(val game: CardGame<*>) : Errand

    data object Join : Errand
}

/** Which screen shows, kept across a rotation. [patience] is how long it goes on asking for a seat whose line dropped. */
class GameNightModel(
    private val neighborhood: Neighborhood,
    private val names: SavedPlayerName,
    private val houseRules: HouseRules,
    private val presence: Presence,
    private val seeds: () -> Long = Random::nextLong,
    private val patience: Duration = 30.seconds,
) : ViewModel() {
    var screen: Screen by mutableStateOf(Screen.Home)
        private set

    var player: PlayerName by mutableStateOf(names.current)
        private set

    /** What the player was about to do when they were asked for a name, until they answer. */
    var interrupted: Errand? by mutableStateOf(null)
        private set

    val reachable: Flow<Boolean> = neighborhood.reachable

    // Once each time the app runs, until they choose one
    private var asksName = !player.isChosen

    private val visits = Visits(CardWire)

    // Ends the table this phone hosts or is visiting, if it has one
    private var leaveTable: () -> Unit = {}

    private fun show(next: Screen) {
        leaveTable()
        leaveTable = {}
        screen = next
    }

    /** Answers with [errand] to go ahead with, or with nothing when the player is to be asked for a name first. */
    fun begin(errand: Errand): Errand? {
        interrupted = errand.takeIf { asksName }

        return errand.takeUnless { asksName }
    }

    /** Answers with what was [interrupted] to ask for this name, to go ahead with now. */
    fun rename(chosen: String): Errand? {
        names.choose(chosen)
        player = names.current
        asksName = false

        return interrupted.also { interrupted = null }
    }

    /** Back to the list of games, closing a table hosted here or leaving one being visited. */
    fun home() = show(Screen.Home)

    fun setUp(game: CardGame<*>, players: Int = game.players.first, rules: Rules = houseRules[game]) = show(Screen.Setup(game, players, rules))

    /** Deals a game with every seat played on this phone. */
    fun deal(setup: Screen.Setup) {
        check(setup.sharesOnePhone) { "${setup.game.name} deals a seat cards of its own, which one screen cannot keep from the others" }

        houseRules[setup.game] = setup.rules
        show(Screen.Playing(setup, setup.game.hostedHere(setup.players, setup.rules, seeds())))
    }

    /** Opens a table for [setup]'s game to phones nearby, until this phone leaves it. */
    fun host(setup: Screen.Setup) {
        val table = HostedTable(setup.game, CardWire, player.name, setup.rules, seeds)
        val hosting = Screen.Hosting(setup, table)

        houseRules[setup.game] = setup.rules
        show(hosting)
        leaveTable = table::leave

        viewModelScope.launch {
            try {
                table.stay(neighborhood, presence)
            } catch (unopened: IOException) {
                if (screen === hosting) show(setup.copy(unopened = true))
            }
        }
    }

    fun find() = show(Screen.Finding(neighborhood.search()))

    fun tableAt(typed: String): OpenTable? = neighborhood.tableAt(typed)

    fun visit(table: OpenTable) {
        val from = when (val now = screen) {
            is Screen.Finding -> now
            is Screen.Visiting -> now.from
            else -> Screen.Finding(neighborhood.search())
        }
        val visited = visits.to(table)

        show(Screen.Visiting(visited, from))
        leaveTable = viewModelScope.launch { visited.stay(player.name, patience, neighborhood, presence) }::cancel
    }

    /** Leaves a table being visited: for another, when it would not have this phone, and otherwise for home. */
    fun leave(visiting: Screen.Visiting) = when (visiting.visited.visit.value.parted) {
        Parting.FULL, Parting.UNDER_WAY, Parting.OTHER_VERSION, Parting.UNREACHABLE -> show(visiting.from)
        Parting.ENDED, Parting.LOST, null -> home()
    }

    // Its own function so the game's state type has a name while the match is made; nothing after needs to know it
    private fun <S> CardGame<S>.hostedHere(players: Int, rules: Rules, seed: Long): List<SeatLink<CardMove, TableView>> {
        val hosted = HostedMatch(Match.start(this, players, rules, seed))

        return hosted.seats.map(hosted::link)
    }
}
