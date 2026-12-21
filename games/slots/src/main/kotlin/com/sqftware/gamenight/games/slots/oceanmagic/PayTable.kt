package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.table.SlotScreen.LineWin

/** What a spin is played for: so many [times] the smallest bet, and twice that with Bubble Boost. */
internal data class Wager(val times: Int, val isBoosted: Boolean) {
    val cost: Int get() = times * if (isBoosted) 100 else 50
}

/** The row of each reel that each of the 50 lines goes along, numbered as the machine has them. */
internal val lines: List<String> = """
    11111 22222 00000 33333 12321 21012 10001 23332 01233 32100
    11211 22122 00100 33233 11221 22112 00010 33323 01210 32123
    00110 33223 01010 32323 12211 21122 11011 22322 10101 23232
    01110 32223 12101 21232 33210 00123 01100 32233 00200 33133
    01000 32333 12221 21112 12121 21212 11311 22022 10121 23212
""".trim().split(Regex("\\s+"))

/** What so many of a [symbol] from the left pay at the smallest bet. All that is wild pays as the logo. */
internal class Pays(val symbol: Char, vararg each: Int) {
    private val each = each.toList()

    fun of(count: Int): Int = each.getOrElse(count - (REELS + 1 - each.size)) { 0 }
}

/** From the best down, where with the boost, the five of one and the three of some pay less. */
internal fun payTable(isBoosted: Boolean): List<Pays> = listOf(Pays(LOGO, 5, 15, 50, if (isBoosted) 250 else 300)) +
    "SJ".map { Pays(it, 10, 30, 100) } + "FTH".map { Pays(it, 10, 20, 75) } + "YRG".map { if (isBoosted) Pays(it, 15, 35) else Pays(it, 5, 15, 35) }

private val tables = listOf(false, true).associateWith { isBoosted -> payTable(isBoosted).associateBy { it.symbol } }

/** What each line wins on reels that stopped on these [windows] with these cells [wild], as played for a [wager], the best of them first. */
internal fun wins(windows: List<String>, wild: Set<Int>, wager: Wager): List<LineWin> {
    val table = tables.getValue(wager.isBoosted)

    return lines.mapIndexedNotNull { line, rows ->
        val along = rows.mapIndexed { reel, row -> windows[reel][row.digitToInt()].takeUnless { row.digitToInt() * REELS + reel in wild } }
        val kind = along.firstNotNullOfOrNull { it }
        val wilds = along.takeWhile { it == null }.size
        val alike = along.takeWhile { it == null || it == kind }.size
        // Wilds alone may pay more than they do with what comes after them
        val best = listOfNotNull(table.getValue(LOGO).of(wilds) to wilds, table[kind]?.let { it.of(alike) to alike }).maxBy { (pays) -> pays }

        best.takeIf { (pays) -> pays > 0 }?.let { (pays, count) -> LineWin(line + 1, rows, count, pays * wager.times) }
    }.sortedByDescending { it.pays }
}
