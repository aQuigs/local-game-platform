package com.sqftware.gamenight.games.priceisright

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first round of The Price Is Right, with its bids and a game of Plinko, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 2307, still = 9, "Everyone guesses what a prize costs. The closest who isn't over the price wins it.", listOf(
    moved(1, """{"type":"write","word":"Bid","least":1,"most":5,"signs":"0123456789","letters":false,"text":"500"}""", "Bea bids first, and guesses \$500."),
    moved(2, """{"type":"write","word":"Bid","least":1,"most":5,"signs":"0123456789","letters":false,"text":"850"}""", "Cy thinks it's worth a lot more."),
    moved(3, """{"type":"write","word":"Bid","least":1,"most":5,"signs":"0123456789","letters":false,"text":"650"}""", "Dee goes in between, with \$650."),
    moved(0, """{"type":"write","word":"Bid","least":1,"most":5,"signs":"0123456789","letters":false,"text":"651"}""", "Ann is last, and bids just a dollar more than Dee. That leaves Dee almost no chance."),
    moved(0, """{"type":"flip","from":{"name":"digit0"},"to":{"name":"digit0"}}""", "The winner plays a game. One digit of each price is right, and picking it wins a chip."),
    moved(0, """{"type":"flip","from":{"name":"digit1"},"to":{"name":"digit1"}}""", "\$90 seems a lot to Ann for a cornhole set, so she picks the 5. But the 9 is right."),
    moved(0, """{"type":"flip","from":{"name":"digit1"},"to":{"name":"digit1"}}""", "She doubts that an iron costs more than \$50. The 8 is right, for another chip."),
    moved(0, """{"type":"flip","from":{"name":"digit1"},"to":{"name":"digit1"}}""", "The 2 is wrong. Ann has three chips, the one that everyone gets and two that she won."),
    moved(0, """{"type":"flip","from":{"name":"chip4"},"to":{"name":"chip4"}}""", "She drops one in the middle. It bounces off the pegs, down to a sum of money."),
    moved(0, """{"type":"flip","from":{"name":"chip4"},"to":{"name":"chip4"}}""", "That won \$1,000. Ann aims for the middle again, where the \$10,000 is."),
    moved(0, """{"type":"flip","from":{"name":"chip4"},"to":{"name":"chip4"}}""", "That one got nothing. Her last chip could still win her as much as \$10,000."),
    moved(0, """{"type":"write","word":"Bid","least":1,"most":5,"signs":"0123456789","letters":false,"text":"700"}""", "Ann has \$11,820! After eight rounds, a Big Wheel and a Showcase, the most money wins."),
))
