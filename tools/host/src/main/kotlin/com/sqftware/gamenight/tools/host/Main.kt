package com.sqftware.gamenight.tools.host

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.catalog.GamePictures
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.isFor
import com.sqftware.gamenight.table.read
import com.sqftware.gamenight.transport.internet.DirectInternet
import com.sqftware.gamenight.transport.internet.OpenedByHand
import com.sqftware.gamenight.transport.lan.Browsers
import com.sqftware.gamenight.transport.lan.DEFAULT_PORT
import com.sqftware.gamenight.transport.lan.hostOverLan
import com.sqftware.gamenight.transport.lan.packedMedia
import com.sqftware.gamenight.transport.lan.page
import kotlin.math.max
import kotlin.random.Random
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private val PAUSE = 300.milliseconds

// Long enough for a result to be read on a guest's screen, or pictured there
private val REST = 5.seconds

private val GAMES = Catalog.associateBy { it.name.lowercase() }

fun main(args: Array<String>) {
    if (args.firstOrNull() == "--tables") return tables(args.drop(1).toSet()).forEach(::println)

    val game = GAMES[args.getOrNull(4) ?: "war"]
    val players = args.getOrNull(1)?.toIntOrNull() ?: game?.players?.first
    val port = (args.getOrNull(2) ?: "$DEFAULT_PORT").toIntOrNull()?.takeIf { it in 1..65535 }
    val seed = args.getOrNull(3)?.toLongOrNull()
    if (args.size !in 1..5 || game == null || players == null || !game.isFor(players) || port == null || (args.size >= 4 && seed == null)) {
        System.err.println("Usage: <name> [players] [port] [seed] [${GAMES.keys.joinToString(" or ")}]")
        System.err.println("To list how few each game seats beside a guest: --tables [game or module]...")
        exitProcess(1)
    }

    // A seed deals the same game every time, for whoever has to know how long a night will take
    val room = Room(game, host = args[0], rules = game.chosen(System.getenv("RULES").orEmpty()), seeds = { seed ?: Random.nextLong() })
    room.seatMore(players > game.usualMost)

    val browsers = Browsers(GamePictures.withPieces, packedMedia, "com.sqftware.gamenight", "gamenight")
    val internet = DirectInternet(OpenedByHand("127.0.0.1"), port = 0, page = { page(browsers) })

    runBlocking {
        hostOverLan(room::serve, port, browsers) { opened ->
            internet.open(args[0], address = null, room::serve) { invite ->
                println("Hosting ${game.name} on port $opened, and by invite at $invite")
                launch {
                    room.place.first { it.link != null }
                    room.passes.forEach { (name, pass) -> println("$name's own link: ${internet.inviteBack(invite, name, pass)}") }
                }
                playAsHost(room, players, PAUSE, REST, ::println)
            }
        }
    }
}

/** Each game that seats a guest, or only those [asked] for by their names or those of their modules, after how few it takes to play. */
private fun tables(asked: Set<String>): List<String> = Catalog.mapNotNull { game ->
    val module = game::class.java.packageName.substringAfterLast('.')
    val few = max(2, game.players.first)

    "$few ${game.name}".takeIf { game.isFor(few) && (asked.isEmpty() || module in asked || game.name.lowercase() in asked) }
}

/** The house rules [said] as `key=choice`, apart, as `pig.twoDice=true snap.jokers=true`, and the rest as the game has them. */
private fun Game<*>.chosen(said: String): Rules {
    val choices = said.split(' ').filter { it.isNotBlank() }.associate { it.substringBefore('=') to it.substringAfter('=') }
    val rules = options.read(choices::get)
    val wrong = choices.filterNot { (key, choice) -> options.any { it.key == key && "${rules[it]}" == choice } }
    require(wrong.isEmpty()) { "$name has no $wrong, only ${options.associate { it.key to it.choices }}" }

    return rules
}
