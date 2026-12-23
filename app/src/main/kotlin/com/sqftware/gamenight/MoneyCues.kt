package com.sqftware.gamenight

import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.MoneyCue
import com.sqftware.gamenight.platform.OceanCue
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.MoneyReels.Companion.ROWS
import com.sqftware.gamenight.table.MoneyReels.Companion.WORTHS
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.ReelSpin

// All of this is in `money.js` too: a change to one is a change to both. Times are in milliseconds, as in films of the real ones

/** On a Cash Machine: how long after a stop it is heard to wait for another, or has the others spin again, and how long a 10 is heard that nothing is awaited after. */
private const val WAITING = 225
private const val ALARMS = 430
private const val TEN = 900

/** How soon each of these fades: what is cut off by a stop or a count, the turning of its reels, and a 10. */
internal const val AT_ONCE = 60
private const val SOON = 150
private const val SLOWLY = 350

private val DIGITS = mapOf('1' to MoneyCue.CASH_ONE, '2' to MoneyCue.CASH_TWO, '5' to MoneyCue.CASH_FIVE, '0' to MoneyCue.CASH_ZERO, 'Z' to MoneyCue.CASH_ZERO)

/** What a win of up to so much is counted to. One of more than the [MOST] goes on after so [long][LONGEST] with a part of that over and over. */
private val COUNTED = listOf(
    2 to MoneyCue.CASH_WIN_2, 5 to MoneyCue.CASH_WIN_5, 15 to MoneyCue.CASH_WIN_15, 20 to MoneyCue.CASH_WIN_20,
    25 to MoneyCue.CASH_WIN_25, 99 to MoneyCue.CASH_WIN_99, 199 to MoneyCue.CASH_WIN_199,
)
private const val MOST = 499
private const val LONGEST = 9_200

/** The most that is only heard to be won, and not to be counted up to its end. */
private const val AT_A_GLANCE = 20

/** On a Green Machine: when its tune starts, how long before a reel stops that is heard, and how long after its reels rest a count starts and ends. */
private const val TUNE_AT = 63
private const val AHEAD = 15
private const val COUNTS_AT = 23
private const val ENDS_AT = 15
private val TUNES = listOf(MoneyCue.GREEN_TUNE_1, MoneyCue.GREEN_TUNE_2, MoneyCue.GREEN_TUNE_3, MoneyCue.GREEN_TUNE_4)

/**
 * What a machine is [heard] with as its reels set off, what those keep [going][kept], and what as it is [set] to another bet. What it is [called] starts the name of each
 * of its own.
 */
private class MoneySound(val called: String, val heard: MoneyReels.() -> List<Pair<Heard, Int>>, val kept: MoneyReels.() -> List<Kept>, val set: Heard = OceanCue.PRESSED) {
    val all: List<Heard> = MoneyCue.entries.filter { it.name.startsWith(called) } + set
}

private val machines = mapOf(
    PrintedBoard.CASH_MACHINE to MoneySound("CASH", { cashHeard }, { cashKept }),
    PrintedBoard.GREEN_MACHINE to MoneySound("GREEN", { greenHeard }, { greenKept }),
    PrintedBoard.TRIPLE_RED_HOT to MoneySound("REDHOT", { redHotHeard }, { redHotKept }, set = MoneyCue.REDHOT_SET),
)
private val MoneyReels.sound get() = machines.getValue(cabinet)

/** All that a machine may be heard with. */
internal val MoneyReels.machineSounds: List<Heard> get() = sound.all

/** What the reels of a machine are heard with as they set off, but for what is [kept] going. */
internal val MoneyReels.heard: List<Pair<Heard, Int>> get() = if (isAside) emptyList() else sound.heard(this)

/** What they keep going as they set off, some of which is over before it would start, as once they are stopped. */
internal val MoneyReels.kept: List<Kept> get() = if (isAside) emptyList() else sound.kept(this)

