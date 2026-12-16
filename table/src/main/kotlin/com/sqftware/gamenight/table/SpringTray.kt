package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A knobbed disc of painted wood, whose size alone says its color. */
@Serializable
@SerialName("disc")
data class Disc(val size: DiscSize) : Piece

/** From the smallest up, with each one's radius as a [SpringTray.Spot] is measured. */
enum class DiscSize(val radius: Int, val dye: Dye) {
    SMALL(1000, Dye.YELLOW),
    MEDIUM(1250, Dye.BLUE),
    LARGE(1600, Dye.RED),
}

/**
 * A wooden tray whose bar, pushed along it by a coil spring, presses the [discs] against its far wall, as seen from the end the spring is at.
 * Each disc is always in the same place in the list, which is null once it has left the tray, and those still in it follow the tray in its
 * pile, in that order. The bar's face is so far [bar] from the far wall. [held] is the place of one that was touched and found held tight,
 * and [popped] are those that the bar's last jump sent flying out, from where they lay.
 */
@Serializable
@SerialName("springTray")
data class SpringTray(val discs: List<Spot?>, val bar: Int, val held: Int? = null, val popped: List<Spot> = emptyList()) : Piece {
    /** Where the disc at [place] is in the tray's pile. */
    fun position(place: Int): Int = 1 + discs.subList(0, place).count { it != null }

    /** In thousandths of a small disc's radius: from the left wall, and from the far wall. */
    @Serializable
    data class Spot(val size: DiscSize, val x: Int, val y: Int)

    companion object {
        /** Between the side walls, and from the far wall to the bar pulled back, as a [Spot] is measured. */
        const val WIDTH = 23700
        const val PULLED = 31800

        /** A mark of the ruler: a bar that jumps so far or more springs the trap. */
        const val TICK = 806
    }
}
