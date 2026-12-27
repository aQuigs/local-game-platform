package com.sqftware.gamenight.games.pickup

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The throw and the first grabs of 52 Card Pickup, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 5, still = 1, "Ann holds the whole pack. Everyone else gets ready.", listOf(
    moved(0, """{"type":"say","word":"Throw the cards","at":[{"name":"pack"}]}""", "She throws it, and the cards land all over the table."),
    moved(0, """{"type":"take","from":{"name":"card17"},"to":{"name":"grabbed","seat":0}}""", "There are no turns. Everyone grabs cards at once, and Ann starts with a queen."),
    moved(1, """{"type":"take","from":{"name":"card41"},"to":{"name":"grabbed","seat":1}}""", "Bea takes the 8 of clubs."),
    moved(2, """{"type":"take","from":{"name":"card45"},"to":{"name":"grabbed","seat":2}}""", "Cy takes the 2 of spades."),
    moved(0, """{"type":"take","from":{"name":"card4"},"to":{"name":"grabbed","seat":0}}""", "A card with another on it can't be taken. This king lay under Ann's queen."),
    moved(1, """{"type":"take","from":{"name":"card19"},"to":{"name":"grabbed","seat":1}}""", "Bea takes a 3 that lay under her 8."),
    moved(2, """{"type":"take","from":{"name":"card28"},"to":{"name":"grabbed","seat":2}}""", "And Cy a king from under the 2."),
    moved(0, """{"type":"take","from":{"name":"card49"},"to":{"name":"grabbed","seat":0}}""", "Ann takes the 10 of spades. There's a card under it, face down."),
    moved(2, """{"type":"take","from":{"name":"card40"},"to":{"name":"grabbed","seat":2}}""", "But Cy is quicker, and takes that one. Whatever is free is anyone's."),
    moved(1, """{"type":"take","from":{"name":"card48"},"to":{"name":"grabbed","seat":1}}""", "Bea takes an ace. It counts no more than any other card."),
    moved(0, """{"type":"take","from":{"name":"card47"},"to":{"name":"grabbed","seat":0}}""", "Ann takes the card that lay under it."),
    moved(2, """{"type":"take","from":{"name":"card38"},"to":{"name":"grabbed","seat":2}}""", "It goes on like this until the table is clear."),
    moved(1, """{"type":"take","from":{"name":"card43"},"to":{"name":"grabbed","seat":1}}""", ""),
    moved(0, """{"type":"take","from":{"name":"card44"},"to":{"name":"grabbed","seat":0}}""", ""),
    moved(1, """{"type":"take","from":{"name":"card42"},"to":{"name":"grabbed","seat":1}}""", ""),
    moved(2, """{"type":"take","from":{"name":"card33"},"to":{"name":"grabbed","seat":2}}""", ""),
    moved(0, """{"type":"take","from":{"name":"card51"},"to":{"name":"grabbed","seat":0}}""", "Then whoever has picked up the most cards wins."),
))
