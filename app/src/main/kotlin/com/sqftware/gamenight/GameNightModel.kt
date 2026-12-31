package com.sqftware.gamenight

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.CueSettings
import com.sqftware.gamenight.platform.EndedGames
import com.sqftware.gamenight.platform.GameFilter
import com.sqftware.gamenight.platform.GameHistory
import com.sqftware.gamenight.platform.HostedTable
import com.sqftware.gamenight.platform.HouseRules
import com.sqftware.gamenight.platform.Internet
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.KeptGame
import com.sqftware.gamenight.platform.LiveGame
import com.sqftware.gamenight.platform.Neighborhood
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Pace
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.PastGame
import com.sqftware.gamenight.platform.PlayerName
import com.sqftware.gamenight.platform.PlayerStats
import com.sqftware.gamenight.platform.Presence
import com.sqftware.gamenight.platform.PublicAddress
import com.sqftware.gamenight.platform.Resumption
import com.sqftware.gamenight.platform.SavedCueSettings
import com.sqftware.gamenight.platform.SavedFavorites
import com.sqftware.gamenight.platform.SavedGames
import com.sqftware.gamenight.platform.SavedPlayerName
import com.sqftware.gamenight.platform.SavedPremoves
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.ShownOnce
import com.sqftware.gamenight.platform.Stock
import com.sqftware.gamenight.platform.Tally
import com.sqftware.gamenight.platform.Updates
import com.sqftware.gamenight.platform.VisitedTable
import com.sqftware.gamenight.platform.Visits
import com.sqftware.gamenight.platform.isLive
import com.sqftware.gamenight.platform.search
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.nearestTo
import com.sqftware.gamenight.table.playedBy
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sharers
import com.sqftware.gamenight.ui.SavedWording
import com.sqftware.gamenight.ui.Wording
import com.sqftware.gamenight.ui.chat.ChatState
import com.sqftware.gamenight.ui.table.HandOrders
import com.sqftware.gamenight.ui.table.Notebooks
import com.sqftware.gamenight.ui.table.Told
import com.sqftware.gamenight.ui.theme.Look
import com.sqftware.gamenight.ui.theme.SavedLook
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException

sealed interface Screen {
    data object Home : Screen

    data class Stats(val tallies: Map<String, Tally>) : Screen

    data object Look : Screen

    data object Sound : Screen

    /**
     * [sharing] says everyone is to play on this phone, [names] are of those who gave one, and [seatsMore] says there may be more of them than the game
     * is meant for. [unopened] says the table this set up could not be opened to phones nearby.
     */
    data class Setup(
        val game: Game<*>,
        val players: Int,
        val rules: Rules,
        val names: Map<Seat, String> = emptyMap(),
        val sharing: Boolean = false,
        val unopened: Boolean = false,
        val seatsMore: Boolean = players > game.usualMost,
    ) : Screen {
        /** How many play, where that is known before anyone sits down: the [players] sharing this phone. */
        val sharers: Int? get() = players.takeIf { sharing }

        /** Those sharing this phone, in seat order, each by the name they gave or none, or nobody where one plays alone. */
        val sharedBy: List<String> get() = if (players == 1) emptyList() else seats(players).map { names[it].orEmpty() }

        /** What is played by, where the [rules] chosen are not enough for those sharing this phone. */
        val played: Rules get() = rules.playedBy(game, sharers, sharing)
    }

    /** The [game] under way on this phone, with a link for each seat played here. */
    class Playing(val setup: Setup, val game: KeptGame, val links: List<SeatLink>) : Screen {
        /** Whom the table was last turned to, where the phone is passed around. */
        var looker: Seat? by mutableStateOf(null)
    }

    /** A table hosted on this phone, where what [setup] says is played, once a game is picked. */
    class Hosting(setup: Setup?, val table: HostedTable) : Screen {
        var setup: Setup? by mutableStateOf(setup)
        val chat = ChatState(table.chat)

        /** Whether the host is picking another game. */
        var changing: Boolean by mutableStateOf(false)

        /** Whether the host is picking what the night is played for. */
        var isPickingGoal: Boolean by mutableStateOf(false)

        /** Whether the lobby shows how friends join, as it does by itself only until the table's first game. */
        var showsWaysIn: Boolean by mutableStateOf(true)
    }

    /** [linked] is where a link says a table is, for the player to say whether to join it. */
    class Finding(val tables: Flow<List<OpenTable>>, linked: String) : Screen {
        /** Until the player has been to a table, which they may come back here from. */
        var isLinked = linked.isNotEmpty()

