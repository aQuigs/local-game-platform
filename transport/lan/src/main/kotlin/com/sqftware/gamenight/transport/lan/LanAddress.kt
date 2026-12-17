package com.sqftware.gamenight.transport.lan

import java.net.InetAddress

/**
 * The port a table opens on unless something else has it, so that what a guest types to reach one is as a rule an
 * address and nothing more. No service is registered at it, and it lies below the ports that systems hand out to
 * connections going out.
 */
const val DEFAULT_PORT = 29452

internal const val JOIN = "/join"

// The digits a keyboard types for an address, spelled out: on Android "\d" also takes the digits of every other script
private val TYPED = Regex("""([0-9]{1,3})\.([0-9]{1,3})\.([0-9]{1,3})\.([0-9]{1,3})(?:[.:]([0-9]{1,5}))?""")

private val CODE = Regex("""http://([0-9.]+:[0-9]+)$JOIN""")

/** Where on the local network a table is reached: its host's IPv4 address, and the port the table opened on. */
data class LanAddress(val host: String, val port: Int = DEFAULT_PORT) {
    /**
     * As a host's screen shows it and a guest types it, with any port but the usual one as a fifth number after another
     * dot: a guest is given a keypad of digits and a dot, which has no colon.
     */
    val typed: String get() = if (port == DEFAULT_PORT) host else "$host.$port"

    /** As a browser is given it. */
    val page: String get() = "http://$host:$port"

    /** As a phone's camera is shown it: the way into the app, or to the [page] without it. */
    val code: String get() = page + JOIN

    companion object {
        /**
         * Where [typed] says a table is, as its [code] does too when the app scans it, or null when that is nowhere on a local network. No
         * name is looked up.
         */
        fun read(typed: String): LanAddress? {
            val address = CODE.matchEntire(typed.trim())?.groupValues?.get(1) ?: typed
            // A keypad of numbers has a comma for its dot where numbers are written with one, so a comma is read as
            // the dot it was typed for
            val parts = TYPED.matchEntire(address.trim().replace(',', '.'))?.groupValues?.drop(1) ?: return null
            val numbers = parts.take(4).map(String::toInt)
            val port = parts[4].ifEmpty { "$DEFAULT_PORT" }.toInt()

            if (numbers.any { it > 255 } || port !in 1..65535 || !InetAddress.getByAddress(ByteArray(4) { numbers[it].toByte() }).isSiteLocalAddress) {
                return null
            }

            return LanAddress(numbers.joinToString("."), port)
        }
    }
}
