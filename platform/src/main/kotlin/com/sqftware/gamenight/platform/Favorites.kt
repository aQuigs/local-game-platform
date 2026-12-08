package com.sqftware.gamenight.platform

private const val FAVORITES = "favorites"

/** The names of the games this device's player likes best, kept in [store]. */
class SavedFavorites(private val store: KeyValueStore) {
    var current: Set<String>
        get() = store[FAVORITES]?.lines().orEmpty().toSet()
        set(chosen) {
            store[FAVORITES] = chosen.joinToString("\n").ifEmpty { null }
        }
}
