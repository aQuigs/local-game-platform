package com.sqftware.gamenight.games.indianpoker

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Two hands of Indian Poker, one won by the highest card and one by a bluff, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 8413, still = 5, "Everyone can see the others' cards, but not their own. The highest card wins.", listOf(
    moved(0, """{"type":"say","word":"Ante 1","at":[{"name":"deck"}]}""", "For each hand, everyone puts a chip in the pot and gets a card, without looking at it."),
    moved(1, """{"type":"say","word":"Ante 1","at":[{"name":"deck"}]}""", ""),
    moved(2, """{"type":"say","word":"Ante 1","at":[{"name":"deck"}]}""", ""),
    moved(3, """{"type":"say","word":"Ante 1","at":[{"name":"deck"}]}""", "Ann sees a 6, a 5 and a 7. Those are low, so her own card is likely to be higher."),
    moved(0, """{"type":"say","word":"Bet 3","bid":{"count":3}}""", "So she bets 3 chips. The others can pay the same to stay in, or fold."),
    moved(1, """{"type":"say","word":"Call 3"}""", "Bea can see Ann's card, and still pays 3. So it's probably not an ace."),
    moved(2, """{"type":"say","word":"Fold"}""", "Cy folds, and is out of this hand."),
    moved(3, """{"type":"say","word":"Fold"}""", "So does Dee. Ann and Bea are left, so they turn up their cards. Ann's 10 beats Bea's 6."),
    moved(0, """{"type":"say","word":"Take 10","at":[{"name":"pot"}]}""", "Ann takes the pot of 10 chips."),
    moved(0, """{"type":"say","word":"Shuffle","at":[{"name":"deck"}]}""", "She shuffles for the next hand."),
    moved(0, """{"type":"say","word":"Ante 1","at":[{"name":"deck"}]}""", "Everyone puts in a chip and gets another card."),
    moved(1, """{"type":"say","word":"Ante 1","at":[{"name":"deck"}]}""", ""),
    moved(2, """{"type":"say","word":"Ante 1","at":[{"name":"deck"}]}""", ""),
    moved(3, """{"type":"say","word":"Ante 1","at":[{"name":"deck"}]}""", "This time, Cy has a king. Ann could only beat it with an ace."),
    moved(1, """{"type":"say","word":"Check"}""", "Bea checks, which means that she stays in without a bet."),
    moved(2, """{"type":"say","word":"Bet 5","bid":{"count":5}}""", "Cy bets 5 chips, the most allowed. Cy can see Ann's card, and she can't."),
    moved(3, """{"type":"say","word":"Fold"}""", "Dee folds."),
    moved(0, """{"type":"say","word":"Fold"}""", "Ann doesn't think she can beat a king, and folds. Then she looks: she had an ace!"),
    moved(1, """{"type":"say","word":"Fold"}""", "Bea folds too, so Cy wins without the highest card."),
    moved(2, """{"type":"say","word":"Take 4","at":[{"name":"pot"}]}""", "Cy saw that ace all along, and bet so much to scare Ann out of the hand."),
))