        /** What was last typed to say where a table is, so that a slip in it can be put right rather than typed again. */
        var typed: String by mutableStateOf(linked)
    }

    /** [from] is the screen the visit came of. */
    class Visiting(val visited: VisitedTable, val from: Screen) : Screen {
        val chat = ChatState(visited.chat)
    }
}

/** The links to the seats played on this phone, game after game. There are none between games, or while its line is down. */
val Screen.games: Flow<List<SeatLink>> get() = when (this) {
    is Screen.Playing -> flowOf(links)
    is Screen.Hosting -> table.place.map { it.links }
    is Screen.Visiting -> visited.visit.map { visit -> listOfNotNull(visit.place?.link.takeIf { visit.parted == null && !visit.returning }) }
    Screen.Home, is Screen.Stats, Screen.Look, Screen.Sound, is Screen.Setup, is Screen.Finding -> emptyFlow()
}

/** Every phone at a table plays music, if its player wants it. The sound screen does too, to let each choice of it be heard. */
val Screen.hasMusic: Flow<Boolean> get() = when (this) {
    is Screen.Playing, is Screen.Hosting, Screen.Sound -> flowOf(true)
    is Screen.Visiting -> visited.visit.map { it.place != null && it.parted == null }
    Screen.Home, is Screen.Stats, Screen.Look, is Screen.Setup, is Screen.Finding -> flowOf(false)
}

// One who has lost the line to a table may be following a new link to it
private val Screen.isTable get() = this is Screen.Playing || this is Screen.Hosting || (this is Screen.Visiting && visited.visit.value.run { parted == null && !returning })

/** What a player sets out to do from home. */
sealed interface Errand {
    data class SetUp(val game: Game<*>) : Errand

    /** Opens a table, for its game to be picked there. */
    data object Host : Errand

    /** Looks for a table, perhaps where a link has [linked] to. */
    data class Join(val linked: String = "") : Errand

    /** Takes up an invite or a link to [table]. */
    data class Accept(val table: OpenTable) : Errand

    /** Asks the player whether to. */
    data class Consider(val table: OpenTable) : Errand
}

