package com.sqftware.gamenight.table

/** What a [PoolCue] is used on, whether a table with balls or a board with rings: all that a hand can do with one there, which the rules and both screens go by. */
interface CueTable {
    /** Of the shot, from 0 as the cue strikes. */
    val tick: Int

    /** Whether it is shown where the cue points, and how much of a push off its line counts, in hundredths. */
    val hasLine: Boolean
    val strays: Int

    /** Whether whoever has the cue may put down what it strikes. */
    val isInHand: Boolean

    /** The place nearest [at] where that may be put down, or [at] itself where it may not. */
    fun holding(at: Vector): Vector

    /** The cue as near to how it is to be held [now] as it may be, which [was] held so before. */
    fun turned(was: PoolCue, now: PoolCue): PoolCue

    /** What is struck meets first as it goes the way of [cue]: where it is then, and the number of what it meets, or null for the side. */
    fun sighted(cue: PoolCue): Pair<Vector, Int?>

    /** The [cue] as it strikes [fast], and so many radians clockwise [astray] of where it was aimed. */
    fun struck(cue: PoolCue, fast: Int = cue.fast, astray: Double = 0.0): PoolCue

    /** Where the tip of the [cue] is, held over all that is behind what it strikes and drawn back [by] so many meters, and which way its butt is from there, one long. */
    fun stick(cue: PoolCue, by: Double): Pair<Vector3, Vector3>
}
