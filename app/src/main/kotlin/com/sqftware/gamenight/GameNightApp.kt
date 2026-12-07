package com.sqftware.gamenight

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.ui.access.DeviceLocalNetworkAccess
import com.sqftware.gamenight.ui.access.LocalNetworkAccess
import com.sqftware.gamenight.ui.access.LocalNetworkRefused
import com.sqftware.gamenight.ui.home.HomeScreen
import com.sqftware.gamenight.ui.lobby.GuestLobby
import com.sqftware.gamenight.ui.lobby.HostLobby
import com.sqftware.gamenight.ui.setup.SetupScreen
import com.sqftware.gamenight.ui.table.Player
import com.sqftware.gamenight.ui.table.Role
import com.sqftware.gamenight.ui.table.TableScreen
import com.sqftware.gamenight.ui.visit.FindScreen
import com.sqftware.gamenight.ui.visit.JoiningScreen
import com.sqftware.gamenight.ui.visit.PartedScreen

/** The screen the model says the app is on. [access] is asked before anything that reaches phones nearby. */
@Composable
fun GameNightApp(model: GameNightModel, access: LocalNetworkAccess = DeviceLocalNetworkAccess) {
    var refused by rememberSaveable { mutableStateOf(false) }
    val nearby = access.asking(onRefused = { refused = true })

    when (val screen = model.screen) {
        Screen.Home -> HomeScreen(
            Catalog,
            model.name,
            model.isNameChosen,
            model.asksName,
            onRename = model::rename,
            onPick = model::setUp,
            onJoin = { nearby(model::find) },
        )

        is Screen.Setup -> {
            BackHandler(onBack = model::home)
            SetupScreen(
                screen.game,
                screen.players,
                screen.rules,
                screen.unopened,
                screen.sharesOnePhone,
                onPlayers = { model.setUp(screen.game, it, screen.rules) },
                onRules = { model.setUp(screen.game, screen.players, it) },
                onInvite = { nearby { model.host(screen) } },
                onDeal = { model.deal(screen) },
                onBack = model::home,
            )
        }

        is Screen.Playing -> {
            val players = screen.links.map { Player(it.seat, stringResource(R.string.player_name, it.seat.index + 1)) }

            val role = Role.OnePhone(onPlayAgain = { model.deal(screen.setup) }, onLeave = model::home)
            val game = screen.setup.game

            TableScreen(players, screen.links, role, game.name, game.guide(screen.setup.rules))
        }

        // What each of these last collected belongs to its own table, and must not show for a moment at the next one
        is Screen.Hosting -> key(screen) { Hosted(screen, model) }

        is Screen.Finding -> key(screen) {
            // Looking keeps the radio busy, so it stops while the app is out of sight
            val tables by screen.tables.collectAsStateWithLifecycle(initialValue = emptyList())
            val reachable by model.reachable.collectAsStateWithLifecycle(initialValue = true)

            BackHandler(onBack = model::home)
            FindScreen(
                tables,
                reachable,
                screen.typed,
                tableAt = {
                    screen.typed = it
                    model.tableAt(it)
                },
                onJoin = model::visit,
                onBack = model::home,
            )
        }

        is Screen.Visiting -> key(screen) { Visited(screen, model) }
    }

    if (refused) {
        LocalNetworkRefused(onDismiss = { refused = false })
    }
}

/** A table hosted here: its lobby, or its game for as long as one is dealt. */
@Composable
private fun Hosted(screen: Screen.Hosting, model: GameNightModel) {
    val place = screen.room.place.collectAsState(initial = null).value ?: return
    val typed by screen.typed.collectAsState()
    val link = place.link
    val game = screen.setup.game

    if (link == null) {
        val reachable by model.reachable.collectAsStateWithLifecycle(initialValue = true)

        HostLobby(game.name, place.guide, place.players, place.seat, takes = game.players, reachable, typed, onDeal = { model.deal(screen) }, onClose = model::home)
    } else {
        val role = Role.Host(onPlayAgain = { model.deal(screen) }, onLobby = { model.gather(screen) }, onLeave = model::home)

        TableScreen(place.seated(), listOf(link), role, game.name, place.guide)
    }
}

/** A visit to a table hosted elsewhere: asking for a seat, the lobby, the game, and how it ended. */
@Composable
private fun Visited(screen: Screen.Visiting, model: GameNightModel) {
    val visit by screen.visit.collectAsState()
    // A table goes by what its host says of it from the moment it seats this phone, which is the first that one reached
    // by typing where it is has to go by
    val sign = visit.sign ?: screen.table.sign
    val place = visit.place
    val link = place?.link
    val parted = visit.parted

    when {
        parted != null -> {
            // A seat is only worth asking back for where one was held, on this visit or one before it. The table is
            // asked for by the sign it has come to go by, so that a host's name once learned is not forgotten
            val rejoin = { model.visit(screen.table.copy(sign = sign)) }.takeIf { parted == Parting.LOST && model.hasSatAt(screen.table) }

            // A guest who was never seated is still looking for a table, where one whose table is over or left is not
            val turnedAway = parted != Parting.ENDED && rejoin == null

            PartedScreen(sign, parted, onRejoin = rejoin, onLeave = { if (turnedAway) model.findAnother(screen) else model.home() })
        }

        place == null -> JoiningScreen(sign, onLeave = model::home)

        link == null -> GuestLobby(sign.game, place.guide, place.players, place.seat, visit.returning, onLeave = model::home)

        else -> {
            val role = Role.Guest(place.players.first(), visit.returning, onLeave = model::home)

            TableScreen(place.seated(), listOf(link), role, sign.game, place.guide)
        }
    }
}

private fun Place<*, *>.seated() = players.mapIndexed { index, name -> Player(Seat(index), name, away = Seat(index) in away) }
