package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * An electronic tower, whose smoked window is dark while its drum turns [from] one of its [STOPS] [to] another. Once it is there, one [picture]
 * of that stop may be lit, and up to two [digits] over it, while it plays a [tune]. It lies on its board, unless it [isOut], with its keys to the side that it
 * [faces]: so many quarters clockwise from the foot of the board as printed, which it is turned with.
 */
@Serializable
@SerialName("tower")
data class Tower(
    val from: Int = 0,
    val to: Int = from,
    val picture: TowerPicture? = null,
    val digits: String = "",
    val isFlashing: Boolean = false,
    val tune: TowerTune? = null,
    val isFast: Boolean = false,
    override val isOut: Boolean = false,
    val faces: Int = 0,
) : Prop {
    init {
        require(from in 0 until STOPS && to in 0 until STOPS && digits.length <= 2 && digits.all { it in '0'..'9' } && faces in 0..3) { "No tower shows $digits from $from to $to facing $faces" }
        require(picture == null || from == to && picture.stop == to) { "$picture cannot be lit from $from to $to" }
    }

    /** As it looks to whoever may not see what is lit: dark, and on its board. */
    val unlit: Tower get() = copy(picture = null, digits = "", isFlashing = false, isOut = false)

    override val millis get() = (to - from).mod(STOPS) * if (isFast) TURNS / 2 else TURNS

    /** As its motor is heard, each time for as long as it takes to the next stop. */
    override val hits get() = (0 until millis step TURNS).toList()

    override fun seenAlsoAs(other: Piece?): Tower = if (other == this) this else unlit

    companion object {
        /** The first of them has no pictures. */
        const val STOPS = 8

        /** How long the drum turns, always the same way, from one to the next. */
        const val TURNS = 440

        /** How long it takes to get up from its board, and to lie down there again. */
        const val GETS_UP = 640
        const val LIES_DOWN = 520

        /** How much larger the table grows, as the eye comes down to it, before all on it but its board is out of sight. */
        const val AWAY = 0.1f
    }
}

/** In the order they are on the drum, with three at each stop after the first, one over another. */
enum class TowerPicture {
    WARRIOR,
    FOOD,
    BEAST,
    SCOUT,
    HEALER,
    GOLD,
    GOLD_KEY,
    SILVER_KEY,
    BRASS_KEY,
    DRAGON,
    SWORD,
    PEGASUS,
    WIZARD,
    BAZAAR_CLOSED,
    KEY_MISSING,
    VICTORY,
    WARRIORS,
    BRIGANDS,
    CURSED,
    LOST,
    PLAGUE,
    ;

    val stop: Int get() = ordinal / 3 + 1

    /** As it is called where it is not drawn. */
    val word: String = capitalized(name).replace('_', ' ')
}

/** What the tower plays, for so many [millis] with the silence after it. */
enum class TowerTune(val millis: Int) {
    BEEP(50),
    TURN_OVER(360),
    DOOR_OPENS(4_000),
    // Only from an older host, which plays the door that shuts after the one that opens
    DOOR_SHUTS(3_950),
    DOOR_OPENS_AND_SHUTS(7_950),
    HORN(1_450),
    ROUND_WON(1_170),
    ROUND_LOST(1_650),
    DEATH_MARCH(3_230),
    DRAGON(1_100),
    DRAGON_SLAIN(2_720),
    FAILURE(1_920),
    PEGASUS(740),
    BAZAAR(3_370),
    SANCTUARY(2_450),
    FRONTIER(1_370),
    LOW_FOOD(1_750),
    SIEGE(3_160),
    THEME(4_780),
}
