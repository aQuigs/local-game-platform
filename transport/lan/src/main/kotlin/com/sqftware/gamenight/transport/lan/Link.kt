package com.sqftware.gamenight.transport.lan

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** One of this device's network interfaces that is up: the kind of network [over] it, and this device's addresses there. */
class Link(val over: Kind, val addresses: List<InetAddress>) {
    enum class Kind {
        /** A Wi-Fi or an Ethernet, which devices nearby can be on too. */
        SHARED,

        /** None that Android names, which is how a hotspot this phone runs looks to it. */
        UNNAMED,

        /** Mobile data or a VPN. Its addresses can look as local as any, and no device nearby reaches this one by them. */
        ELSEWHERE,
    }
}

/**
 * The interfaces this device has up, with what [over] says is over each one it knows by name. They are read off the device,
 * since no list of networks need name a hotspot this device runs.
 */
fun linksUp(over: Map<String?, Link.Kind>): List<Link> = NetworkInterface.getNetworkInterfaces().asSequence()
    .filter { it.isUp && !it.isLoopback }
    .map { Link(over[it.name] ?: Link.Kind.UNNAMED, it.inetAddresses.toList()) }
    .toList()

/** This device's addresses on the networks it shares with devices nearby, those on a Wi-Fi first. */
internal fun List<Link>.localAddresses(): List<String> = filter { it.over != Link.Kind.ELSEWHERE }
    .sortedBy { it.over }
    .flatMap { it.addresses }
    .filter { it is Inet4Address && it.isSiteLocalAddress }
    .mapNotNull { it.hostAddress }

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
        } catch (gone: SocketException) {
            // An interface went while it was being read, which the next reading will have settled
            null
        }

        now?.let { emit(read(it)) }
        delay(pause)
    }
}.distinctUntilChanged().flowOn(Dispatchers.IO)
