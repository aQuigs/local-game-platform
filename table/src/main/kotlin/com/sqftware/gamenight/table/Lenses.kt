package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Simon's four lenses of [DYES], around a middle with a [START] button, each lit from under with a tone of its own. Its buttons are the lenses, by their
 * place in [DYES], and [START]. From when it is shown, its [signals] light one after another, each for so many milliseconds [on] and dark for so many
 * [off] before the next, and so do the [presses] that are new, the last of so many [pressed] in all. From when it starts [isBuzzing], a buzz is heard,
 * whether it lights anything or not, in place of the tones of what it lights.
 */
@Serializable
@SerialName("lenses")
data class Lenses(
    val signals: List<Int> = emptyList(),
    val on: Int = 0,
    val off: Int = 0,
    val presses: List<Press> = emptyList(),
    val pressed: Int = 0,
    val isBuzzing: Boolean = false,
) : Piece {
    /** A [lens] that [seat] pressed. */
    @Serializable
    @SerialName("LensPress")
    data class Press(val lens: Int, val seat: Seat)

    /** A [lens] lit [from] and [until] so many milliseconds after it is shown. */
    data class Lit(val lens: Int, val from: Int, val until: Int)

    /** How long its signals take to light, from when it is shown. */
    val millis: Int get() = signals.size * (on + off) - off

    /**
     * What lights once this is shown in place of [before], while what that lit goes on, one after another: its signals where anything but its presses
     * is new, and its presses made since, but those of seats [here], which lit as they were made. Nothing where nothing was shown before.
     */
    fun lit(before: Lenses?, here: Set<Seat> = emptySet()): List<Lit> {
        if (before == null) return emptyList()

        val replays = signals != before.signals || on != before.on || off != before.off || isBuzzing != before.isBuzzing
        val signaled = if (replays) signals.map { it to null } else emptyList()
        val fresh = presses.takeLast((pressed - before.pressed).coerceIn(0, presses.size)).map { it.lens to it.seat }

        return (signaled + fresh).mapIndexedNotNull { at, (lens, seat) -> Lit(lens, at * (on + off), at * (on + off) + on).takeIf { seat !in here } }
    }

    companion object {
        /** The lenses as the toy has them, left to right and then top to bottom, which is also from the lowest tone to the highest. */
        val DYES = listOf(Dye.GREEN, Dye.RED, Dye.YELLOW, Dye.BLUE)
        const val START = 4
    }
}
