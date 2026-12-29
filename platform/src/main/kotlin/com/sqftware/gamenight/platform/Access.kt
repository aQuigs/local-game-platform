package com.sqftware.gamenight.platform

/** The device's say in whether this app may do one thing it leaves to the player. */
fun interface Access {
    /** The permission the player has yet to grant, by the device's own name for it, or null when there is none. */
    fun missing(): String?
}
