package com.sqftware.gamenight.table

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A ring painted in the middle of a square court that has a low wooden border, and the [marbles] on it. Shots start from the ring's line,
 * from so far around it clockwise from the north, as [Move.Shoot.from] says, and two lines across the court touch the ring at the north and
 * the south. [shooting] is the seat whose shot it is, where one seat's is. [strikes] counts how often two marbles have been heard to hit each other,
 * and [knocks] how often one has been heard to hit the border.
 */
@Serializable
@SerialName("ring")
data class Ring(val marbles: List<Marble>, val shooting: Seat? = null, val strikes: Int = 0, val knocks: Int = 0) : Piece {
    /** The marble that is no one's in the ring nearest [at]. */
    fun nearestTo(at: Vector): Marble? = marbles.filter { it.seat == null && it.at.length < RING }.minByOrNull { (it.at - at).length }

    /**
     * A marble where it lies, in tenths of a millimeter east and north of the middle of the ring, and the [seat] whose shooter it is, if anyone's.
     * Until what a shooter set rolling has stopped, it says where it was [shot] from, for every screen to look along that, and whether it
     * [isRolling], for every screen to keep it in sight. Its [number] is its own all game, unlike its place among the others, which changes as
     * others are picked up, so every screen shows it turned the same way.
     */
    @Serializable
    @SerialName("RingMarble")
    data class Marble(val x: Int, val y: Int, val seat: Seat? = null, val shot: Shot? = null, val number: Int = 0, val isRolling: Boolean = false) {
        /** In meters. */
        val at: Vector get() = Vector(x.toDouble() / FINE, y.toDouble() / FINE)
    }

    /** Where a marble was shot from, as it lies, and [toward] which way, in tenths of a degree clockwise from the north. */
    @Serializable
    @SerialName("RingShot")
    data class Shot(val x: Int, val y: Int, val toward: Int) {
        val at: Vector get() = Vector(x.toDouble() / FINE, y.toDouble() / FINE)
    }

    companion object {
        // All in meters
        /** Of the ring, and of the court within its border, from the middle. */
        const val RING = 1.524
        const val COURT = 1.8288

        /** Of a marble that is no one's, and of a shooter. */
        const val TARGET = 0.0079375
        const val SHOOTER = 0.009525

        /** As many as there are of a meter where a marble lies. */
        const val FINE = 10_000

        /** Where a shot [from] so far along the line starts: just outside the ring, so far around it clockwise from the north. */
        fun onLine(from: Int): Vector = (from * 2 * PI / Move.Shoot.ALONG).let { Vector(sin(it), cos(it)) } * (RING + SHOOTER)
    }
}
