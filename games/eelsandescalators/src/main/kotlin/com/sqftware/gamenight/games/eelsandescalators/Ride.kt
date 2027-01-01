package com.sqftware.gamenight.games.eelsandescalators

import kotlinx.serialization.Serializable

/** How long most of them are from end to end, in tenths of the board's cells, and how far past the middle of a square both ends together can be, and still be in theirs. */
private const val LONG = 680
private const val ROOM = 150

/** What lies on the board and takes a pawn from one of its ends to the other. */
enum class Ride(val title: String, val isEel: Boolean = true, internal val long: Int = LONG) {
    FIRST_ESCALATOR("Escalator", isEel = false),
    SECOND_ESCALATOR("Escalator", isEel = false),
    THIRD_ESCALATOR("Escalator", isEel = false),
    FIRST_EEL("Eel"),
    SECOND_EEL("Eel"),
    THIRD_EEL("Eel"),
    FOURTH_EEL("Eel"),

    /** Its tail lies on a square and its mouth in the blue beside it, so it leads nowhere. */
    YOU_LOSE("“You Lose” Eel"),
    LONG_EEL("Long Eel", long = 960),
    ;

    /** What of it lies on the square that it is entered at. */
    internal val entrance: String get() = if (this == YOU_LOSE) "tail" else if (isEel) "mouth" else "foot"

    /** The squares that it can lead to from this [entry]: down the path for an eel, and up for an escalator. */
    internal fun exits(entry: Int): List<Int> = ends.getValue(this)[entry - 1]

    /** The squares that it can be entered at, whatever else lies there. */
    internal val squares: List<Int> get() = SQUARES.filter { this == YOU_LOSE || exits(it).isNotEmpty() }

    private companion object {
        val ends: Map<Ride, List<List<Int>>> = entries.associateWith { ride ->
            SQUARES.map { entry -> SQUARES.filter { exit -> ride != YOU_LOSE && (exit < entry) == ride.isEel && (middle(exit) - middle(entry)).let { it dot it } in ride.reach } }
        }

        val Ride.reach get() = ((long - ROOM) * (long - ROOM)).toDouble()..((long + ROOM) * (long + ROOM)).toDouble()
    }
}

/** A [ride] as it lies, from its [entry], which is an eel's mouth or an escalator's foot, to its [exit]. The “You Lose” Eel has none. */
@Serializable
data class Laid(val ride: Ride, val entry: Int, val exit: Int? = null) {
    /** With its entry on another of its squares, and as nearly the way it lay as it can. */
    fun at(entry: Int): Laid {
        if (exit == null) return copy(entry = entry)
        val way = middle(exit) - middle(this.entry)

        return copy(entry = entry, exit = ride.exits(entry).minBy { to -> (middle(to) - middle(entry) - way).let { it dot it } })
    }

    companion object {
        /** With its entry there, whichever way its exit is, for its player to turn. */
        fun of(ride: Ride, entry: Int): Laid = Laid(ride, entry, ride.exits(entry).firstOrNull())
    }
}
