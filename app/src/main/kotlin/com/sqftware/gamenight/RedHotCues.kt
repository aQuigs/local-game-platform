package com.sqftware.gamenight

import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.MoneyCue
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.MoneyReels.Companion.BONUS
import com.sqftware.gamenight.table.MoneyReels.Companion.WILD

// All of this is in `money.js` too: a change to one is a change to both. Times are in milliseconds, as in films of the real one

/**
 * How long after its reels set off how much a free game pays bursts out, when the tune of those starts, and the fire of them once they are won, how long both go on for want of more, and how
 * long the fire does while its player has not started them.
 */
private const val TIMES = 150
private const val FREE_TUNE_AT = 500
private const val FIRE_AT = 1_700
private const val LINGERS = 2_000
private const val WAITS_ON = 60_000

/** How long the tune of the reels goes on after a spin sets off, and how soon it then fades, or as free games are won, and what goes on in those once they are over. */
private const val TUNES_FOR = 15_000
private const val TUNE_FADES = 3_000
private const val WON_FADES = 600
private const val OVER_FADES = 300

private val STOPPED = listOf(MoneyCue.REDHOT_STOPPED_1, MoneyCue.REDHOT_STOPPED_2, MoneyCue.REDHOT_STOPPED_3)
private val BONUSES = listOf(MoneyCue.REDHOT_BONUS_1, MoneyCue.REDHOT_BONUS_2, MoneyCue.REDHOT_BONUS_3)
private val WILDS = listOf(MoneyCue.REDHOT_WILD_1, MoneyCue.REDHOT_WILD_2, MoneyCue.REDHOT_WILD_3)

/** What Triple Red Hot 7s is heard with: each reel that stops, on a bonus after one on all before it, or on a wild that wins, or what it tells of its free games. */
internal val MoneyReels.redHotHeard: List<Pair<Heard, Int>> get() {
    val free = free
    val spin = spins.singleOrNull() ?: return listOfNotNull(free?.let { (if (it.isOver) MoneyCue.REDHOT_TOLD else MoneyCue.REDHOT_WON) to 0 })

    val columns = spin.at.mapIndexed(::column)
    val stops = spin.turning.flatMap { reel ->
        val isBonus = columns.take(reel + 1).all { BONUS in it }
        val isWild = lines.any { columns[reel][it.rows[reel].digitToInt()] == WILD }

        listOfNotNull(STOPPED[reel], BONUSES[reel].takeIf { isBonus }, MoneyCue.REDHOT_BELL.takeIf { isBonus && reel == columns.lastIndex }, WILDS[reel].takeIf { isWild }).map { it to spin.stops[reel] }
    }
    // One whose reels were stopped has been heard to set off
    val setsOff = when {
        rests == 0 -> emptyList()
        free == null -> listOf(MoneyCue.REDHOT_PRESSED to 0)
        else -> listOfNotNull((MoneyCue.REDHOT_START to 0).takeIf { spin.from > 0 }, MoneyCue.REDHOT_TIMES to spin.from + TIMES)
    }

    return setsOff + stops + listOfNotNull((MoneyCue.REDHOT_COUNTED to done).takeIf { pays > 0 })
}

/** What it keeps going. */
internal val MoneyReels.redHotKept: List<Kept> get() {
    val free = free
    val spin = spins.singleOrNull()
    val played = if (spin == null) emptyList() else listOfNotNull(
        Kept(MoneyCue.REDHOT_HELD, spin.stops[1].coerceAtLeast(0), rests, AT_ONCE).takeIf { isHeld },
        Kept(MoneyCue.REDHOT_COUNTING, rests + waits, done, AT_ONCE).takeIf { pays > 0 },
    )

    return when {
        free == null -> if (spin == null) emptyList() else listOf(Kept(MoneyCue.REDHOT_TUNE, 0, TUNES_FOR, TUNE_FADES), Kept(MoneyCue.REDHOT_TURNING, 0, rests, AT_ONCE)) + played
        free.played == 0 -> listOf(Kept(MoneyCue.REDHOT_TUNE, 0, 1, WON_FADES), Kept(MoneyCue.REDHOT_FIRE, FIRE_AT, WAITS_ON, WON_FADES))
        free.isOver -> listOf(MoneyCue.REDHOT_FREE_TUNE, MoneyCue.REDHOT_FIRE).map { Kept(it, 0, 1, OVER_FADES) }
        else -> listOf(
            Kept(MoneyCue.REDHOT_FIRE, 0, millis + LINGERS, WON_FADES),
            Kept(MoneyCue.REDHOT_FREE_TUNE, if ((spin?.from ?: 0) > 0) FREE_TUNE_AT else 0, millis + LINGERS, WON_FADES),
        ) + played
    }
}