/** What is heard of a machine as it is set to another bet. */
internal fun MoneyReels.set(then: MoneyReels): List<Pair<Heard, Int>> = if (isAside || spins.isNotEmpty() || bet == then.bet || from != then.places) emptyList() else listOf(sound.set to 0)

/** The reels that turn in it. */
internal val ReelSpin.turning get() = stops.indices.filter { stops[it] != ReelSpin.STANDS }

private val MoneyReels.cashHeard: List<Pair<Heard, Int>> get() = spins.flatMap { spin ->
    spin.turning.flatMap { reel ->
        val stop = spin.stops[reel]

        listOfNotNull(MoneyCue.CASH_STOPPED to stop, DIGITS[letter(reel, spin.at[reel])]?.takeIf { counts(spin, reel, stop.toFloat()) }?.let { it to stop })
    }
} + listOfNotNull((MoneyCue.CASH_COUNTED to done).takeIf { pays > AT_A_GLANCE })

private val MoneyReels.greenHeard: List<Pair<Heard, Int>> get() = listOfNotNull((MoneyCue.GREEN_PRESSED to 0).takeIf { rests > 0 }) + spins.flatMap { spin ->
    spin.turning.map { reel -> landed(column(reel, spin.at[reel]).maxOf { WORTHS[it] ?: 0 }) to (spin.stops[reel] - AHEAD).coerceAtLeast(0) }
} + listOfNotNull((MoneyCue.GREEN_COUNTED to done + ENDS_AT).takeIf { pays > 0 })

private fun landed(most: Int) = when {
    most == 0 -> MoneyCue.GREEN_STOPPED
    most <= 5 -> MoneyCue.GREEN_SMALL
    most <= 20 -> MoneyCue.GREEN_MIDDLE
    else -> MoneyCue.GREEN_LARGE
}

private val MoneyReels.cashKept: List<Kept> get() {
    if (pays == 0) return spins.flatMapIndexed(::turning)

    val counts = rests + waits
    val tune = COUNTED.firstOrNull { (most) -> pays <= most }?.second ?: MoneyCue.CASH_WIN_499
    val ends = if (pays > MOST) counts + LONGEST else done

    return spins.flatMapIndexed(::turning) + Kept(tune, counts, ends, AT_ONCE) + Kept(MoneyCue.CASH_WIN_ON, ends, done, AT_ONCE)
}

private val MoneyReels.greenKept: List<Kept> get() =
    listOf(Kept(TUNES[from.sum() % TUNES.size], TUNE_AT, rests, AT_ONCE), Kept(MoneyCue.GREEN_COUNTING, rests + COUNTS_AT, done, AT_ONCE))

/** What goes on in [spin], the one [at] this place among those of a Cash Machine, until its last reel stops. */
private fun MoneyReels.turning(at: Int, spin: ReelSpin): List<Kept> {
    val isTwo = at == 0 && letter(0, spin.at[0]) != 'T' && (0..1).all { counts(spin, it, spin.stops[1].toFloat()) }
    val ten = spin.turning.firstOrNull { letter(it, spin.at[it]) == 'T' }?.let(spin.stops::get)

    return listOfNotNull(
        Kept(MoneyCue.CASH_TURNING, 0, spin.rests, SOON).takeIf { at == 0 },
        Kept(MoneyCue.CASH_WAITING, spin.stops[1] + WAITING, spin.rests, AT_ONCE).takeIf { isTwo },
        if (at == 0) null else Kept(if (spin.isRed) MoneyCue.CASH_RED else MoneyCue.CASH_ZEROS, spins[at - 1].rests + ALARMS, spin.rests, AT_ONCE),
        ten?.let { if (it < spin.rests) Kept(MoneyCue.CASH_TEN, it, spin.rests, AT_ONCE) else Kept(MoneyCue.CASH_TEN, it, it + TEN, SLOWLY) },
    )
}
