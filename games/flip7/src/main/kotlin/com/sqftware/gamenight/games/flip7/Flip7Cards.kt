package com.sqftware.gamenight.games.flip7

import com.sqftware.gamenight.cards.decksFor
import com.sqftware.gamenight.games.flip7.Flip7.brutal
import com.sqftware.gamenight.games.flip7.Flip7.vengeance
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Rules

internal const val BONUS = 15

internal val Rules.isBrutal get() = this[vengeance] && this[brutal]

internal fun number(number: Int) = ColorCard(CardSign.NUMBER, number)

internal val ColorCard.isNumber get() = sign == CardSign.NUMBER || sign == CardSign.LUCKY || sign == CardSign.UNLUCKY

internal val ColorCard.isPenalty get() = sign == CardSign.MINUS || sign == CardSign.DIVIDE

/** One deck is enough for so many players. */
internal const val ONE_DECK = 16

internal fun packFor(rules: Rules, players: Int = ONE_DECK): List<ColorCard> = List(decksFor(players, ONE_DECK)) { if (rules[vengeance]) vengefulPack else plainPack }.flatten()

private val plainPack = packed(12, CardSign.PLUS, ColorCard(CardSign.TIMES, 2), List(3) { listOf(ColorCard(CardSign.FREEZE), ColorCard(CardSign.FLIP, 3), ColorCard(CardSign.HEART)) })

private val vengefulPack =
    packed(13, CardSign.MINUS, ColorCard(CardSign.DIVIDE, 2), List(2) { listOf(CardSign.ONE_MORE, CardSign.SWAP, CardSign.STEAL, CardSign.DISCARD).map { ColorCard(it) } + ColorCard(CardSign.FLIP, 4) }) -
        number(7) - number(13) + number(7).copy(sign = CardSign.UNLUCKY) + number(13).copy(sign = CardSign.LUCKY)

private fun packed(highest: Int, modifier: CardSign, factor: ColorCard, actions: List<List<ColorCard>>): List<ColorCard> =
    listOf(number(0)) + (1..highest).flatMap { number -> List(number) { number(number) } } + (2..10 step 2).map { ColorCard(modifier, it) } + factor + actions.flatten()

/** The position of a number among these that came before, or with the lucky one came twice. */
internal val List<ColorCard>.clash: Int? get() {
    val lucky = firstOrNull { it.sign == CardSign.LUCKY }?.number

    return indices.firstOrNull { at -> take(at).count { it.number == this[at].number } > if (this[at].number == lucky) 1 else 0 }
}

internal val List<ColorCard>.areSeven get() = size >= 7 && clash == null

/** Whether these numbers score nothing for want of seven. */
internal fun List<ColorCard>.areZeroed(rules: Rules) = rules[vengeance] && number(0) in this && !areSeven

/** What a seat's [numbers] and its [others] come to. */
internal fun points(numbers: List<ColorCard>, others: List<ColorCard>, rules: Rules): Int {
    fun factor(sign: CardSign) = if (others.any { it.sign == sign }) 2 else 1
    fun total(sign: CardSign) = others.filter { it.sign == sign }.sumOf { it.number }

    val sum = if (numbers.areZeroed(rules)) 0 else numbers.sumOf { it.number }
    val points = sum * factor(CardSign.TIMES) / factor(CardSign.DIVIDE) + total(CardSign.PLUS) - total(CardSign.MINUS)

    return (if (rules.isBrutal) points else maxOf(points, 0)) + if (numbers.areSeven) BONUS else 0
}

internal val ColorCard.title get() = when (sign) {
    CardSign.NUMBER -> "$number"
    CardSign.FLIP -> if (number == 3) "Flip Three" else "Flip Four"
    else -> toString().split(" ").joinToString(" ") { it.replaceFirstChar(Char::titlecase) }
}

internal val ColorCard.said get() = when {
    sign == CardSign.LUCKY || sign == CardSign.UNLUCKY -> "the $title"
    isNumber && (number == 8 || number == 11) -> "an $title"
    else -> "a $title"
}
