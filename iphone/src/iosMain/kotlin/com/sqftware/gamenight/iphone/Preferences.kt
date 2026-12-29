package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.KeyValueStore
import platform.Foundation.NSUserDefaults

/** Kept in the app's own preferences, each key under [name]. */
class Preferences(private val name: String) : KeyValueStore {
    private val saved = NSUserDefaults.standardUserDefaults

    override fun get(key: String): String? = saved.stringForKey("$name.$key")

    override fun set(key: String, value: String?) = saved.setObject(value, "$name.$key")
}
