package com.sqftware.gamenight.games.mousetrap

/** What a space of the board has its mouse's player do, once that mouse has landed there by its own roll. */
internal sealed interface Space {
    /** Adds so many [parts] to the trap and takes as many cheeses, where the number of [players] still in the game is on it. */
    data class Build(val players: IntRange = 2..4, val parts: Int = 1) : Space

    /** Takes so many cheeses, or loses them where it is less than none. */
    data class Cheese(val pieces: Int) : Space

    /** Goes on to another space, and does nothing there. */
    data class Go(val to: Int) : Space

    /** Takes cheese from the rival who has the most. */
    data object Rob : Space

    data object Crank : Space

    /** Where nobody can move a mouse but its own player. */
    data object Safe : Space

    data object Nothing : Space
}

/** The spaces in the loop at the end of the track, which is gone around until one mouse is left. */
internal const val SAFE = 44
internal const val CRANK = 46
internal const val WHEEL = 49

/** The dog's bone, where nothing happens but that a dog may send a mouse back to it. */
private const val BONE = 21

/** The spaces of the board of 1994 in order, read from it. */
internal val TRACK: List<Space> = run {
    val (two, twos, all) = listOf(2..2, 2..3, 2..4).map { Space.Build(it) }
    val pair = Space.Build(parts = 2)

    listOf(
        Space.Nothing, two, Space.Cheese(2), all, two, Space.Go(3), all, Space.Cheese(1), all, twos,
        Space.Go(14), all, two, Space.Go(0), all, Space.Go(9), two, all, twos, two,
        all, Space.Nothing, all, two, Space.Cheese(-2), two, all, Space.Go(BONE), all, twos,
        Space.Go(WHEEL), two, all, Space.Go(29), two, all, twos, Space.Rob, all, Space.Cheese(-3),
        all, twos, Space.Go(36), two, Space.Safe, pair, Space.Crank, pair, Space.Cheese(2), Space.Cheese(2),
    )
}

/** The most that a die takes a mouse on. */
private const val FARTHEST = 6

/** All that a mouse may come to from a [space] by one roll, and that space. */
internal fun reach(space: Int): List<Int> = generateSequence(space, ::next).take(FARTHEST + 1).toList()

/** The space after this one. */
internal fun next(space: Int) = if (space == TRACK.lastIndex) SAFE else space + 1
