package com.sqftware.gamenight.games.quickhands

import java.util.Properties

/** What a player does to the gadget, whatever a skin calls it. */
enum class Control { PRESS, TWIST, PULL, FLICK, SHAKE }

/** The game's words, which another skin has others for. */
internal object Skin {
    private val words = Properties().apply {
        // By its whole path, since a minified app has renamed the packages that a path from a class would start at
        checkNotNull(Skin::class.java.classLoader?.getResourceAsStream("quickhands/words.properties")) { "The skin's words are not in the app" }.reader().use(::load)
    }

    val name = word("name")

    private val calls = Control.entries.associateWith { word("control.${it.name.lowercase()}") }

    fun call(control: Control) = calls.getValue(control)

    private fun word(key: String) = checkNotNull(words.getProperty(key)) { "The skin has no $key" }
}
