package com.sqftware.gamenight.games.pinochle

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A hand of Pinochle for three, from the bids and the melds to the third trick, in which Ann reaches her bid, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 688, still = 12, "There are two of every card from the 9 up. Everyone has 15, and three are left over.", listOf(
    moved(1, """{"type":"say","word":"Pass"}""", "First, everyone bids how many points they will score. Bea passes, so she is out."),
    moved(2, """{"type":"say","word":"Bid 250","bid":{"count":250}}""", "Cy bids 250, the lowest bid there is."),
    moved(0, """{"type":"say","word":"Bid 270","bid":{"count":270}}""", "Ann bids 270. She has a run, the top five diamonds from ace to jack, worth 150."),
    moved(2, """{"type":"say","word":"Bid 280","bid":{"count":280}}""", "Cy goes up to 280."),
    moved(0, """{"type":"say","word":"Bid 290","bid":{"count":290}}""", "Ann bids 290, about as much as she can hope to make."),
    moved(2, """{"type":"say","word":"Pass"}""", "Cy passes, so Ann wins the bid. Now she has to score at least 290 points."),
    moved(0, """{"type":"take","from":{"name":"turnedUp"},"to":{"name":"hand","seat":0},"word":"Take the kitty"}""", "She takes the three cards left over. The king of hearts gives her all four kings."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[14,15,16],"to":{"name":"passed","seat":0},"word":"Discard"}""", "She discards three clubs. The 10 among them still counts 10 points for her."),
    moved(0, """{"type":"say","word":"Diamonds"}""", "Ann makes diamonds trump, since a run only counts in the trump suit."),
    moved(0, """{"type":"say","word":"Lay down"}""", "She lays down her melds: the run for 150, four kings for 80, and a marriage for 20."),
    moved(1, """{"type":"say","word":"Lay down"}""", "Bea has a pinochle, the queen of spades with the jack of diamonds. Both 9s count too."),
    moved(2, """{"type":"say","word":"Lay down"}""", "A marriage is a king and queen of one suit. Cy has two, for 20 points each."),
    moved(0, """{"type":"say","word":"Play"}""", "Her melds and the discarded 10 make 260. The other 30 have to come from tricks."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"played","seat":0}}""", "Ann leads an ace of spades. Each ace, 10 and king in a trick is worth 10 points."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[8],"to":{"name":"played","seat":1}}""", "Everyone has to follow suit, and beat the best card if they can. Bea can't beat an ace."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[7],"to":{"name":"played","seat":2}}""", "Cy follows with a 9, which is worth nothing."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", "Ann takes the trick, and 10 points for her ace."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"played","seat":0}}""", "She leads the other ace of spades."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"played","seat":1}}""", "Bea follows with a jack. That's worth nothing either."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"played","seat":2}}""", "Cy plays a queen, so Ann wins another 10 points."),
    moved(0, """{"type":"say","word":"Collect","at":[{"name":"played","seat":0},{"name":"played","seat":1},{"name":"played","seat":2}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"played","seat":0}}""", "Now the ace of diamonds, the highest trump."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[9],"to":{"name":"played","seat":1}}""", "Bea follows with a 9, the lowest trump."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"played","seat":2}}""", "Cy is out of diamonds. Ann has reached 290. Falling short would have cost her 290."),
))
