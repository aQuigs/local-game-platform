package com.sqftware.gamenight

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.Access
import com.sqftware.gamenight.platform.CodeScanner
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Cues
import com.sqftware.gamenight.platform.Examples
import com.sqftware.gamenight.platform.Gravity
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.Music
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.PastGame
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.PlayerName
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.LeaveDialog
import com.sqftware.gamenight.ui.LocalExample
import com.sqftware.gamenight.ui.LocalPastGames
import com.sqftware.gamenight.ui.LocalSettings
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.NightScores
import com.sqftware.gamenight.ui.OverAll
import com.sqftware.gamenight.ui.PoppingUp
import com.sqftware.gamenight.ui.Setting
import com.sqftware.gamenight.ui.ShowingOnce
import com.sqftware.gamenight.ui.access.optional
import com.sqftware.gamenight.ui.access.required
import com.sqftware.gamenight.ui.chat.Chatting
import com.sqftware.gamenight.ui.home.HomeScreen
import com.sqftware.gamenight.ui.lobby.ChangeGameScreen
import com.sqftware.gamenight.ui.lobby.GoalScreen
import com.sqftware.gamenight.ui.lobby.GuestLobby
import com.sqftware.gamenight.ui.lobby.HostLobby
import com.sqftware.gamenight.ui.lobby.HostVote
import com.sqftware.gamenight.ui.lobby.InviteBack
import com.sqftware.gamenight.ui.lobby.WaysIn
import com.sqftware.gamenight.ui.look.LookScreen
import com.sqftware.gamenight.ui.phone.phone
import com.sqftware.gamenight.ui.setup.SetupScreen
import com.sqftware.gamenight.ui.setup.nameOf
import com.sqftware.gamenight.ui.sound.SoundScreen
import com.sqftware.gamenight.ui.stats.HistoryScreen
import com.sqftware.gamenight.ui.stats.StatsScreen
import com.sqftware.gamenight.ui.table.LocalGravity
import com.sqftware.gamenight.ui.table.LocalHeard
import com.sqftware.gamenight.ui.table.LocalKept
import com.sqftware.gamenight.ui.table.PassedAround
import com.sqftware.gamenight.ui.table.Player
import com.sqftware.gamenight.ui.table.Role
import com.sqftware.gamenight.ui.table.TableScreen
import com.sqftware.gamenight.ui.table.allOf
import com.sqftware.gamenight.ui.table.awaitMotion
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.visit.FindScreen
import com.sqftware.gamenight.ui.visit.JoiningScreen
import com.sqftware.gamenight.ui.visit.PartedScreen
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

/**
 * The screen the model says the app is on. [network] is asked for before anything that reaches phones nearby, and [notices]
 * before sitting at a table, where [cues] tell of what happens and there may be [music]. A host's code is read with [scanner],
 * and a board tilted by [gravity].
 */
@Composable
fun GameNightApp(model: GameNightModel, network: Access, notices: Access, cues: Cues, music: Music, scanner: CodeScanner, gravity: Gravity) =
    CompositionLocalProvider(LocalGravity provides gravity) { ShowingOnce(model.shownOnce::first) { PoppingUp { Screens(model, network, notices, cues, music, scanner) } } }

