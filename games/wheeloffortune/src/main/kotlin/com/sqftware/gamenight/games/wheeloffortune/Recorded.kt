package com.sqftware.gamenight.games.wheeloffortune

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first puzzle of a game of Wheel of Fortune, with a Bankrupt in it, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 11534, still = 5, "A phrase is hidden behind the tiles. Find its letters, then solve it to win money.", listOf(
    moved(2, """{"type":"say","word":"Spin","at":[{"name":"wheel"}]}""", "Cy is up first, and spins for what a letter will be worth."),
    moved(2, """{"type":"say","word":"T"}""", "It's \$1,000 for each. Cy calls T, a common letter. There are four, for \$4,000!"),
    moved(2, """{"type":"say","word":"Buy a vowel"}""", "Consonants earn money, but a vowel costs \$250. Cy can afford one."),
    moved(2, """{"type":"say","word":"E"}""", "There are five Es, and the words begin to show."),
    moved(2, """{"type":"say","word":"Spin","at":[{"name":"wheel"}]}""", "As long as the letters are right, it's still Cy's turn. Cy spins again."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"wheel"}]}""", "Bankrupt took all \$3,750 that Cy had earned, and the turn. Now Ann spins."),
    moved(0, """{"type":"say","word":"S"}""", "Ann calls S. There is none, so she earns nothing, and her turn is over."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"wheel"}]}""", "Bea is up. Only whoever solves the puzzle keeps the money they earned in it."),
    moved(1, """{"type":"say","word":"N"}""", "It's \$500 for each letter. Bea calls N and finds two, for \$1,000."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"wheel"}]}""", "She thinks she knows the phrase, but risks one more spin for more money."),
    moved(1, """{"type":"say","word":"R"}""", "Two Rs, for \$250 each. That makes \$1,500."),
    moved(1, """{"type":"say","word":"Solve"}""", "Another spin could be Bankrupt for her too, so Bea solves it now."),
    moved(1, """{"type":"write","word":"Solve it","least":6,"most":6,"blanks":"_ETTER __TE T__N NE_ER","text":"BLAHAV"}""", "Better late than never! Bea keeps her \$1,500. The next wheel can pay even more."),
))
