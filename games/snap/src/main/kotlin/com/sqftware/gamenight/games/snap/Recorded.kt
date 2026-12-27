package com.sqftware.gamenight.games.snap

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first two snaps of a game, and a wrong one between them, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 3937, still = 6, "The whole deck is dealt out face down. Whoever wins all the cards wins the game.", listOf(
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"faceUp","seat":0}}""", "Everyone turns over their top card in turn, onto a pile of their own."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"faceUp","seat":1}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"faceUp","seat":2}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"faceUp","seat":0}}""", "On Ann's next turn, a 3 covers her king. Only the top cards count."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"faceUp","seat":1}}""", "Bea turns over a 4."),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"faceUp","seat":2}}""", "Cy does too. Two top cards of the same rank!"),
    moved(0, """{"type":"say","word":"Snap!"}""", "Ann shouts “Snap!” first, and wins both piles."),
    moved(1, """{"type":"say","word":"Snap!"}""", "Bea was a moment too late, which costs her nothing."),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"faceUp","seat":0}}""", "The four cards went under Ann's deck, and it goes on."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"faceUp","seat":1}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"faceUp","seat":2}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"faceUp","seat":0}}""", "Ann turns over a 9."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"faceUp","seat":1}}""", "Bea turns over a 6."),
    moved(2, """{"type":"say","word":"Snap!"}""", "Cy shouts “Snap!” too soon, since a 6 isn't a 9. So Cy pays each of the others a card."),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"faceUp","seat":2}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"faceUp","seat":0}}""", "Ann turns over a 7."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"faceUp","seat":1}}""", "And so does Bea!"),
    moved(1, """{"type":"say","word":"Snap!"}""", "This time Bea is first. She wins both piles, eight cards in all."),
))
