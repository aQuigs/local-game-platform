package com.sqftware.gamenight.games.slots.money

import com.sqftware.gamenight.games.slots.Shown
import com.sqftware.gamenight.games.slots.Weights
import com.sqftware.gamenight.games.slots.bar
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.MoneyReels.Companion.BLANK
import com.sqftware.gamenight.table.MoneyReels.Companion.WORTHS
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.ReelSpin
import com.sqftware.gamenight.table.ReelSpin.Companion.STANDS
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.grouped
import kotlin.math.roundToInt
import kotlin.random.Random

/** What each reel of a Cash Machine may show, `T` for 10 and `Z` for 00, and what those are read as. */
private val READ = mapOf(BLANK to "", 'T' to "10", 'Z' to "00")

/** What a [window] of its reels is worth: all that they show, read as one number. */
internal fun read(window: String): Int = window.map { READ[it] ?: it }.joinToString("").toIntOrNull() ?: 0

/** How many of a million spins stop on each window. */
internal typealias Odds = Map<String, Double>

/** Windows each with how often they were seen, [each] of which stands for so many of a million. */
internal fun seen(each: Double, windows: String): Odds = windows.trim().split(Regex("\\s+")).associate { it.take(3) to it.drop(4).toDouble() * each }

/**
 * Everi's Cash Machine. Its reels are those of its patent (US 10,950,083, figure 2). How often it stops on what is as counted in 2,677 spins of films of it, but for
 * wins of 100 credits and more, which are made rarer than those until it pays back 96%, and for those that no film shows. With one reel or two in play, which no film
 * shows either, it pays back as much.
 */
