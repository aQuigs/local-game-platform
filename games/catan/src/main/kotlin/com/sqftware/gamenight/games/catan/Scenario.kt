package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import kotlin.random.Random

private val AT_SEA = listOf(Build.SHIP, Build.ROAD, Build.SETTLEMENT, Build.CITY)

/**
 * What a game sets out to do, of which its book has the [number] and [title]: how many points win it, how many a seat's first settlement in each area
 * away from home earns it, what there is to know [about] that, what a seat [builds] with, in its supply in this order, and by sea, on which maps for 3, 4,
 * and 5 or 6 players, which are read only once one is played, since every game is made as the app starts.
 */
enum class Scenario(
    val number: Int, val title: String, val winning: Int, val reward: Int = 0, val about: String = "",
    val builds: List<Build> = listOf(Build.ROAD, Build.SETTLEMENT, Build.CITY), private val charts: () -> List<Chart> = { emptyList() },
) {
    CATAN(0, "Catan", winning = 10),
    NEW_SHORES(
        1, "Heading for New Shores", winning = 14, reward = 2, about = "You start on the main island. Your first settlement on each small island is worth 2 more points.", AT_SEA,
        charts = {
            listOf(
                Chart(
                    """
                    h12 a5 s s
                    s s s p4 m9
                    s g4 p6 s g3 s
                    s p2 m5 f10 s a4 s
                    h8 p10 p9 f8 s s
                    g11 m3 h11 s m8
                    g6 f5 s h10
                    """,
                    harbors = "10:4 11:1 22:3 22:5 25:0 33:4 34:1 34:3", pirate = 21, foreign = listOf(0, 1, 2, 3, 7, 8, 13, 14, 20, 27, 32, 36),
                ),
                Chart(
                    """
                    m8 p11 s a4 s
                    s s s s h5 m2
                    s p5 f6 m4 s f9 s
                    s g12 h11 g3 p9 s a10 s
                    h6 f10 d g11 f5 s s
                    m3 p4 h9 p8 s h3
                    g8 f2 m10 s g6
                    """,
                    harbors = "12:5 13:0 19:4 22:0 30:1 33:4 36:2 39:3 40:2", pirate = 25, foreign = listOf(0, 1, 2, 3, 4, 9, 10, 16, 17, 24, 32, 38, 43),
                ),
                Chart(
                    """
                    a9 s . . . s m6
                    m11 s . . . . s s
                    p8 s . . . . . s h12
                    s s . . . . . . s s
                    h4 s . . . . . s g3
                    f2 s . . . . s s
                    a5 s . . . s a10
                    """,
                    harbors = "3:0 9:5 12:0 17:4 21:1 26:3 31:2 45:3 48:1 54:3 55:2", pirate = 24, foreign = listOf(0, 6, 7, 14, 15, 23, 34, 42, 43, 50, 51, 57),
                    areas = listOf(listOf(0, 7, 15), listOf(6, 14, 23), listOf(34, 43, 51), listOf(42, 50, 57)),
                ),
            )
        },
    ),
    ISLANDS(
        2, "The Four Islands", winning = 13, reward = 2, about = "You start on any of the islands. Your first settlement on each of the others is worth 2 more points.", AT_SEA,
        charts = {
            listOf(
                Chart(
                    """
                    s s g4 p3
                    m4 f9 s g9 h5
                    p6 m10 s f8 h11 s
                    s s s s s s s
                    g11 m8 f3 s h10 h6
                    f5 p9 s m2 g5
                    p12 s s s
                    """,
                    harbors = "5:2 8:0 9:5 13:3 22:0 22:3 27:2 29:2 31:5", pirate = 18,
                ),
                Chart(
                    """
                    p8 s f9 f11
                    h10 s m3 g12 p5
                    g5 f3 s h5 m10 s
                    s s s f6 s s s
                    h4 p9 s s f9 p11
                    g6 m4 h2 s m8
                    p10 g11 s g4
                    """,
                    harbors = "4:4 8:2 9:2 18:5 22:3 27:2 27:5 29:0 33:4", pirate = 21,
                ),
                Chart(
                    """
                    p12 m4 s f6 s m9 p6
                    f8 m10 s m11 h10 s g3 h10
                    h11 g9 s p3 f4 s s f4 s
                    s s s s s s s s s s
                    s h4 s s p8 f10 s f5 g6
                    f9 g12 s g5 m3 s h8 p9
                    p5 m6 s p2 s h5 g2
                    """,
                    harbors = "1:5 3:0 6:0 8:2 13:3 16:3 43:4 46:3 50:1 52:0 56:3", pirate = 24,
                ),
            )
        },
    ),
    DESERT(
        4, "Through the Desert", winning = 14, reward = 2,
        about = "You start on the main island. Your first settlement on the strip beyond the desert, and on each small island, is worth 2 more points.", AT_SEA,
        charts = {
            listOf(
                Chart(
                    """
                    a4 d s m8
                    f3 d f4 s p11
                    g6 d h5 p6 s s
                    s s m3 f10 s a5 s
                    f11 h6 g2 h9 s s
                    m10 g9 f8 s g9
                    p8 p4 s m5
                    """,
                    harbors = "6:0 22:3 23:5 25:0 25:2 33:2 33:4 34:1", pirate = 21, foreign = listOf(0, 3, 4, 8, 9, 14, 20, 27, 32, 36),
                ),
                Chart(
                    """
                    a10 d f5 s m9
                    m11 d h3 p6 s g4
                    g8 d m8 g10 f4 s h2
                    s s f10 h11 p9 s s s
                    h12 h6 g5 f8 s a5 p3
                    p3 p11 m4 s s s
                    s f9 s m6 g12
                    """,
                    harbors = "2:1 15:0 15:2 20:4 29:2 33:2 33:4 40:1 40:3", pirate = 25, foreign = listOf(0, 4, 5, 10, 11, 17, 24, 31, 32, 38, 42, 43),
                ),
                Chart(
                    """
                    a4 m6 h11 s f12 g5 m3 h6
                    f5 p2 d d d d d s s
                    s s s g2 f8 p9 f10 s s a10
                    s m4 f5 g10 h5 p10 f4 h8 s s s
                    p12 g3 h12 m6 h11 m3 g9 s s m8
                    h9 m11 s s s s s p11 f3
                    p6 s p8 g2 s a4 s g9
                    """,
                    harbors = "23:1 28:5 30:5 34:2 38:5 40:2 42:3 44:3 48:4 49:2 57:3", pirate = 63,
                    foreign = listOf(0, 1, 2, 4, 5, 6, 7, 8, 9, 26, 36, 47, 54, 55, 56, 59, 60, 61, 62, 64),
                ),
            )
        },
    ),
    ;

    /** What of that lies on the sides of the hexes. */
    val routes: List<Build> = listOf(Build.ROAD, Build.SHIP).filter(builds::contains)

    fun chart(players: Int): Chart = charts()[minOf(players, 5) - 3]
}

