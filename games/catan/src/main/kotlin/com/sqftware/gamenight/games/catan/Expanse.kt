package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Seat
import kotlin.random.Random

/** The lands of the starting island but the pasture that is printed on the frame, with up to 4 players and with more. */
private const val HOME = "hhffffpppggmmm"
private const val HOME_LARGE = "hhhfffffpppppgggmmmmm"

/** What is hidden in each of the two areas with up to 4 players: every hex by its terrain, the numbers of its lands and shoals, and the boon that only one of its villages has. */
private val NORTH = Hidden("mmfpghss", listOf(3, 4, 5, 6, 9, 10), listOf(1, 2, 3), Boon.FIVE)
private val SOUTH = Hidden("mfpgghss", listOf(4, 5, 8, 9, 10, 11), listOf(4, 5, 6), Boon.FOUR)

/** Likewise with more, where one sea of each area lies open. */
private val NORTH_LARGE = Hidden("mmmffpgghs", listOf(2, 3, 4, 5, 5, 6, 9, 9, 10), listOf(1, 2, 3), Boon.FIVE)
private val SOUTH_LARGE = Hidden("mmfppgghhs", listOf(3, 4, 4, 5, 8, 9, 10, 10, 11), listOf(4, 5, 6), Boon.FOUR)

/** The numbers of the lairs, and of those there are more of with more than 4 players. */
private val LAIRS = listOf(3, 4, 5, 9, 10, 11)
private val MORE_LAIRS = listOf(9, 10)

/**
 * Hexes by the letters of their terrain, and [numbers] for those that yield anything but gold, whose number its lair has. Each shoal has one of the [shoals], and there is a village of each kind, one of which only this has.
 */
internal data class Hidden(private val hexes: String, private val numbers: List<Int>, private val shoals: List<Int>, private val only: Boon) {
    operator fun plus(more: String) = copy(hexes = hexes + more)

    operator fun minus(hex: Char) = copy(hexes = hexes.replaceFirst("$hex", ""))

    fun dealt(random: Random): List<Pair<Terrain, Int?>> {
        val left = numbers.shuffled(random).iterator()
        val fish = shoals.shuffled(random).iterator()
        val boons = listOf(Boon.VOYAGE, Boon.GOLD, only).shuffled(random).iterator()

        return hexes.map(Terrain::of).shuffled(random).map { terrain ->
            terrain to when {
                terrain == Terrain.SHOAL -> fish.next()
                terrain == Terrain.JUNGLE -> boons.next().ordinal
                terrain.resource != null -> left.next()
                else -> null
            }
        }
    }
}

/** Where a color starts by the book: its harbor settlement with a ship by it, and its settlement with a road, each at a corner or along a side of a hex. */
internal class Outset(val harbor: String, val ship: String, val home: String, val road: String)

/**
 * The map of an exploration, in rows as in its book: the starting island, each of its lands by its number and first its terrain, unless those are at random, then dots for
 * the sea, a C for the council, and what is hidden in the [north], each as an N, and in the [south], each as an S. Everyone sets out from where they are
 * [printed][starts], or else from wherever they like.
 */
internal class Expanse(map: String, private val north: Hidden, private val south: Hidden, private val home: String = "", private val starts: Map<Color, Outset> = emptyMap()) : Waters {
    override val hasPirate get() = false

    private val rows = map.trim().lines().map { it.trim().split(' ') }
    private val hexes = rows(rows.map { it.size })
    private val printed = hexes.zip(rows.flatten()).toMap()

    override fun dealt(random: Random, isVaried: Boolean): Island {
        val lands = printed.filterValues { each -> each.any(Char::isDigit) }
        val shuffled = home.map(Terrain::of).shuffled(random).iterator()
        val terrain = lands.mapValues { (_, each) -> if (each[0].isDigit()) shuffled.next() else Terrain.of(each[0]) }
        fun hidden(letter: String, those: Hidden) = printed.filterValues(letter::equals).keys.zip(those.dealt(random)).toMap()
        val hidden = hidden("N", north) + hidden("S", south)

        return Island(
            printed.mapValues { (hex) -> terrain[hex] ?: if (hex in hidden) Terrain.FOG else if (printed[hex] == "C") Terrain.COUNCIL else Terrain.SEA }, lands.mapValues { (_, each) -> each.filter(Char::isDigit).toInt() },
            harbors = emptyMap(), start = lands.keys, robber = null, hidden = hidden,
        )
    }

    override fun begun(state: CatanState): CatanState {
        val random = Random(state.seed)
        val none = Track(state.seats.map { 0 })
        val missions = state.scenario.missions
        val lairs = if (Mission.LAIRS !in missions) emptyList() else if (state.box == Box.EXTENDED) LAIRS + MORE_LAIRS else LAIRS
        val own = Explorers(missions.associateWith { none }, lairs.shuffled(random))
        val now = state.copy(seed = random.nextLong(), hands = state.hands.map { it + GOLD_FOUND }, own = own)

        return if (starts.isEmpty()) now else state.colors.indices.fold(now) { it, seat -> it.settingOut(Seat(seat)) }
    }

