package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

/** What a card is played on. */
@Serializable
sealed interface Aim {
    @Serializable
    data class OfPlayer(val seat: Seat) : Aim

    /** A monster in the fight. */
    @Serializable
    data class OfFoe(val number: Int) : Aim

    /** The players in the fight, or whom they fight. */
    @Serializable
    data class OfSide(val isAgainst: Boolean) : Aim

    /** A card before a player, or to be laid there with it. */
    @Serializable
    data class OfCard(val copy: Copy) : Aim
}

/** Whom, or which monster, a card or an ability is for that is only for such. */
val Aim?.player: Seat get() = (this as Aim.OfPlayer).seat
val Aim?.foe: Int get() = (this as Aim.OfFoe).number

/** What a class lets its player do for cards that they discard. */
enum class Power(val trait: Trait, val word: String) {
    BERSERK(Trait.WARRIOR, "Go berserk"), TURNING(Trait.CLERIC, "Turn the undead"), BACKSTAB(Trait.THIEF, "Backstab"), THEFT(Trait.THIEF, "Steal"), CHARM(Trait.WIZARD, "Charm")
}

/** What a player does, that everything else comes of. */
@Serializable
sealed interface Deed {
    val by: Seat

    // Before the first turn

    @Serializable
    data class PicksSex(override val by: Seat, val sex: Trait) : Deed
    @Serializable
    data class SaysReady(override val by: Seat) : Deed
    @Serializable
    data class RollsToStart(override val by: Seat) : Deed

    // A turn

    /** Turns up the top Door, or as a Cleric may, the top discard instead. */
    @Serializable
    data class KicksDoor(override val by: Seat, val raises: Boolean = false) : Deed
    @Serializable
    data class LooksForTrouble(override val by: Seat, val monster: Copy) : Deed
    @Serializable
    data class Loots(override val by: Seat) : Deed

    /** Gives away cards that are too many, to whom they say next where that is null, or to the discards where nobody is to have them. */
    @Serializable
    data class Gives(override val by: Seat, val copy: Copy, val to: Seat?) : Deed
    @Serializable
    data class EndsTurn(override val by: Seat) : Deed

    // What lies before them

    @Serializable
    data class Lays(override val by: Seat, val copy: Copy) : Deed

    /** Puts an item to use in place of what is in its way, or sets it aside. */
    @Serializable
    data class Turns(override val by: Seat, val copy: Copy) : Deed

    /** Has their Hireling carry it. */
    @Serializable
    data class HandsOver(override val by: Seat, val copy: Copy) : Deed

    /** Is of a race or a class no longer. */
    @Serializable
    data class Drops(override val by: Seat, val copy: Copy) : Deed

    // Cards and abilities

    @Serializable
    data class Plays(override val by: Seat, val copy: Copy, val at: Aim? = null) : Deed
    @Serializable
    data class Uses(override val by: Seat, val power: Power, val copies: List<Copy>, val at: Aim? = null) : Deed

    // A fight

    /** Asks everyone for help, or does so no longer. */
    @Serializable
    data class AsksForHelp(override val by: Seat) : Deed

    /** Says what they would help for, or null for no. */
    @Serializable
    data class NamesPrice(override val by: Seat, val price: Price?) : Deed

    /** Has [helper] help, at their price, or where they [have no say][isCompelled] in it, for nothing. */
    @Serializable
    data class TakesHelp(override val by: Seat, val helper: Seat, val isCompelled: Boolean = false) : Deed

    /** Says that they have won, for the others to say OK to, or to wait. */
    @Serializable
    data class Claims(override val by: Seat) : Deed
    @Serializable
    data class SaysOkay(override val by: Seat) : Deed
    @Serializable
    data class Waits(override val by: Seat) : Deed

    /** Rids the fight of a monster by what its card says: by [paying] it, or for nothing. */
    @Serializable
    data class Dismisses(override val by: Seat, val foe: Int, val paying: Copy? = null) : Deed

    @Serializable
    data class Flees(override val by: Seat) : Deed

    /** Runs from a monster, by a roll, or by [leaving] something behind for it. */
    @Serializable
    data class Runs(override val by: Seat, val foe: Int, val leaving: Copy? = null) : Deed

    // Selling and trading

    @Serializable
    data class SitsDown(override val by: Seat, val desk: Desk?) : Deed
    @Serializable
    data class Sells(override val by: Seat) : Deed

    /** Answers what [with] offers them. */
    @Serializable
    data class Trades(override val by: Seat, val with: Seat, val isAgreed: Boolean) : Deed
}
