package com.sqftware.gamenight.transport.internet

import java.io.IOException
import java.net.DatagramSocket
import java.net.InetSocketAddress
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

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
internal suspend fun addressTowards(host: String): String = withContext(Dispatchers.IO) {
    DatagramSocket().use {
        it.connect(InetSocketAddress(host, 1900))
        it.localAddress.hostAddress.orEmpty()
    }
}
