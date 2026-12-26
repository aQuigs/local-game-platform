package com.sqftware.gamenight.games.slots.oceanmagic

import kotlinx.serialization.Serializable

/** What a spin is played for: so many [times] the smallest bet, and twice that with Bubble Boost. */
@Serializable
internal data class Wager(val times: Int, val isBoosted: Boolean) {
    val cost: Int get() = times * if (isBoosted) 100 else 50
}

/** The row of each reel that each of Ocean Magic's 50 lines goes along, numbered as the machine has them. */
internal val oceanMagicLines: List<String> = """
    11111 22222 00000 33333 12321 21012 10001 23332 01233 32100
    11211 22122 00100 33233 11221 22112 00010 33323 01210 32123
    00110 33223 01010 32323 12211 21122 11011 22322 10101 23232
    01110 32223 12101 21232 33210 00123 01100 32233 00200 33133
    01000 32333 12221 21112 12121 21212 11311 22022 10121 23212
""".trim().split(Regex("\\s+"))

/** What so many of a [symbol] from the left pay at the smallest bet, [each] up to all of the reels. All that is wild pays as the logo. */
internal class Pays(val symbol: Char, vararg each: Int) {
    val each = each.toList()

    /** What so many of it pay along so many [reels]. */
    fun of(count: Int, reels: Int): Int = each.getOrElse(count - (reels + 1 - each.size)) { 0 }
}

/** Ocean Magic's, from the best down, where with the boost, the five of one and the three of some pay less. */
internal fun oceanMagicPays(isBoosted: Boolean): List<Pays> = listOf(Pays(LOGO, 5, 15, 50, if (isBoosted) 250 else 300)) +
    "SJ".map { Pays(it, 10, 30, 100) } + "FTH".map { Pays(it, 10, 20, 75) } + "YRG".map { if (isBoosted) Pays(it, 15, 35) else Pays(it, 5, 15, 35) }
