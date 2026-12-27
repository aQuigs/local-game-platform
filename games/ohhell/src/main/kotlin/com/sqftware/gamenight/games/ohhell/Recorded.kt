package com.sqftware.gamenight.games.ohhell

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The whole first hand of Oh Hell, from the bids to the scores, in which Bea is made to win a trick too many, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 1, still = 18, "Everyone has 7 cards. The king turned up in the middle makes diamonds trump.", listOf(
    moved(1, """{"type":"say","word":"Bid 2","bid":{"count":2}}""", "First, everyone says how many tricks they will take. Bea bids 2."),
    moved(2, """{"type":"say","word":"Bid 2","bid":{"count":2}}""", "Cy bids 2 as well. What counts is to take exactly as many: no more and no fewer."),
    moved(0, """{"type":"say","word":"Bid 2","bid":{"count":2}}""", "Ann has two aces, and bids 2. The last to bid may not make the bids add up to 7."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played","seat":1}}""", "Bea leads the 8 of clubs. Everyone has to play a club if they have one."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"played","seat":2}}""", "Cy plays the ace, the highest club."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played","seat":0}}""", "Ann follows with the 7. Cy's ace wins the trick."),
    moved(2, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "Cy takes the trick, and leads the next."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"played","seat":2}}""", "It's another club, the 10."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played","seat":0}}""", "Ann follows with the 3."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"played","seat":1}}""", "Bea has no clubs left, so she can trump. Any diamond beats every other suit."),
    moved(1, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "That's 1 of the 2 tricks that Bea wants."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"played","seat":1}}""", "She leads the ace of diamonds, the highest trump. Nothing can beat it."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"played","seat":2}}""", "Cy follows with the 7."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "Ann's only diamond is the 10, so she has to play it."),
    moved(1, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "Bea has her 2 tricks now, so she wants to lose all the rest."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"played","seat":1}}""", "She gets rid of a high card, the king of hearts. She hopes that someone has the ace."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"played","seat":2}}""", "Cy plays the 3."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played","seat":0}}""", "Ann has the ace, but plays her 10. Now Bea wins a trick that she doesn't want."),
    moved(1, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "Bea has 3 tricks, and has missed her bid."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played","seat":1}}""", "Bea leads the 9 of spades."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"played","seat":2}}""", "Cy still needs a trick, and plays the jack."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"played","seat":0}}""", "Ann beats them both with her ace. That's the first of her 2 tricks."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "Now the ace of hearts that she saved. There's no higher heart, so only a trump beats it."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"played","seat":1}}""", "Bea has no hearts left, and throws a spade."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"played","seat":2}}""", "Neither does Cy, so nobody beats Ann's ace. She has her 2 tricks."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "Now she has to lose the last trick."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "She leads the 5 of spades, her lowest card."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"played","seat":1}}""", "Bea has to follow suit, and her 8 is higher. She wins one more."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"played","seat":2}}""", "Only Ann made her bid: 10 points and 1 for each trick. The others just get 1 a trick."),
))
