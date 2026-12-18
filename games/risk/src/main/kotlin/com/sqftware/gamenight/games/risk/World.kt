package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.games.risk.Arm.ARTILLERY
import com.sqftware.gamenight.games.risk.Arm.CAVALRY
import com.sqftware.gamenight.games.risk.Arm.INFANTRY
import com.sqftware.gamenight.games.risk.Continent.AFRICA
import com.sqftware.gamenight.games.risk.Continent.ASIA
import com.sqftware.gamenight.games.risk.Continent.AUSTRALIA
import com.sqftware.gamenight.games.risk.Continent.EUROPE
import com.sqftware.gamenight.games.risk.Continent.NORTH_AMERICA
import com.sqftware.gamenight.games.risk.Continent.SOUTH_AMERICA
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Shade

/** [bonus] is what holding all of it brings in. */
enum class Continent(val bonus: Int) {
    NORTH_AMERICA(5),
    SOUTH_AMERICA(2),
    EUROPE(5),
    AFRICA(3),
    ASIA(7),
    AUSTRALIA(2),
    ;

    val territories by lazy { Territory.entries.filter { it.continent == this } }
}

enum class Arm { INFANTRY, CAVALRY, ARTILLERY }

/** [arm] is what its card shows, its cell is where armies stand on the board, and [onward] are its borders with those after it. */
enum class Territory(val continent: Continent, val arm: Arm, column: Int, row: Int, private val onward: () -> List<Territory> = { emptyList() }) {
    ALASKA(NORTH_AMERICA, INFANTRY, 3, 3, { listOf(NORTHWEST_TERRITORY, ALBERTA, KAMCHATKA) }),
    NORTHWEST_TERRITORY(NORTH_AMERICA, ARTILLERY, 10, 2, { listOf(GREENLAND, ALBERTA, ONTARIO) }),
    GREENLAND(NORTH_AMERICA, CAVALRY, 19, 2, { listOf(ONTARIO, QUEBEC, ICELAND) }),
    ALBERTA(NORTH_AMERICA, CAVALRY, 7, 6, { listOf(ONTARIO, WESTERN_US) }),
    ONTARIO(NORTH_AMERICA, CAVALRY, 11, 6, { listOf(QUEBEC, WESTERN_US, EASTERN_US) }),
    QUEBEC(NORTH_AMERICA, CAVALRY, 15, 6, { listOf(EASTERN_US) }),
    WESTERN_US(NORTH_AMERICA, ARTILLERY, 7, 10, { listOf(EASTERN_US, CENTRAL_AMERICA) }),
    EASTERN_US(NORTH_AMERICA, ARTILLERY, 12, 11, { listOf(CENTRAL_AMERICA) }),
    CENTRAL_AMERICA(NORTH_AMERICA, ARTILLERY, 8, 14, { listOf(VENEZUELA) }),

    VENEZUELA(SOUTH_AMERICA, INFANTRY, 12, 17, { listOf(PERU, BRAZIL) }),
    PERU(SOUTH_AMERICA, INFANTRY, 12, 21, { listOf(BRAZIL, ARGENTINA) }),
    BRAZIL(SOUTH_AMERICA, ARTILLERY, 16, 20, { listOf(ARGENTINA, NORTH_AFRICA) }),
    ARGENTINA(SOUTH_AMERICA, INFANTRY, 13, 26),

    ICELAND(EUROPE, INFANTRY, 24, 5, { listOf(GREAT_BRITAIN, SCANDINAVIA) }),
    GREAT_BRITAIN(EUROPE, ARTILLERY, 24, 9, { listOf(SCANDINAVIA, NORTHERN_EUROPE, WESTERN_EUROPE) }),
    SCANDINAVIA(EUROPE, CAVALRY, 30, 3, { listOf(NORTHERN_EUROPE, UKRAINE) }),
    NORTHERN_EUROPE(EUROPE, ARTILLERY, 29, 8, { listOf(WESTERN_EUROPE, SOUTHERN_EUROPE, UKRAINE) }),
    WESTERN_EUROPE(EUROPE, ARTILLERY, 24, 14, { listOf(SOUTHERN_EUROPE, NORTH_AFRICA) }),
    SOUTHERN_EUROPE(EUROPE, ARTILLERY, 30, 12, { listOf(UKRAINE, NORTH_AFRICA, EGYPT, MIDDLE_EAST) }),
    UKRAINE(EUROPE, CAVALRY, 33, 7, { listOf(URAL, AFGHANISTAN, MIDDLE_EAST) }),

