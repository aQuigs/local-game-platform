package com.sqftware.gamenight.games.concentration

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Concentration, up to three pairs, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 5, still = 13, "All the cards lie face down. Two of the same rank are a pair, and the most pairs win.", listOf(
    moved(2, """{"type":"flip","from":{"name":"spot35"},"to":{"name":"spot35"}}""", "Cy turns up any card, an 8."),
    moved(2, """{"type":"flip","from":{"name":"spot22"},"to":{"name":"spot22"}}""", "Then a second one, a queen. That's no pair, so both are turned back."),
    moved(0, """{"type":"flip","from":{"name":"spot9"},"to":{"name":"spot9"}}""", "Ann is next, and turns up a 4."),
    moved(0, """{"type":"flip","from":{"name":"spot13"},"to":{"name":"spot13"}}""", "And a 10. No pair either, but everyone has seen where the cards lie."),
    moved(1, """{"type":"flip","from":{"name":"spot46"},"to":{"name":"spot46"}}""", "Bea turns up a queen."),
    moved(1, """{"type":"flip","from":{"name":"spot22"},"to":{"name":"spot22"}}""", "She remembers where Cy's queen was. That's a pair!"),
    moved(1, """{"type":"take","from":{"name":"spot22"},"to":{"name":"taken"}}""", "Bea takes both queens, and goes again."),
    moved(1, """{"type":"flip","from":{"name":"spot29"},"to":{"name":"spot29"}}""", "This card is a 9."),
    moved(1, """{"type":"flip","from":{"name":"spot43"},"to":{"name":"spot43"}}""", "And this one a jack, so her turn is over."),
    moved(2, """{"type":"flip","from":{"name":"spot40"},"to":{"name":"spot40"}}""", "Cy turns up a 10, and remembers that Ann did too."),
    moved(2, """{"type":"flip","from":{"name":"spot12"},"to":{"name":"spot12"}}""", "But the 10 was one card further to the right. This is a 7."),
    moved(0, """{"type":"flip","from":{"name":"spot40"},"to":{"name":"spot40"}}""", "Now Ann knows where two 10s are. She starts with Cy's."),
    moved(0, """{"type":"flip","from":{"name":"spot13"},"to":{"name":"spot13"}}""", "And here is her own, right next to the 7."),
    moved(0, """{"type":"take","from":{"name":"spot13"},"to":{"name":"taken"}}""", "She takes the pair, and goes again."),
    moved(0, """{"type":"flip","from":{"name":"spot50"},"to":{"name":"spot50"}}""", "A new card this time. It's a 7!"),
    moved(0, """{"type":"flip","from":{"name":"spot12"},"to":{"name":"spot12"}}""", "Thanks to Cy's mistake, she knows where another one is."),
    moved(0, """{"type":"take","from":{"name":"spot12"},"to":{"name":"taken"}}""", "That's Ann's second pair in a row. She goes on until she misses."),
))
