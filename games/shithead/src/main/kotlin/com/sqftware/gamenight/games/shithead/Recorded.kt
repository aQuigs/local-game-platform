package com.sqftware.gamenight.games.shithead

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The swaps and first turns of a game of Shithead, up to the first burn, for a newcomer to watch. Made by `./gradlew -q :tools:recorder:run --args='shithead 3 26 6..100000 burns "takes the pile"'`, with each line written from what it printed. */
internal val recorded = Recording(seats = 3, seed = 6, still = 18, "Everyone gets 3 cards face down, 3 face up on them and 3 in hand, and may swap first.", listOf(
    moved(0, """{"type":"swap","from":{"name":"hand","seat":0},"position":0,"with":{"name":"faceUp","seat":0},"other":2}""", "Ann puts a strong card, the 10 of hearts, face up for later, and takes the queen of clubs."),
    moved(2, """{"type":"swap","from":{"name":"hand","seat":2},"position":0,"with":{"name":"faceUp","seat":2},"other":2}""", "Cy swaps the ace of diamonds into the face-up cards."),
    moved(2, """{"type":"swap","from":{"name":"hand","seat":2},"position":1,"with":{"name":"faceUp","seat":2},"other":1}""", "Cy swaps again, and puts up the ace of clubs."),
    moved(1, """{"type":"swap","from":{"name":"hand","seat":1},"position":0,"with":{"name":"faceUp","seat":1},"other":2}""", "Bea swaps the 9 of clubs into her face-up cards."),
    moved(1, """{"type":"say","word":"Ready"}""", "Bea is ready."),
    moved(0, """{"type":"say","word":"Ready"}""", "Ann is ready too."),
    moved(2, """{"type":"say","word":"Ready"}""", "Cy is ready, and play begins: whoever plays a 3 first starts."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"pile"},"most":1}""", "Cy plays the 3 of diamonds, and so starts."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"pile"},"most":1}""", "Ann plays the 7 of spades: each card must be equal to or higher than the one below."),
    moved(1, """{"type":"take","from":{"name":"pile"},"to":{"name":"hand","seat":1}}""", "Bea picks up the pile rather than play on it."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"pile"},"most":1}""", "The pile is empty, so Cy may play anything: the 3 of clubs."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"pile"},"most":1}""", "Ann plays the 4 of spades, then draws to keep three cards in her hand."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"pile"},"most":1}""", "Bea plays a 2, which goes on anything, and anything may go on it."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"pile"},"most":2}""", "Cy plays the 5 of spades."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"pile"},"most":1}""", "Ann plays the queen of clubs."),
    moved(1, """{"type":"take","from":{"name":"pile"},"to":{"name":"hand","seat":1}}""", "Bea has nothing that can go on a queen, so she has to pick up the pile."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"pile"},"most":1}""", "The pile is empty again, so Cy plays the 5 of hearts."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0,2],"to":{"name":"pile"},"most":2}""", "Ann plays both her kings at once: cards of one rank may go down together."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[6],"to":{"name":"pile"},"most":1}""", "Bea plays a 2 on the kings."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"pile"},"most":1}""", "Cy plays another 2."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"pile"},"most":1}""", "After a 2 anything goes, so Ann plays the 6 of clubs."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[7],"to":{"name":"pile"},"most":1}""", "Bea plays the queen of clubs."),
    moved(2, """{"type":"take","from":{"name":"pile"},"to":{"name":"hand","seat":2}}""", "Cy picks up the pile rather than play on the queen."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"pile"},"most":1}""", "The pile is empty, so Ann plays her lowest card, the 3 of hearts."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"pile"},"most":1}""", "Bea plays the jack of hearts."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"pile"},"most":1}""", "Cy plays a 10, which burns the pile: it's out of the game, and Cy plays again."),
))
