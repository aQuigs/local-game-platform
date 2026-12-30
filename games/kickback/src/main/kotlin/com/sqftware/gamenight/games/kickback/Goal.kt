package com.sqftware.gamenight.games.kickback

import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.cards.oneOfEach
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Count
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
import com.sqftware.gamenight.table.numeral
import com.sqftware.gamenight.table.with
import kotlin.math.abs
import kotlinx.serialization.Serializable

/** How many cards a straight and a flush take, and how many by a house rule. */
internal const val LONG = 5
internal const val SHORT = 4

/** How many goals everyone has to finish, but for a house rule. */
internal const val TO_FINISH = 5

/** How early Jump Ahead has to come of so many goals [toFinish]: right before the final goal, that would only be done twice in a row. */
internal fun earlyOf(toFinish: Int): String = (toFinish - 2).let { if (it == 1) "your first goal" else "one of your first ${numeral(it)} goals" }

/** The ranks as they go in a straight, where an ace is low or high but never between two others. */
private val inRow = listOf(Rank.ACE) + Rank.inSuit

private val evenRanks = listOf(Rank.TWO, Rank.FOUR, Rank.SIX, Rank.EIGHT, Rank.TEN)

/** What three cards of one suit add up to. */
private const val SUITED_SUM = 21

/** How many cards too few or too many may still look like a set. */
private const val NEAR = 2

/**
 * What a player is to finish, as they [say][says] it, with its card, and another where straights and flushes are [SHORT]. It is a set of so many cards, but for
 * [KICKER] and [JUMP_AHEAD], where the goals that players are on say which sets are good for it.
 */
enum class Goal(val says: String, private val print: Print, private val size: Int = 0, private val short: Print = print) {
    TWO_PAIR("two pair", Print.TWO_PAIR, 4),
    THREE_OF_A_KIND("three of a kind", Print.THREE_OF_A_KIND, 3),
    STRAIGHT("a straight", Print.STRAIGHT, LONG, short = Print.STRAIGHT_OF_4),
    FLUSH("a flush", Print.FLUSH, LONG, short = Print.FLUSH_OF_4),
    FULL_HOUSE("a full house", Print.FULL_HOUSE, 5),
    THREE_PAIR("three pair", Print.THREE_PAIR, 6),
    SUITED_21("a suited 21", Print.SUITED_21, 3),
    EIGHT_OF_ONE_COLOR("eight of one color", Print.EIGHT_OF_ONE_COLOR, 8),
    FOUR_FACE_CARDS("four face cards", Print.FOUR_FACE_CARDS, 4),
    SIX_EVENS("six evens", Print.SIX_EVENS, 6),
    KICKER("Kicker", Print.KICKER),
    JUMP_AHEAD("Jump Ahead", Print.JUMP_AHEAD),
    ;

    val title: String get() = capitalized(says)

    /** Whether it is a set of cards by itself, whatever anyone is on. */
    val isSet: Boolean get() = size > 0

    fun card(long: Int): Print = if (long == SHORT) short else print

    /** How many cards a set of it has, where straights and flushes are so [long]. */
    fun size(long: Int): Int = if (this == STRAIGHT || this == FLUSH) long else size

    /** What its card doesn't show, where straights and flushes are so [long], of so many goals [toFinish]. */
    fun notes(long: Int, toFinish: Int): List<String> = when (this) {
        TWO_PAIR, THREE_PAIR -> listOf("Four of a kind counts as two pairs.")
        THREE_OF_A_KIND -> listOf("Any three cards of the same rank.")
        STRAIGHT -> listOf("Any mix of suits.", "An ace is low or high, never in the middle.")
        FLUSH -> listOf("Any ${numeral(size(long))} cards of the same suit.")
        FULL_HOUSE -> listOf("Three cards of one rank and two of another.")
        SUITED_21 -> listOf("Three cards of one suit.", "J, Q and K are 10.", "An ace is 1 or 11.")
        EIGHT_OF_ONE_COLOR -> listOf("All red or all black, in any mix of suits.")
        FOUR_FACE_CARDS -> listOf("Any mix of J, Q and K.", "Aces don't count.")
        SIX_EVENS -> listOf("Any mix of 2, 4, 6, 8 and 10.", "Face cards don't count.")
        KICKER -> listOf("Another player's goal counts even if they can't be knocked back.", "If everyone else is on Kicker too, any goal that anyone has works.", "If someone else plays one that works, you're knocked back.")
        JUMP_AHEAD -> listOf("You still have to do that goal again at the end.", "This has to be ${earlyOf(toFinish)}.")
    }