@Composable
private fun Screens(model: GameNightModel, network: Access, notices: Access, cues: Cues, music: Music, scanner: CodeScanner) {
    val nearby = network.required()
    val looking = network.optional()
    val noticed = notices.optional()
    val phone = phone()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Afresh as the reminder changes too, which may be during a turn
    LaunchedEffect(model.screen, model.cues.reminder) {
        model.tableCues.follow(model.screen.games, cues, setsOff = ::awaitMotion)
    }

    LaunchedEffect(model.screen) { model.told.follow(model.screen.games) }

    // Standing by takes power, so it stops while the app is out of sight
    LaunchedEffect(model.screen, model.cues.sound, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { model.tableCues.standBy(model.screen.games, cues) }
    }

    val hasMusic by remember(model.screen) { model.screen.hasMusic }.collectAsState(initial = false)

    val mood = model.cues.music
    if (mood != null && hasMusic) {
        LaunchedEffect(lifecycle, mood) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { music.play(mood, snapshotFlow { model.cues.musicVolume }) }
        }
    }

    // A new volume is heard as it is chosen, as the music's is
    LaunchedEffect(model, cues) {
        snapshotFlow { model.cues.soundVolume }.drop(1).collect { cues.sound(Cue.CARD_MOVED, it) }
    }

    // Each time the app is opened, since it may stay running in the background for days
    LaunchedEffect(model, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { model.lookForUpdate() }
    }

    val tell = phone::say

    val join = { table: OpenTable ->
        val visit = { noticed { model.visit(table) } }
        if (table.far) visit() else nearby(visit)
    }

    when (val screen = model.screen) {
        Screen.Home -> {
            val go = { errand: Errand ->
                when (errand) {
                    is Errand.SetUp -> model.setUp(errand.game)
                    Errand.Host -> nearby { noticed { model.host() } }
                    // A table elsewhere is joined without the local network, so a player who refuses it still goes on to find one
                    is Errand.Join -> looking { model.find(errand.linked) }
                    is Errand.Accept -> join(errand.table)
                    is Errand.Consider -> model.considered = errand.table
                }
            }

            // Collected anew each time the app is opened, since no seat is held for days
            val rejoinable by model.rejoinable.collectAsStateWithLifecycle(initialValue = null)
            // Looked for only once the player has let the app onto the network, which only a touch of theirs asks for
            val opened by remember(model, network) { if (network.missing() == null) model.opened else emptyFlow() }.collectAsStateWithLifecycle(initialValue = null)

            LaunchedEffect(model) { model.lookForPaused() }

            LaunchedEffect(model.linked) { model.beginLinked()?.let(go) }

            HomeScreen(
                Catalog,
                model.favorites,
                model.category,
                model.filter,
                asksName = model.interrupted != null,
                offersUpdate = model.offersUpdate,
                onRename = { model.rename(it)?.let(go) },
                onCategory = { model.category = it },
                onFilter = { model.filter = it },
                onPick = { model.begin(Errand.SetUp(it))?.let(go) },
                onFavorite = model::favorite,
                model.leftOut,
                onLeaveOut = model::leaveOut,
                rejoinable = rejoinable,
                isLive = rejoinable?.let { isLive(it, model, network) } == true,
                paused = model.paused,
                onResume = { kept -> if (kept.host == null) model.resume(kept) else nearby { noticed { model.resume(kept) } } },
                onDelete = model::delete,
                onJoin = { model.begin(Errand.Join())?.let(go) },
                onHost = { model.begin(Errand.Host)?.let(go) },
                considered = model.considered,
                onAccept = { model.begin(Errand.Accept(it))?.let(go) },
                onConsidered = { model.considered = null },
                opened = opened,
                onPutOff = model::putOff,
                onCloseOffer = model::closeOffer,
                onStats = model::stats,
                onLook = model::changeLook,
                onSound = model::changeSound,
                onUpdate = model::update,
                onPutOffUpdate = model::putOffUpdate,
                onTell = tell,
            )
        }

        is Screen.Stats -> {
            var isLookingBack by rememberSaveable { mutableStateOf(false) }

            StatsScreen(screen.tallies, onHistory = { isLookingBack = true }, onBack = model::home)
            if (isLookingBack) PastGames(model) { isLookingBack = false }
        }

        Screen.Look -> SettingScreen(Setting.LOOK, model, onBack = model::home)

        Screen.Sound -> SettingScreen(Setting.SOUND, model, onBack = model::home, you = model.player)

        is Screen.Setup -> SetupScreen(
            screen,
            onChange = { model.setUp(it.game, it.players, it.rules, it.names, it.sharing, it.seatsMore) },
            onInvite = { nearby { noticed { model.host(screen) } } },
            onDeal = model::deal,
            onBack = model::home,
            onTell = tell,
        )

        // What each of these last collected belongs to its own table, and must not show for a moment at the next one
        is Screen.Playing -> key(screen) { CompositionLocalProvider(LocalExample provides remember { screen.setup.run { suspend { Examples.of(game, played, players) } } }) { OnThisPhone(screen, model, cues) } }

        is Screen.Hosting -> key(screen) { CompositionLocalProvider(LocalExample provides screen.table::example) { Hosted(screen, model, cues, onTell = tell) } }

        is Screen.Finding -> key(screen) {
            val looks = remember(network) { network.missing() == null }
            // Looking keeps the radio busy, so it stops while the app is out of sight
            val tables by (if (looks) screen.tables else emptyFlow()).collectAsStateWithLifecycle(initialValue = emptyList())
            val reachable by model.reachable.collectAsStateWithLifecycle(initialValue = true)

            FindScreen(
                tables,
                looks,
                reachable,
                screen.typed,
                screen.isLinked,
                tableAt = model::tableAt,
                scan = scanner::scan,
                onTyped = { screen.typed = it },
                onJoin = { table ->
                    screen.isLinked = false
                    join(table)
                },
                onBack = model::home,
            )
        }

        is Screen.Visiting -> key(screen) { CompositionLocalProvider(LocalExample provides screen.visited::example) { Visited(screen, model, network, cues, onTell = tell) } }
    }

    model.lost?.let { lost ->
        LeaveDialog(
            title = stringResource(R.string.paused_lost_title),
            text = stringResource(R.string.paused_lost_text, LocalWording.current.of(lost.game.name)),
            stay = stringResource(R.string.paused_keep),
            leave = stringResource(R.string.paused_delete_it),
            onStay = { model.lost = null },
            onLeave = {
                model.lost = null
                model.delete(lost)
            },
        )
    }
    if (model.unopened) Sorry(title = null, stringResource(R.string.setup_unopened)) { model.unopened = false }
}

