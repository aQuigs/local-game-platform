package com.sqftware.gamenight.transport.lan

import java.net.InetAddress

// The digits a keyboard types for an address, spelled out: on Android "\d" also takes the digits of every other script
private val TYPED = Regex("""([0-9]{1,3})\.([0-9]{1,3})\.([0-9]{1,3})\.([0-9]{1,3})(?:[.:]([0-9]{1,5}))?""")

/** Where on the local network a table is reached: its host's IPv4 address, and the port the table opened on. */
data class LanAddress(val host: String, val port: Int = DEFAULT_PORT) {
    /**
     * As a host's screen shows it and a guest types it. The port goes unsaid when it is the usual one. Any other is a
     * fifth number after another dot, and not after the colon a port is written with elsewhere: a guest is given a
     * keypad of digits and a dot, which has no colon, and so types everything a host's screen can show.
     */
    val typed: String get() = if (port == DEFAULT_PORT) host else "$host.$port"

    companion object {
        /**
         * Where [typed] says a table is, or null when it says no such thing: four numbers with dots between, then the
         * port as a fifth unless it is the usual one. A port after a colon is read too, for whoever writes it as it is
         * written elsewhere. No name is looked up, and only an address of the kind kept for local networks is taken,
         * which is nowhere on the internet.
         */
        fun read(typed: String): LanAddress? {
            // A keypad of numbers has a comma for its dot where numbers are written with one, so a comma is read as
            // the dot it was typed for
            val parts = TYPED.matchEntire(typed.trim().replace(',', '.'))?.groupValues?.drop(1) ?: return null
            val numbers = parts.take(4).map(String::toInt)
            val port = parts[4].ifEmpty { "$DEFAULT_PORT" }.toInt()

            if (numbers.any { it > 255 } || port !in 1..65535 || !InetAddress.getByAddress(ByteArray(4) { numbers[it].toByte() }).isSiteLocalAddress) {
                return null
            }

            return LanAddress(numbers.joinToString("."), port)
        }
    }
}
