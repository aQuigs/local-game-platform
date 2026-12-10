package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The properties that make a set: those of a color, the railroads or the utilities. */
enum class DeedGroup : Group {
    BROWN,
    LIGHT_BLUE,
    PINK,
    ORANGE,
    RED,
    YELLOW,
    GREEN,
    DARK_BLUE,
    RAILROAD,
    UTILITY,
    ;

    override val word = name.lowercase().replace('_', ' ')
    override val plural get() = if (this == UTILITY) "utilities" else super.plural
}

/** A hand is sorted in this order. */
enum class Property(val title: String, val group: DeedGroup) {
    MEDITERRANEAN("Mediterranean Avenue", DeedGroup.BROWN),
    BALTIC("Baltic Avenue", DeedGroup.BROWN),
    ORIENTAL("Oriental Avenue", DeedGroup.LIGHT_BLUE),
    VERMONT("Vermont Avenue", DeedGroup.LIGHT_BLUE),
    CONNECTICUT("Connecticut Avenue", DeedGroup.LIGHT_BLUE),
    ST_CHARLES("St. Charles Place", DeedGroup.PINK),
    STATES("States Avenue", DeedGroup.PINK),
    VIRGINIA("Virginia Avenue", DeedGroup.PINK),
    ST_JAMES("St. James Place", DeedGroup.ORANGE),
    TENNESSEE("Tennessee Avenue", DeedGroup.ORANGE),
    NEW_YORK("New York Avenue", DeedGroup.ORANGE),
    KENTUCKY("Kentucky Avenue", DeedGroup.RED),
    INDIANA("Indiana Avenue", DeedGroup.RED),
    ILLINOIS("Illinois Avenue", DeedGroup.RED),
    ATLANTIC("Atlantic Avenue", DeedGroup.YELLOW),
    VENTNOR("Ventnor Avenue", DeedGroup.YELLOW),
    MARVIN_GARDENS("Marvin Gardens", DeedGroup.YELLOW),
    PACIFIC("Pacific Avenue", DeedGroup.GREEN),
    NORTH_CAROLINA("North Carolina Avenue", DeedGroup.GREEN),
    PENNSYLVANIA("Pennsylvania Avenue", DeedGroup.GREEN),
    PARK_PLACE("Park Place", DeedGroup.DARK_BLUE),
    BOARDWALK("Boardwalk", DeedGroup.DARK_BLUE),
    READING("Reading Railroad", DeedGroup.RAILROAD),
    PENNSYLVANIA_RAILROAD("Pennsylvania Railroad", DeedGroup.RAILROAD),
    B_AND_O("B. & O. Railroad", DeedGroup.RAILROAD),
    SHORT_LINE("Short Line", DeedGroup.RAILROAD),
    ELECTRIC("Electric Company", DeedGroup.UTILITY),
    WATER_WORKS("Water Works", DeedGroup.UTILITY),
}

/** The card for a [property]. */
@Serializable
@SerialName("deed")
data class Deed(val property: Property) : Piece {
    val group: DeedGroup get() = property.group

    override fun toString() = property.title

    companion object {
        /** One for each property. */
        val all: List<Deed> = Property.entries.map(::Deed)
    }
}
