package com.sqftware.gamenight.games.handsandfeet

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank

internal const val CLEAN = 500
internal const val DIRTY = 300
private const val CLOSED = 7
private const val MOST_WILDS = 3

internal val Card.isWild get() = isJoker || rank == Rank.TWO

internal val Card.isThree get() = rank == Rank.THREE

internal val Card.points get() = when (rank) {
    Rank.JOKER -> 50
    Rank.ACE, Rank.TWO -> 20
    Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING -> 10
    Rank.THREE -> if (suit.isRed) 300 else 5
    else -> 5
}

/** The cards of a book's place, bottom first, read as a book. */
internal class Book(private val cards: List<Card>) {
    private val naturals = cards.filterNot { it.isWild }
    private val wilds = cards.size - naturals.size

    val rank: Rank? = naturals.firstOrNull()?.rank

    val isClean = wilds == 0

    /** At 7 cards, where they make a book at all. */
    val isClosed = cards.size >= CLOSED && fault(cards) == null

    /** What it scores at the end of a round. */
    val points = if (!isClosed) cards.sumOf { it.points } else if (isClean) CLEAN else DIRTY

    /** Where the card lies that goes on top once it is closed, red if it is clean and black if dirty, unless one is there or it has none. */
    val toTop: Int? = cards.indexOfLast { it.suit.isRed == isClean }.takeIf { isClosed && it in 0 until cards.lastIndex }

    /** A closed book tells clean from dirty by the color of its top card, as at a real table, and in words only where it has no card of that color. */
    val mark get() = when {
        cards.last().suit.isRed == isClean -> ""
        isClean -> "Clean"
        else -> "Dirty"
    }

    /** Whether [card] may go in, for it to be right in the end. */
    fun takes(card: Card) = !card.isThree && if (card.isWild) cards.size < CLOSED else naturals.all { it.rank == card.rank }

    /** What is wrong with it, if anything, where it lay as [atTurnStart] when the turn began: a wild only goes in while the book had room for it. */
    fun fault(atTurnStart: List<Card>): String? {
        val ranks = naturals.map { it.rank }.distinct()
        val room = (CLOSED - atTurnStart.size).coerceAtLeast(0)

        return when {
            cards.isEmpty() -> null
            ranks.size > 1 -> "A book can't mix ${ranks[0].plural} and ${ranks[1].plural}"
            naturals.size < 2 || cards.size < 3 -> "A book needs 3 cards, 2 of them natural"
            wilds > naturals.size -> "Wild cards can't outnumber the naturals in your ${ranks[0].plural}"
            wilds > MOST_WILDS || wilds - atTurnStart.count { it.isWild } > room -> "Your ${ranks[0].plural} close at 7, so no more wild cards"
            else -> null
        }
    }
}
