package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The whole first hand of Knockout Whist, which knocks Bea out, and the start of the next, for a newcomer to watch. */
internal val recordedKnockoutWhist = Recording(seats = 3, seed = 344, still = 15, "Everyone has 7 cards. The 6 turned up in the middle makes diamonds trump.", listOf(
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played","seat":1}}""", "Whoever takes no tricks is out, so Bea starts with a high card: the king of hearts."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[5],"to":{"name":"played","seat":2}}""", "Everyone has to play a heart if they have one. Cy's ace beats the king."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played","seat":0}}""", "Ann's only heart is the jack, so Cy wins the trick."),
    moved(2, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "One trick is enough to stay in the game, so Cy is safe. Cy leads the next."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"played","seat":2}}""", "Cy leads the ace of spades."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "Ann has no spades, so she can trump. Even the 2 of diamonds beats an ace."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played","seat":1}}""", "Bea follows with the 5 of spades, and Ann wins."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "Now Ann is safe too."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played","seat":0}}""", "Ann leads the ace of clubs."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played","seat":1}}""", "Bea's only club is the king, so she has to give it up."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"played","seat":2}}""", "Cy follows with the 10, and Ann wins again."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "Bea still needs a trick."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played","seat":0}}""", "Ann leads another club, the jack."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played","seat":1}}""", "Bea has no clubs left, so she trumps with the 5 of diamonds."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"played","seat":2}}""", "Cy has no clubs either, and plays a higher trump. Bea loses again."),
    moved(2, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"played","seat":2}}""", "Cy leads the 5 of hearts."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played","seat":0}}""", "Ann has no hearts left, and trumps with the 3."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"played","seat":1}}""", "Bea has to follow with a heart, and can't trump."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "Two tricks are left for Bea to save herself."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "Ann leads her last club, the 6."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played","seat":1}}""", "Bea plays a heart. She has no clubs, and must be out of trumps."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"played","seat":2}}""", "Cy trumps with the king."),
    moved(2, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"played","seat":2}}""", "Cy leads the last trick with the 4 of spades."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "Ann has one trump left, and takes her fourth trick."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played","seat":1}}""", "Bea's jack would have beaten the 4, but not a trump. She has no tricks, so she is out."),
    moved(0, """{"type":"say","word":"Next hand"}""", "Every hand is one card shorter than the last."),
    moved(1, """{"type":"say","word":"Next hand"}""", "Bea can only watch from now on. Ann and Cy play until one of them is out."),
    moved(2, """{"type":"say","word":"Next hand"}""", "They have 6 cards each this time."),
    moved(0, """{"type":"say","word":"Hearts"}""", "Ann took the most tricks, so she names trump. Hearts are her best, a jack and a 6."),
))
