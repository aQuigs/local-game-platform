package com.sqftware.gamenight.games.quickhands

import com.sqftware.gamenight.table.Control
import com.sqftware.gamenight.table.Gadget
import java.util.Properties

/** What the game is called and how its gadget is laid out, which another skin has otherwise. */
internal object Skin {
    private val lines = Properties().apply {
        // By its whole path, since a minified app has renamed the packages that a path from a class would start at
        checkNotNull(Skin::class.java.classLoader?.getResourceAsStream("quickhands/skin.properties")) { "The skin is not in the app" }.reader().use(::load)
    }

    val name = line("name")

    private val parts = Control.entries.associateWith { control ->
        val key = control.name.lowercase()
        val (x, y, width, height) = line("$key.place").split(' ').map(String::toInt)

        Gadget.Part(control, line("$key.word"), x, y, width, height)
    }

    fun call(control: Control) = parts.getValue(control).word

    fun gadget(controls: List<Control>) = Gadget(controls.map(parts::getValue))

    private fun line(key: String) = checkNotNull(lines.getProperty(key)) { "The skin has no $key" }
}