/**
 * A map of the book: its hexes in rows, from the top left of the page as it lies with its right side up, each by its terrain's letter and its number, or a
 * dot where the island of the box itself goes. Each harbor is on one side of a hex, and the pirate starts on one too.
 *
 * Settlements start on what is not [foreign], and where nothing is, anywhere. The [areas] that a first settlement earns points in are so many hexes each,
 * or if none are said, each island there is, or that deserts make of one.
 */
class Chart(map: String, harbors: String, private val pirate: Int, private val foreign: List<Int> = emptyList(), private val areas: List<List<Int>> = emptyList()) {
    private val rows = map.trim().lines().map { it.trim().split(' ') }
    private val hexes = rows(rows.map { it.size })
    private val printed = hexes.zip(rows.flatten())
    private val harbors = harbors.split(' ').map { it.split(':').map(String::toInt) }.map { (hex, side) -> hexes[hex].sides[side] }
    private val away = foreign.mapTo(mutableSetOf(), hexes::get)

    /** As it is printed, or where it [isVaried], with the lands at home and those abroad, with the sea around them, each shuffled among themselves, and then the numbers. The harbors are always shuffled. */
    fun dealt(random: Random, isVaried: Boolean): Island {
        val rest = printed.filter { it.second != "." }.associate { (hex, it) -> hex to Terrain.of(it[0]) }
        // Both are laid out around the same middle, so its hexes are where the dots are
        val main = if (rest.size == hexes.size) null else Box.EXTENDED.layout.dealt(random, shuffled = isVaried)
        val numbers = printed.mapNotNull { (hex, it) -> it.drop(1).toIntOrNull()?.let { number -> hex to number } }.toMap()
        // The deserts that part one land from another stay where they are, as does the sea about the islands
        val groups = listOf(rest.keys.filter { it !in away && rest[it] != Terrain.SEA && it !in parting(rest) }, away.toList())
        val terrain = if (isVaried) rest + groups.flatMap { group -> group.zip(group.map(rest::getValue).shuffled(random)) } else rest
        val laid = if (isVaried) groups.fold(emptyMap()) { laid, group -> laid + random.laid(terrain.filterKeys(group::contains), group.mapNotNull(numbers::get), isFair = foreign.isEmpty()) } else numbers

        val all = hexes.associateWith { terrain[it] ?: main!!.terrain.getValue(it) }
        val land = all.filterValues { it != Terrain.SEA }.keys
        val kinds = (Resource.entries + listOfNotNull(Resource.WOOL.takeIf { harbors.size > 10 })).let { kinds -> kinds + List(harbors.size - kinds.size) { null } }

        return Island(
            all, laid + main?.numbers.orEmpty(), harbors.zip(kinds.shuffled(random)).toMap(),
            start = land - away - parting(all),
            areas = areas.map { area -> area.map(hexes::get).filterTo(mutableSetOf(), land::contains) }.ifEmpty { masses(if (away.isEmpty()) land else land intersect away) },
            robber = rest.keys.firstOrNull { terrain[it] == Terrain.DESERT } ?: rest.keys.first { laid[it] == 12 },
            pirate = hexes[pirate],
        )
    }

    /** The deserts between home and what lies abroad. */
    private fun parting(terrain: Map<Hex, Terrain>) = terrain.filter { (hex, it) -> it == Terrain.DESERT && hex.beside.any(away::contains) }.keys
}

/** Each part of these hexes that hangs together. */
private fun masses(hexes: Set<Hex>): List<Set<Hex>> = hexes.map { it.region(hexes::contains) }.distinct()
