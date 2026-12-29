package com.sqftware.gamenight.transport.lan

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.io.IOException

/** One of this device's network interfaces that is up: the kind of network [over] it, and this device's addresses there. */
class Link(val over: Kind, val addresses: List<String>) {
    enum class Kind {
        /** A Wi-Fi or an Ethernet, which devices nearby can be on too. */
        SHARED,

        /** None that Android names, which is how a hotspot this phone runs looks to it. */
        UNNAMED,

        /** Mobile data or a VPN. Its addresses can look as local as any, and no device nearby reaches this one by them. */
        ELSEWHERE,
    }
}

/** This device's addresses on the networks it shares with devices nearby, those on a Wi-Fi first. */
internal fun List<Link>.localAddresses(): List<String> = filter { it.over != Link.Kind.ELSEWHERE }
    .sortedBy { it.over }
    .flatMap { it.addresses }
    .filter { LanAddress.read(it) != null }

/** Whether devices nearby can reach this one: wherever it has an address for them to type, and on any Wi-Fi even without. */
internal fun List<Link>.reachNearby(): Boolean = any { it.over == Link.Kind.SHARED } || localAddresses().isNotEmpty()

/**
 * What [read] makes of the [links] this device has, afresh each time that changes. They are read again after every [pause]:
 * before Android 16 an app is not told of a hotspot starting or stopping.
 */
internal fun <T> following(links: () -> List<Link>, pause: Duration = 2.seconds, read: (List<Link>) -> T): Flow<T> = flow {
    while (true) {
        val now = try {
            links()
        } catch (gone: IOException) {
            // An interface went while it was being read, which the next reading will have settled
            null
        }

        now?.let { emit(read(it)) }
        delay(pause)
    }
}.distinctUntilChanged().flowOn(Dispatchers.IO)
