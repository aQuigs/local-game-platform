package com.sqftware.gamenight.games.boggle

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The start of a round of Boggle, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 6830, still = 8, "Find as many words as you can before the sand runs out.", listOf(
    moved(0, """{"type":"say","word":"Shake"}""", "Ann shakes the letters."),
    moved(0, """{"type":"say","word":"Lift the lid"}""", "The lid comes off, and the sand starts to run. Everyone looks at the same time."),
    moved(0, """{"type":"write","word":"Write it","least":3,"most":17,"text":"GATHER"}""", "Ann finds GATHER. Each letter has to touch the next, side by side or corner to corner."),
    moved(1, """{"type":"write","word":"Write it","least":3,"most":17,"text":"BEAR"}""", "Bea finds a word too. You can't see each other's until time is up."),
    moved(0, """{"type":"write","word":"Write it","least":3,"most":17,"text":"SHORT"}""", "Ann finds SHORT, across the top."),
    moved(0, """{"type":"write","word":"Write it","least":3,"most":17,"text":"BEAR"}""", "BEAR is there too. But if Bea has it as well, it counts for nobody."),
    moved(1, """{"type":"write","word":"Write it","least":3,"most":17,"text":"THREAD"}""", "Bea finds another."),
    moved(0, """{"type":"write","word":"Write it","least":3,"most":17,"text":"TRADE"}""", "TRADE scores 2. Longer words are worth more: GATHER scores 3."),
))
