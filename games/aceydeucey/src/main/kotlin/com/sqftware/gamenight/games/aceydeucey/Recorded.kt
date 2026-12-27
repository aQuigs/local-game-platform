package com.sqftware.gamenight.games.aceydeucey

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first two rounds of Acey Deucey, up to a pot won whole, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 104365, still = 7, "Everyone has put a chip in the pot. On Ann's turn, a jack and a 3 are turned up.", listOf(
    moved(0, """{"type":"say","word":"Bet 2","bid":{"count":2}}""", "She bets 2 chips that the next card's rank is between them. It's a 10, so she wins 2."),
    moved(1, """{"type":"say","word":"Bet 1","bid":{"count":1}}""", "Between a 5 and an ace, which is high, Bea bets a chip. A king comes, so she wins 1."),
    moved(2, """{"type":"say","word":"Pass"}""", "Only a jack falls between a 10 and a queen, so Cy passes, which costs nothing."),
    moved(3, """{"type":"say","word":"Lower"}""", "Dee gets a pair of kings, so the bet is on the next card being higher or lower."),
    moved(3, """{"type":"say","word":"Bet the pot"}""", "Dee bets a chip on lower. But an ace comes, so the chip goes into the pot."),
    moved(1, """{"type":"say","word":"Pass"}""", "Bea's 9 and 7 are too close. Then Cy gets a 3 and a 4, with nothing between to bet on."),
    moved(3, """{"type":"say","word":"Bet the pot"}""", "Dee bets 2 on a 2 and an ace. But another 2 comes, and a match like that costs double."),
    moved(0, """{"type":"say","word":"Bet the pot"}""", "With a 2 and a queen, Ann bets the whole pot of 6 chips. A 4 comes, and wins it all!"),
))
