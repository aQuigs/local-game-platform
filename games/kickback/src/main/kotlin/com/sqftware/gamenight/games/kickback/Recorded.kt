package com.sqftware.gamenight.games.kickback

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Shown once Ann has knocked Cy back. */
internal val recorded = recording(still = 14)

/** Shown as Bea is about to knock Ann back, and then finishes a goal too. */
internal val glimpsed = recording(still = 19)

/** The first turn of each of three players, from a deal where all of them have a set to play and two knock someone back, for a newcomer to watch. */
private fun recording(still: Int) = Recording(seats = 3, seed = 60, still, "Everyone gets 9 cards, then puts the same five goals in an order of their own.", listOf(
    moved(0, """{"type":"swap","from":{"name":"goals","seat":0},"position":2,"with":{"name":"goals","seat":0},"other":4}""", "Ann keeps two pair first, and puts a full house before a straight."),
    moved(0, """{"type":"say","word":"Ready"}""", "Ann is ready, but nobody sees that order yet."),
    moved(1, """{"type":"swap","from":{"name":"goals","seat":1},"position":1,"with":{"name":"goals","seat":1},"other":3}""", "Bea wants two pair first too, and then a flush."),
    moved(1, """{"type":"say","word":"Ready"}""", "Bea is ready."),
    moved(2, """{"type":"swap","from":{"name":"goals","seat":2},"position":0,"with":{"name":"goals","seat":2},"other":1}""", "Cy was dealt three 10s, so three of a kind goes first."),
    moved(2, """{"type":"say","word":"Ready"}""", "Now that everyone is ready, all the orders are shown. Cy starts."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", "Cy draws two cards to start the turn."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[6,7,8],"to":{"name":"discard"},"word":"Play set"}""", "Cy plays three 10s. That's Cy's current goal, so it's finished."),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", "Cy draws back up to 9 cards, and two pair is next."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "In the first round, the second player draws three cards."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", ""),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1,2,3,4],"to":{"name":"discard"},"word":"Play set"}""", "Ann finishes two pair. Cy was on it too, and has to do three of a kind again!"),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws back up to 9 cards, and gets two extra next turn for knocking Cy back."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Everyone after the second player draws four cards in the first round."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[8,9,10],"to":{"name":"discard"},"word":"Play set"}""", "Three queens aren't Bea's goal, but Ann is on three of a kind, and is knocked back."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[4,5,6,7],"to":{"name":"discard"},"word":"Play set"}""", "Bea plays another set, two pair, which finishes Bea's current goal."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea draws back up to 9 cards."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", ""),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", ""),
))
