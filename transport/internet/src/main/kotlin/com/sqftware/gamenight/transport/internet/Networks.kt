package com.sqftware.gamenight.transport.internet

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.io.IOException

private val LOOK_EVERY = 2.seconds

// Any address on the internet will do, as nothing is sent there
private const val ANYWHERE = "1.1.1.1"

/** The address this device has on the network it reaches the internet by, each time that changes. Being offline for a while is no change, and starting so is "". */
internal fun networksJoined(): Flow<String> = flow {
    var last = ""

    while (true) {
        last = addressIfOnline() ?: last
        emit(last)
        delay(LOOK_EVERY)
    }
}.distinctUntilChanged()

private suspend fun addressIfOnline(): String? = try {
    addressTowards(ANYWHERE).takeUnless { it == "0.0.0.0" }
} catch (offline: IOException) {
    null
}

/** This device's own address on the way to [host]. Nothing is sent. */
internal suspend fun addressTowards(host: String): String = withContext(Dispatchers.IO) { ownAddressTo(host) }

/** As [addressTowards], once it may take its time. */
internal expect fun ownAddressTo(host: String): String

/** The address of the computer called [name], of the only kind that an invite has room for. */
internal suspend fun ipv4(name: String): String = withContext(Dispatchers.IO) { addressOf(name) } ?: throw IOException("$name has no IPv4 address")

/** As [ipv4], once it may take its time, or null where the computer has none. Fails if there is none of that name. */
internal expect fun addressOf(name: String): String?
