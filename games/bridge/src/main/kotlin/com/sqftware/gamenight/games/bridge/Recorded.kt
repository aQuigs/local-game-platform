package com.sqftware.gamenight.games.bridge

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The auction of a hand of Bridge and its first four tricks, played with the dummy face up and Ann trumping a heart, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 34, still = 17, "Ann and Cy are partners, against Bea and Dee. Ann is the first to deal.", listOf(
    moved(0, """{"type":"say","word":"Deal"}""", "Everyone gets 13 cards. The auction is next: how many tricks will each side take?"),
    moved(0, """{"type":"say","word":"Bid 1 spade","bid":{"count":1,"suit":"SPADES"}}""", "Ann bids 1 spade. That's one trick more than six, with her longest suit as trump."),
    moved(1, """{"type":"say","word":"Pass"}""", "Bea passes."),
    moved(2, """{"type":"say","word":"Bid 4 spades","bid":{"count":4,"suit":"SPADES"}}""", "Cy likes Ann's spades, and raises the bid to 4. Now they would have to take ten tricks."),
    moved(3, """{"type":"say","word":"Pass"}""", "Dee passes."),
    moved(0, """{"type":"say","word":"Pass"}""", "Ann is happy with that, and passes too."),
    moved(1, """{"type":"say","word":"Pass"}""", "Three passes in a row end the auction. The contract is 4 spades."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[8],"to":{"name":"played","seat":1}}""", "Ann bid spades first, so she is the declarer. Bea, to her left, leads the first card."),
    moved(2, """{"type":"say","word":"Lay down"}""", "Cy is the dummy. The whole hand goes face up, and Ann plays it as well as her own."),
    moved(0, """{"type":"play","from":{"name":"laid"},"positions":[6],"to":{"name":"played","seat":2}}""", "Hearts were led, so Ann follows with the lowest heart from the dummy."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[12],"to":{"name":"played","seat":3}}""", "Dee has to follow suit too, and plays the queen."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[7],"to":{"name":"played","seat":0}}""", "Ann's only heart is the 7. Bea's ace is the highest, so it wins."),
    moved(1, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "Bea takes the trick. Ann can afford to lose only two more."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[9],"to":{"name":"played","seat":1}}""", "Bea leads hearts again."),
    moved(0, """{"type":"play","from":{"name":"laid"},"positions":[5],"to":{"name":"played","seat":2}}""", "The dummy has to follow. Ann picks its 6."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[10],"to":{"name":"played","seat":3}}""", "Dee's jack is winning so far."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[11],"to":{"name":"played","seat":0}}""", "But Ann has no hearts left, so she can trump. Even the 2 of spades beats any heart."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "That's one of the ten tricks. Ann leads the next."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[7],"to":{"name":"played","seat":0}}""", "She leads trumps, so that Bea and Dee run out of them and can't trump her tricks."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played","seat":1}}""", "Bea follows with the 3."),
    moved(0, """{"type":"play","from":{"name":"laid"},"positions":[3],"to":{"name":"played","seat":2}}""", "The dummy plays its lowest spade."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[1],"to":{"name":"played","seat":3}}""", "Dee follows with the 5, and Ann's ace wins."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[7],"to":{"name":"played","seat":0}}""", "Bea and Dee have two spades left between them, so Ann leads another."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"played","seat":1}}""", "There's the first, the 8."),
    moved(0, """{"type":"play","from":{"name":"laid"},"positions":[0],"to":{"name":"played","seat":2}}""", "The dummy's king beats it."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[3],"to":{"name":"played","seat":3}}""", "And that's the last. If Ann and Cy get their ten tricks, they score 120 points."),
))
