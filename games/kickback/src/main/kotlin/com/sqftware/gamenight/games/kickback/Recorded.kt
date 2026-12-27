package com.sqftware.gamenight.games.kickback

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Shown once Bea has knocked Ann back. */
internal val recorded = recording(still = 19)

/** Shown as Cy is about to knock Bea back, and then finishes a goal too. */
internal val glimpsed = recording(still = 24)

/** The first turn of each of three players, from a deal where all of them have a set to play and two knock someone back, for a newcomer to watch. */
private fun recording(still: Int) = Recording(seats = 3, seed = 17306, still, "Everyone gets 9 cards. Three goals are for everyone, and each player picks two more.", listOf(
    moved(0, """{"type":"play","from":{"name":"offer","seat":0},"positions":[3],"to":{"name":"goals","seat":0}}""", "Ann picks Jump Ahead. The set for Ann's last goal will finish it."),
    moved(0, """{"type":"play","from":{"name":"offer","seat":0},"positions":[0],"to":{"name":"goals","seat":0}}""", "Ann picks a flush too, which comes last."),
    moved(0, """{"type":"say","word":"Ready"}""", "Ann is ready, but nobody sees those goals yet."),
    moved(1, """{"type":"play","from":{"name":"offer","seat":1},"positions":[2],"to":{"name":"goals","seat":1}}""", "Bea picks Kicker, which a set for another player's current goal will finish."),
    moved(1, """{"type":"play","from":{"name":"offer","seat":1},"positions":[1],"to":{"name":"goals","seat":1}}""", "Bea picks three pair too."),
    moved(1, """{"type":"swap","from":{"name":"goals","seat":1},"position":0,"with":{"name":"goals","seat":1},"other":1}""", "Bea was dealt a jack and three queens, so four face cards go first."),
    moved(1, """{"type":"say","word":"Ready"}""", "Bea is ready."),
    moved(2, """{"type":"play","from":{"name":"offer","seat":2},"positions":[1],"to":{"name":"goals","seat":2}}""", "Cy picks three pair."),
    moved(2, """{"type":"play","from":{"name":"offer","seat":2},"positions":[1],"to":{"name":"goals","seat":2}}""", "Cy picks Kicker too."),
    moved(2, """{"type":"swap","from":{"name":"goals","seat":2},"position":0,"with":{"name":"goals","seat":2},"other":3}""", "Cy puts three pair first, and a suited 21 in its place."),
    moved(2, """{"type":"say","word":"Ready"}""", "Now that everyone is ready, all the goals are shown. Ann starts."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws two cards to start the turn."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2,8,10],"to":{"name":"discard"},"word":"Play set"}""", "Ann plays the 3, 8 and king of spades. A king is 10, so that's a suited 21: finished!"),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws back up to 9 cards, and four face cards are next."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "In the first round, the second player draws three cards."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[7,8,9,10],"to":{"name":"discard"},"word":"Play set"}""", "Bea finishes four face cards. Ann was on them too, and has to do a suited 21 again!"),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea draws back up to 9 cards, and gets two extra next turn for knocking Ann back."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", "Everyone after the second player draws four cards in the first round."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1,8,10],"to":{"name":"discard"},"word":"Play set"}""", "A suited 21 isn't Cy's current goal, but it is Bea's, and Bea is knocked back."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1,2,3,4,5,6],"to":{"name":"discard"},"word":"Play set"}""", "Cy plays another set, three pair, which finishes Cy's current goal."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", "Cy draws back up to 9 cards."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", ""),
))
