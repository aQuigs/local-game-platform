package com.sqftware.gamenight.games.mahjong

import com.sqftware.gamenight.table.MahjongSuit
import com.sqftware.gamenight.table.MahjongTile
import com.sqftware.gamenight.table.without

internal const val MOST_FAAN = 10

/** What a hand scores for, with tiles to show it by. */
enum class Faan(val title: String, val worth: Int, val example: String = "") {
    DRAGONS("Set of dragons", 1, "d1 d1 d1"),
    OWN_WIND("Own wind", 1, "w2 w2 w2"),
    ROUND_WIND("Round's wind", 1, "w1 w1 w1"),
    OWN_FLOWER("Own flower", 1, "f2"),
    NO_FLOWERS("No flowers", 1),
    SELF_DRAWN("Self-drawn", 1),
    ALL_CHOWS("All chows", 1, "b1 b2 b3"),
    ALL_PUNGS("All pungs", 3, "b1 b1 b1"),
    SUIT_AND_HONORS("One suit and honors", 3, "o2 o3 w1"),
    SEVEN_PAIRS("Seven pairs", 4, "b1 b1 o5 o5"),
    ONE_SUIT("One suit", 6, "c1 c5 c9"),
    THREE_DRAGONS("Three dragons", MOST_FAAN, "d1 d2 d3"),
    FOUR_WINDS("Four winds", MOST_FAAN, "w1 w2 w3"),
    ALL_HONORS("All honors", MOST_FAAN, "w1 d1 d2"),
    ALL_ENDS("All ones and nines", MOST_FAAN, "c1 b9 o1"),
    ORPHANS("Thirteen orphans", MOST_FAAN, "o1 w1 d1"),
    NINE_GATES("Nine gates", MOST_FAAN, "o1 o5 o9"),
    FOUR_KONGS("Four kongs", MOST_FAAN, "b2 b2 b2 b2"),
}

internal val List<Faan>.total get() = sumOf { it.worth }.coerceAtMost(MOST_FAAN)

/** What a player pays for a hand, unless they pay double, by how many faan it has. */
internal val POINTS = listOf(1, 2, 4, 8, 16, 16, 16, 32, 32, 32, 64)

private val MahjongTile.isEnd get() = suit.isNumbered && (number == 1 || number == suit.size)

/** The tile so many places on in its suit, if its suit goes on so far. */
internal fun MahjongTile.next(by: Int): MahjongTile? = if (suit.isNumbered && number + by in 1..suit.size) copy(number = number + by) else null

/** Whether a flower is that of the seat with this [wind]. */
internal fun MahjongTile.isOf(wind: Int): Boolean = (number - wind) % 4 == 0

/** Whether these are three or four of a kind. */
internal val List<MahjongTile>.isPung get() = size > 2 && distinct().size == 1

internal fun <T> List<T>.holds(others: List<T>): Boolean = without(others).size == size - others.size

private val orphans = (MahjongSuit.entries - MahjongSuit.FLOWERS).flatMap { suit -> (1..suit.size).map { MahjongTile(suit, it) } }.filter { it.isEnd || !it.suit.isNumbered }
private val gates = listOf(1, 1, 1, 2, 3, 4, 5, 6, 7, 8, 9, 9, 9)

/** A hand that may have won: the tiles [held], with the one it won with, and the sets [laid]. The winds are by their numbers, from east. It has [flowers] unless the game has none. */
internal class Hand(val held: List<MahjongTile>, val laid: List<List<MahjongTile>>, val flowers: List<MahjongTile>?, val ownWind: Int, val roundWind: Int, val isSelfDrawn: Boolean) {
    private val all = held + laid.flatten()

    /** The sets that score the most, the ones [laid] first, or null if it has not won. */
    val sets = ways().maxByOrNull { it.faan().total }

    val faan = sets?.faan()

    /** Every way that it comes to four sets and a pair, or to another hand that wins. */
    private fun ways(): List<List<List<MahjongTile>>> {
        val sorted = held.sortedWith(compareBy({ it.suit }, { it.number }))
        val inSets = sorted.distinct().map { listOf(it, it) }.filter(sorted::holds).flatMap { pair -> sorted.without(pair).inSets().map { laid + it + listOf(pair) } }
        val inPairs = sorted.chunked(2).takeIf { laid.isEmpty() && it.all { pair -> pair.size == 2 && pair.distinct().size == 1 } }
        val asOrphans = listOf(sorted).takeIf { sorted.size == orphans.size + 1 && sorted.distinct() == orphans }

        return inSets + listOfNotNull(inPairs, asOrphans)
    }

    private fun List<List<MahjongTile>>.faan(): List<Faan> {
        val sets = this
        val pungs = filter { it.isPung }
        val suits = all.map { it.suit }.distinct()
        val suited = suits.count { it.isNumbered }

        val rare = when {
            size == 1 -> Faan.ORPHANS
            suited == 0 -> Faan.ALL_HONORS
            all.all { it.isEnd } -> Faan.ALL_ENDS
            pungs.count { it.first().suit == MahjongSuit.DRAGONS } == 3 -> Faan.THREE_DRAGONS
            size == 5 && count { it.first().suit == MahjongSuit.WINDS } == 4 -> Faan.FOUR_WINDS
            count { it.size == 4 } == 4 -> Faan.FOUR_KONGS
            laid.isEmpty() && suits.size == 1 && all.map { it.number }.holds(gates) -> Faan.NINE_GATES
            else -> null
        }
        if (rare != null) return listOf(rare)

        return buildList {
            fun scores(faan: Faan, isSo: Boolean) {
                if (isSo) add(faan)
            }

            scores(Faan.ALL_CHOWS, sets.size == 5 && pungs.isEmpty())
            scores(Faan.ALL_PUNGS, pungs.size == 4)
            scores(Faan.SEVEN_PAIRS, sets.size == 7)
            scores(Faan.ONE_SUIT, suits.size == 1)
            scores(Faan.SUIT_AND_HONORS, suited == 1 && suits.size > 1)
            for (pung in pungs.map { it.first() }) {
                scores(Faan.DRAGONS, pung.suit == MahjongSuit.DRAGONS)
                scores(Faan.OWN_WIND, pung.suit == MahjongSuit.WINDS && pung.number == ownWind)
                scores(Faan.ROUND_WIND, pung.suit == MahjongSuit.WINDS && pung.number == roundWind)
            }
            scores(Faan.SELF_DRAWN, isSelfDrawn)
            flowers?.forEach { scores(Faan.OWN_FLOWER, it.isOf(ownWind)) }
            scores(Faan.NO_FLOWERS, flowers?.isEmpty() == true)
        }
    }
}

/** Every way that these, in order, come to sets and nothing else. */
private fun List<MahjongTile>.inSets(): List<List<List<MahjongTile>>> {
    val first = firstOrNull() ?: return listOf(emptyList())
    val chow = listOfNotNull(first, first.next(1), first.next(2)).takeIf { it.size == 3 }

    return listOfNotNull(List(3) { first }, chow).filter(::holds).flatMap { set -> without(set).inSets().map { listOf(set) + it } }
}
