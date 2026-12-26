package com.sqftware.gamenight.games.hanabi

import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.capitalized
import kotlinx.serialization.Serializable

/** How high a firework goes, a card at a time. */
internal const val HIGHEST = 5

/** How many cards of a color there are of each number, from 1. */
internal val COPIES = listOf(3, 2, 2, 2, 1)

/** [dye] is what stands for it on a tag. That has no colors of the rainbow, so it is the one no other firework has. */
enum class FireworkColor(val dye: Dye) {
    RED(Dye.RED),
    YELLOW(Dye.YELLOW),
    GREEN(Dye.GREEN),
    BLUE(Dye.BLUE),
    WHITE(Dye.WHITE),
    MULTICOLOR(Dye.PURPLE),
    ;

    val word = name.lowercase()
    val title = capitalized(name)
}

data class HanabiCard(val color: FireworkColor, val number: Int) {
    val piece get() = ScannedCard(CardSet.HANABI, "${color.word}_$number", toString())

    override fun toString() = "${color.word} $number"
}

private val cards = FireworkColor.entries.flatMap { color -> (1..HIGHEST).map { HanabiCard(color, it) } }.associateBy { it.piece }

internal val ScannedCard.printed: HanabiCard get() = cards.getValue(this)

/** What a player may say of some of another's cards. */
internal sealed interface Clue {
    /** On its button. */
    val word: String

    fun fits(card: HanabiCard, hasWild: Boolean): Boolean

    /** What it says of so [many] cards. */
    fun of(many: Int): String

    data class OfColor(val color: FireworkColor) : Clue {
        override val word get() = color.title

        override fun fits(card: HanabiCard, hasWild: Boolean) = card.color == color || hasWild && card.color == FireworkColor.MULTICOLOR
        override fun of(many: Int) = if (many == 1) "1 card is ${color.word}" else "$many cards are ${color.word}"
    }

    data class OfNumber(val number: Int) : Clue {
        override val word get() = "$number"

        override fun fits(card: HanabiCard, hasWild: Boolean) = card.number == number
        override fun of(many: Int) = if (many == 1) "1 card is a $number" else "$many cards are ${number}s"
    }
}

/** Every clue that points at [card]. A wild one is never said to be multicolor, but is of every other color. */
internal fun cluesOn(card: HanabiCard, hasWild: Boolean): List<Clue> =
    FireworkColor.entries.filterNot { hasWild && it == FireworkColor.MULTICOLOR }.map { Clue.OfColor(it) }.filter { it.fits(card, hasWild) } + Clue.OfNumber(card.number)

/** All that has been said of a card in someone's hand. */
@Serializable
data class Told(val colors: Set<FireworkColor> = emptySet(), val number: Int? = null) {
    internal operator fun plus(clue: Clue) = when (clue) {
        is Clue.OfColor -> copy(colors = colors + clue.color)
        is Clue.OfNumber -> copy(number = clue.number)
    }

    /** Only a wild card is of two colors. */
    internal val tag: Tag? get() {
        val color = if (colors.size > 1) FireworkColor.MULTICOLOR else colors.singleOrNull()

        return if (color == null && number == null) null else Tag("${color?.title?.first() ?: ""}${number ?: ""}", color?.dye)
    }
}
