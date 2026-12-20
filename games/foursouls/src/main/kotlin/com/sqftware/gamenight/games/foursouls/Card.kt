package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.ScannedCard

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
    val lines = checkNotNull(Card::class.java.getResource("/cards/cards.txt")).readText().lines().filter { it.isNotEmpty() && !it.startsWith("#") }

    // A line ends with the last column that says something
    lines.map { it.split('\t') + List(COLUMNS) { "" } }.associate { (kind, id, name, copies, health, dice, attack, souls, rewards, marks, text) ->
        val pays = rewards.split(' ').filter { it.isNotEmpty() }.map { said -> Reward(Prize.entries.first { it.sign == said[0] }, said.drop(1).toIntOrNull()) }

        id to Card(id, name, Kind.valueOf(kind), copies.toInt(), health.orNone(), dice.orNone(), attack.orNone(), souls.orNone(), pays, marks.split(' ').toSet(), text)
    }
}

private const val COLUMNS = 11

private fun String.orNone() = if (isEmpty()) 0 else toInt()

val allCards: Collection<Card> get() = cards.values

fun card(id: String): Card = cards.getValue(id)

private operator fun <T> List<T>.component6() = this[5]
private operator fun <T> List<T>.component7() = this[6]
private operator fun <T> List<T>.component8() = this[7]
private operator fun <T> List<T>.component9() = this[8]
private operator fun <T> List<T>.component10() = this[9]
private operator fun <T> List<T>.component11() = this[10]
