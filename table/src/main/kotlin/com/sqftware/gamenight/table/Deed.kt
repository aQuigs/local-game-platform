package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The properties that make a set: those of a color, the railroads or the utilities. A [house] costs so much on any of a color. */
enum class DeedGroup(val house: Int = 0) : Group {
    BROWN(house = 50),
    LIGHT_BLUE(house = 50),
    PINK(house = 100),
    ORANGE(house = 100),
    RED(house = 150),
    YELLOW(house = 150),
    GREEN(house = 200),
    DARK_BLUE(house = 200),
    RAILROAD,
    UTILITY,
    ;

    override val word = name.lowercase().replace('_', ' ')
    override val plural get() = if (this == UTILITY) "utilities" else super.plural
}

/** A hand is sorted in this order. A street's [rents] are for its bare ground, then each house up to four, then a hotel. */
enum class Property(val title: String, val group: DeedGroup, val price: Int, vararg val rents: Int) {
    MEDITERRANEAN("Mediterranean Avenue", DeedGroup.BROWN, 60, 2, 10, 30, 90, 160, 250),
    BALTIC("Baltic Avenue", DeedGroup.BROWN, 60, 4, 20, 60, 180, 320, 450),
    ORIENTAL("Oriental Avenue", DeedGroup.LIGHT_BLUE, 100, 6, 30, 90, 270, 400, 550),
    VERMONT("Vermont Avenue", DeedGroup.LIGHT_BLUE, 100, 6, 30, 90, 270, 400, 550),
    CONNECTICUT("Connecticut Avenue", DeedGroup.LIGHT_BLUE, 120, 8, 40, 100, 300, 450, 600),
    ST_CHARLES("St. Charles Place", DeedGroup.PINK, 140, 10, 50, 150, 450, 625, 750),
    STATES("States Avenue", DeedGroup.PINK, 140, 10, 50, 150, 450, 625, 750),
    VIRGINIA("Virginia Avenue", DeedGroup.PINK, 160, 12, 60, 180, 500, 700, 900),
    ST_JAMES("St. James Place", DeedGroup.ORANGE, 180, 14, 70, 200, 550, 750, 950),
    TENNESSEE("Tennessee Avenue", DeedGroup.ORANGE, 180, 14, 70, 200, 550, 750, 950),
    NEW_YORK("New York Avenue", DeedGroup.ORANGE, 200, 16, 80, 220, 600, 800, 1000),
    KENTUCKY("Kentucky Avenue", DeedGroup.RED, 220, 18, 90, 250, 700, 875, 1050),
    INDIANA("Indiana Avenue", DeedGroup.RED, 220, 18, 90, 250, 700, 875, 1050),
    ILLINOIS("Illinois Avenue", DeedGroup.RED, 240, 20, 100, 300, 750, 925, 1100),
    ATLANTIC("Atlantic Avenue", DeedGroup.YELLOW, 260, 22, 110, 330, 800, 975, 1150),
    VENTNOR("Ventnor Avenue", DeedGroup.YELLOW, 260, 22, 110, 330, 800, 975, 1150),
    MARVIN_GARDENS("Marvin Gardens", DeedGroup.YELLOW, 280, 24, 120, 360, 850, 1025, 1200),
    PACIFIC("Pacific Avenue", DeedGroup.GREEN, 300, 26, 130, 390, 900, 1100, 1275),
    NORTH_CAROLINA("North Carolina Avenue", DeedGroup.GREEN, 300, 26, 130, 390, 900, 1100, 1275),
    PENNSYLVANIA("Pennsylvania Avenue", DeedGroup.GREEN, 320, 28, 150, 450, 1000, 1200, 1400),
    PARK_PLACE("Park Place", DeedGroup.DARK_BLUE, 350, 35, 175, 500, 1100, 1300, 1500),
    BOARDWALK("Boardwalk", DeedGroup.DARK_BLUE, 400, 50, 200, 600, 1400, 1700, 2000),
    READING("Reading Railroad", DeedGroup.RAILROAD, 200),
    PENNSYLVANIA_RAILROAD("Pennsylvania Railroad", DeedGroup.RAILROAD, 200),
    B_AND_O("B. & O. Railroad", DeedGroup.RAILROAD, 200),
    SHORT_LINE("Short Line", DeedGroup.RAILROAD, 200),
    ELECTRIC("Electric Company", DeedGroup.UTILITY, 150),
    WATER_WORKS("Water Works", DeedGroup.UTILITY, 150),
    ;

    /** Whether it can be built on. */
    val isStreet: Boolean get() = group.house > 0

    val mortgage: Int get() = price / 2

    /** What is pictured on its deed, if anything, as `CardPictures` calls it. */
    val picture: String? get() = when (group) {
        DeedGroup.RAILROAD -> group.name
        DeedGroup.UTILITY -> name
        else -> null
    }

    /** Its name as its deed has room for it. */
    val heading: String get() = title.replace("Avenue", "Ave.")

    /** What is charged for it alone. */
    val rent: String get() = when (group) {
        DeedGroup.RAILROAD -> "Rent $25"
        DeedGroup.UTILITY -> "Rent 4 × dice"
        else -> "Rent $${rents.first()}"
    }

    /** What is charged for it with more, such as houses. */
    val raises: List<Pair<String, String>> get() = when (group) {
        DeedGroup.RAILROAD -> listOf("2 railroads" to "$50", "3 railroads" to "$100", "4 railroads" to "$200")
        DeedGroup.UTILITY -> listOf("Both" to "10 × dice")
        else -> listOf("1 house", "2 houses", "3 houses", "4 houses").zip(rents.drop(1).map { "$$it" })
    }

    /** What else there is to know of it. */
    val terms: List<String> get() = listOfNotNull(
        rents.lastOrNull()?.let { "Hotel $$it" },
        "Mortgage $$mortgage",
        "Houses $${group.house} each".takeIf { isStreet },
    )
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