/** Tells the player what could not be done. */
@Composable
private fun Sorry(title: String?, text: String, onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = title?.let { { Text(it) } },
    text = { Text(text) },
    confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.parted_ok)) } },
)

@Composable
private fun SettingScreen(setting: Setting, model: GameNightModel, onBack: () -> Unit, you: PlayerName? = null) = when (setting) {
    // Home asks for a name over itself, so no errand waits on one given here
    Setting.SOUND -> SoundScreen(model.cues, model.premoves, onChange = model::change, onPremoves = model::allowPremoves, onBack, you, onRename = model::rename)
    Setting.LOOK -> LookScreen(model.look, model.wording, onChange = model::wear, onReword = model::reword, onBack)
}

/** Every game that ended on this phone, over the whole screen, narrowed at first to those that all of [with] were in. */
@Composable
private fun PastGames(model: GameNightModel, with: Set<String> = emptySet(), onClose: () -> Unit) = OverAll(onClose) {
    val past by produceState<List<PastGame>?>(initialValue = null, model) { value = model.pastGames() }

    past?.let { HistoryScreen(it, Catalog, with, onBack = onClose) }
}

/** A [table] whose menu and lobby open those [offered] over it, and its menu and result the past games of [everyone] there, where what its player alone hears is given by [cues]. They are kept out of it, to stay open as it turns to another player or game. */
@Composable
private fun WithSettings(model: GameNightModel, cues: Cues, everyone: Collection<String>, offered: List<Setting> = Setting.entries, table: @Composable () -> Unit) {
    var opened by rememberSaveable { mutableStateOf<Setting?>(null) }
    var isLookingBack by rememberSaveable { mutableStateOf(false) }
    val close = { opened = null }
    val heard = remember(model, cues) { { cue: Heard -> model.tableCues.hear(cue, cues) } }
    val kept = remember(model, cues) { { kept: Heard, part: Float, pace: Float -> model.tableCues.keep(kept, part, pace, cues) } }

    CompositionLocalProvider(LocalSettings provides remember(offered) { offered.associateWith { setting -> { opened = setting } } }, LocalPastGames provides { isLookingBack = true }, LocalHeard provides heard, LocalKept provides kept, content = table)

    opened?.let { OverAll(close) { SettingScreen(it, model, onBack = close) } }
    if (isLookingBack) PastGames(model, everyone.toSet()) { isLookingBack = false }
}

