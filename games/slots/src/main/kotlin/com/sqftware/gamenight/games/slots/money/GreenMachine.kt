package com.sqftware.gamenight.games.slots.money

import com.sqftware.gamenight.games.slots.Shown
import com.sqftware.gamenight.games.slots.Weights
import com.sqftware.gamenight.games.slots.bar
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.MoneyReels.Companion.BLANK
import com.sqftware.gamenight.table.MoneyReels.Companion.GROWS_EVERY
import com.sqftware.gamenight.table.MoneyReels.Companion.ROWS
import com.sqftware.gamenight.table.MoneyReels.Companion.WORTHS
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.ReelSpin
import com.sqftware.gamenight.table.ReelSpin.Companion.STANDS
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * The original Green Machine, by Bally. Its reel, the same for all five, and how often each stops where are read off a film of 580 spins. No $500 or $1,000 stops in that:
 * how often those do is set for it to pay back 92%.
 */
internal data object GreenMachine : MoneySlot(
    "Green Machine",
    PrintedBoard.GREEN_MACHINE,
    bare(4, 86, 232, 119),
    // From the top down: each bill, as MoneyReels.WORTHS has them, with the blanks after it
    rings = listOf("1-5-F-5-5-1-T-1-2---D---H---1---5---W---M---"),
    bets = (1..5).map { Bet(costs = it, reels = it) },
) {
    /** How many of 2,880 reels stopped on each window, the rarest evened out. */
    private val STOPS = seen(
        1.0,
        """
            ---:2491 -1-:76 --1:73 1--:45 -5-:32 2--:21 T-1:17 -T-:16 -2-:16 5-5:11 1-2:11 1-T:10 5--:8 --W:7.7 W--:7.7 -W-:7.6 1-5:7 5-F:4.3 F-5:4.3 -F-:2.4 --5:5 5-1:4
            --H:1 -H-:1 H--:1 --D:.045 -D-:.045 D--:.045 --M:.02 -M-:.02 M--:.02
        """,
    )

    private val ring get() = rings.single()

    fun window(at: Int): String = List(ROWS) { ring[(at + it) % ring.length] }.joinToString("")

    /** How often it stops at each place of the ring, of which those that show the same share how often that is seen. */
    val often: List<Double> = ring.indices.map(::window).let { all -> all.map { shown -> STOPS.getOrDefault(shown, 0.0) / all.count { it == shown } } }
    private val weights = Weights(often.map { (it * 100_000).roundToInt() })

    fun pays(at: Int): Int = window(at).sumOf { WORTHS[it] ?: 0 }

    override val inPlay = 40

    override val deck = deck(TokenSheet.GREENKEYS, bar(bare(81, 238, 78, 36), TokenSheet.GREENBARS)) { at -> bare(4 + 47 * at, 210, 44, 25) }

    override fun howToPlay(shown: Shown) = greenLessons(shown)

    override fun stop(reel: Int, random: Random) = weights.draw(random)

    override fun spun(set: MoneyReels, random: Random) = spun(List(set.played) { stop(it, random) }, set)

    /** Reels that are [set] to a bet with a spin of those played that stops at these places. */
    fun spun(stops: List<Int>, set: MoneyReels): MoneyReels {
        val pays = stops.sumOf(::pays)
        val bills = stops.sumOf { at -> window(at).count { it != BLANK } }

        return set.copy(
            spins = listOf(ReelSpin(stops + set.from.drop(stops.size), REELS.mapIndexed { reel, stop -> if (reel < stops.size) stop else STANDS })),
            pays = pays,
            counts = (pays * COUNTS).roundToInt().coerceAtMost(LONGEST),
            grows = GROWS * bills,
        )
    }

    // In milliseconds, as in that film: when each reel stops, how long a credit takes to count and any win at most, and how long all of its bills take to grow in turn
    private val REELS = listOf(607, 932, 1_251, 1_541, 1_826)
    private const val COUNTS = 35.4
    private const val LONGEST = 20_000
    private const val GROWS = GROWS_EVERY * 3
}
