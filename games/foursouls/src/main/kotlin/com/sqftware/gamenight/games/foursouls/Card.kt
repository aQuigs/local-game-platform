package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.stock

/** What a card is one of. Those of a [Stock] share its back. */
enum class Kind { CHARACTER, STARTING, LOOT, TREASURE, MONSTER, SOUL }

/** What a killed monster pays: so many of it, or as many as a die shows where that is null. */
data class Reward(val of: Prize, val many: Int?)

enum class Prize(val sign: Char) { CENTS('¢'), LOOT('L'), TREASURE('T') }

/** A card as it is printed, of which there are [copies]. What it does is in [does]. */
class Card(
    val id: String,
    val name: String,
    val kind: Kind,
    val copies: Int,
    val health: Int,
    /** The number that hits it. */
    val dice: Int,
    val attack: Int,
    val souls: Int,
    val rewards: List<Reward>,
    private val marks: Set<String>,
    val text: String,
) {
    val isEvent get() = "event" in marks
    val isCurse get() = "curse" in marks
    val isTrinket get() = "trinket" in marks
    val isGuppy get() = "guppy" in marks

    /** Whether it is left out with two players. */
    val isForThree get() = "3+" in marks

    /** The deck it is of, and whose discard it goes to. A bonus soul has none. */
    val stock: Stock? get() = if (kind == Kind.STARTING) Stock.TREASURE else Stock.entries.firstOrNull { it.kind == kind }

    /** The item a character starts with, but for Eden, who chooses one. */
    val startsWith: Card? get() = marks.firstNotNullOfOrNull { it.substringAfter("with:", "").ifEmpty { null } }?.let(::card)

    val does: Does by lazy { (deeds[id] ?: Does()).also { it.printed(this) } }

    /** For a saved game to be known by its state's text. */
    override fun toString() = id
}

/** One of the copies of a [card], which each have a picture of their own. */
data class Copy(val card: Card, val number: Int = 1) {
    /** Made once, since every view shows most of them. */
    val piece: Piece by lazy(LazyThreadSafetyMode.PUBLICATION) { ScannedCard(CardSet.FOUR_SOULS, "${card.kind.name.lowercase()}/${card.id}${if (number > 1) "-$number" else ""}", card.name) }
}

private val cards: Map<String, Card> by lazy {
    stock("cards/cards.txt").filter { it.isNotEmpty() && !it.startsWith("#") }.map { line ->
        // A line ends with the last column that says something
        val columns = line.split('\t')
        fun text(column: Int) = columns.getOrElse(column) { "" }
        fun number(column: Int) = text(column).ifEmpty { "0" }.toInt()

        Card(
            kind = Kind.valueOf(text(0)), id = text(1), name = text(2), copies = number(3), health = number(4), dice = number(5), attack = number(6), souls = number(7),
            rewards = text(8).split(' ').filter { it.isNotEmpty() }.map { said -> Reward(Prize.entries.first { it.sign == said[0] }, said.drop(1).toIntOrNull()) },
            marks = text(9).split(' ').toSet(),
            text = text(10),
        )
    }.associateBy { it.id }
}

val allCards: Collection<Card> get() = cards.values

fun card(id: String): Card = cards.getValue(id)
