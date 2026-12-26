package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.ById
import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.stock
import kotlinx.serialization.Serializable

/** What cards come in: the game, or what adds to it by a [rule] of its own, some cards of which are [shown] in How to play. */
enum class Box(val pictures: CardSet, val rule: RuleOption.Switch? = null, val shown: List<String> = emptyList()) {
    BASE(CardSet.FOUR_SOULS),
    GOLD_BOX(CardSet.FOUR_SOULS_GOLD_BOX, RuleOption.Switch("foursouls.goldBox", "Gold Box", default = false), listOf("the_lost", "hush", "skeleton_key")),
    PLUS(CardSet.FOUR_SOULS_PLUS, RuleOption.Switch("foursouls.fourSoulsPlus", "Four Souls+", default = false), listOf("guppy", "moms_heart", "mutant_spider")),
    REQUIEM(CardSet.FOUR_SOULS_REQUIEM, RuleOption.Switch("foursouls.requiem", "Requiem", default = false), listOf("bethany", "mother", "mega_bomb")),
    ROOMS(CardSet.FOUR_SOULS_REQUIEM, RuleOption.Switch("foursouls.rooms", "Rooms", default = false), listOf("red_champions", "slot_machine", "gus")),
    ;

    fun isIn(rules: Rules): Boolean = rule == null || rules[rule]
}

/** What a card is one of. Those of a [Stock] share its back. */
enum class Kind { CHARACTER, STARTING, LOOT, TREASURE, MONSTER, SOUL, ROOM }

/** What a killed monster pays: so many of it, or as many as a die shows where that is null. */
@Serializable
data class Reward(val of: Prize, val many: Int?)

enum class Prize(val sign: Char) { CENTS('¢'), LOOT('L'), TREASURE('T') }

/** A card as it is printed. What it does is in [does]. */
@Serializable(with = CardById::class)
class Card(
    val id: String,
    val name: String,
    val kind: Kind,
    /** What each copy of it comes in. */
    val boxes: List<Box>,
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
    val isBoss get() = kind == Kind.MONSTER && health > 0 && souls > 0

    /** Whether it always lies in a slot of its own, more than there were, and nothing over it. */
    val isIndomitable get() = "indomitable" in marks

    /** Whether it is printed so, as the items that characters start with all are. */
    val isEternal get() = kind == Kind.CHARACTER || kind == Kind.STARTING || "eternal" in marks

    /** What it is once turned over, and whether it is in no deck, as only a card brings it into play or it is the back of another. */
    val otherSide: Card? get() = (named("turns") ?: named("back"))?.let(::card)
    val front: Card get() = named("back")?.let(::card) ?: this
    val isOutside get() = "outside" in marks || named("back") != null

    /** Whether it is left out with two players. */
    val isForThree get() = "3+" in marks

    /** Those of it that come in [these], each with the number it has among them all. */
    fun copies(these: Set<Box>): List<Copy> = boxes.mapIndexedNotNull { index, box -> Copy(this, index + 1).takeIf { box in these } }

    /** The deck it is of, and whose discard it goes to. A bonus soul has none. */
    val stock: Stock? get() = if (kind == Kind.STARTING) Stock.TREASURE else Stock.entries.firstOrNull { it.kind == kind }

    /** The item a character starts with, but for Eden, who chooses one. */
    val startsWith: Card? get() = named("with")?.let(::card)

    /** What is said after [mark], if it has that. */
    private fun named(mark: String): String? = marks.firstNotNullOfOrNull { it.substringAfter("$mark:", "").ifEmpty { null } }

    val does: Does by lazy { Does().apply { deeds[id]?.invoke(this) }.also { it.printed(this) } }

    /** For a saved game to be known by its state's text. */
    override fun toString() = id
}

/** One of the copies of a [card], many of which have a picture of their own. */
@Serializable
data class Copy(val card: Card, val number: Int = 1) {
    /** Made once, since every view shows most of them. */
    val piece: Piece by lazy(LazyThreadSafetyMode.PUBLICATION) { ScannedCard((card.boxes.getOrNull(number - 1) ?: card.boxes.first()).pictures, "${card.kind.name.lowercase()}/${card.id}${if (number > 1) "-$number" else ""}", card.name, isWide = card.kind == Kind.ROOM) }
}

private val cards: Map<String, Card> by lazy {
    stock("cards/cards.txt").filter { it.isNotEmpty() && !it.startsWith("#") }.map { line ->
        // A line ends with the last column that says something
        val columns = line.split('\t')
        fun text(column: Int) = columns.getOrElse(column) { "" }
        fun number(column: Int) = text(column).ifEmpty { "0" }.toInt()

        Card(
            kind = Kind.valueOf(text(0)), id = text(1), name = text(2), boxes = text(3).split('+').flatMapIndexed { box, copies -> List(copies.toInt()) { Box.entries[box] } }, health = number(4), dice = number(5), attack = number(6), souls = number(7),
            rewards = text(8).split(' ').filter { it.isNotEmpty() }.map { said -> Reward(Prize.entries.first { it.sign == said[0] }, said.drop(1).toIntOrNull()) },
            marks = text(9).split(' ').toSet(),
            text = text(10),
        )
    }.associateBy { it.id }
}

val allCards: Collection<Card> get() = cards.values

fun card(id: String): Card = cards.getValue(id)

internal object CardById : ById<Card>("foursouls.Card", Card::id, ::allCards)
