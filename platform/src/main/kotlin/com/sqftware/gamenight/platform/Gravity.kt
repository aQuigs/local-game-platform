package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.Flow

/** Which way is up from this phone, as it feels it, to tilt what is on its screen by how it is held. */
interface Gravity {
    /**
     * Each time it changes, in the axes of the screen: to its right, to its top and out of it toward whoever looks, in any unit. The screen
     * keeps its way round while this is collected, or the axes would turn under the player's hand. Null where this phone cannot tell.
     */
    val up: Flow<Up>?

    data class Up(val x: Float, val y: Float, val z: Float)
}
