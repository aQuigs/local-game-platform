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
    ALASKA(NORTH_AMERICA, INFANTRY, 0, 3, { listOf(NORTHWEST_TERRITORY, ALBERTA, KAMCHATKA) }),
    NORTHWEST_TERRITORY(NORTH_AMERICA, ARTILLERY, 5, 2, { listOf(GREENLAND, ALBERTA, ONTARIO) }),
    GREENLAND(NORTH_AMERICA, CAVALRY, 14, 1, { listOf(ONTARIO, QUEBEC, ICELAND) }),
    ALBERTA(NORTH_AMERICA, CAVALRY, 3, 7, { listOf(ONTARIO, WESTERN_US) }),
    ONTARIO(NORTH_AMERICA, CAVALRY, 8, 7, { listOf(QUEBEC, WESTERN_US, EASTERN_US) }),
    QUEBEC(NORTH_AMERICA, CAVALRY, 13, 7, { listOf(EASTERN_US) }),
    WESTERN_US(NORTH_AMERICA, ARTILLERY, 5, 12, { listOf(EASTERN_US, CENTRAL_AMERICA) }),
    EASTERN_US(NORTH_AMERICA, ARTILLERY, 10, 12, { listOf(CENTRAL_AMERICA) }),
    CENTRAL_AMERICA(NORTH_AMERICA, ARTILLERY, 5, 17, { listOf(VENEZUELA) }),

    VENEZUELA(SOUTH_AMERICA, INFANTRY, 10, 18, { listOf(PERU, BRAZIL) }),
    PERU(SOUTH_AMERICA, INFANTRY, 9, 23, { listOf(BRAZIL, ARGENTINA) }),
    BRAZIL(SOUTH_AMERICA, ARTILLERY, 14, 22, { listOf(ARGENTINA, NORTH_AFRICA) }),
    ARGENTINA(SOUTH_AMERICA, INFANTRY, 10, 28),

    ICELAND(EUROPE, INFANTRY, 18, 5, { listOf(GREAT_BRITAIN, SCANDINAVIA) }),
    GREAT_BRITAIN(EUROPE, ARTILLERY, 17, 10, { listOf(SCANDINAVIA, NORTHERN_EUROPE, WESTERN_EUROPE) }),
    SCANDINAVIA(EUROPE, CAVALRY, 23, 4, { listOf(NORTHERN_EUROPE, UKRAINE) }),
    NORTHERN_EUROPE(EUROPE, ARTILLERY, 22, 9, { listOf(WESTERN_EUROPE, SOUTHERN_EUROPE, UKRAINE) }),
    WESTERN_EUROPE(EUROPE, ARTILLERY, 17, 15, { listOf(SOUTHERN_EUROPE, NORTH_AFRICA) }),
    SOUTHERN_EUROPE(EUROPE, ARTILLERY, 22, 14, { listOf(UKRAINE, NORTH_AFRICA, EGYPT, MIDDLE_EAST) }),
    UKRAINE(EUROPE, CAVALRY, 27, 7, { listOf(URAL, AFGHANISTAN, MIDDLE_EAST) }),

    NORTH_AFRICA(AFRICA, CAVALRY, 19, 20, { listOf(EGYPT, EAST_AFRICA, CONGO) }),
    EGYPT(AFRICA, INFANTRY, 24, 19, { listOf(EAST_AFRICA, MIDDLE_EAST) }),
    EAST_AFRICA(AFRICA, INFANTRY, 28, 22, { listOf(CONGO, SOUTH_AFRICA, MADAGASCAR, MIDDLE_EAST) }),
    CONGO(AFRICA, INFANTRY, 24, 25, { listOf(SOUTH_AFRICA) }),
    SOUTH_AFRICA(AFRICA, ARTILLERY, 24, 30, { listOf(MADAGASCAR) }),
    MADAGASCAR(AFRICA, CAVALRY, 29, 30),

    URAL(ASIA, CAVALRY, 32, 6, { listOf(SIBERIA, AFGHANISTAN, CHINA) }),
    SIBERIA(ASIA, CAVALRY, 33, 1, { listOf(YAKUTSK, IRKUTSK, MONGOLIA, CHINA) }),
    YAKUTSK(ASIA, CAVALRY, 38, 1, { listOf(KAMCHATKA, IRKUTSK) }),
    KAMCHATKA(ASIA, INFANTRY, 43, 3, { listOf(IRKUTSK, MONGOLIA, JAPAN) }),
    IRKUTSK(ASIA, CAVALRY, 37, 6, { listOf(MONGOLIA) }),
    MONGOLIA(ASIA, INFANTRY, 38, 11, { listOf(JAPAN, CHINA) }),
    JAPAN(ASIA, ARTILLERY, 43, 11),
    AFGHANISTAN(ASIA, CAVALRY, 31, 11, { listOf(CHINA, MIDDLE_EAST, INDIA) }),
    CHINA(ASIA, INFANTRY, 35, 15, { listOf(INDIA, SIAM) }),
    MIDDLE_EAST(ASIA, INFANTRY, 27, 15, { listOf(INDIA) }),
    INDIA(ASIA, CAVALRY, 31, 18, { listOf(SIAM) }),
    SIAM(ASIA, INFANTRY, 38, 19, { listOf(INDONESIA) }),

    INDONESIA(AUSTRALIA, ARTILLERY, 38, 24, { listOf(NEW_GUINEA, WESTERN_AUSTRALIA) }),
    NEW_GUINEA(AUSTRALIA, INFANTRY, 43, 23, { listOf(WESTERN_AUSTRALIA, EASTERN_AUSTRALIA) }),
    WESTERN_AUSTRALIA(AUSTRALIA, ARTILLERY, 39, 29, { listOf(EASTERN_AUSTRALIA) }),
    EASTERN_AUSTRALIA(AUSTRALIA, ARTILLERY, 44, 29),
    ;

    val title = name.split('_').joinToString(" ") { if (it == "US") "U.S." else it.take(1) + it.drop(1).lowercase() }
    val pile = PileId(name)
    val cell = PilePlace.Cell(column, row, Shade.BARE, columns = 4, rows = 4)

    val neighbors: Set<Territory> by lazy { entries.filterTo(mutableSetOf()) { it in onward() || this in it.onward() } }
}
