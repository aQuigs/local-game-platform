package com.sqftware.gamenight.platform

/** Keeps what it is given only as long as the test. */
class TestStore(vararg kept: Pair<String, String>) : KeyValueStore {
    private val kept = mutableMapOf(*kept)

    override fun get(key: String): String? = kept[key]

    override fun set(key: String, value: String?) {
        if (value == null) kept -= key else kept[key] = value
    }
}
