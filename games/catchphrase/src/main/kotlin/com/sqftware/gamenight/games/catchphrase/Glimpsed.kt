package com.sqftware.gamenight.games.catchphrase

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The disc going from hand to hand, a word guessed each time, where players who only guess would keep breaking the rules. */
internal val glimpsed = Recording(seats = 4, seed = 1, still = 4, "", listOf(
    moved(0, """{"type":"say","word":"New word","at":[{"name":"button"}]}""", ""),
    moved(0, """{"type":"say","word":"They got it!"}""", ""),
    moved(1, """{"type":"say","word":"New word","at":[{"name":"button"}]}""", ""),
    moved(1, """{"type":"say","word":"They got it!"}""", ""),
    moved(2, """{"type":"say","word":"New word","at":[{"name":"button"}]}""", ""),
    moved(2, """{"type":"say","word":"They got it!"}""", ""),
    moved(3, """{"type":"say","word":"New word","at":[{"name":"button"}]}""", ""),
    moved(3, """{"type":"say","word":"They got it!"}""", ""),
))