    /** The positions of every set of it in [held], where straights and flushes are so [long]. */
    fun among(held: List<Card>, long: Int): List<List<Int>> = sets(held, size(long))

    /** As [among], but for a set of so [many] cards, for those goals that would look the same with more or fewer. */
    private fun sets(held: List<Card>, many: Int): List<List<Int>> {
        val ranks = held.indices.groupBy { held[it].rank }

        fun alike(count: Int) = ranks.flatMap { (rank, cards) -> cards.choose(count).map { rank to it } }
        // Four of a rank are two
        fun pairs(count: Int, of: List<List<Int>> = ranks.values.toList()): List<List<Int>> = when {
            count == 0 -> listOf(emptyList())
            of.isEmpty() -> emptyList()
            else -> (0..minOf(count, of.first().size / 2)).flatMap { few -> pairs(count - few, of.drop(1)).flatMap { rest -> of.first().choose(few * 2).map { it + rest } } }
        }

        fun suited(count: Int) = held.indices.groupBy { held[it].suit }.values.flatMap { it.choose(count) }

        val sets = when (this) {
            TWO_PAIR -> pairs(2)
            THREE_OF_A_KIND -> alike(3).map { (_, three) -> three }
            STRAIGHT -> inRow.windowed(many).flatMap { row -> row.map { ranks[it].orEmpty() }.oneOfEach() }
            FLUSH -> suited(many)
            FULL_HOUSE -> alike(3).flatMap { (rank, three) -> alike(2).filter { (other) -> other != rank }.map { (_, pair) -> three + pair } }
            THREE_PAIR -> pairs(3)
            SUITED_21 -> suited(3).filter { three -> SUITED_SUM in sums(three.map(held::get)) }
            EIGHT_OF_ONE_COLOR -> held.indices.groupBy { held[it].suit.isRed }.values.flatMap { it.choose(many) }
            FOUR_FACE_CARDS -> held.indices.filter { held[it].rank in Rank.JACK..Rank.KING }.choose(many)
            SIX_EVENS -> held.indices.filter { held[it].rank in evenRanks }.choose(many)
            KICKER, JUMP_AHEAD -> emptyList()
        }

        return sets.map { it.sorted() }
    }

    /** Whether all of [cards] together are a set of it. */
    fun isAllOf(cards: List<Card>, long: Int): Boolean = cards.size == size(long) && among(cards, long).isNotEmpty()

    /** Why [cards], which are no set of it, nearly are, or null where they are nowhere near one. */
    fun whyNot(cards: List<Card>, long: Int): String? {
        val takes = "$title takes ${size(long)} cards"

        return when (this) {
            STRAIGHT, FLUSH, EIGHT_OF_ONE_COLOR, FOUR_FACE_CARDS, SIX_EVENS -> takes.takeIf { abs(cards.size - size(long)) in 1..NEAR && sets(cards, cards.size).isNotEmpty() }
            SUITED_21 -> when {
                cards.distinctBy { it.suit }.size > 1 -> null
                cards.size == size -> "Those add up to ${sums(cards).joinToString(" or ")}, not $SUITED_SUM"
                else -> takes.takeIf { SUITED_SUM in sums(cards) }
            }
            else -> null
        }
    }

    companion object {
        /** All that [cards] may add up to, as an ace is 1 or 11. */
        private fun sums(cards: List<Card>): List<Int> {
            val low = cards.sumOf { it.rank.aceLow.coerceAtMost(10) }

            return (0..cards.count { it.rank == Rank.ACE }).map { low + 10 * it }
        }
    }
}

/** Every one of these goals that is in [cards], if all of them together are a set of one, as two pair and three of a kind are in a full house. */
internal fun Collection<Goal>.madeOf(cards: List<Card>, long: Int): Set<Goal> =
    if (none { it.isAllOf(cards, long) }) emptySet() else filterTo(mutableSetOf()) { it.among(cards, long).isNotEmpty() }

/**
 * How far a seat is with its goals: it put them in this [order], and has [finished] the first few. Each that it has [lost] once, or that counts as lost once, is
 * locked while it is finished. Those on offer that it has not picked are [left], and it [isRepicking] while it goes over its picks again, though it has enough.
 */
