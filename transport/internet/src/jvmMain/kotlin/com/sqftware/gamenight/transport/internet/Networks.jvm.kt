package com.sqftware.gamenight.transport.internet

import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress

internal actual fun ownAddressTo(host: String): String = DatagramSocket().use {
    it.connect(InetSocketAddress(host, 1900))
    it.localAddress.hostAddress.orEmpty()
}

internal actual fun addressOf(name: String): String? = InetAddress.getAllByName(name).firstNotNullOfOrNull { (it as? Inet4Address)?.hostAddress }
