package com.sqftware.gamenight.games.codenames

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A clue that fits two words, and both of them found, where players who only guess would type any letters. */
internal val glimpsed = Recording(seats = 4, seed = 12, still = 4, "", listOf(
    moved(2, """{"type":"say","word":"Start"}""", ""),
    moved(2, """{"type":"say","word":"Clue for 2","bid":{"count":2}}""", ""),
    moved(2, """{"type":"write","word":"Give clue","least":1,"most":20,"text":"COWBOY"}""", ""),
    moved(0, """{"type":"play","from":{"name":"word5"},"positions":[0],"to":{"name":"tokens0"},"word":"Guess Saddle"}""", ""),
    moved(0, """{"type":"play","from":{"name":"word21"},"positions":[0],"to":{"name":"tokens0"},"word":"Guess Cactus"}""", ""),
))
