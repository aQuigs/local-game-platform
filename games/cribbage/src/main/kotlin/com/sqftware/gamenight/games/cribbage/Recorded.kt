package com.sqftware.gamenight.games.cribbage

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first hand of Cribbage, from the cut to the count of the crib, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1461, still = 12, "Points move the pegs around the board, a hole for each. The first to 121 wins.", listOf(
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"drawn","seat":0},"word":"Cut"}""", "Both cut a card from the deck, and the lower one deals first. Ann's is a 9."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"drawn","seat":1},"word":"Cut"}""", "Bea's is a jack, so Ann deals."),
    moved(0, """{"type":"say","word":"Deal"}""", "Both get six cards, and lay two away face down. Those four are the crib."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0,4],"to":{"name":"crib"},"word":"Lay away"}""", "Ann keeps a 3, a 5 and two 7s, since 3, 5 and 7 add up to 15. A 15 scores points."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0,2],"to":{"name":"crib"},"word":"Lay away"}""", "Bea lays two away too. The crib is an extra hand for the dealer, to count at the end."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"turnedUp"},"word":"Cut"}""", "Bea cuts the starter. It's a queen, worth 10, and will be a fifth card in both hands."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"played"}}""", "Now they take turns playing cards, adding them up. Bea starts with an 8."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"played"}}""", "Ann's 7 makes the count exactly 15, for 2 points."),
    moved(0, """{"type":"say","word":"Peg 2","at":[{"name":"board"}]}""", "Her back peg jumps ahead of the front one, to show the 2 points."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played"}}""", "Bea plays a 9. In any order, 7, 8 and 9 make a run, for 3 points."),
    moved(1, """{"type":"say","word":"Peg 3","at":[{"name":"board"}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played"}}""", "Ann's other 7 makes 31, the highest the count can go. Hitting it scores 2."),
    moved(0, """{"type":"say","word":"Peg 2","at":[{"name":"board"}]}""", "The count starts over from 0."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played"}}""", "Bea plays a 10."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played"}}""", "Ann's 5 makes 15 again, for 2 more points."),
    moved(0, """{"type":"say","word":"Peg 2","at":[{"name":"board"}]}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played"}}""", "Bea matches it with a 5 of her own. A pair scores 2."),
    moved(1, """{"type":"say","word":"Peg 2","at":[{"name":"board"}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played"}}""", "Ann plays the last card of all, for 1 point."),
    moved(0, """{"type":"say","word":"Peg 1","at":[{"name":"board"}]}""", "Now both hands count, with the queen. Bea has two 15s for 4, and a run of three: 7 in all."),
    moved(1, """{"type":"say","word":"Peg 7","at":[{"name":"board"}]}""", "Ann's 3 and 5 make 15 with either 7, and the 5 does with the queen. Her pair makes it 8."),
    moved(0, """{"type":"say","word":"Peg 8","at":[{"name":"board"}]}""", "Then the dealer counts the crib. It has a pair of kings, so Ann gets 2 more."),
    moved(0, """{"type":"say","word":"Peg 2","at":[{"name":"board"}]}""", "Ann has 17 points and Bea 12. Now Bea deals the next hand."),
))
