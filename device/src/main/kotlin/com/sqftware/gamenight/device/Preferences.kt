package com.sqftware.gamenight.device

import android.content.Context
import androidx.core.content.edit
import com.sqftware.gamenight.platform.KeyValueStore

/** Kept in the app's own preferences, under [name]. */
class Preferences(context: Context, name: String) : KeyValueStore {
    private val saved = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun get(key: String): String? = saved.getString(key, null)

    override fun set(key: String, value: String?) = saved.edit { putString(key, value) }
}