    /** With what the book has for the color of [seat], with no ship where nobody plays that. */
    private fun CatanState.settingOut(seat: Seat): CatanState {
        val outset = starts.getValue(color(seat))
        val home = hexes.at(outset.home, Hex::corners).single()
        val built = copy(
            buildings = buildings + (hexes.at(outset.harbor, Hex::corners).single() to Building(seat, isCity = true)) + (home to Building(seat)),
            routes = routes + (hexes.at(outset.road, Hex::sides).single() to Laid(seat, Build.ROAD)),
        )

        return if (seat in neutrals) built else built.launched(hexes.at(outset.ship, Hex::sides).single(), listOf(Cargo.SETTLER), seat).gaining(seat, island.yields(home))
    }

    companion object {
        /** A first map, where everything at home lies as in the book. */
        val LAND_HO by lazy {
            Expanse(
                """
                        m11 f9 . . N N
                       g3 p8 . . N N N
                      h4 p10 . . N . N N
                     p6 m12 f8 . . . . . .
                      g10 p4 . . S . S S
                       f11 h6 . . S S S
                        m3 f5 . . S S
                """,
                NORTH, SOUTH,
                starts = mapOf(
                    Color.RED to Outset(harbor = "1:3", ship = "1:2", home = "45:0", road = "45:0"),
                    Color.BLUE to Outset(harbor = "46:0", ship = "46:0", home = "0:3", road = "0:2"),
                    Color.WHITE to Outset(harbor = "23:3", ship = "23:2", home = "30:0", road = "30:0"),
                    Color.ORANGE to Outset(harbor = "23:0", ship = "23:0", home = "21:0", road = "21:0"),
                ),
            )
        }

        val LAIRS_SMALL by lazy {
            Expanse(
                """
                        11 9 . . N N N
                       3 8 . . N N N N
                      4 10 . . N N . N N
                     p6 12 8 . . . . . . .
                      10 4 . . S S . S S
                       11 6 . . S S S S
                        3 5 . . S S S
                """,
                NORTH + "aaa", SOUTH + "aaa", HOME,
            )
        }

        val LAIRS_LARGE by lazy {
            Expanse(
                """
                        2 9 . . N . N
                       11 8 . . N N N N
                      4 10 . . N N N N N
                     10 3 8 . . N . N . N
                    p6 5 4 5 . . . . . . .
                     3 10 6 . . S . S . S
                      8 4 . . S S S S S
                       11 6 . . S S S S
                        12 9 . . S . S
                """,
                NORTH_LARGE + "aaaa", SOUTH_LARGE + "aaaa", HOME_LARGE,
            )
        }

        val FISH_SMALL by lazy {
            Expanse(
                """
                        11 9 . . N N N
                       3 8 . . N N N N
                      4 10 . . N N . N N
                     p6 12 8 C . . . . . .
                      10 4 . . S S . S S
                       11 6 . . S S S S
                        3 5 . . S S S
                """,
                NORTH - 's' - 's' + "aaaii", SOUTH - 's' - 's' + "aaiii", HOME,
            )
        }

        val FISH_LARGE by lazy {
            Expanse(WIDER, NORTH_LARGE - 's' + "aaaaiii", SOUTH_LARGE - 's' + "aaaaiii", HOME_LARGE)
        }

        val SPICES_SMALL by lazy {
            Expanse(
                """
                        11 9 . . N N N N
                       3 8 . . N N N N N
                      4 10 . . N N . N . N
                     p6 12 8 C . . . . . . .
                      10 4 . . S S . S . S
                       11 6 . . S S S S S
                        3 5 . . S S S S
                """,
                NORTH - 's' + "iiijjj", SOUTH - 's' + "iiijjj", HOME,
            )
        }

        val SPICES_LARGE by lazy {
            Expanse(WIDER, NORTH_LARGE + "iiijjj", SOUTH_LARGE + "iiijjj", HOME_LARGE)
        }

        val ALL_SMALL by lazy {
            Expanse(
                """
                        11 9 . . N N N N N
                       3 8 . . N N N N N N
                      4 10 . . N N . N . N N
                     p6 12 8 C . . . . . . . .
                      10 4 . . S S . S . S S
                       11 6 . . S S S S S S
                        3 5 . . S S S S S
                """,
                NORTH - 's' + "aaaiiijjj", SOUTH - 's' + "aaaiiijjj", HOME,
            )
        }

        val ALL_LARGE by lazy {
            Expanse(
                """
                        2 9 . . N . N . N
                       11 8 . . N N N N N N
                      4 10 . . N N N N N N N
                     10 3 8 . . N . N . N . N
                    p6 5 4 5 C . . . . . . . .
                     3 10 6 . . S . S . S . S
                      8 4 . . S S S S S S S
                       11 6 . . S S S S S S
                        12 9 . . S . S . S
                """,
                NORTH_LARGE + "aaaaiiijjj", SOUTH_LARGE + "aaaaiiijjj", HOME_LARGE,
            )
        }

        /** What Fish for Catan and Spices for Catan both have with 5 and 6 players. */
        private const val WIDER = """
                    2 9 . . N . N N
                   11 8 . . N N N N N
                  4 10 . . N N N . . N
                 10 3 8 . . N . N N . N
                p6 5 4 5 C . . . . . . .
                 3 10 6 . . S . S S . S
                  8 4 . . S S S . . S
                   11 6 . . S S S S S
                    12 9 . . S . S S
        """
    }
}