@Composable
private fun OnThisPhone(screen: Screen.Playing, model: GameNightModel, cues: Cues) {
    val setup = screen.setup
    val game = setup.game
    val players = screen.links.mapNotNull { it.seat }.map { Player(it, if (setup.players == 1) model.player.name else setup.nameOf(it)) }
    val role = Role.OnePhone(onPlayAgain = { model.deal(setup) }, onPause = model::home, onEnd = { model.end(screen) })
    val guide = remember(setup) { game.guide(setup.played) }
    val table = @Composable { links: List<SeatLink>, onlookers: List<SeatLink> ->
        TableScreen(players, links, role, game.name, guide, model.handOrders, onlookers, model.told.notices) { model.notebooks[screen.game.id, it] }
    }

    WithSettings(model, cues, setup.sharedBy.filter { it.isNotEmpty() }) {
        if (game.isPassedAround) {
            PassedAround(players, screen.links, role, screen.looker, onLook = { screen.looker = it }) { link, onlookers -> table(listOf(link), if (game.isPeeked) onlookers else emptyList()) }
        } else {
            table(screen.links, emptyList())
        }
    }
}

@Composable
private fun Hosted(screen: Screen.Hosting, model: GameNightModel, cues: Cues, onTell: (String) -> Unit) {
    val needNewLink = stringResource(R.string.invite_moved)
    LaunchedEffect(Unit) {
        // The lobby has no menu, and its invite is in plain sight
        screen.table.stranded.collect { if (screen.table.place.first().links.isNotEmpty()) onTell(needNewLink) }
    }

    val place = screen.table.place.collectAsState(initial = null).value ?: return

    Chatting(screen.chat, place.me, watchers = place.watchers) { WithSettings(model, cues, place.others) { Hosted(screen, place, model, onTell) } }
}

@Composable
private fun Hosted(screen: Screen.Hosting, place: Place, model: GameNightModel, onTell: (String) -> Unit) {
    val table = screen.table
    val links = place.links
    val ballot = place.ballot
    val takeVote = { table.takeVote(Catalog) }
    var isInviting by rememberSaveable { mutableStateOf(false) }
    val change = { game: Game<*> -> model.change(screen, game) }

    LaunchedEffect(links.isEmpty()) {
        if (links.isEmpty()) model.lookForPaused() else screen.showsWaysIn = false
    }

    when {
        links.isNotEmpty() -> {
            // A phone that every seat plays on has moves to make, whether or not its owner does
            val watching = place.watchingNow().takeIf { links.first().seat == null }
            val role = Role.Host(onInvite = { isInviting = true }, onPlayAgain = table::deal, onPause = table::pause, onEnd = table::gather, onVote = takeVote, onGoOn = table::goOnWithout, next = place.nextForWatchers(), watching = watching)

            TableScreen(place.seated(), links, role, place.game.orEmpty(), place.guide, model.handOrders, told = model.told.notices, scores = { place.goal?.let { NightScores(it, place.standings) } }, watchers = place.watchers, premoves = model.premoves, turnSign = model.cues.turnSign) { model.notebooks[place.match, it] }
            if (isInviting) {
                val ways = waysIn(screen, model)

                InviteBack(ways, model.ownInvites(screen, ways.invitation), onClose = { isInviting = false })
            }
        }

        ballot != null -> HostVote(
            place,
            ballot,
            model.favorites,
            model.category,
            onCategory = { model.category = it },
            onVote = table::vote,
            onPlay = { winner -> change(Catalog.first { it.name == winner }) },
            onCancel = table::callOffVote,
        )

        screen.changing -> ChangeGameScreen(
            Catalog,
            model.favorites,
            model.category,
            onCategory = { model.category = it },
            onPick = change,
            onFavorite = model::favorite,
            model.leftOut,
            onLeaveOut = model::leaveOut,
            hasGame = place.game != null,
            onBack = { screen.changing = false },
        )

        screen.isPickingGoal -> GoalScreen(
            place.goal,
            onPlay = {
                table.playFor(it)
                screen.isPickingGoal = false
            },
            onBack = { screen.isPickingGoal = false },
        )

        else -> HostLobby(
            place,
            screen.setup?.game,
            screen.setup?.rules ?: Rules.DEFAULT,
            waysIn(screen, model),
            screen.showsWaysIn,
            onShowWaysIn = { screen.showsWaysIn = it },
            paused = model.pausedFor(screen),
            onResume = model::resume,
            onRules = { model.rule(screen, it) },
            onSeatMore = table::seatMore,
            onChangeGame = model.unlessResuming { screen.changing = true },
            onVote = model.unlessResuming(takeVote),
            onNight = model.unlessResuming { screen.isPickingGoal = true },
            onDeal = model.unlessResuming(table::deal),
            onPick = table::pick,
            onTopUp = table::topUp,
            onClear = table::clearBoard,
            onClose = model::home,
            onTell = onTell,
        )
    }
}