    NORTH_AFRICA(AFRICA, CAVALRY, 25, 19, { listOf(EGYPT, EAST_AFRICA, CONGO) }),
    EGYPT(AFRICA, INFANTRY, 30, 17, { listOf(EAST_AFRICA, MIDDLE_EAST) }),
    EAST_AFRICA(AFRICA, INFANTRY, 35, 22, { listOf(CONGO, SOUTH_AFRICA, MADAGASCAR, MIDDLE_EAST) }),
    CONGO(AFRICA, INFANTRY, 31, 23, { listOf(SOUTH_AFRICA) }),
    SOUTH_AFRICA(AFRICA, ARTILLERY, 31, 28, { listOf(MADAGASCAR) }),
    MADAGASCAR(AFRICA, CAVALRY, 36, 28),

    URAL(ASIA, CAVALRY, 39, 5, { listOf(SIBERIA, AFGHANISTAN, CHINA) }),
    SIBERIA(ASIA, CAVALRY, 43, 4, { listOf(YAKUTSK, IRKUTSK, MONGOLIA, CHINA) }),
    YAKUTSK(ASIA, CAVALRY, 47, 2, { listOf(KAMCHATKA, IRKUTSK) }),
    KAMCHATKA(ASIA, INFANTRY, 53, 3, { listOf(IRKUTSK, MONGOLIA, JAPAN) }),
    IRKUTSK(ASIA, CAVALRY, 47, 6, { listOf(MONGOLIA) }),
    MONGOLIA(ASIA, INFANTRY, 47, 10, { listOf(JAPAN, CHINA) }),
    JAPAN(ASIA, ARTILLERY, 53, 10),
    AFGHANISTAN(ASIA, CAVALRY, 38, 10, { listOf(CHINA, MIDDLE_EAST, INDIA) }),
    CHINA(ASIA, INFANTRY, 43, 11, { listOf(INDIA, SIAM) }),
    MIDDLE_EAST(ASIA, INFANTRY, 35, 15, { listOf(INDIA) }),
    INDIA(ASIA, CAVALRY, 42, 16, { listOf(SIAM) }),
    SIAM(ASIA, INFANTRY, 47, 17, { listOf(INDONESIA) }),

    INDONESIA(AUSTRALIA, ARTILLERY, 47, 23, { listOf(NEW_GUINEA, WESTERN_AUSTRALIA) }),
    NEW_GUINEA(AUSTRALIA, INFANTRY, 52, 21, { listOf(WESTERN_AUSTRALIA, EASTERN_AUSTRALIA) }),
    WESTERN_AUSTRALIA(AUSTRALIA, ARTILLERY, 49, 28, { listOf(EASTERN_AUSTRALIA) }),
    EASTERN_AUSTRALIA(AUSTRALIA, ARTILLERY, 55, 28),
    ;

    val title = name.split('_').joinToString(" ") { if (it == "US") "U.S." else it.take(1) + it.drop(1).lowercase() }
    val pile = PileId(name)
    val cell = PilePlace.Cell(column, row, Shade.BARE, columns = 4, rows = 4)

    val neighbors: Set<Territory> by lazy { entries.filterTo(mutableSetOf()) { it in onward() || this in it.onward() } }
}

/** The border that the 40th Anniversary Collector's Edition left off its map by mistake. */
internal val misprinted = setOf(Territory.EAST_AFRICA, Territory.MIDDLE_EAST)
