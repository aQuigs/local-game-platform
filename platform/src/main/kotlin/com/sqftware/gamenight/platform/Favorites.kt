package com.sqftware.gamenight.platform

private const val FAVORITES = "favorites"
private const val LEFT_OUT = "leftOut"

/** The names of the games this device's player likes best, and of those they never want drawn at random, kept in [store]. */
class SavedFavorites(private val store: KeyValueStore) {
    var current: Set<String>
        get() = named(FAVORITES)
        set(chosen) = name(FAVORITES, chosen)

    var leftOut: Set<String>
        get() = named(LEFT_OUT)
        set(chosen) = name(LEFT_OUT, chosen)

    private fun named(key: String) = store[key]?.lines().orEmpty().toSet()

    private fun name(key: String, games: Set<String>) {
        store[key] = games.joinToString("\n").ifEmpty { null }
    }
}
