package com.sqftware.gamenight.table

/**
 * How a tower of blocks feels under a finger, all in one place to be changed after it was tried: a change to one is a change to the page's feel.js
 * too. Lengths are in millimeters, forces in thousandths of a newton, and there are 60 ticks to a second.
 */
object Feel {
    /** How much of what presses on wood holds it before it slides, and drags at it once it does. */
    const val HOLDS = 0.42
    const val RUBS = 0.3

    /** How hard a finger pushes or draws a block at most. */
    const val PUSH = 3500.0

    /** How deep a tap presses, for how many ticks, and how hard at most. */
    const val TAP = 3.0
    const val TAP_TICKS = 5
    const val TAP_PUSH = 600.0

    /** How much farther than the finger a block goes at most, to be out before the finger is at the edge of the screen. */
    const val GEARS = 2.0

    /** How near that edge, in dp, a finger is at it, and how fast a block then comes on while the finger rests there, each second. */
    const val BRINK = 12
    const val CREEP = 60.0

    /** What of the way across a block a crooked finger draws it aside, how far at most, and what of the way to the finger it goes in a tick. */
    const val ASIDE = 0.35
    const val ASIDE_MOST = 6.0
    const val FOLLOWS = 0.45

    /** How far past what is over and under it a block is, by its long side or across, when the hand draws it out the rest of the way: less than nothing while it is still under. */
    const val FREE_ALONG = -12.0
    const val FREE_ACROSS = -4.0
}
