package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first eight tricks of German Whist, some to win the card turned up and one to get out of it, for a newcomer to watch. */
internal val recordedGermanWhist = Recording(seats = 2, seed = 655, still = 5, "Ann and Bea have 13 cards each. The card turned up is a spade, so spades are trump.", listOf(
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"played","seat":1}}""", "A trick wins the card turned up. Bea wants that ace, so she leads the ace of hearts."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"played","seat":0}}""", "Ann has to follow suit. The 10 is her only heart, so Bea wins."),
    moved(1, """{"type":"take","from":{"name":"turnedUp"},"to":{"name":"hand","seat":1},"word":"Take it"}""", "Bea takes the ace of spades. Ann takes the card under it, and the next is turned up."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[4],"to":{"name":"played","seat":1}}""", "It's another ace. Bea leads a high heart, the jack."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"played","seat":0}}""", "Ann has no hearts now, so she can trump. Even a 5 of spades beats any heart."),
    moved(0, """{"type":"take","from":{"name":"turnedUp"},"to":{"name":"hand","seat":0},"word":"Take it"}""", "Ann takes the ace of clubs."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[12],"to":{"name":"played","seat":0}}""", "Next up is the king of spades, a high trump. Ann leads her new ace to win it."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[8],"to":{"name":"played","seat":1}}""", "Bea has to follow with a club, and can't beat the ace."),
    moved(0, """{"type":"take","from":{"name":"turnedUp"},"to":{"name":"hand","seat":0},"word":"Take it"}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[9],"to":{"name":"played","seat":0}}""", "With the ace gone, the king is the highest club. Ann leads it to win the queen."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[12],"to":{"name":"played","seat":1}}""", "Bea follows with a 2."),
    moved(0, """{"type":"take","from":{"name":"turnedUp"},"to":{"name":"hand","seat":0},"word":"Take it"}""", "Ann takes the queen of hearts."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[9],"to":{"name":"played","seat":0}}""", "Any trump is worth having, even a 4. Ann leads the jack of clubs."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[4],"to":{"name":"played","seat":1}}""", "Bea's 9 is too low."),
    moved(0, """{"type":"take","from":{"name":"turnedUp"},"to":{"name":"hand","seat":0},"word":"Take it"}""", "Ann takes the 4 of spades."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[6],"to":{"name":"played","seat":0}}""", "Next up is the lowest trump, the 2. Ann leads an 8 for it."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[7],"to":{"name":"played","seat":1}}""", "Bea has no clubs left. She could trump, but not for a 2, so she throws a low card."),
    moved(0, """{"type":"take","from":{"name":"turnedUp"},"to":{"name":"hand","seat":0},"word":"Take it"}""", "Ann takes the 2 of spades."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"played","seat":0}}""", "A 6 of hearts is not worth much, so Ann leads her lowest card to lose the trick."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[6],"to":{"name":"played","seat":1}}""", "Bea has to follow suit, and can't help winning."),
    moved(1, """{"type":"take","from":{"name":"turnedUp"},"to":{"name":"hand","seat":1},"word":"Take it"}""", "Bea gets the 6, and Ann the card under it: the king of hearts, which only she sees."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[10],"to":{"name":"played","seat":1}}""", "The queen of spades is a good trump, so Bea leads the king of diamonds to win it."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[7],"to":{"name":"played","seat":0}}""", "Ann has to follow with a diamond, and can't beat the king."),
    moved(1, """{"type":"take","from":{"name":"turnedUp"},"to":{"name":"hand","seat":1},"word":"Take it"}""", "Once the deck is gone, the last 13 tricks count. Whoever takes more of them wins."),
))
