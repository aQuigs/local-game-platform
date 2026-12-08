package com.sqftware.gamenight.tools.guest

import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.transport.socket.UnreachableException
import com.sqftware.gamenight.transport.socket.visitOverSocket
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

    val parted = try {
        runBlocking { visitOverSocket(host, port) { line -> playAsGuest(line, name, pause.milliseconds, ::println) } }
    } catch (unreachable: UnreachableException) {
        fail("${unreachable.message}: ${unreachable.cause ?: "nothing was said"}")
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
