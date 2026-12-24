package com.sqftware.gamenight.games.canasta

import com.sqftware.gamenight.cards.Book
import com.sqftware.gamenight.cards.BookWords
import com.sqftware.gamenight.cards.isWild
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank

internal const val NATURAL = 500
internal const val MIXED = 300
internal const val MOST_WILDS = 3

private const val TOO_WILD = "A meld takes $MOST_WILDS wild cards at most"
private const val WILD_THREES = "Black threes take no wild cards"

internal val words = BookWords("meld", closed = "canasta", clean = "natural", dirty = "mixed")

internal val Card.isRedThree get() = rank == Rank.THREE && suit.isRed

internal val Card.points get() = when (rank) {
    Rank.JOKER -> 50
    Rank.ACE, Rank.TWO -> 20
    in Rank.EIGHT..Rank.KING -> 10
    else -> 5
}

/** It goes on growing once it is a canasta. The only threes in one are black. */
internal class Meld(cards: List<Card>) : Book(cards, words, Card::points) {
    override val points = cardPoints + if (!isClosed) 0 else if (isClean) NATURAL else MIXED

    /** How many more wild cards it takes. */
    val room = if (rank == Rank.THREE) 0 else MOST_WILDS - wilds

    /** How many more cards make it a canasta. */
    val short = CLOSED - cards.size

    operator fun plus(more: List<Card>) = Meld(cards + more)

    override fun refusal(card: Card) = when {
        card.isWild && room <= 0 -> if (rank == Rank.THREE) WILD_THREES else TOO_WILD
        else -> super.refusal(card)
    }

    override fun tooWild(rank: Rank, atTurnStart: List<Card>) = when {
        wilds > 0 && rank == Rank.THREE -> WILD_THREES
        wilds > MOST_WILDS -> TOO_WILD
        else -> null
    }
}
