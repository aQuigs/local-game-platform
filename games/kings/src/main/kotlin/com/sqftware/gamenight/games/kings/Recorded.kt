package com.sqftware.gamenight.games.kings

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of Kings in the Corner, won in two turns, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 208, still = 13, "Both are dealt seven cards to get rid of. The four around the deck each start a pile.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"corner1"}}""", "Ann has drawn a card to start her turn. Her king goes in a corner. Only kings go there."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"side3"}}""", "On a pile goes the next lower card, in the other color: a black 10 on a red jack."),
    moved(0, """{"type":"take","from":{"name":"side2"},"to":{"name":"side1"}}""", "She can move a whole pile the same way. The red 7 goes on the black 8."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"side2"}}""", "That leaves a gap beside the deck, which takes any card. She plays her red 6 there."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"side2"}}""", "She picked it since four more of her cards can follow. First, the black 5."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"side2"}}""", "Then the red 4."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"side2"}}""", "The black 3."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"side2"}}""", "And the red 2."),
    moved(0, """{"type":"say","word":"Done"}""", "Her last card, the 9 of spades, fits nowhere. So she's done."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"side2"}}""", "Bea draws a card too. Her black ace goes on the red 2. Nothing can go on an ace."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"corner2"}}""", "She has a king as well, for another corner."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"side1"}}""", "Her black 6 goes on the red 7."),
    moved(1, """{"type":"say","word":"Done"}""", "She's done, with five cards left."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"corner1"}}""", "Ann draws a black queen, just right for a red king."),
    moved(0, """{"type":"take","from":{"name":"side3"},"to":{"name":"corner1"}}""", "Now the pile that starts with the red jack can go on the queen."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"side3"}}""", "That leaves a gap for her last card. She has none left, so she wins."),
))
