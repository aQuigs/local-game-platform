package com.sqftware.gamenight.games.phase10

import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.choices
import com.sqftware.gamenight.table.isWild

internal const val HIGHEST = 12

internal val ColorCard.isSkip get() = sign == CardSign.SKIP

/** How cards go together, which a wild does as any of them. */
enum class Kind {
    SET,
    RUN,
    COLOR,
    ;

    /** Whether it takes a card that is not wild to say what it is. A set can wait for the next card added to it. */
    val needsNumber get() = this != SET

    /** How the cards at [positions] of [held] go with a row that is [laid], or make one where that is empty. Null if they do not. */
    fun fit(laid: List<ColorCard>, held: List<ColorCard>, positions: List<Int>): Fit? {
        val (wild, real) = positions.partition { held[it].isWild }
        val numbered = laid.filterNot { it.isWild } + real.map(held::get)

        return when {
            numbered.any { it.isSkip } || needsNumber && numbered.isEmpty() -> null
            this == RUN -> real.associateBy { held[it].number }.takeIf { it.size == real.size }?.let { inRun(laid, it, wild) }
            numbered.distinctBy { if (this == SET) it.number else it.color }.size > 1 -> null
            else -> Fit(under = emptyList(), over = real.sortedBy { held[it].number } + wild)
        }
    }

    /** Wilds go between cards that are apart, and then as far up as a run goes. */
    private fun inRun(laid: List<ColorCard>, real: Map<Int, Int>, wild: List<Int>): Fit? {
        val lowest = laid.withIndex().firstOrNull { !it.value.isWild }?.let { (at, card) -> card.number - at }
        val filled = lowest?.let { it until it + laid.size } ?: IntRange.EMPTY
        val size = laid.size + real.size + wild.size
        val start = minOf((real.keys + setOfNotNull(lowest)).min(), HIGHEST + 1 - size)
        val spare = wild.iterator()

        val added = (start until start + size).minus(filled).associateWith { real[it] ?: if (spare.hasNext()) spare.next() else return null }
        val (under, over) = added.entries.partition { it.key < filled.first }.run { first.map { it.value } to second.map { it.value } }

        return Fit(under, over, spare = minOf(over.takeLastWhile(wild::contains).size, start - 1)).takeIf { start > 0 }
    }
}

/** The positions of cards that go at the low end of a row and at its high end, each from low to high. Of those at the high end, the last [spare] are wilds that could go at the low end instead. */
data class Fit(val under: List<Int>, val over: List<Int>, val spare: Int = 0)

/** At least [size] cards that go together. */
data class Part(val kind: Kind, val size: Int) {
    override fun toString() = when (kind) {
        Kind.SET -> "set of $size"
        Kind.RUN -> "run of $size"
        Kind.COLOR -> "$size of one color"
    }

    /** On the place for it, where there is little room. */
    val label get() = if (kind == Kind.COLOR) "One color" else toString().replaceFirstChar(Char::titlecase)

    /** Everything it can be made of, as the number of each card, or its color. */
    val ways: List<List<Any>> get() = when (kind) {
        Kind.SET -> (1..HIGHEST).map { number -> List(size) { number } }
        Kind.RUN -> (1..HIGHEST + 1 - size).map { start -> (start until start + size).toList() }
        Kind.COLOR -> CardColor.entries.map { color -> List(size) { color } }
    }

    /** The positions of every choice of cards in [held] that make it. */
    fun among(held: List<ColorCard>): List<List<Int>> = held.choices().filter { it.size >= size && kind.fit(emptyList(), held, it) != null }
}

private fun List<Any>.counted() = groupingBy { it }.eachCount()

/** What a seat plays a hand to make, all at once. */
data class Phase(val parts: List<Part>) {
    constructor(vararg parts: Part) : this(parts.toList())

    private val ways = parts.fold(listOf(emptyList<List<Any>>())) { ways, part -> ways.flatMap { way -> part.ways.map { way + listOf(it) } } }.map { Way(it) }

    override fun toString() = if (parts.size > parts.distinct().size) "${parts.size} ${parts.first()}".replace("set", "sets") else parts.joinToString(" + ")

    /** How many cards [held] is short of it, at the least. It needs one that is not wild, unless it [hasNumber] already in what is laid. */
    fun shortfall(held: List<ColorCard>, hasNumber: Boolean = false): Int {
        val has = held.filter { it.sign == CardSign.NUMBER }.flatMap { listOfNotNull<Any>(it.number, it.color) }.counted()
        val wilds = held.count { it.isWild }

        fun held(wanted: Map<Any, Int>) = wanted.entries.sumOf { (what, count) -> minOf(count, has[what] ?: 0) }

        return ways.minOf { way ->
            val real = held(way.whole)
            val isNumbered = way.numbered?.let { held(it) > 0 } ?: (hasNumber || real > 0)

            maxOf(way.size - real - wilds, if (isNumbered) 0 else 1)
        }
    }

    /** What the [whole] is made of, and the one part that needs a number of its own, if any does, as how many of each. */
    private inner class Way(made: List<List<Any>>) {
        val numbered = made.zip(parts).firstOrNull { (_, part) -> part.kind.needsNumber }?.first?.counted()
        val whole = made.flatten().counted()
        val size = whole.values.sum()
    }

    companion object {
        private fun set(size: Int) = Part(Kind.SET, size)
        private fun run(size: Int) = Part(Kind.RUN, size)

        val all = listOf(
            Phase(set(3), set(3)),
            Phase(set(3), run(4)),
            Phase(set(4), run(4)),
            Phase(run(7)),
            Phase(run(8)),
            Phase(run(9)),
            Phase(set(4), set(4)),
            Phase(Part(Kind.COLOR, 7)),
            Phase(set(5), set(2)),
            Phase(set(5), set(3)),
        )
    }
}
