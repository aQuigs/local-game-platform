package com.sqftware.gamenight.games.handsandfeet

import com.sqftware.gamenight.cards.Book
import com.sqftware.gamenight.cards.BookWords
import com.sqftware.gamenight.cards.isWild
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank

internal const val CLEAN = 500
internal const val DIRTY = 300
private const val MOST_WILDS = 3

internal val words = BookWords("book", closed = "book", clean = "clean", dirty = "dirty")

internal val Card.isThree get() = rank == Rank.THREE

internal val Card.points get() = when (rank) {
    Rank.JOKER -> 50
    Rank.ACE, Rank.TWO -> 20
    Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING -> 10
    Rank.THREE -> if (suit.isRed) 300 else 5
    else -> 5
}

/** One that closes at 7 cards takes no more wilds, and they never outnumber the naturals. */
internal class HandsAndFeetBook(cards: List<Card>) : Book(cards, words, Card::points) {
    override val points = if (!isClosed) cardPoints else if (isClean) CLEAN else DIRTY

    override fun refusal(card: Card) = when {
        card.isThree -> "Threes never go in books"
        card.isWild && cards.size >= CLOSED -> "A closed book takes no more wild cards"
        else -> super.refusal(card)
    }

    /** A wild only goes in while the book had room for it. */
    override fun tooWild(rank: Rank, atTurnStart: List<Card>): String? {
        val room = (CLOSED - atTurnStart.size).coerceAtLeast(0)

        return when {
            wilds > naturals.size -> "Wild cards can't outnumber the naturals in your ${rank.plural}"
            wilds > MOST_WILDS || wilds - atTurnStart.count { it.isWild } > room -> "Your ${rank.plural} close at 7, so no more wild cards"
            else -> null
        }
    }
}
