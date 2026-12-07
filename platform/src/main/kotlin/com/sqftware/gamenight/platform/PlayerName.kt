package com.sqftware.gamenight.platform

private const val NAME = "name"

/** What this device's player is called at any table, and whether they chose it. */
data class PlayerName(val name: String, val isChosen: Boolean)

/** The name kept in [store]. Until a player chooses one it is the [device]'s own, so nobody has to type to play. */
class SavedPlayerName(private val store: KeyValueStore, private val device: String) {
    val current: PlayerName get() = PlayerName(store[NAME] ?: device, isChosen = store[NAME] != null)

    /** A blank name gives up the one chosen before. */
    fun choose(name: String) {
        store[NAME] = name.trim().ifEmpty { null }
    }
}
