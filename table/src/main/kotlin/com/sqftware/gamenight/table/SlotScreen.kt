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
    ) {
        /** Whether any of them bursts, big ones too. */
        val isBursting: Boolean get() = bursts.isNotEmpty() || big.bursts.isNotEmpty()

        /** Those that the horn blows, small ones and then big ones as [Times.flights] has them, each with whether it is big. */
        val flown: List<Pair<Int, Boolean>> get() = blown.map { it to false } + big.blown.map { it to true }
    }

    /** Bubbles two cells wide and high, by the cell of the lower left quarter of each, which is on the screen while any of it is, as only half of one in the top row is. */
    @Serializable
    data class Big(val before: List<Int> = emptyList(), val blown: List<Int> = emptyList(), val bursts: List<Int> = emptyList()) {
        companion object {
            /** The cells of one by that of its lower left quarter on a screen so many cells [across], as far as it is on the screen. */
            fun cells(at: Int, across: Int): List<Int> = listOf(at - across, at - across + 1, at, at + 1).filter { it >= 0 }
        }
    }

    /**
     * A cabinet's screen as IGT's films of it time it: its horn is so many cells [across][hornAcross] and [down][hornDown] from the middle of the first, its first reel
     * stops so long after a spin sets off where nothing is blown ([first]), and each after it so much later ([apart]).
     */
    class Make(val hornAcross: Double, val hornDown: Double, val first: Int, val apart: Int)

    val make: Make get() = MAKES.getValue(cabinet)

    /** How many cells across and down the middle of a cell is from that of the first, or of a [big][isBig] bubble by the cell of its lower left quarter. */
    fun middle(at: Int, isBig: Boolean = false): Pair<Double, Double> {
        val half = if (isBig) 0.5 else 0.0

        return at % reels.size + half to at / reels.size - half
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
        private val make = screen.make
        val isBig: Boolean = screen.pays > 0 && screen.pays >= BIG * screen.bet
        val flights: List<Int> = run {
            // How far the middle of a cell, or of a big bubble, is from the horn, in cells as high as they are
            fun away(at: Int, isBig: Boolean = false) = screen.middle(at, isBig).let { (across, down) -> length((across - make.hornAcross) * WIDER, down - make.hornDown) }
            val farthest = away(0)

            screen.bubbles.flown.map { (at, isBig) -> FLIES.first + ((FLIES.last - FLIES.first) * away(at, isBig) / farthest).roundToInt() }
        }
        private val first = flights.maxOrNull()?.let { BLOWS + it + LANDED } ?: make.first
        val stops: List<Int> = screen.reels.indices.map { reel -> if (screen.isHurried) 0 else first + make.apart * reel + HELD * screen.held.count { it <= reel } }
        val stood: Int = stops.last() + SETTLES
        val wild: Int = stood + if (screen.bubbles.isBursting) BURSTS else 0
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

        /** Each cabinet's, as measured from IGT's films of it. */
        private val MAKES = mapOf(
            PrintedBoard.OCEAN_MAGIC to Make(hornAcross = 3.8, hornDown = 3.48, first = 1_480, apart = 250),
            PrintedBoard.OCEAN_MAGIC_GRAND to Make(hornAcross = 3.72, hornDown = 5.52, first = 1_100, apart = 350),
        )

        /** How much wider than high a cell is. */
        private const val WIDER = 1.5

        /** Where bubbles are blown, how long after the last of them lands the first reel stops, and how much longer a reel that is held takes. */
        const val LANDED = 800
        const val HELD = 2_600

        /** When the bubbles that the horn blows leave it, all at once, and how long one flies: beside the horn and to the farthest place from it, as in IGT's films and its game. */
        const val BLOWS = 2_000
        private val FLIES = 500..1_200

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
