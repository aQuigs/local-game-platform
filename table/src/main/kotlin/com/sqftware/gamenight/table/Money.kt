package com.sqftware.gamenight.table

import kotlin.math.abs

/** An amount of play money, as it is printed and said. */
val Int.dollars: String get() = (if (this < 0) "-$" else "$") + abs(this).grouped

/** Likewise, without the sign of a currency. */
val Int.grouped: String get() = (if (this < 0) "-" else "") + "${abs(this)}".reversed().chunked(3).joinToString(",").reversed()

/** How much more there is, or less. */
val Int.signed: String get() = if (this < 0) written else "+$this"

/** So many, as it is written, with a minus sign rather than a hyphen. */
val Int.written: String get() = "$this".replace('-', '−')

/** As short as it is written on a chip, past so many to three figures: 250, 1K, 1250, 12.5K, 1.03M. The page's `short` is the same. */
val Int.short: String get() {
    val digits = "$this"
    val whole = (digits.length - 1) % 3 + 1

    return if (this < 1_000 || this < 10_000 && this % 1_000 != 0) digits
    else "${digits.take(whole)}.${digits.substring(whole, 3)}".trimEnd('0').trimEnd('.') + if (this < 1_000_000) "K" else "M"
}

/** As few of [worths], which go from the largest down, as come to [amount], or of those only the first [most]. */
fun fewest(amount: Int, worths: List<Int>, most: Int = Int.MAX_VALUE): List<Int> {
    val worth = worths.firstOrNull { it <= amount }

    return if (worth == null || most == 0) emptyList() else listOf(worth) + fewest(amount - worth, worths, most - 1)
}
