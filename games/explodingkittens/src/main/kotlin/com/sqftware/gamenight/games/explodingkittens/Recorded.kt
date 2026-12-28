package com.sqftware.gamenight.games.explodingkittens

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** An Attack that ends in an explosion, for a newcomer to watch: who sees the kittens coming passes them on, and one Defuse is not enough for two. */
internal val recorded = Recording(seats = 3, seed = 1471407, still = 14, "Draw an Exploding Kitten and you're out, unless you have a Defuse. The last one left wins.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"played"}}""", "On a turn, play as many cards as you like, or none. Ann plays See the Future."),
    moved(1, """{"type":"say","word":"OK"}""", ""),
    moved(2, """{"type":"say","word":"OK"}""", "Only Ann sees the next three cards of the deck. Two of them are Exploding Kittens!"),
    moved(0, """{"type":"say","word":"Done"}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played"}}""", "Drawing ends a turn. An Attack ends it without drawing, and Bea has to take two turns."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played"}}""", "Anyone may play a Nope at any time, to stop what was played. Bea does."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played"}}""", "A Nope can be Noped too, so Ann's Attack goes on."),
    moved(1, """{"type":"say","word":"OK"}""", ""),
    moved(2, """{"type":"say","word":"OK"}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0,1],"to":{"name":"hand","seat":0}}""", "Two cats alike take a card from someone. Bea plays two Tacocats on Ann."),
    moved(0, """{"type":"say","word":"OK"}""", ""),
    moved(2, """{"type":"say","word":"OK"}""", ""),
    moved(1, """{"type":"flip","from":{"name":"hand","seat":0},"to":{"name":"hand","seat":1},"word":"Take one"}""", "She takes one without seeing which."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea draws, and it's an Exploding Kitten!"),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[4],"to":{"name":"played"},"word":"Defuse it"}""", "Her Defuse saves her."),
    moved(1, """{"type":"say","word":"Under 4 cards","bid":{"count":4}}""", "She hides the kitten back in the deck, wherever she likes. Nobody else sees where."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "That was one turn. For her second, she draws the other kitten, with no Defuse left."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", "Bea is out. Ann and Cy play on, with one kitten in the deck, until one of them explodes."),
))
