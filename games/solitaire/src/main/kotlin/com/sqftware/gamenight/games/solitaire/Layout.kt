package com.sqftware.gamenight.games.solitaire

import com.sqftware.gamenight.cards.runsDownTo
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit
import kotlinx.serialization.Serializable

internal const val COLUMNS = 7
internal const val HOMES = 4
internal const val PACK = 52

/** A pile that cards are played from. */
internal sealed interface Place {
    data object Waste : Place

    data object Drawn : Place
}

/** A pile that they are played on as well. */
internal sealed interface Goal : Place {
    /** One of the four that each go from ace to king in a suit. */
    data class Home(val index: Int) : Goal

    data class Column(val index: Int) : Goal
}

/** Where a card that can be played lies. */
internal data class Start(val from: Place, val position: Int)

/** Cards that lie face down and those that lie face up on them, of which there are some unless it is empty. Each runs from the bottom. */
@Serializable
data class Column(val down: List<Card>, val up: List<Card>) {
    /** What is left without the cards from [position] on, whose last is turned up if it has to be. */
    internal fun without(position: Int): Column {
        val left = up.take(position - down.size)

        return if (left.isEmpty()) Column(down.dropLast(1), down.takeLast(1)) else copy(up = left)
    }
}

/**
 * The cards of one player, each pile from the bottom. Those [drawn] were last turned over from the [stock] and lie on the [waste], each with its
 * rank in sight. Once the waste [wasTurnedBack] as the stock, all of that has been seen.
 */
@Serializable
data class Layout(
    val stock: List<Card>,
    val columns: List<Column>,
    val waste: List<Card> = emptyList(),
    val drawn: List<Card> = emptyList(),
    val homes: List<List<Card>> = List(HOMES) { emptyList() },
    val wasTurnedBack: Boolean = false,
) {
    /** How many cards are home. */
    val home: Int get() = homes.sumOf { it.size }

    /** Whether any card of the stock lies face up beside it. */
    val isTurnedOver: Boolean get() = waste.isNotEmpty() || drawn.isNotEmpty()

    /** Whether nothing is hidden any more, so that every card can go home, one after the other. */
    val isOpen: Boolean get() = stock.isEmpty() && !isTurnedOver && columns.all { it.down.isEmpty() }

    /** Whether the face of [card] has been up. */
    fun hasShown(card: Card): Boolean = (wasTurnedBack || card !in stock) && columns.none { card in it.down }

    /** Every card that can be played, with those that lie on it and go along. */
    internal val runs: Map<Start, List<Card>> get() = buildMap {
        fun putLast(from: Place, cards: List<Card>) {
            if (cards.isNotEmpty()) put(Start(from, cards.lastIndex), cards.takeLast(1))
        }

        if (drawn.isEmpty()) putLast(Place.Waste, waste) else putLast(Place.Drawn, drawn)
        homes.forEachIndexed { index, home -> putLast(Goal.Home(index), home) }
        columns.forEachIndexed { index, (down, up) -> up.indices.forEach { put(Start(Goal.Column(index), down.size + it), up.drop(it)) } }
    }

    internal fun accepts(to: Goal, run: List<Card>): Boolean {
        val card = run.first()

        return when (to) {
            is Goal.Home -> {
                val top = homes[to.index].lastOrNull()

                run.size == 1 && if (top == null) card.rank == Rank.ACE else card.suit == top.suit && card.rank.aceLow == top.rank.aceLow + 1
            }
            is Goal.Column -> columns[to.index].up.lastOrNull()?.runsDownTo(card) ?: (card.rank == Rank.KING)
        }
    }

    /** With the [run] from [start] played. */
    internal fun moved(start: Start, run: List<Card>, to: Goal): Layout = without(start).run {
        when (to) {
            is Goal.Home -> copy(homes = homes.with(to.index) { it + run })
            is Goal.Column -> copy(columns = columns.with(to.index) { it.copy(up = it.up + run) })
        }
    }

    private fun without(start: Start): Layout = when (val from = start.from) {
        Place.Waste -> copy(waste = waste.dropLast(1))
        Place.Drawn -> copy(drawn = drawn.dropLast(1))
        is Goal.Home -> copy(homes = homes.with(from.index) { it.dropLast(1) })
        is Goal.Column -> copy(columns = columns.with(from.index) { it.without(start.position) })
    }

    fun turned(count: Int): Layout = copy(stock = stock.dropLast(count), waste = waste + drawn, drawn = stock.takeLast(count).reversed())

    /** With the waste turned back over as the stock. */
    fun restocked(): Layout = copy(stock = (waste + drawn).reversed(), waste = emptyList(), drawn = emptyList(), wasTurnedBack = true)

    /** Once every card has gone home. */
    fun finished(): Layout {
        val suits = homes.map { it.firstOrNull()?.suit }
        val others = (Suit.entries - suits.filterNotNull().toSet()).iterator()

        return copy(columns = List(COLUMNS) { Column(emptyList(), emptyList()) }, homes = suits.map { whole(it ?: others.next()) })
    }

    companion object {
        /** As dealt from [cards]: one more to each column than to the one before, with the last of them face up, and the rest to the stock. */
        fun of(cards: List<Card>): Layout {
            val columns = List(COLUMNS) { index -> cards.drop(index * (index + 1) / 2).take(index + 1).let { Column(it.dropLast(1), it.takeLast(1)) } }

            return Layout(cards.drop(COLUMNS * (COLUMNS + 1) / 2), columns)
        }

        internal fun whole(suit: Suit) = Rank.inSuit.sortedBy { it.aceLow }.map { Card(it, suit) }
    }
}

private fun <T> List<T>.with(index: Int, change: (T) -> T) = mapIndexed { at, each -> if (at == index) change(each) else each }
