package com.sqftware.gamenight.tools.guest

import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.transport.lan.visitOverLan
import java.io.IOException
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.runBlocking

fun main(args: Array<String>) {
    val port = args.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..65535 }
    val pause = (args.getOrNull(3) ?: "300").toIntOrNull()?.takeIf { it >= 0 }
    if (args.size !in 3..4 || port == null || pause == null) {
        fail("Usage: <host> <port> <name> [pause in milliseconds]")
    }

    val (host, _, name) = args
    var reached = false

    val parted = try {
        runBlocking {
            visitOverLan(host, port) { line ->
                reached = true
                playAsGuest(line, name, pause.milliseconds, ::println)
            }
        }
    } catch (failure: IOException) {
        // Once the table is reached, a failure is not one of reaching it, and is shown whole
        if (reached) throw failure
        fail("No table to be reached at $host:$port: $failure")
    }

    // Only a table its host closed is a visit that went as it should: a script filling seats must hear of any other end
    if (parted != Parting.ENDED) {
        exitProcess(1)
    }
}

private fun fail(why: String): Nothing {
    System.err.println(why)
    exitProcess(1)
}
