package com.sqftware.gamenight.table

import kotlin.math.abs

/** An amount of play money, as it is printed and said. */
val Int.dollars: String get() = (if (this < 0) "-$" else "$") + "${abs(this)}".reversed().chunked(3).joinToString(",").reversed()

/** As few of [worths], which go from the largest down, as come to [amount], or of those only the first [most]. */
fun fewest(amount: Int, worths: List<Int>, most: Int = Int.MAX_VALUE): List<Int> {
    val worth = worths.firstOrNull { it <= amount }

    return if (worth == null || most == 0) emptyList() else listOf(worth) + fewest(amount - worth, worths, most - 1)
}
