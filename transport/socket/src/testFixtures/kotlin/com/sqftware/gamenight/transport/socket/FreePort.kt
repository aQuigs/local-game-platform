package com.sqftware.gamenight.transport.socket

import java.net.InetAddress
import java.net.ServerSocket

/**
 * A port nothing has on this machine's own address. Binding to any other address does not tell: a Mac lets a table have a
 * port that another program listens on at this one alone, and that program gets the calls.
 */
fun freePort(): Int = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { it.localPort }
