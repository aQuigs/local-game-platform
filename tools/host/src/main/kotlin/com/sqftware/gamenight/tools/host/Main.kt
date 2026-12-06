package com.sqftware.gamenight.tools.host

import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.transport.lan.DEFAULT_PORT
import com.sqftware.gamenight.transport.lan.hostOverLan
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking

private val PAUSE = 300.milliseconds

// Long enough for a result to be read on a guest's screen, or pictured there
private val REST = 5.seconds

fun main(args: Array<String>) {
    val players = (args.getOrNull(1) ?: "${War.players.first}").toIntOrNull()?.takeIf { it in War.players }
    val port = (args.getOrNull(2) ?: "$DEFAULT_PORT").toIntOrNull()?.takeIf { it in 1..65535 }
    val seed = args.getOrNull(3)?.toLongOrNull()
    if (args.size !in 1..4 || players == null || port == null || (args.size == 4 && seed == null)) {
        System.err.println("Usage: <name> [players, ${War.players.first} to ${War.players.last}] [port] [seed]")
        exitProcess(1)
    }

    // A seed deals the same game every time, for whoever has to know how long a night will take
    val room = if (seed == null) Room(War, CardWire, host = args[0]) else Room(War, CardWire, host = args[0], seeds = { seed })

    runBlocking {
        hostOverLan(room::serve, port) { opened ->
            println("Hosting ${War.name} on port $opened")
            playAsHost(room, players, PAUSE, REST, ::println)
        }
    }
}
