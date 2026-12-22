package com.sqftware.gamenight.table

import kotlin.math.ceil
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The reels of a slot machine in a [cabinet] with nothing on them but money, so that what they show is what they pay. Each turns down past the glass with its ring of
 * letters, of [rings] with one for each or one that all share, and stood at a place of that [from] before. Only the first so many are [played] for a [bet], with so many
 * [credits] left as they set off. They go through [spins], a first and any that this led to, the last of which [pays]: that is counted for so long as it
 * [counts], after they have rested as it [waits]. Then what they show may still grow, one after another, while it [grows]. With no spins, the machine stands as it was
 * left. One that [isAside] is a small one of another machine, which is not heard. All of that is in milliseconds.
 */
@Serializable
@SerialName("moneyReels")
data class MoneyReels(
    val cabinet: PrintedBoard,
    val rings: List<String>,
    val from: List<Int>,
    val played: Int,
    val bet: Int,
    val spins: List<ReelSpin> = emptyList(),
    val pays: Int = 0,
    val credits: Int = 0,
    val waits: Int = 0,
    val counts: Int = 0,
    val grows: Int = 0,
    val isAside: Boolean = false,
) : Prop {
    /** When all have stopped for good, and when what they pay is counted. */
    val rests: Int get() = spins.lastOrNull()?.rests ?: 0
    val done: Int get() = rests + waits + counts

    override val millis: Int get() = maxOf(done, rests + grows)

    override val hits get() = emptyList<Int>()

    override val countsWins get() = true

    /** What is on [reel] at a [place] of its ring, however far around. */
    fun letter(reel: Int, place: Int): Char = rings[reel % rings.size].let { it[place.mod(it.length)] }

    /** How it stands or goes after so many [millis]: the last of its spins to have set off by then, or before that, one in which nothing turns. */
    fun under(millis: Float): IndexedValue<ReelSpin> = spins.withIndex().lastOrNull { (_, spin) -> millis >= spin.from } ?: IndexedValue(-1, ReelSpin(from, from.map { ReelSpin.STANDS }))

    /** Whether what [reel] shows counts so many [millis] into a [spin]: once it has stopped, but a zero only behind another digit that has. */
    fun counts(spin: ReelSpin, reel: Int, millis: Float): Boolean {
        fun shows(each: Int) = if (each < played && spin.stops[each] <= millis) letter(each, spin.at[each]) else BLANK

        return shows(reel) != BLANK && (0..reel).any { shows(it) in WORTHS }
    }

    /** The letters in sight on [reel] of a [GREEN_MACHINE][PrintedBoard.GREEN_MACHINE] from this [place] down. */
    fun column(reel: Int, place: Int): String = String(CharArray(ROWS) { letter(reel, place + it) })

    /** How much of what it pays is counted after so many [millis]. */
    fun counted(millis: Float): Int = if (millis >= done) pays else ceil(pays * ((millis - rests - waits) / counts).coerceAtLeast(0f)).toInt()

    companion object {
        /** A place with nothing on it, and what each other letter is worth. Of zeros there are `0` and `Z`, which is two of them, worth nothing themselves. */
        const val BLANK = '-'
        val WORTHS = mapOf('1' to 1, '2' to 2, '5' to 5, 'T' to 10, 'W' to 20, 'F' to 50, 'H' to 100, 'D' to 500, 'M' to 1_000)

        /** How many places of a reel are in sight on a Green Machine, and how often another of the bills there grows. */
        const val ROWS = 3
        const val GROWS_EVERY = 1_700
    }
}

/**
 * One spin of some [MoneyReels], which sets off [from] a time: the place [at] which each reel stands after it, and when each [stops], or [STANDS] for one that does not
 * turn in it. One that [isRed] is in red light.
 */
@Serializable
@SerialName("ReelSpin")
data class ReelSpin(val at: List<Int>, val stops: List<Int>, val from: Int = 0, val isRed: Boolean = false) {
    val rests: Int get() = stops.max().coerceAtLeast(0)

    companion object {
        const val STANDS = -1
    }
}
