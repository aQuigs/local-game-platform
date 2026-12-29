package com.sqftware.gamenight.games.explodingkittens

import com.sqftware.gamenight.cards.decksFor
import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.ScannedCard
import kotlinx.serialization.Serializable

/** A card of the original edition, by the name of its picture. */
enum class Card(val title: String, val copies: Int, prints: Int = copies) {
    EXPLODING_KITTEN("Exploding Kitten", 4),
    DEFUSE("Defuse", 6),
    ATTACK("Attack", 4),
    SKIP("Skip", 4),
    FAVOR("Favor", 4),
    SHUFFLE("Shuffle", 4),
    SEE_THE_FUTURE("See the Future", 5),
    NOPE("Nope", 5),
    TACOCAT("Tacocat", 4, prints = 1),
    CATTERMELON("Cattermelon", 4, prints = 1),
    HAIRY_POTATO_CAT("Hairy Potato Cat", 4, prints = 1),
    BEARD_CAT("Beard Cat", 4, prints = 1),
    RAINBOW_RALPHING_CAT("Rainbow-Ralphing Cat", 4, prints = 1),
    ;

    /** Of each copy, made once, as every view shows most of them. */
    internal val pieces: List<ScannedCard> = List(copies) { ScannedCard(CardSet.EXPLODING_KITTENS, name.lowercase() + if (prints > 1) "_${it + 1}" else "", title) }

    companion object {
        /** Every card of so many [boxes]. */
        fun deck(boxes: Int = 1): List<Copy> = entries.flatMap { card -> List(card.copies * boxes) { Copy(card, it) } }

        /** As many as have a kitten for everyone but the winner. */
        fun boxesFor(players: Int): Int = decksFor(players - 1, EXPLODING_KITTEN.copies)
    }
}

/** One of the copies of a card, which no other is. */
@Serializable
data class Copy(val card: Card, val number: Int = 0) {
    val piece: ScannedCard get() = card.pieces[number % card.copies]

    override fun toString() = card.title
}
