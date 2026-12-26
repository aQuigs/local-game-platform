package com.sqftware.gamenight.games.kickback

import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.cards.oneOfEach
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.faces
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable

/** How many cards a straight and a flush take, and how many by a house rule. */
internal const val LONG = 5
internal const val SHORT = 4

/** The ranks as they go in a straight, where an ace is low or high but never between two others. */
private val inRow = listOf(Rank.ACE) + Rank.inSuit

/** A set of cards that everyone is to finish, as a player [says] it, with its card, and another where straights and flushes are [SHORT]. */
enum class Goal(val says: String, private val print: Print, private val short: Print = print) {
    TWO_PAIR("two pair", Print.TWO_PAIR),
    THREE_OF_A_KIND("three of a kind", Print.THREE_OF_A_KIND),
    STRAIGHT("a straight", Print.STRAIGHT, short = Print.STRAIGHT_OF_4),
    FLUSH("a flush", Print.FLUSH, short = Print.FLUSH_OF_4),
    FULL_HOUSE("a full house", Print.FULL_HOUSE),
    ;

    val title: String get() = capitalized(says)

    fun card(long: Int): Print = if (long == SHORT) short else print

    /** The positions of every set of it in [held], where straights and flushes are so [long]. */
    fun among(held: List<Card>, long: Int): List<List<Int>> {
        val ranks = held.indices.groupBy { held[it].rank }

        fun alike(count: Int) = ranks.flatMap { (rank, cards) -> cards.choose(count).map { rank to it } }

        val sets = when (this) {
            TWO_PAIR -> alike(2).flatMap { (low, pair) -> alike(2).filter { (rank) -> rank > low }.map { (_, other) -> pair + other } }
            THREE_OF_A_KIND -> alike(3).map { (_, three) -> three }
            STRAIGHT -> inRow.windowed(long).flatMap { row -> row.map { ranks[it].orEmpty() }.oneOfEach() }
            FLUSH -> held.indices.groupBy { held[it].suit }.values.flatMap { it.choose(long) }
            FULL_HOUSE -> alike(3).flatMap { (rank, three) -> alike(2).filter { (other) -> other != rank }.map { (_, pair) -> three + pair } }
        }

        return sets.map { it.sorted() }
    }

    companion object {
        /** Every goal that is in [cards], if all of them together are a set of one, as two pair and three of a kind are in a full house. */
        fun of(cards: List<Card>, long: Int): Set<Goal> {
            val sets = entries.associateWith { it.among(cards, long) }.filterValues { it.isNotEmpty() }

            return if (sets.values.any { cards.indices.toList() in it }) sets.keys else emptySet()
        }
    }
}

/** How far a seat is with its goals: it put them in this [order], and has [finished] the first few. Each that it has [lost] once, or that counts as lost once, is locked while it is finished. */
@Serializable
data class Progress(val order: List<Goal> = Goal.entries, val finished: Int = 0, val lost: Set<Goal> = emptySet()) {
    val current: Goal? get() = order.getOrNull(finished)

    val isDone: Boolean get() = current == null

    /** Whether nothing can knock it back, since it has finished none, or the last is locked. */
    val isSafe: Boolean get() = finished == 0 || isLocked(finished - 1)

    fun isLocked(at: Int): Boolean = at < finished && order[at] in lost

    /** Those that a set finishes which has all of [made] in it: the current one, then any right after it. */
    fun finishedBy(made: Set<Goal>): List<Goal> = order.drop(finished).takeWhile { it in made }

    /** By a house rule, it also [locksBefore]: those finished before this one count as lost once. */
    fun finishing(locksBefore: Boolean = false): Progress = copy(finished = finished + 1, lost = if (locksBefore) lost + order.take(finished) else lost)

    fun knockedBack(): Progress = copy(finished = finished - 1, lost = lost + order[finished - 1])

    /** As it lies on the table: what is finished is lit, with a lock on what cannot be lost, or in red if it [wasHit] and has only just lost it, and what comes after the current goal is to look past. */
    fun laid(id: PileId, long: Int, wasHit: Boolean = false): PileView = PileView(
        id,
        "Goals",
        PileLayout.ROW,
        order.map { it.card(long) }.faces,
        deck = Deck.GOALS,
        faded = (finished + 1 until order.size).toSet(),
        glow = (0 until finished).associateWith { Glow.WON } + if (wasHit) mapOf(finished to Glow.THREATENED) else emptyMap(),
        tags = order.indices.filter(::isLocked).associateWith { Tag("🔒") },
    )

    fun swapped(one: Int, other: Int): Progress = copy(order = order.with(one, order[other]).with(other, order[one]))
}
