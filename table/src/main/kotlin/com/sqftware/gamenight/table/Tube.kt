package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.sin
import kotlin.math.PI
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A clear tube of [dye] that stands in a round base, whose four [sides] are the trays of those seats, if anyone's, clockwise as seen from
 * above. The [marbles] in it lie on the [Stick]s of the same pile, and those that have fallen are in the trays. Each is always in the same place in the list.
 * One [hits] something so many milliseconds after they set off for where they are here.
 */
@Serializable
@SerialName("tube")
data class Tube(val marbles: List<Ball>, val sides: List<Seat?>, val dye: Dye, val hits: List<Int> = emptyList()) : Piece {
    /** In hundredths of a marble's radius: to the right of the tube's middle and away from it, as seen from the first side, and up from where its holes start. */
    @Serializable
    data class Ball(val x: Int, val y: Int, val z: Int, override val turned: List<Int> = Spun.MADE, override val spin: List<Int> = Spun.STILL) : Spun

    companion object {
        /** How high one is at least that has yet to go in, and one on the floor of a tray, in a marble's radii. */
        const val TOP = 24
        const val FLOOR = -10.8

        /** The cat's eyes that go in it, of which each marble has one by its place in the list. */
        val LOOKS = listOf(
            MarbleLook(0x95CA9C, 0x4AA356, 0x249133, isClear = true),
            MarbleLook(0xC3D798, 0xEFD146, 0xEEC920, isClear = true),
            MarbleLook(0xC3B997, 0xEF6844, 0xEE491D, isClear = true),
            MarbleLook(0x94B7BD, 0x4662CB, 0x2042C2, isClear = true),
            MarbleLook(0xA3D2C6, 0x7BC1E9, 0x61B6E6, isClear = true),
        )

        /**
         * What turns the picture of a purple tube into one of another plastic: how much red, green, blue, opacity and light goes into each of the first four. Found
         * by least squares from all three as tools/kerplunk.html models them, with no opacity out of nothing, which would show around the tube.
         */
        val PLASTICS = mapOf(
            Dye.BLUE to listOf(0.211, 1.009, -0.235, 0.005, -0.9, 0.399, 0.487, 0.16, 0.004, -6.6, -0.041, 0.054, 1.015, -0.001, -4.7, 0.004, 0.076, -0.065, 0.978, 0.0),
            Dye.YELLOW to listOf(1.092, -0.262, 0.284, 0.031, -22.1, 0.559, 0.201, 0.367, 0.02, -21.2, -1.183, 1.568, 0.644, 0.0, -9.0, 0.036, 0.191, -0.172, 0.929, 0.0),
        )
    }
}

/** A stick through a [Tube], in at one hole and out [to] another, that has been drawn so far [out] on that side, in hundredths of a marble's radius. */
@Serializable
@SerialName("stick")
data class Stick(val from: Hole, val to: Hole, val dye: Dye, val out: Int = 0) : Piece {
    /** So many columns counterclockwise from the right, and so many rows up. */
    @Serializable
    data class Hole(val column: Int, val row: Int) {
        private val angle get() = column * 2 * PI / COLUMNS

        // Where it is, in a marble's radii, as a marble's place is measured
        val x: Double get() = cos(angle) * RADIUS
        val y: Double get() = sin(angle) * RADIUS
        val z: Double get() = 0.6 + row * 0.95
    }

    companion object {
        const val COLUMNS = 40
        const val ROWS = 5

        /** Of the tube, inside, and of a stick, and how long that is to either side of its middle, all in a marble's radii. */
        const val RADIUS = 5.3
        const val THICK = 0.19
        const val HALF = 11.5
    }
}
