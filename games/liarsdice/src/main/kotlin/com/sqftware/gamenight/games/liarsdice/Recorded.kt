package com.sqftware.gamenight.games.liarsdice

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Two rounds of Liar's Dice, with a lie that is caught and a bid that is doubted but true, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 299718, still = 7, "Everyone rolls five dice and sees only their own. 1s are wild: they count as any number.", listOf(
    moved(0, """{"type":"say","word":"Bid three 4s","bid":{"count":3,"face":4}}""", "Ann has three 4s herself, so she bids that there are three 4s among all the dice."),
    moved(1, """{"type":"say","word":"Bid three 6s","bid":{"count":3,"face":6}}""", "Bea has to bid higher or call that a lie. She bids as many dice, of a higher number."),
    moved(2, """{"type":"say","word":"Bid four 5s","bid":{"count":4,"face":5}}""", "Cy bids more dice, which can then be of any number: four 5s."),
    moved(0, """{"type":"say","word":"Bid five 4s","bid":{"count":5,"face":4}}""", "Ann bids five 4s. With her three, the others need only two, and 1s count too."),
    moved(1, """{"type":"say","word":"Bid five 6s","bid":{"count":5,"face":6}}""", "Bea bids five as well, but 6s are higher than 4s."),
    moved(2, """{"type":"say","word":"Bid six 6s","bid":{"count":6,"face":6}}""", "Cy goes one higher: six 6s."),
    moved(0, """{"type":"say","word":"Liar!"}""", "Ann has none, so she calls Cy a liar. There are only four, even with the wild 1s."),
    moved(2, """{"type":"say","word":"Roll the dice"}""", "So Cy has one die fewer, rolls everyone's dice again and bids first."),
    moved(2, """{"type":"say","word":"Bid three 5s","bid":{"count":3,"face":5}}""", "Cy bids three 5s."),
    moved(0, """{"type":"say","word":"Bid five 5s","bid":{"count":5,"face":5}}""", "Ann has three, with her wild 1, and Cy likely has some too. So she jumps to five."),
    moved(1, """{"type":"say","word":"Liar!"}""", "Bea doesn't believe it. But there are exactly five, so she's wrong and loses a die."),
    moved(1, """{"type":"say","word":"Roll the dice"}""", "Whoever loses a die starts the next round. The last player with any dice left wins."),
))
