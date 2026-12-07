package com.sqftware.gamenight.platform

/** Text this device keeps between runs of the app. */
interface KeyValueStore {
    operator fun get(key: String): String?

    /** Null forgets what was kept. */
    operator fun set(key: String, value: String?)
}
