package com.sqftware.gamenight.transport.lan

import java.net.NetworkInterface

/**
 * The interfaces this device has up, with what [over] says is over each one it knows by name. They are read off the device,
 * since no list of networks need name a hotspot this device runs.
 */
fun linksUp(over: Map<String?, Link.Kind>): List<Link> = NetworkInterface.getNetworkInterfaces().asSequence()
    .filter { it.isUp && !it.isLoopback }
    .map { Link(over[it.name] ?: Link.Kind.UNNAMED, it.inetAddresses.toList().mapNotNull { address -> address.hostAddress }) }
    .toList()
