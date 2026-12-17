package com.sqftware.gamenight.platform

private const val SHOWN = "shown"

/**
 * What this device's player is shown only once, as a tip or the goal of a game new to them, kept in [store] for it never to be shown again. Without
 * one nothing is, since it would be every time.
 */
class ShownOnce(private val store: KeyValueStore? = null) {
    /** Whether what [key] names is yet to be shown, which from then on it has been. */
    fun first(key: String): Boolean = store != null && (store[key] == null).also { if (it) store[key] = SHOWN }
}
