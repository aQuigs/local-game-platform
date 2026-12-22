package com.sqftware.gamenight

import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.OceanCue
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.SlotScreen.Companion.SHOWN

/** A sound kept going, as `keep` has it, from so many milliseconds into what sets it off [until] so many, or until that is set off again, unless it then starts again at once. */
internal data class Kept(val heard: Heard, val from: Int, val until: Int)

// When, in milliseconds: a press is heard after it is pressed, the horn after it is pressed, a reel after it stops and what it stopped on after that, a reel that is held
// for how long, and bubbles that burst after all have stood still. As in IGT's films
private const val PRESSES = 90
private const val HORN = 300
private const val CLICKS = 60
private const val LANDS = 390
private const val RISES = 2_100
private const val BURSTS = 180

/**
 * How many bubbles the horn blows, big ones too, for it to sound longer, and longer again, as IGT's own game has it, and how long each horn sounds before it fades, as
 * its recording.
 */
private const val SOME = 3
private const val MANY = 5
private val SOUNDS = mapOf(OceanCue.HORN_FEW to 3_600, OceanCue.HORN_SOME to 3_490, OceanCue.HORN_MANY to 6_190)

/** How long the tune of the reels goes on after they are done, and that of picking while its player has not picked. */
private const val LINGERS = 2_000
private const val PICKS = 60_000

/**
 * What the screen of a machine is heard with as it sets off, as `slotHeard` in `reels.js` has it, but for what is [kept] going, and a bubble picked, which its face has
 * heard at the tap. Not where it [isAside][SlotScreen.isAside].
 */
internal val SlotScreen.heard: List<Pair<Heard, Int>> get() {
    val bonus = bonus
    val times = times

    return when {
        isAside || isStill -> emptyList()
        bonus != null -> listOfNotNull((OceanCue.OPENED to 0).takeIf { bonus.popped.isEmpty() }, (OceanCue.SPLASH to SHOWN).takeIf { bonus.isOver })
        times == null -> listOf(OceanCue.CHORD to 0)
        else -> listOfNotNull((OceanCue.PRESSED to 0).takeIf { free == null || isHurried }) +
            times.stops.distinct().map { OceanCue.STOPPED to it + CLICKS } +
            land.filter { it + 1 !in held && !(it == reels.lastIndex && lit.isNotEmpty()) }.map { OceanCue.CHEST to times.stops[it] + LANDS }.distinct() +
            listOfNotNull(
                (OceanCue.BURST to times.stood + BURSTS).takeIf { isBursting },
                (OceanCue.WILD to times.wild).takeIf { wilds.isNotEmpty() && !isBursting },
                (OceanCue.CHORD to times.wild).takeIf { times.isBig || lit.isNotEmpty() },
                (OceanCue.SPLASH to times.pays).takeIf { times.isBig },
                (OceanCue.COUNTED to times.done).takeIf { pays > 0 },
            )
    }
}

/** What it keeps going as it sets off, as `slotKept` in `reels.js` has it. */
internal val SlotScreen.kept: List<Kept> get() {
    val times = times
    val tune = if (free != null || bonus != null) OceanCue.FREE_TUNE else OceanCue.TUNE

    return when {
        isAside || isStill -> emptyList()
        times == null -> listOf(Kept(tune, 0, if (bonus == null) SHOWN + LINGERS else PICKS))
        else -> listOf(Kept(tune, 0, times.done + LINGERS)) +
            listOfNotNull(hornCue?.let { Kept(it, HORN, HORN + SOUNDS.getValue(it)) }, Kept(OceanCue.COUNTING, times.pays, times.done).takeIf { pays > 0 }) +
            held.filter { !isHurried }.map { Kept(OceanCue.HELD, times.stops[it - 1] + LANDS, times.stops[it - 1] + LANDS + RISES) }
    }
}

private val SlotScreen.isBursting get() = bubbles.bursts.isNotEmpty() || bubbles.big.bursts.isNotEmpty()

private val SlotScreen.hornCue get() = (bubbles.blown.size + bubbles.big.blown.size).let { blown ->
    when {
        blown == 0 || isHurried -> null
        blown >= MANY -> OceanCue.HORN_MANY
        blown >= SOME -> OceanCue.HORN_SOME
        else -> OceanCue.HORN_FEW
    }
}

/** What is heard of the screen of a machine as it is set to another bet, as `slotSet` in `reels.js` has it: its key, and Bubble Boost when that is turned on. */
internal fun SlotScreen.set(then: SlotScreen): List<Pair<Heard, Int>> = when {
    isAside || !isStill || reels.map { it.window } != then.reels.map { it.window } || bet == then.bet && bubbles.isBoosted == then.bubbles.isBoosted -> emptyList()
    else -> listOf(OceanCue.PRESSED to 0) + listOfNotNull((OceanCue.BOOSTED to PRESSES).takeIf { bubbles.isBoosted && !then.bubbles.isBoosted })
}