@Composable
private fun waysIn(screen: Screen.Hosting, model: GameNightModel): WaysIn {
    val reachable by model.reachable.collectAsStateWithLifecycle(initialValue = true)
    val typed by screen.table.typed.collectAsState()
    val invitation by screen.table.invitation.collectAsState()

    return WaysIn(
        reachable,
        addresses = typed.map { model.codeAt(it) ?: it },
        code = typed.firstNotNullOfOrNull(model::codeAt),
        invitation,
        onInvite = { model.invite(screen, it) },
    )
}

/** Whether [table] can be come back to now. One nearby goes unchecked until the player lets the app onto the network, which a touch then asks for. */
@Composable
private fun isLive(table: OpenTable, model: GameNightModel, network: Access): Boolean {
    val isLive by remember(table, model, network) { if (table.far || network.missing() == null) model.isLive(table) else flowOf(true) }
        .collectAsStateWithLifecycle(initialValue = false)

    return isLive
}

@Composable
private fun Visited(screen: Screen.Visiting, model: GameNightModel, network: Access, cues: Cues, onTell: (String) -> Unit) {
    val visit by screen.visited.visit.collectAsState()
    val table = screen.visited.table
    val place = visit.place
    val link = place?.link
    val parted = visit.parted
    // Once at the table, a game dealt there is waited for rather than joined
    var isSeated by rememberSaveable { mutableStateOf(false) }

    GameNightTheme(model.look.with(place?.look.orEmpty()::get)) {
        // Over the root's, for what pops up to be in the host's look too
        PoppingUp {
            when {
                parted != null -> PartedScreen(table, parted, isLive = parted == Parting.LOST && isLive(table, model, network), onRejoin = { model.visit(table) }, onTell, onUpdate = model::update, onLeave = { model.leave(screen) })

                // Nor while a game that is dealt is yet to be shown, which is all there is to see of joining one under way
                place == null || link == null && place.match != null && !isSeated -> JoiningScreen(table, onLeave = model::home)

                else -> Chatting(screen.chat, place.me, visit.returning, place.watchers) {
                    SideEffect { isSeated = true }
                    // Not their look, which is the host's here
                    WithSettings(model, cues, place.others, listOf(Setting.SOUND)) {
                        if (link == null) {
                            GuestLobby(place, visit.returning, model.favorites, onVote = screen.visited::vote, onPick = { pick -> place.game?.let { screen.visited.pick(it, pick) } }, onLeave = model::home)
                        } else {
                            val role = Role.Guest(place.host, visit.returning, place.watchingNow(), onLeave = model::home)

                            TableScreen(place.seated(), listOf(link), role, place.game.orEmpty(), place.guide, model.handOrders, told = model.told.notices, scores = { place.goal?.let { NightScores(it, place.standings) } }, watchers = place.watchers, premoves = model.premoves, turnSign = model.cues.turnSign) { model.notebooks[place.match, it] }
                        }
                    }
                }
            }
        }
    }
}

/** All who play but this phone's player, whom every game of theirs has. */
private val Place.others get() = players - me

private fun Place.seated() = players.mapIndexed { index, name -> Player(Seat(index), name, away = Seat(index) in away) }

/** What a device that watches is told of the next game. */
@Composable
private fun Place.watchingNow(): String? = watching?.let {
    stringResource(
        when {
            sitsOut -> R.string.table_sitting_out
            isNext -> R.string.table_next
            else -> R.string.table_no_seat
        },
    )
}

/** Who of those waiting is dealt into the next game, and who has no seat in it. */
@Composable
private fun Place.nextForWatchers(): List<String> {
    val (dealt, left) = waiting.take(free) to waiting.drop(free)

    return listOfNotNull(
        dealt.takeIf { it.isNotEmpty() }?.let { pluralStringResource(R.plurals.over_next, it.size, allOf(it)) },
        left.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.over_no_seat, allOf(it), LocalWording.current.of(game.orEmpty())) },
    )
}
