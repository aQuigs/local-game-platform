package com.sqftware.gamenight.games.threecardpoker

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank

/** What three cards can make, from the lowest. Fewer of them make a straight than a flush, so here it is the higher. A Pair Plus [pays] so much to one, and who plays gets a [bonus] of so much to one on the Ante. */
enum class Kind(internal val label: String, internal val pays: Int = 0, internal val bonus: Int = 0) {
    HIGH_CARD("High card"),
    PAIR("Pair", pays = 1),
    FLUSH("Flush", pays = 3),
    STRAIGHT("Straight", pays = 6, bonus = 1),
    THREE_OF_A_KIND("Three of a kind", pays = 30, bonus = 4),
    STRAIGHT_FLUSH("Straight flush", pays = 40, bonus = 5),
}

/** Its [ranks] tell it from another of the same [kind], from the one that matters most. */
internal data class Hand(val kind: Kind, val ranks: List<Rank>) : Comparable<Hand> {
    override fun compareTo(other: Hand) = compareValuesBy(this, other, { it.kind }, { it.ranks.getOrNull(0) }, { it.ranks.getOrNull(1) }, { it.ranks.getOrNull(2) })

    val name: String get() = when (kind) {
        Kind.HIGH_CARD -> "${ranks[0].word} high"
        Kind.PAIR -> "pair of ${ranks[0].plural}"
        Kind.THREE_OF_A_KIND -> ranks[0].counted(3)
        else -> kind.label.lowercase()
    }

    val beats: String get() = if (kind == Kind.THREE_OF_A_KIND) "beat" else "beats"

    override fun toString() = if (kind == Kind.HIGH_CARD || kind == Kind.THREE_OF_A_KIND) name else "a $name"
}

private val lowestStraight = listOf(Rank.ACE, Rank.THREE, Rank.TWO)

internal val List<Card>.hand: Hand get() {
    val ranks = groupBy { it.rank }.entries.sortedWith(compareBy({ -it.value.size }, { -it.key.ordinal })).map { it.key }
    val isFlush = distinctBy { it.suit }.size == 1
    val isLowest = ranks == lowestStraight

    val kind = when {
        ranks.size == 1 -> Kind.THREE_OF_A_KIND
        ranks.size == 2 -> Kind.PAIR
        isLowest || ranks[0].ordinal - ranks[2].ordinal == 2 -> if (isFlush) Kind.STRAIGHT_FLUSH else Kind.STRAIGHT
        isFlush -> Kind.FLUSH
        else -> Kind.HIGH_CARD
    }

    return Hand(kind, if (isLowest) ranks.drop(1) else ranks)
}
