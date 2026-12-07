package com.sqftware.gamenight

import android.content.Context
import android.os.Build
import androidx.core.content.edit

/** The name this phone's player goes by at a table, kept between runs of the app. */
interface PlayerName {
    /** Never blank: a player who has chosen no name, or clears the one they chose, goes by a name the phone already has. */
    var name: String

    /** Whether the player chose [name], rather than going by the phone's. */
    val isChosen: Boolean
}

/** Kept in the app's own preferences. Until a name is chosen it is the phone's model, so nobody has to type one to play. */
class SavedPlayerName(context: Context) : PlayerName {
    private val saved = context.getSharedPreferences("player", Context.MODE_PRIVATE)

    override var name: String
        get() = saved.getString(NAME, null) ?: Build.MODEL
        set(chosen) = saved.edit { if (chosen.isBlank()) remove(NAME) else putString(NAME, chosen.trim()) }

    override val isChosen get() = saved.contains(NAME)

    private companion object {
        const val NAME = "name"
    }
}
