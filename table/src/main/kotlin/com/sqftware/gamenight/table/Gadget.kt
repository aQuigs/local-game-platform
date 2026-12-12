package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a hand does to a part of a [Gadget]. To shake is done to all of it. */
enum class Control { PRESS, TWIST, PULL, FLICK, SHAKE }

/** Something to hold, with [parts] that each answer to a hand in a way of their own. */
@Serializable
@SerialName("gadget")
data class Gadget(val parts: List<Part>) : Piece {
    /** Where its [control] is touched, in thousandths of the gadget's height from its top left corner. Using it makes the [Move.Say] of its [word]. */
    @Serializable
    @SerialName("gadgetPart")
    data class Part(val control: Control, val word: String, val x: Int, val y: Int, val width: Int, val height: Int)
}