internal data object CashMachine : MoneySlot(
    "Cash Machine",
    PrintedBoard.CASH_MACHINE,
    bare(4, 90, 232, 117),
    // From the top down, each symbol four places apart, since a blank also stops one short of its middle or one past it
    rings = listOf("-T--25-1", "50-0--5-", "0-Z-0--5").map { reel -> reel.map { "$it---" }.joinToString("") },
    bets = listOf(Bet(costs = 1, reels = 1), Bet(costs = 5, reels = 2), Bet(costs = 10, reels = 3)),
) {
    private const val FILMED = 1e6 / 2_677

    /** By how many reels are played. A window that is missing here pays nothing. */
    val odds: Map<Int, Odds> = mapOf(
        1 to seen(1e4, "1--:12 2--:9 5--:6 T--:3.6"),
        2 to seen(1e3, "1--:100 2--:70 5--:36 -5-:24 T--:40 10-:15 15-:20 20-:30 25-:12 50-:15 55-:1 T0-:11.8 T5-:5 -0-:26"),
        3 to seen(FILMED, "1--:290 2--:194 5--:59 -5-:54 --5:27 -05:7 T--:75 10-:37 1-0:32 15-:46 1-5:13 20-:44 2-0:34 25-:30 2-5:3 50-:20 5-0:6 -50:16 -55:2 55-:1") +
            seen(FILMED * .7525, "100:34 T0-:18 T-0:2 1-Z:4 T5-:7 105:6 150:8 155:3 200:10 2-Z:20 205:2 250:2 255:4 500:5 5-Z:1 555:1") +
            seen(1.0, "550:60 505:40 T-Z:150 10Z:100 T00:50 T05:30 T50:30 T55:30 15Z:40 20Z:40 25Z:20 50Z:8 55Z:5 T0Z:2 T5Z:3") +
            // Zeros behind nothing, still so once the rest have spun again
            seen(FILMED, "--Z:37 --0:31 -00:29 -0-:26 -0Z:14"),
    ).mapValues { (_, paying) -> paying + ("---" to 1e6 - paying.values.sum()) }

    /** How often a win that could have come by zeros that hold does, and how often another is only read in full once red light has had the blank reels spin again. */
    private const val BY_ZEROS = .27
    private const val BY_RED = .23

    override val inPlay = 39

    override val deck = deck(TokenSheet.CASHKEYS, bar(bare(4, 257, 232, 24), TokenSheet.CASHBARS)) { at -> bare(4 + 78 * at, 212, 76, 40) }

    override val worths = bets.map { bet -> Worth("Bet ${bet.costs}", "Up to ${odds.getValue(bet.reels).keys.maxOf(::read).grouped}", PieceKind.PROP, pieces = emptyList()) }

    override fun howToPlay(shown: Shown) = cashLessons(shown)

    /** Every place that [reel] stops at with this [letter] in its window: at that itself, or for a blank wherever it is well clear of what is beside it. */
    fun places(reel: Int, letter: Char): List<Int> = rings[reel].let { ring -> ring.indices.filter { at -> if (letter == BLANK) (at - 2..at + 2).all { ring[it.mod(ring.length)] == BLANK } else ring[at] == letter } }

    private val drawn = odds.mapValues { (_, windows) -> windows.keys.toList() to Weights(windows.values.map { (it * 1_000).roundToInt() }) }

    override fun stop(reel: Int, random: Random) = places(reel, BLANK).random(random)

    override fun spun(set: MoneyReels, random: Random) = drawn.getValue(set.played).let { (windows, weights) -> spun(windows[weights.draw(random)].take(set.played), set, random) }

    /** What has the reels that were blank spin again, how long that waits for, and how long all but the last of them then turn. */
    private enum class Again(val waits: Int, val turns: Int) { ZEROS(1_100, 2_000), RED(1_880, 1_900) }

    /** Reels that are [set] to a bet with a spin that ends with this [window] on those played, by way of another that led to it now and then. */
    fun spun(window: String, set: MoneyReels, random: Random): MoneyReels {
        fun only(isKept: (Int) -> Boolean) = window.mapIndexed { reel, letter -> if (isKept(reel)) letter else BLANK }.joinToString("")
        fun List<Int>.showing(shown: String, reels: Iterable<Int>) = mapIndexed { reel, at -> if (reel in reels) places(reel, shown[reel]).random(random) else at }

        val pays = read(window)
        val zeros = only { window[it] !in WORTHS }
        val leads = window.indexOfFirst { it in WORTHS }
        val again = when {
            zeros.any { it != BLANK } && (pays == 0 || random.nextDouble() < BY_ZEROS) -> Again.ZEROS
            // Only with more behind its first digit, from which alone most in films start
            leads >= 0 && window.drop(leads + 1).any { it != BLANK } && random.nextDouble() < BY_RED -> Again.RED
            else -> null
        }
        val shown = when (again) {
            null -> window
            Again.ZEROS -> zeros
            Again.RED -> only { it == leads }
        }
        val blank = shown.indices.filter { shown[it] == BLANK }
        val first = ReelSpin(set.from.showing(shown, shown.indices), firstStops(shown).mapIndexed { reel, stop -> if (reel < shown.length) SETS_OFF + stop else STANDS }, from = SETS_OFF)
        val spins = listOfNotNull(first, again?.let { after(first, blank, first.at.showing(window, blank), it) })

        return set.copy(spins = spins, pays = pays, waits = if (pays < 100) 200 else 250, counts = COUNTS.first { (most) -> pays <= most }.second)
    }

    /** How long after it is heard its reels are seen to set off, and how long the last of those that spin again turns. All of its times are in milliseconds, as in 26 films. */
    private const val SETS_OFF = 100
    private const val LAST = 5_200

    /** How long a win of up to so much is counted, for which its tune is as long. */
    private val COUNTS = listOf(0 to 0, 2 to 1_500, 5 to 1_600, 15 to 1_700, 20 to 1_900, 25 to 1_600, 99 to 3_600, 199 to 3_400, 499 to 9_500, Int.MAX_VALUE to 20_000)

    /** When each reel stops that is to show this [window], from when they set off: with two digits in sight, or a 10 on the first, the last keeps everyone waiting. */
    private fun firstStops(window: String): List<Int> = when {
        window[0] == 'T' -> listOf(1_300, 2_600, 6_000)
        BLANK !in window.take(2) -> listOf(1_300, 2_000, 5_520)
        else -> listOf(1_300, 2_000, 2_650)
    }

    /** The spin after the [first] that has the reels which were [blank] come to stand [at] other places. */
    private fun after(first: ReelSpin, blank: List<Int>, at: List<Int>, why: Again): ReelSpin {
        val from = first.rests + why.waits
        // Behind zeros that is the first, whose digit makes them worth something
        val last = if (why == Again.ZEROS && 0 in blank) 0 else blank.last()

        return ReelSpin(at, at.indices.map { if (it in blank) from + if (it == last) LAST else why.turns else STANDS }, from, isRed = why == Again.RED)
    }
}
