package com.sqftware.gamenight.games.simon

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A short game of Simon, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 9, still = 6, "Repeat the lights and tones that Simon plays.", listOf(
    moved(0, """{"type":"press","pile":{"name":"lenses"},"button":4}""", "Ann presses START, and Simon plays one signal: red."),
    moved(0, """{"type":"press","pile":{"name":"lenses"},"button":1}""", "Ann presses it back. Now Simon plays red again, and adds blue."),
    moved(1, """{"type":"press","pile":{"name":"lenses"},"button":1}""", "It's Bea's turn, so Bea repeats both."),
    moved(1, """{"type":"press","pile":{"name":"lenses"},"button":3}""", "Simon adds one each time, and gets faster as it goes."),
    moved(0, """{"type":"press","pile":{"name":"lenses"},"button":1}""", "Ann repeats red, blue and green."),
    moved(0, """{"type":"press","pile":{"name":"lenses"},"button":3}""", ""),
    moved(0, """{"type":"press","pile":{"name":"lenses"},"button":0}""", "Next are red, blue, green and yellow."),
    moved(1, """{"type":"press","pile":{"name":"lenses"},"button":1}""", "Bea presses red\u2026"),
    moved(1, """{"type":"press","pile":{"name":"lenses"},"button":3}""", "\u2026then blue\u2026"),
    moved(1, """{"type":"press","pile":{"name":"lenses"},"button":0}""", "\u2026then green\u2026"),
    moved(1, """{"type":"press","pile":{"name":"lenses"},"button":1}""", "\u2026and red, but it was yellow. Simon razzes: Bea is out, and Ann wins."),
))