/** Which screen shows, kept across a rotation. [patience] is how long it goes on asking for a seat whose line dropped. */
class GameNightModel(
    private val neighborhood: Neighborhood,
    private val internet: Internet,
    private val names: SavedPlayerName,
    private val savedFavorites: SavedFavorites,
    private val houseRules: HouseRules,
    private val stats: PlayerStats,
    private val history: GameHistory,
    private val looks: SavedLook,
    private val wordings: SavedWording,
    private val savedCues: SavedCueSettings,
    private val savedPremoves: SavedPremoves,
    private val visits: Visits,
    private val presence: Presence,
    private val updates: Updates,
    val handOrders: HandOrders,
    private val seeds: () -> Long = Random::nextLong,
    private val patience: Duration = 30.seconds,
    private val pace: Pace = Pace.UNHURRIED,
    private val stock: Stock = Stock(),
    private val saved: SavedGames = SavedGames(),
    val shownOnce: ShownOnce = ShownOnce(),
    val games: List<Game<*>> = Catalog,
) : ViewModel() {
    var screen: Screen by mutableStateOf(Screen.Home)
        private set

    val notebooks = Notebooks()
    val told = Told()

    var player: PlayerName by mutableStateOf(names.current)
        private set

    /** The names of the games the player likes best. */
    var favorites: Set<String> by mutableStateOf(savedFavorites.current)
        private set

    /** The names of the games the player never wants drawn at random. */
    var leftOut: Set<String> by mutableStateOf(savedFavorites.leftOut)
        private set

    /** Which games the player last looked through, to go on from there after a look at one of them, or a search. */
    var category: GameCategory by mutableStateOf(GameCategory.CARDS)

    /** Which games home shows, until the app is closed. */
    var filter: GameFilter by mutableStateOf(GameFilter(sharing = false))

    var look: Look by mutableStateOf(looks.current)
        private set

    var wording: Wording by mutableStateOf(wordings.current)
        private set

    var cues: CueSettings by mutableStateOf(savedCues.current)
        private set

    val tableCues = TableCues { cues }

    /** Whether the player sets moves aside for their next turn while others play. */
    var premoves: Boolean by mutableStateOf(savedPremoves.current)
        private set

    /** The games dealt on this phone that were paused or cut short, the last one played first, for home and the lobby to offer. */
    var paused: List<KeptGame> by mutableStateOf(emptyList())
        private set

    /** The last one that could not go on, as after an update that changed its rules, until the player has said whether to keep it for a later one. */
    var lost: KeptGame? by mutableStateOf(null)

    /** Whether a table could not be opened before its game was picked, until the player has been told. */
    var unopened: Boolean by mutableStateOf(false)

    private val ended = EndedGames {
        stats.count(it)
        history.keep(it)
    }

    private var resumingAt: Screen? = null

    /** What the player was about to do when they were asked for a name, until they answer. */
    var interrupted: Errand? by mutableStateOf(null)
        private set

    /** What a link has the player set out to do, until home takes it up. */
    var linked: Errand? by mutableStateOf(null)
        private set

    /** The table a link leads to that the player is being asked about. */
    var considered: OpenTable? by mutableStateOf(null)

    /** Whether to tell the player of a newer version of the app, or null while the app looks for one. */
    var offersUpdate: Boolean? by mutableStateOf(null)
        private set

    val reachable: Flow<Boolean> = neighborhood.reachable

    val rejoinable: Flow<OpenTable?> = visits.rejoinable

    /** Whether [table] is there to come back to. Tried off the main thread, which each try would hold up for a moment. */
    fun isLive(table: OpenTable): Flow<Boolean> = table.isLive(internet, neighborhood).flowOn(Dispatchers.Default)

    // The tables found nearby that home offers no more: put off there, or been to. By id, which a table is announced under
    // anew for each game, to be offered again.
    private val settled = MutableStateFlow(emptySet<String>())

    // Those whose offer was only closed, which home offers again once the player has been elsewhere
    private val closed = MutableStateFlow(emptySet<String>())

    /**
     * The first table found nearby that the player has neither put off, closed the offer of, nor been to, and that holds no seat
     * of theirs, which home offers already. Looked for only while this is collected.
     */
    val opened: Flow<OpenTable?> = combine(neighborhood.search(), settled, closed, rejoinable) { found, settled, closed, held ->
        found.firstOrNull { it.id !in settled && it.id !in closed && held?.isAlso(it) != true }
    }

    fun putOff(table: OpenTable) = settled.update { it + table.id }

    fun closeOffer(table: OpenTable) = closed.update { it + table.id }

    // Once each time the app runs, until they choose one
    private var asksName = !player.isChosen

    // The player is told of an update once each time the app runs
    private var looksForUpdate = true

    // The same friends play one game after another
    private var seatNames = emptyMap<Seat, String>()

    // Ends the game this phone plays by itself, or the table it hosts or is visiting, if it has one
    private var leaveTable: () -> Unit = {}

    private fun show(next: Screen) {
        leaveTable()
        leaveTable = {}
        if (next != Screen.Home) closed.value = emptySet()
        screen = next
    }

    /** Answers with [errand] to go ahead with, or with nothing when the player is to be asked for a name first. */
    fun begin(errand: Errand): Errand? {
        interrupted = errand.takeIf { asksName }

        return errand.takeUnless { asksName }
    }

    suspend fun lookForPaused() {
        paused = withContext(Dispatchers.IO) { saved.unfinished() }
    }

    /** What can go on at [hosting]'s table, and how, and after that any game paused there that someone who has come since is in the way of. */
    fun pausedFor(hosting: Screen.Hosting): Map<KeptGame, Resumption> {
        val table = hosting.table

        // One played elsewhere is for its own guests: a host alone has just come from home, where each was offered
        return paused.filter { it.host != null }.associateWith(table::resumption)
            .filter { (kept, resumption) -> table.played(kept) || resumption.seated.isNotEmpty() && resumption.inTheWay.isEmpty() }
            .toList().sortedBy { (_, resumption) -> resumption.inTheWay.isNotEmpty() }.toMap()
    }

    fun delete(kept: KeptGame) {
        saved.end(kept)
        paused = paused.without(kept)
    }

    // Looking for them again answers with others of the same id
    private fun List<KeptGame>.without(kept: KeptGame) = filter { it.id != kept.id }

    suspend fun lookForUpdate() {
        if (!looksForUpdate) return
        offersUpdate = null

        // No table is offered until this answers, so it is not waited for long
        val isAvailable = withTimeoutOrNull(3.seconds) { updates.isAvailable() } == true
        looksForUpdate = !isAvailable
        offersUpdate = isAvailable
    }

    fun update() = updates.open()

    fun putOffUpdate() {
        offersUpdate = false
    }

    /** Sets out where [link] leads, unless the player is at a table, which no link takes them from. */
    fun follow(link: String) {
        if (screen.isTable) return

        home()
        considered = null
        linked = errandOf(link, ::tableAt)
    }

    /** As [begin], for what is [linked]. */
    fun beginLinked(): Errand? = linked?.let {
        linked = null
        begin(it)
    }

    /** Answers with what was [interrupted] to ask for this name, to go ahead with now. */
    fun rename(chosen: String): Errand? {
        names.choose(chosen)
        player = names.current
        asksName = false

        return interrupted.also { interrupted = null }
    }

    fun favorite(game: Game<*>, isFavorite: Boolean) {
        favorites = if (isFavorite) favorites + game.name else favorites - game.name
        savedFavorites.current = favorites
    }

    fun leaveOut(game: Game<*>, isOut: Boolean) {
        leftOut = if (isOut) leftOut + game.name else leftOut - game.name
        savedFavorites.leftOut = leftOut
    }

    fun changeSound() = show(Screen.Sound)

    fun change(chosen: CueSettings) {
        savedCues.current = chosen
        cues = chosen
    }

    fun allowPremoves(allowed: Boolean) {
        savedPremoves.current = allowed
        premoves = allowed
    }

    /** Back to the list of games, closing a table hosted here or leaving one being visited. */
    fun home() = show(Screen.Home)

    fun stats() = show(Screen.Stats(stats.tallies))

    /** Every game that ended on this phone, the last one first. */
    suspend fun pastGames(): List<PastGame> = withContext(Dispatchers.IO) { history.read() }

    fun changeLook() = show(Screen.Look)

    fun wear(chosen: Look) {
        looks.current = chosen
        look = chosen
        (screen as? Screen.Hosting)?.table?.wear(chosen.written)
    }

    fun reword(chosen: Wording) {
        wordings.current = chosen
        wording = chosen
    }

    /** A phone is shared by two at least. */
    fun setUp(game: Game<*>, players: Int = maxOf(2, game.players.first), rules: Rules = houseRules[game], names: Map<Seat, String> = seatNames, sharing: Boolean = false, seatsMore: Boolean = players > game.usualMost) {
        seatNames = names
        // A game that friends had a phone each for may have had more than one phone is for
        val seated = game.sharers(seatsMore).nearestTo(players).takeIf { sharing } ?: players
        show(Screen.Setup(game, seated, rules, names, sharing, seatsMore = seatsMore))
    }

    /** Deals a game with every seat played on this phone. */
    fun deal(setup: Screen.Setup) {
        check(setup.game.takesTurns || setup.players == 1) { "${setup.game.name} takes a screen for each seat" }

        houseRules[setup.game] = setup.rules
        // Two taps on Deal would leave a game that nobody paused
        (screen as? Screen.Playing)?.let { saved.end(it.game) }
        play(setup, saved.keep(stock.deal(setup.game, setup.players, setup.played, seeds()), setup.names))
    }

    private fun play(setup: Screen.Setup, live: LiveGame) {
        var isLeft = false
        val links = live.hosted(pace, isPutAway = { isLeft })
        show(Screen.Playing(setup, live.kept, links))
        // Whose phone it is does not say which seat is theirs
        val following = viewModelScope.launch { ended.follow(live.kept.id, setup.game.name, setup.sharedBy.ifEmpty { listOf(player.name) }, own = null, links.first(), live.kept.played) }
        leaveTable = {
            isLeft = true
            following.cancel()
        }
    }

    /** Leaves a game played on this phone, which ends with it. */
    fun end(playing: Screen.Playing) {
        saved.end(playing.game)
        home()
    }

    /** Goes on with [kept] where it was left, unless the player leaves this screen first. A long one takes a moment to play again. */
    fun resume(kept: KeptGame) {
        // A second tap
        if (resumingAt != null) return
        val from = screen
        resumingAt = from

        viewModelScope.launch {
            val live = withContext(Dispatchers.Default) { saved.resume(kept) }
            resumingAt = null

            if (live == null) lost = kept
            if (live == null || screen !== from || !goOn(live, from as? Screen.Hosting)) return@launch
            paused = paused.without(kept)
        }
    }

    /** [action], which does nothing while a game is loading to go on from this screen, since that would be dealt over whatever it started. */
    fun unlessResuming(action: () -> Unit): () -> Unit = { if (screen !== resumingAt) action() }

    /**
     * Goes on with a game on this phone, if it was played on one, or else at [hosting]'s table or a new one, open to friends elsewhere too if
     * they were invited. Answers false where someone who has sat down meanwhile is in its way.
     */
    private fun goOn(live: LiveGame, hosting: Screen.Hosting?): Boolean {
        val kept = live.kept
        val host = kept.host
        val setup = Screen.Setup(kept.game, kept.players, kept.rules, kept.names, sharing = host == null)

        if (host == null) {
            play(setup, live)
            return true
        }

        // Whoever was at the table knows its host by the name they had
        val at = hosting ?: open(setup, host)
        if (!at.table.resume(live)) return false

        at.setup = setup
        if (kept.invite != null && at.table.invitation.value == null) invite(at, address = null)

        return true
    }

    /** Opens a table for [setup]'s game to phones nearby, or for one yet to be picked, until this phone leaves it. */
    fun host(setup: Screen.Setup? = null) {
        setup?.let { houseRules[it.game] = it.rules }
        open(setup, player.name)
    }

    private fun open(setup: Screen.Setup?, host: String): Screen.Hosting {
        val table = HostedTable(setup?.game, host, setup?.rules ?: Rules.DEFAULT, seeds, look.written, pace, stock, saved)
        val hosting = Screen.Hosting(setup, table)
        if (setup?.seatsMore == true) table.seatMore(true)

        show(hosting)
        leaveTable = table::leave
        viewModelScope.launch {
            try {
                ended.during(table.place) { table.stay(neighborhood, presence) }
            } catch (failed: IOException) {
                // Or the time of a game resumed there would run on
                table.pause()
                if (screen === hosting) {
                    unopened = setup == null
                    show(setup?.copy(unopened = true) ?: Screen.Home)
                }
            }
        }

        return hosting
    }

    /** Plays [game] by the house rules last chosen for it at [hosting]'s table from then on, where the host has any it has no seat for sit out. */
    fun change(hosting: Screen.Hosting, game: Game<*>) {
        hosting.table.change(game, houseRules[game])
        hosting.setup = Screen.Setup(game, game.players.first, houseRules[game])
        hosting.changing = false
    }

    /** Has [hosting]'s game played by [rules] from its next deal, as long as it is still the one there and no game is loading to go on. */
    fun rule(hosting: Screen.Hosting, rules: Rules) {
        val setup = hosting.setup ?: return

        if (hosting !== resumingAt && hosting.table.rule(setup.game, rules)) {
            houseRules[setup.game] = rules
            hosting.setup = setup.copy(rules = rules)
        }
    }

    /** Lets in friends who are not nearby. [address] is the router's, when the player has opened it by hand. */
    fun invite(hosting: Screen.Hosting, address: PublicAddress?) {
        viewModelScope.launch { hosting.table.invite(internet, address) }
    }

    /** The link for each guest at [hosting]'s table that brings them back to their seat, by name, once there is an invite. */
    fun ownInvites(hosting: Screen.Hosting, invitation: Invitation?): List<Pair<String, String>> =
        (invitation as? Invitation.Open)?.let { open -> hosting.table.passes.map { (name, pass) -> name to internet.inviteBack(open.code, name, pass) } }.orEmpty()

    fun find(linked: String) = show(Screen.Finding(neighborhood.search(), linked))

    /** The table a player means by [text], typed, pasted or linked to: its address, or an invite that is somewhere in it. */
    fun tableAt(text: String): OpenTable? = internet.tableAt(text) ?: neighborhood.tableAt(text)

    fun codeAt(typed: String): String? = neighborhood.codeAt(typed)

    fun visit(table: OpenTable) {
        val from = screen.let { if (it is Screen.Visiting) it.from else it }
        val visited = visits.to(table)

        putOff(table)
        show(Screen.Visiting(visited, from))
        leaveTable = viewModelScope.launch {
            ended.during(visited.visit.map { it.place }) { visited.stay(player.name, patience, internet, neighborhood, presence) }
        }::cancel
    }

    /** Leaves a table being visited: for another, when it would not have this phone, and otherwise for home. */
    fun leave(visiting: Screen.Visiting) = when (visiting.visited.visit.value.parted) {
        Parting.FULL, Parting.UNDER_WAY, Parting.OTHER_VERSION, Parting.UNREACHABLE, Parting.OLD_INVITE -> show(visiting.from)
        Parting.ENDED, Parting.LOST, null -> home()
    }

    /** The process may go on without this, and with it whatever still runs here. */
    override fun onCleared() = leaveTable()
}
