package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Seat
import kotlin.random.Random

/** The lands of the starting island but the pasture that is printed on the frame, with up to 4 players and with more. */
private const val HOME = "hhffffpppggmmm"
private const val HOME_LARGE = "hhhfffffpppppgggmmmmm"

/** What is hidden in each of the two areas with up to 4 players: every hex by its terrain, and the numbers of its lands. */
private val NORTH = Hidden("mmfpghss", listOf(3, 4, 5, 6, 9, 10))
private val SOUTH = Hidden("mfpgghss", listOf(4, 5, 8, 9, 10, 11))

/** The numbers of the lairs. */
private val LAIRS = listOf(3, 4, 5, 9, 10, 11)

/** Hexes by the letters of their terrain, and [numbers] for those that yield anything but gold, whose number its lair has. */
internal class Hidden(private val hexes: String, private val numbers: List<Int>) {
    operator fun plus(more: String) = Hidden(hexes + more, numbers)

    fun dealt(random: Random): List<Pair<Terrain, Int?>> {
        val left = numbers.shuffled(random).iterator()

        return hexes.map(Terrain::of).shuffled(random).map { it to if (it.resource == null) null else left.next() }
    }
}

/** Where a color starts by the book: its harbor settlement with a ship by it, and its settlement with a road, each at a corner or along a side of a hex. */
internal class Outset(val harbor: String, val ship: String, val home: String, val road: String)

/**
 * The map of an exploration, in rows as in its book: the starting island, each of its lands by its number and first its terrain, unless those are at random, then dots for
 * the sea, and what is hidden in the [north], each as an N, and in the [south], each as an S. Some of the [lairs]' numbers go to those that are captured. Everyone sets out on the [missions], from where they are
 * [printed][starts], or else from wherever they like.
 */
internal class Expanse(map: String, private val north: Hidden, private val south: Hidden, private val missions: List<Mission>, private val lairs: List<Int> = emptyList(), private val home: String = "", private val starts: Map<Color, Outset> = emptyMap()) : Waters {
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
            printed.mapValues { (hex) -> terrain[hex] ?: if (hex in hidden) Terrain.FOG else Terrain.SEA }, lands.mapValues { (_, each) -> each.filter(Char::isDigit).toInt() },
            harbors = emptyMap(), start = lands.keys, robber = null, hidden = hidden,
        )
    }

    override fun begun(state: CatanState): CatanState {
        val random = Random(state.seed)
        val none = Track(state.seats.map { 0 })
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
                NORTH, SOUTH, missions = emptyList(),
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
                NORTH + "aaa", SOUTH + "aaa", listOf(Mission.LAIRS), LAIRS, HOME,
            )
        }

        /** With 5 and 6 players one sea of each area lies open. */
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
                Hidden("mmmffpgghsaaaa", listOf(2, 3, 4, 5, 5, 6, 9, 9, 10)), Hidden("mmfppgghhsaaaa", listOf(3, 4, 4, 5, 8, 9, 10, 10, 11)), listOf(Mission.LAIRS), LAIRS + listOf(9, 10), HOME_LARGE,
            )
        }
    }
}
