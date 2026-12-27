package com.sqftware.gamenight.games.ratscrew

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first three piles of a game, one won by a challenge and two by a slap, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 2655, still = 12, "The whole deck is dealt out face down. Whoever wins all the cards wins the game.", listOf(
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", "Everyone turns over their top card in turn, onto one pile."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"pile"}}""", "Cy turns over an ace. That's a challenge, and Ann has four cards to answer it."),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", "She needs a face card or another ace. A 7 is neither."),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", "A jack! Now Bea is challenged, and a jack gives her only one card."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", "It's a 10, so she fails. The pile is Ann's, since she turned over the jack."),
    moved(0, """{"type":"take","from":{"name":"pile"},"to":{"name":"deck","seat":0},"word":"Slap"}""", "Ann takes all six cards."),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", "She starts the next pile."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck","seat":2},"to":{"name":"pile"}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", "Now Ann turns over an ace, so Bea has four cards to answer it."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", "An ace right away! But two of the same rank in a row can be slapped, by anyone."),
    moved(0, """{"type":"take","from":{"name":"pile"},"to":{"name":"deck","seat":0},"word":"Slap"}""", "Ann slaps first, and wins the pile."),
    moved(0, """{"type":"flip","from":{"name":"deck","seat":0},"to":{"name":"pile"}}""", "She starts the next with yet another ace. Bea has four cards again."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", "An 8 is no answer."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", "Nor is a 5."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", "That's three cards, and still no face card or ace."),
    moved(1, """{"type":"flip","from":{"name":"deck","seat":1},"to":{"name":"pile"}}""", "The last is a 5, so Bea fails. But 5, 4, 5 is a sandwich, which can be slapped too."),
    moved(1, """{"type":"take","from":{"name":"pile"},"to":{"name":"deck","seat":1},"word":"Slap"}""", "Bea is the first to slap it, so she wins the pile and not Ann."),
))
