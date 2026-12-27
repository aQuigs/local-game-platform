package com.sqftware.gamenight.games.skipbo

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first four turns of Skip-Bo, up to a pile that is cleared away, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 87, still = 11, "Everyone has a stock of 30 cards, with the top one showing. The first to play it all wins.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"build0"}}""", "Every pile in the middle starts with a 1. Ann has three, so she plays one."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"build1"}}""", "She plays the second as well, for a pile of its own."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"build2"}}""", "And the third. Next turn, she fills her hand up to five cards again."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"discard0","seat":0}}""", "She ends her turn with a discard. Her 4 goes in front of her, to be played later."),
    moved(1, """{"type":"play","from":{"name":"stockpile","seat":1},"positions":[29],"to":{"name":"build0"}}""", "Bea's stock shows a Skip-Bo card, which stands for any number. She plays it as the 2."),
    moved(1, """{"type":"play","from":{"name":"stockpile","seat":1},"positions":[28],"to":{"name":"build0"}}""", "The next card on her stock is a 3, and it fits right away."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"build1"}}""", "Now her stock shows a 12, which fits nowhere yet. She plays a 2 from her hand."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"build1"}}""", "Her 3 goes on it."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"discard0","seat":1}}""", "She ends her turn by discarding a 10."),
    moved(0, """{"type":"play","from":{"name":"discard0","seat":0},"positions":[0],"to":{"name":"build0"}}""", "Everyone builds the same piles, so Ann's 4 from last turn can go on Bea's 3."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"build0"}}""", "She plays a 5 from her hand."),
    moved(0, """{"type":"play","from":{"name":"stockpile","seat":0},"positions":[29],"to":{"name":"build0"}}""", "That's what it was for: the 6 on her stock fits now."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"build2"}}""", "Next is a 3. Ann plays a 2 to make a place for it."),
    moved(0, """{"type":"play","from":{"name":"stockpile","seat":0},"positions":[28],"to":{"name":"build2"}}""", "The 3 comes off her stock."),
    moved(0, """{"type":"play","from":{"name":"stockpile","seat":0},"positions":[27],"to":{"name":"build1"}}""", "And a 4, which fits as well."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"build1"}}""", "A 6 is next. Ann has no 5 left, so she plays a Skip-Bo card as the 5."),
    moved(0, """{"type":"play","from":{"name":"stockpile","seat":0},"positions":[26],"to":{"name":"build1"}}""", "The 6 comes off."),
    moved(0, """{"type":"play","from":{"name":"stockpile","seat":0},"positions":[25],"to":{"name":"build0"}}""", "And a 7. That's five cards off her stock in one turn."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"discard0","seat":0}}""", "Now it shows a 10, which fits nowhere. She discards a 9, and her turn is over."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"build0"}}""", "Bea wants to play the 12 on her stock. The first pile is at 7, so she plays an 8."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"build0"}}""", "A Skip-Bo card is the 9."),
    moved(1, """{"type":"play","from":{"name":"discard0","seat":1},"positions":[0],"to":{"name":"build0"}}""", "Her 10 has been waiting on her discards."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"build0"}}""", "Another Skip-Bo card is the 11."),
    moved(1, """{"type":"play","from":{"name":"stockpile","seat":1},"positions":[27],"to":{"name":"build0"}}""", "Her 12 completes the pile, which is cleared away. Bea has 27 to go, and Ann has 25."),
))
