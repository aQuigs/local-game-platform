package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.table.DeedGroup
import com.sqftware.gamenight.table.Property

/** A place on the board to land on. */
sealed interface Space {
    val title: String

    data class Lot(val property: Property) : Space {
        override val title get() = property.title
    }

    data class Draw(val pile: DrawPile) : Space {
        override val title get() = pile.title
    }

    data class Tax(override val title: String, val amount: Int) : Space

    enum class Corner(override val title: String) : Space {
        GO("GO"),
        JAIL("Just Visiting"),
        PARKING("Free Parking"),
        TO_JAIL("Go to Jail"),
    }
}

enum class DrawPile(val title: String) {
    CHANCE("Chance"),
    CHEST("Community Chest"),
}

val Property.isStreet: Boolean get() = group.house > 0

val DeedGroup.properties: List<Property> get() = Property.entries.filter { it.group == this }

/** The spaces from GO on, where a seat stands on one by its number. */
object Board {
    /** Each zero is a corner, and each letter a street, railroad, utility, Chance, chest or tax. */
    private const val PLAN = "0SbSiRScSS" + "0SUSSRSbSS" + "0ScSSRSSUS" + "0SSbSRcSlS"

    val spaces: List<Space> = run {
        val corners = Space.Corner.entries.iterator()
        val railroads = DeedGroup.RAILROAD.properties.iterator()
        val utilities = DeedGroup.UTILITY.properties.iterator()
        val streets = Property.entries.filter { it.isStreet }.iterator()

        PLAN.map { mark ->
            when (mark) {
                '0' -> corners.next()
                'R' -> Space.Lot(railroads.next())
                'U' -> Space.Lot(utilities.next())
                'c' -> Space.Draw(DrawPile.CHANCE)
                'b' -> Space.Draw(DrawPile.CHEST)
                'i' -> Space.Tax("Income Tax", 200)
                'l' -> Space.Tax("Luxury Tax", 100)
                else -> Space.Lot(streets.next())
            }
        }
    }

    val jail = spot(Space.Corner.JAIL)

    fun spot(space: Space): Int = spaces.indexOf(space)

    /** The first of [group] that comes after [spot]. */
    fun nearest(group: DeedGroup, spot: Int): Int = (1..spaces.size).map { (spot + it) % spaces.size }.first { (spaces[it] as? Space.Lot)?.property?.group == group }
}
