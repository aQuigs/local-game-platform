package com.sqftware.gamenight.games.oldmaid

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of Old Maid from a deal of many pairs, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 1198, still = 5, "All the cards are dealt, and pairs laid down. One queen is missing, so one has no match.", listOf(
    moved(0, """{"type":"play","from":{"name":"offered"},"positions":[0],"to":{"name":"hand","seat":0},"word":"Take"}""", "Ann takes one of Cy's cards without seeing them. It's a jack, and she has no other."),
    moved(1, """{"type":"play","from":{"name":"offered"},"positions":[3],"to":{"name":"hand","seat":1},"word":"Take"}""", "Everyone takes from the player before. Bea takes Ann's 9, and has nothing to pair it with."),
    moved(2, """{"type":"play","from":{"name":"offered"},"positions":[1],"to":{"name":"hand","seat":2},"word":"Take"}""", "Cy takes that 9 from Bea and does have another, so the pair is laid down."),
    moved(0, """{"type":"play","from":{"name":"offered"},"positions":[0],"to":{"name":"hand","seat":0},"word":"Take"}""", "Cy has one card left, so Ann has to take it: the last queen! Now Cy has none, and is safe."),
    moved(1, """{"type":"play","from":{"name":"offered"},"positions":[2],"to":{"name":"hand","seat":1},"word":"Take"}""", "Bea takes Ann's 2, and lays down a pair. Ann still has the queen."),
    moved(0, """{"type":"play","from":{"name":"offered"},"positions":[0],"to":{"name":"hand","seat":0},"word":"Take"}""", "Ann takes a 4 from Bea, which pairs with her own."),
    moved(1, """{"type":"play","from":{"name":"offered"},"positions":[0],"to":{"name":"hand","seat":1},"word":"Take"}""", "Ann has only a jack and the queen left. Bea takes the queen, which pairs with nothing."),
    moved(0, """{"type":"play","from":{"name":"offered"},"positions":[1],"to":{"name":"hand","seat":0},"word":"Take"}""", "Ann takes it right back."),
    moved(1, """{"type":"play","from":{"name":"offered"},"positions":[1],"to":{"name":"hand","seat":1},"word":"Take"}""", "Bea takes it again."),
    moved(0, """{"type":"play","from":{"name":"offered"},"positions":[1],"to":{"name":"hand","seat":0},"word":"Take"}""", "This time Ann takes the jack, and has a pair. Bea is left with the queen, and loses."),
))
