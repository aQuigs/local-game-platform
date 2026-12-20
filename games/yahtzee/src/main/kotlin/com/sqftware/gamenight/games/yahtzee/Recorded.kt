package com.sqftware.gamenight.games.yahtzee

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Two rounds of Yahtzee, for a newcomer to watch. Made by `./gradlew -q :tools:recorder:run --args='yahtzee 2 9 3148..100000 "one roll left"'`, with each line written from what it printed. */
internal val recorded = Recording(seats = 2, seed = 3148, still = 8, "Each turn is up to three rolls of five dice, then a score on one line of the sheet.", listOf(
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls all five dice: 3, 3, 2, 4 and 6."),
    moved(1, """{"type":"score","line":"Twos","points":2}""", "Bea could roll twice more, but stops and scores 2 on Twos: the total of her 2s."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann's turn. She rolls 2, 3, 1, 4 and 1."),
    moved(0, """{"type":"score","line":"Threes","points":3}""", "Ann scores her 3 on Threes: 3 points. Each line of the sheet is used once."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls 4, 3, 3, 2 and 4."),
    moved(1, """{"type":"roll","pile":{"name":"dice"},"kept":[0,4]}""", "Bea keeps her two 4s and rolls the other three: 4, 2, 5, 5 and 4."),
    moved(1, """{"type":"score","line":"Fives","points":10}""", "Bea scores her two 5s on Fives: 10 points."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls 6, 4, 2, 6 and 4."),
    moved(0, """{"type":"score","line":"Sixes","points":12}""", "Ann scores her two 6s on Sixes: 12 points, which puts her ahead, 15 to 12."),
))
