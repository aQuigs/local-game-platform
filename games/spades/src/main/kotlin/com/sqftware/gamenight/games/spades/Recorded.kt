package com.sqftware.gamenight.games.spades

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The bids and the first four tricks of a hand of Spades, with a spade that beats three hearts and a nil bid, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 29, still = 13, "Everyone has 13 cards. Ann and Cy are partners, and so are Bea and Dee.", listOf(
    moved(1, """{"type":"say","word":"Bid 3","bid":{"count":3}}""", "First, everyone bids how many tricks they will take. Bea bids 3."),
    moved(2, """{"type":"say","word":"Bid 5","bid":{"count":5}}""", "Cy bids 5."),
    moved(3, """{"type":"say","word":"Bid nil"}""", "Dee bids nil: no tricks at all. That scores 100 points, but one trick costs 100."),
    moved(0, """{"type":"say","word":"Bid 3","bid":{"count":3}}""", "Ann has two kings and a lot of spades, so she bids 3. With Cy's 5, they need 8."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[12],"to":{"name":"played","seat":1}}""", "Bea leads the ace of hearts. Everyone has to play a heart if they have one."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[12],"to":{"name":"played","seat":2}}""", "Cy follows with the 10."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[1],"to":{"name":"played","seat":3}}""", "A king could win a trick, so Dee gets rid of it under Bea's ace."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "Ann's only heart is the queen. The ace is the highest, so Bea wins."),
    moved(1, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "She takes the four cards, which make one trick, and leads the next."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"played","seat":1}}""", "With the ace, king and queen gone, Bea's jack is now the highest heart."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"played","seat":2}}""", "But Cy has no hearts left, so Cy can play a spade. Any spade beats the other suits."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[5],"to":{"name":"played","seat":3}}""", "Dee follows with the 9 of hearts."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[11],"to":{"name":"played","seat":0}}""", "Ann has no hearts either. Her partner is winning, so she saves her spades."),
    moved(2, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "Cy takes the trick. That's one of the 8 that Cy and Ann need."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[10],"to":{"name":"played","seat":2}}""", "Cy leads the ace of clubs, the highest of its suit."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[2],"to":{"name":"played","seat":3}}""", "Dee throws the jack under it, so that it can't win a trick later."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"played","seat":0}}""", "Ann follows with the 6."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[9],"to":{"name":"played","seat":1}}""", "Bea plays the 7, so Cy's ace wins."),
    moved(2, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2},{"name":"played","seat":3}]}""", "That's two. Partners count their tricks together."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[4],"to":{"name":"played","seat":2}}""", "Nobody may lead a spade until one has been played. One has, so Cy leads the queen."),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[8],"to":{"name":"played","seat":3}}""", "Dee follows with the 3."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"played","seat":0}}""", "Ann keeps her king for later, and plays the 4."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"played","seat":1}}""", "Bea's ace wins. If Ann and Cy get their 8 tricks, they score 80. If not, they lose 80."),
))