@Serializable
data class Progress(val order: List<Goal> = Goal.entries.take(TO_FINISH), val finished: Int = 0, val lost: Set<Goal> = emptySet(), val left: List<Goal> = emptyList(), val isRepicking: Boolean = false) {
    val current: Goal? get() = order.getOrNull(finished)

    /** Whether it has finished them all, which it has not while it has yet to pick any. */
    val isDone: Boolean get() = order.isNotEmpty() && current == null

    /** Whether nothing can knock it back, since it has finished none, or the last is locked. */
    val isSafe: Boolean get() = finished == 0 || isLocked(finished - 1)

    /** The set of cards that it is on, as someone else's [Kicker][Goal.KICKER] has it, if any. */
    val set: Goal? get() = current?.let(::aimOf)?.takeIf { it.isSet }

    /** Whether it is still to pick, of so many goals [toFinish]. Only what it then has is put in order. */
    fun isPicking(toFinish: Int): Boolean = isRepicking || order.size < toFinish

    /** Why it cannot be ready with this order of so many goals [toFinish], or null if it can. */
    fun whyNotReady(toFinish: Int): String? = when {
        order.size < toFinish -> "Pick ${Count(toFinish - order.size, "more goal", "more goals")}"
        order.first() == Goal.KICKER -> "Kicker can't be your first goal"
        order.indexOf(Goal.JUMP_AHEAD) >= toFinish - 2 -> "Jump Ahead has to be ${earlyOf(toFinish)}"
        else -> null
    }

    fun isLocked(at: Int): Boolean = at < finished && order[at] in lost

    /** The goal that is to be done for [goal]: the last one for [Goal.JUMP_AHEAD], or itself. */
    fun aimOf(goal: Goal): Goal = if (goal == Goal.JUMP_AHEAD) order.last() else goal

    /** Up to [most] goals that one set may finish: the current one, then those right after it, but never Jump Ahead with the last one, which is still to be done. */
    fun next(most: Int): List<Goal> = order.drop(finished).take(most).distinctBy(::aimOf)

    /** By a house rule, it also [locksBefore]: those finished before this one count as lost once. */
    fun finishing(locksBefore: Boolean = false): Progress = copy(finished = finished + 1, lost = if (locksBefore) lost + order.take(finished) else lost)

    fun knockedBack(): Progress = copy(finished = finished - 1, lost = lost + order[finished - 1])

    /** As it lies on the table: what is finished is lit, with a lock on what cannot be lost, or in red if it was [setBack] so many just now, and what comes after the current goal is to look past. */
    fun laid(id: PileId, long: Int, setBack: Int = 0): PileView = PileView(
        id,
        "Goals",
        PileLayout.ROW,
        order.map { it.card(long) }.faces,
        deck = Deck.GOALS,
        faded = (finished + maxOf(1, setBack) until order.size).toSet(),
        glow = (0 until finished).associateWith { Glow.WON } + (finished until finished + setBack).associateWith { Glow.THREATENED },
        tags = order.indices.filter(::isLocked).associateWith { Tag("🔒") },
    )

    fun swapped(one: Int, other: Int): Progress = copy(order = order.with(one, order[other]).with(other, order[one]))

    /** Whether it may pick [goal] of those on offer, until it has as many as it is [toFinish], or put it back. */
    fun mayToggle(goal: Goal, toFinish: Int): Boolean = order.size < toFinish || goal in order

    /**
     * With [goal] put back, or else picked too, of so many goals [toFinish] of which so many are [shared]. Picks go in among the shared ones, or the places at one
     * end would seem to be for them alone. The last makes an order that is allowed.
     */
    fun toggling(goal: Goal, shared: Int, toFinish: Int): Progress {
        if (goal in order) return copy(order = order - goal, left = left + goal, isRepicking = false)
        val at = minOf(2 * (order.size - shared), order.size)
        val picked = copy(order = order.take(at) + goal + order.drop(at), left = left - goal)

        return if (picked.order.size < toFinish || picked.whyNotReady(toFinish) == null) picked else picked.copy(order = picked.order.sortedBy(::alwaysAllowed))
    }

    /** What it is sorted by for an order that is allowed whatever else is in it. */
    private fun alwaysAllowed(goal: Goal) = when (goal) {
        Goal.JUMP_AHEAD -> 0
        Goal.KICKER -> 2
        else -> 1
    }
}
