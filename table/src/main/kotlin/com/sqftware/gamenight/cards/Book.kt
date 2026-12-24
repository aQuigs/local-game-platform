package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank

/** Whether it stands for others in a [Book]. */
val Card.isWild: Boolean get() = isJoker || rank == Rank.TWO

/** What a game calls a [book], one that is [closed], and those of them without and with wild cards. */
class BookWords(val book: String, val closed: String, val clean: String, val dirty: String)

/** The [cards] of a place in a [BookGame], bottom first, read as a book: of one rank, at least two of them natural, and the others wild. [worth] is what each counts. */
abstract class Book(protected val cards: List<Card>, private val words: BookWords, worth: (Card) -> Int) {
    protected val naturals = cards.filterNot { it.isWild }
    protected val wilds = cards.size - naturals.size

    val rank: Rank? = naturals.firstOrNull()?.rank

    val isClean = wilds == 0

    /** At 7 cards, where they make a book at all. */
    val isClosed: Boolean by lazy { cards.size >= CLOSED && fault(cards) == null }

    val cardPoints = cards.sumOf(worth)

    /** What it scores at the end of a round. */
    abstract val points: Int

    val kind = if (isClean) words.clean else words.dirty

    /** Where the card lies that goes on top once it is closed, red if it is clean and black if dirty, unless one is there or it has none. */
    val toTop: Int? get() = cards.indexOfLast { it.suit.isRed == isClean }.takeIf { isClosed && it in 0 until cards.lastIndex }

    /** Whether the color of its top card tells its [kind], as at a real table. */
    val isToldByTop: Boolean get() = cards.last().suit.isRed == isClean

    /** Why [card] may not go in, if it never could be right there. */
    open fun refusal(card: Card): String? = rank?.takeIf { !card.isWild && naturals.any { it.rank != card.rank } }?.let { "That ${words.book} is ${it.plural}" }

    /** What is wrong with it, if anything, where it lay as [atTurnStart] when the turn began. */
    fun fault(atTurnStart: List<Card>): String? {
        val ranks = naturals.map { it.rank }.distinct()

        return when {
            cards.isEmpty() -> null
            ranks.size > 1 -> "A ${words.book} can't mix ${ranks[0].plural} and ${ranks[1].plural}"
            naturals.size < 2 || cards.size < 3 -> "A ${words.book} needs 3 cards, 2 of them natural"
            else -> tooWild(ranks.single(), atTurnStart)
        }
    }

    /** What is wrong with how many of its cards are wild, by its game's own limits. */
    protected abstract fun tooWild(rank: Rank, atTurnStart: List<Card>): String?

    companion object {
        /** How many cards close one. */
        const val CLOSED = 7
    }
}
