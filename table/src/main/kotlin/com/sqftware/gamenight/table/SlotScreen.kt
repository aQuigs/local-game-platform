package com.sqftware.gamenight.table

import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * All of the screen of a slot machine in a [cabinet]. Its cells are counted along its rows, from the top left, as many across as it has [reels] and down as each
 * shows. It shows how its last spin went: what the [reels] stop on, which are
 * [held] back for what is still to come on them, which [land] some of what leads to more, the cells that turn [wild][wilds], what that [pays] in all, the best [lines] of it one after another, and the cells
 * [lit] at last, which lead to more. What the machine had [won] and its player's [credits] are as that spin set off. One that [isStill] stands as it was left, one that [isHurried] is of a player who stopped
 * its reels, and one that [isAside] is a small one of another machine, which is not heard.
 */
@Serializable
@SerialName("slotScreen")
data class SlotScreen(
    val reels: List<Reel>,
    val held: List<Int> = emptyList(),
    val land: List<Int> = emptyList(),
    val wilds: List<Int> = emptyList(),
    val lines: List<LineWin> = emptyList(),
    val lit: List<Int> = emptyList(),
    val pays: Int = 0,
    val credits: Int = 0,
    val won: Int = 0,
    val bet: Int = 0,
    val free: FreeGames? = null,
    val bonus: Bonus? = null,
    val bubbles: Bubbles = Bubbles(),
    val cabinet: PrintedBoard = PrintedBoard.OCEAN_MAGIC,
    val isStill: Boolean = false,
    val isHurried: Boolean = false,
    val isAside: Boolean = false,
) : Prop {
    /** A [ring] of symbols, a letter each, that turns down past the screen until the one [at] so many of it is at the top, after those [from] before. */
    @Serializable
    data class Reel(val ring: String, val at: Int, val from: String) {
        val window: String get() = (ring + ring).substring(at, at + from.length)
    }

    /** What the first [count] of the cells along a [line], by its number and its row on each reel, pay. */
    @Serializable
    data class LineWin(val line: Int, val rows: String, val count: Int, val pays: Int)

    /** How many of its free games have been [played]. Once that [isOver], the screen says what they won. */
    @Serializable
    data class FreeGames(val played: Int, val of: Int, val isOver: Boolean = false)

    /** So many [picks] of bubbles, what each of those [popped] hid, and whether [that is all][isOver]. */
    @Serializable
    data class Bonus(val picks: Int, val popped: List<Hidden> = emptyList(), val isOver: Boolean = false) {
        val games: Int get() = popped.sumOf { it.games }
    }

    /** So many free [games] and more [picks]. */
    @Serializable
    data class Hidden(val games: Int, val picks: Int = 0)

    /**
     * Bubbles that rise over the reels, by their cells: those there [before], which go up a row, the reels that one [rose] into from below, and where others are
     * [blown], as they are only where that [isBoosted]. Each in [bursts] does so over what it is on. The [next] reels are those that one is about to rise into, and
     * [big] ones go alike.
     */
    @Serializable
    data class Bubbles(
        val before: List<Int> = emptyList(),
        val rose: List<Int> = emptyList(),
        val blown: List<Int> = emptyList(),
        val bursts: List<Int> = emptyList(),
        val next: List<Int> = emptyList(),
        val big: Big = Big(),
        val isBoosted: Boolean = false,
    )

    /** Bubbles two cells wide and high, by the cell of the lower left quarter of each, which is on the screen while any of it is, as only half of one in the top row is. */
    @Serializable
    data class Big(val before: List<Int> = emptyList(), val blown: List<Int> = emptyList(), val bursts: List<Int> = emptyList())

    /** Where the horn is on the screen of a cabinet, in cells [across] and [down] from the middle of the first, each so much [wider] than high. */
    class Horn(val across: Double, val down: Double, val wider: Double)

    val horn: Horn get() = HORNS.getValue(cabinet)

    /** How far the middle of a cell, or of a [big][isBig] bubble by the cell of its lower left quarter, is from the horn, in cells as high as they are. */
    private fun away(at: Int, isBig: Boolean = false): Double = with(horn) {
        val half = if (isBig) 0.5 else 0.0

        length((at % reels.size + half - across) * wider, at / reels.size - half - down)
    }

    /** What it is seen to do, or null while it does nothing or its player picks. */
    val times: Times? by lazy { if (isStill || bonus != null || free?.isOver == true) null else Times(this) }

    override val millis: Int get() = when {
        isStill -> 0
        bonus?.isOver == true -> SHOWN + OPENS
        else -> times?.run { done + LINE * lines.size } ?: SHOWN
    }

    override val hits get() = emptyList<Int>()

    override val countsWins get() = true

    /**
     * When each thing in a spin happens, in milliseconds from its start: how long each bubble the horn blows [flies][flights] from [BLOWS] on, longer the farther it
     * goes, and then each big one, the reels [stop][stops], all have [stood] still, what is [wild] turns so and what won lights up, and what it [pays] is counted until
     * that is [done]. The rules go on by it too, and the page works out the same in `reels.js`.
     */
    class Times(screen: SlotScreen) {
        val isBig: Boolean = screen.pays > 0 && screen.pays >= BIG * screen.bet
        val flights: List<Int> = with(screen.bubbles) { blown.map { screen.away(it) } + big.blown.map { screen.away(it, isBig = true) } }
            .map { FLIES.first + ((FLIES.last - FLIES.first) * it / screen.away(0)).roundToInt() }
        private val pace = STOPS.getValue(screen.cabinet)
        private val first = flights.maxOrNull()?.let { BLOWS + it + LANDED } ?: pace.first
        val stops: List<Int> = screen.reels.indices.map { reel -> if (screen.isHurried) 0 else first + pace.second * reel + HELD * screen.held.count { it <= reel } }
        val stood: Int = stops.last() + SETTLES
        val wild: Int = stood + if (screen.bubbles.run { bursts.isEmpty() && big.bursts.isEmpty() }) 0 else BURSTS
        val pays: Int = wild + if (isBig) HOLDS else 0
        val done: Int = if (screen.pays > 0) {
            pays + (screen.pays * 1_000L / screen.bet.coerceAtLeast(1)).toInt().let { if (isBig) (it / 2).coerceIn(COUNTS_BIG) else it.coerceIn(COUNTS) }
        } else {
            wild + if (screen.wilds.isEmpty()) 0 else WILDS
        }
    }

    companion object {
        /** How many symbols of a reel go by in a second. */
        const val SPEED = 20

        /** When the first reel of each cabinet stops, and how much later each after it does, as measured from films of it. */
        private val STOPS = mapOf(PrintedBoard.OCEAN_MAGIC to (1_480 to 250), PrintedBoard.OCEAN_MAGIC_GRAND to (1_100 to 350))

        /** Where bubbles are blown, how long after the last of them lands the first reel stops, and how much longer a reel that is held takes. */
        const val LANDED = 800
        const val HELD = 2_600

        /** When the bubbles that the horn blows leave it, all at once, and how long one flies: beside the horn and to the farthest place from it, as in IGT's films and its game. */
        const val BLOWS = 2_000
        private val FLIES = 500..1_200

        /** The horn of each cabinet, as measured from IGT's films of it. */
        private val HORNS = mapOf(PrintedBoard.OCEAN_MAGIC to Horn(3.8, 3.48, 1.5), PrintedBoard.OCEAN_MAGIC_GRAND to Horn(3.72, 5.52, 1.5))

        /** How long the reels take to stand still, bubbles to burst and what is wild to turn so, a big win is seen before it is counted, and each line that pays is. */
        const val SETTLES = 250
        const val BURSTS = 1_880
        const val WILDS = 300
        const val HOLDS = 2_000
        const val LINE = 1_100

        /** How long what a bubble hid, or what free games won, takes to come up, and how long all that the bubbles hid does after that. */
        const val SHOWN = 1_500
        const val OPENS = 350

        /** How many times the bet a big win is. */
        const val BIG = 5

        private val COUNTS = 450..1_450
        private val COUNTS_BIG = 3_400..9_000
    }
}
