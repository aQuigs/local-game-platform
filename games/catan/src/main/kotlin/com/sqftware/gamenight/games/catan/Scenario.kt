package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Print
import kotlin.random.Random

private val ASHORE = listOf(Build.ROAD, Build.SETTLEMENT, Build.CITY)
private val ABROAD = listOf(Build.ROAD, Build.SETTLEMENT, Build.HARBOR_SETTLEMENT, Build.VESSEL, Build.SETTLER)
private val AT_SEA = listOf(Build.SHIP, Build.ROAD, Build.SETTLEMENT, Build.CITY)
private const val RANDOM = "The islands lie as in the book, but their lands, numbers and harbors are at random, never a 6 or an 8 beside another or on gold"

/**
 * What a game sets out to do, of which its book has the [number] and [title]: how many points win it, how many a seat's first settlement in each area
 * away from home earns it, what there is to know [about] that, what a seat [builds] with, in its supply in this order, and by sea, how many [settlements]
 * it starts with, the last of them a city where it [startsWithCity], which [awards] there are and [kinds] of resource to trade, which [developments]
 * there are to buy with so many players, whether it [hasRobber], the [least] and the [most] players it is for if not any number, the [goal] for so many points to win, how its map is [laid] out, and a [random] one, if there may be, which [missions] everyone sets out on, and which maps it has for 3, 4, and 5 or 6
 * players, which are read only once one is played, since every game is made as the app starts.
 */
enum class Scenario(
    val number: Int, val title: String, val winning: Int, val reward: Int = 0, val about: String = "",
    val builds: List<Build> = ASHORE, val settlements: Int = 2, val startsWithCity: Boolean = false,
    val awards: List<Print> = listOf(Print.LONGEST_ROAD, Print.LARGEST_ARMY), val kinds: List<Resource> = Resource.RAW, val developments: (Int) -> List<Print> = { Box.of(it).developments }, val hasRobber: Boolean = true, val least: Int? = null, val most: Int? = null, val goal: (Int) -> String = { "The first to $it points on their own turn wins." }, val laid: String = "The map is the book's, with its harbors at random.",
    val random: String? = "$RANDOM.", val missions: List<Mission> = emptyList(), private val charts: () -> List<Waters> = { emptyList() },
) {
    CATAN(0, "Catan", winning = 10),
    KNIGHTS(
        0, "Cities & Knights", winning = 13, builds = ASHORE + listOf(Build.WALL, Build.KNIGHT, Build.STRONG_KNIGHT, Build.MIGHTY_KNIGHT), startsWithCity = true,
        awards = listOf(Print.LONGEST_ROAD), kinds = Resource.RAW + Resource.COMMODITIES, developments = { emptyList() },
    ),
    FISHERMEN(
        1, "The Fishermen of Catan", winning = 10, goal = { "The first to $it points on their own turn wins, or to ${it + 1} with the old boot." }, random = null,
        charts = {
            val small = Shoals(Box.BASE, numbers = listOf(4, 5, 6, 8, 9, 10), tokens = listOf(11, 10, 8))

            listOf(small, small, Shoals(Box.EXTENDED, numbers = listOf(4, 5, 5, 6, 8, 9, 9, 10), tokens = listOf(15, 15, 13)))
        },
    ),
    RIVERS(
        2, "The Rivers of Catan", winning = 10, builds = ASHORE + Build.BRIDGE, kinds = Resource.RAW + Resource.GOLD, random = null,
        charts = {
            val small = Valley(Box.BASE, listOf(Course(River.LONG, at = 3, turned = 3), Course(River.SHORT, at = 12, turned = 3)), rest = "ffffggggpphm", doubles = true)

            val large = listOf(Course(River.SHORT, at = 1, turned = 5), Course(River.LONG, at = 28, turned = 1), Course(River.THIRD, at = 17, turned = 0))

            listOf(small, small, Valley(Box.EXTENDED, large, rest = "ffffffggggggppphhhmm", doubles = false))
        },
    ),
    CARAVANS(
        3, "The Caravans", winning = 12, random = null,
        charts = {
            val small = Desert(Box.BASE, oases = listOf(9), camels = 22)

            listOf(small, small, Desert(Box.EXTENDED, oases = listOf(8, 21), camels = 33))
        },
    ),
    ATTACK(
        4, "Barbarian Attack", winning = 12, startsWithCity = true, awards = listOf(Print.LONGEST_ROAD), kinds = Resource.RAW + Resource.GOLD,
        developments = { ORDERS }, hasRobber = false, random = null,
        charts = {
            val small = Frontier(Box.BASE, "3 8 d 9 4 5 10 12 6 10 8 11 4 9 3 5 c 6 2", coast = "ffhhpppmgg", inland = "fphmmgg", army = 36)

            listOf(
                small, small,
                Frontier(Box.EXTENDED, "12 9 3 4 5 10 8 5 11 6 3 d c 8 10 4 6 c d 3 8 11 9 6 4 9 10 2 5 11", coast = "fffhhhppmmgg", inland = "ffhhpppmmmgggg", army = 48),
            )
        },
    ),
    LAND_HO(1, "Land Ho!", winning = 8, emptyList(), most = 4, { listOf(Expanse.LAND_HO, Expanse.LAND_HO) }),
    PIRATE_LAIRS(2, "Pirate Lairs", winning = 12, listOf(Mission.LAIRS), most = null, { listOf(Expanse.LAIRS_SMALL, Expanse.LAIRS_SMALL, Expanse.LAIRS_LARGE) }),
    FISH(3, "Fish for Catan", winning = 15, listOf(Mission.LAIRS, Mission.FISH), most = null, { listOf(Expanse.FISH_SMALL, Expanse.FISH_SMALL, Expanse.FISH_LARGE) }),
    SPICES(4, "Spices for Catan", winning = 15, listOf(Mission.FISH, Mission.SPICES), most = null, { listOf(Expanse.SPICES_SMALL, Expanse.SPICES_SMALL, Expanse.SPICES_LARGE) }),
    MISSIONS(5, "Explorers & Pirates", winning = 17, Mission.entries, most = null, { listOf(Expanse.ALL_SMALL, Expanse.ALL_SMALL, Expanse.ALL_LARGE) }),
    WAGONS(
        5, "Traders & Barbarians", winning = 13, startsWithCity = true, awards = listOf(Print.LARGEST_ARMY), kinds = Resource.RAW + Resource.GOLD,
        developments = ::errands, hasRobber = false, random = null,
        charts = {
            val small = Highways(Box.BASE.layout, "f f q f f p p c p g g g h h h m m m k", barbarians = "1:2 8:3 14:1", wares = 6)

            listOf(small, small, Highways(TRADE_LAYOUT, TRADE_MAP, barbarians = "2:2 16:3 31:1", wares = 9))
        },
    ),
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
                    harbors = "5:2 8:0 9:5 13:3 22:0 22:3 27:2 29:2 31:5", pirate = 18, isFair = true,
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
                    harbors = "4:4 8:2 9:2 18:5 22:3 27:2 27:5 29:0 33:4", pirate = 21, isFair = true,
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
                    harbors = "1:5 3:0 6:0 8:2 13:3 16:3 43:4 46:3 50:1 52:0 56:3", pirate = 24, isFair = true,
                ),
            )
        },
    ),
    FOG(
        3, "The Fog Islands", winning = 12,
        about = "A road or a ship that comes to a question mark turns it up. A land found there pays you one of its cards at once, and gold any card.", builds = AT_SEA,
        random = "$RANDOM, except under the question marks.",
        charts = {
            listOf(
                Chart(
                    """
                    ? ? s h6 f11
                    ? ? ? s f5 g3
                    s s s ? s p8 p9
                    s f6 p5 s ? s m4 s
                    s h11 f9 s ? s s
                    s m8 g10 s ? ?
                    s p12 s ? ?
                    """,
                    harbors = "3:0 4:1 17:0 19:3 24:1 27:3 35:2 40:4", pirate = 18, hidden = "s s a3 a3 g4 g5 h6 h8 m9 m10 p11 f12",
                ),
                Chart(
                    """
                    ? s h4 g10 m3
                    ? ? s p9 f6 h12
                    s s ? s s p10 m8
                    s m3 s ? ? s g11 s
                    g6 f4 s ? ? s f5
                    h9 p8 s ? ? s
                    p2 f5 s ? ?
                    """,
                    harbors = "2:0 4:1 4:5 17:0 19:4 26:3 32:0 39:2 39:4", pirate = 18, hidden = "s s a3 a4 g5 g6 h8 h9 m10 m11 p11 f12",
                ),
                Chart(
                    """
                    h5 p6 m3 d h11 h8 m11 g6
                    s g2 p4 m6 m10 p9 h12 f4 s
                    ? s f8 g9 h3 m12 g10 f3 s ?
                    s ? s s f5 g11 p8 s s ? s
                    ? ? ? s s s s ? ? ?
                    ? ? ? ? ? ? ? ? ?
                    a4 ? ? ? ? ? ? a10
                    """,
                    harbors = "0:0 2:5 4:0 7:5 9:4 15:1 20:3 23:2 32:2", pirate = 35, foreign = listOf(57, 64),
                    hidden = "s s s s s s s s s s s s a2 g2 g3 h4 h5 m5 m6 p8 p9 p9 f10 f11 f12",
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
    TRIBE(
        5, "The Forgotten Tribe", winning = 13,
        about = "Nobody settles on the small islands, and the robber never goes there, but the tribe on them has gifts for whoever comes by ship: a point, a development card, or a harbor to place by a building of yours.",
        builds = AT_SEA,
        random = "The small islands are the book's, with their harbors at random. The main island's lands and numbers are at random, never a 6 or an 8 beside another, nor a good number at its narrow end.",
        charts = {
            val small = Chart(
                """
                a m s d m g
                s s s s s s s
                g6 f9 m11 h5 f6 m4 s p
                s p10 h8 p4 g12 f5 p2 s s
                f11 g9 m3 p8 h10 g3 s f
                s s s s s s s
                d h s h d a
                """,
                harbors = "0:5 3:5 20:0 37:2 45:3 48:2", pirate = 2, robber = 49, foreign = listOf(0, 1, 3, 4, 5, 20, 37, 45, 46, 48, 49, 50), abroad = Abroad.BARREN,
                barred = listOf(18, 27, 35) to setOf(5, 6, 8, 9), begins = tribe(chits = "0:0 3:0 5:0 20:1 37:1 45:2 48:3 50:2", cards = "0:4 5:1 45:4 50:1"),
            )

            listOf(
                small, small,
                Chart(
                    """
                    d d s a a s p p
                    s s s s s s s s s
                    g3 h5 m11 p8 h4 f10 g4 h3 f8 m5
                    s f11 p12 f5 g10 p5 h9 g2 p9 h10 s
                    f6 m4 g9 h8 f11 m3 p4 g6 f3 m6
                    s s s s s s s s s
                    d d s m h s g a
                    """,
                    harbors = "1:0 3:5 6:0 7:0 57:3 58:2 61:2 63:3", pirate = 59, robber = 58, foreign = listOf(0, 1, 3, 4, 6, 7, 57, 58, 60, 61, 63, 64), abroad = Abroad.BARREN,
                    barred = listOf(26, 36, 47) to setOf(5, 6, 8, 9), begins = tribe(chits = "0:5 1:5 3:0 4:5 6:5 58:3 60:2 61:3 63:2 64:2", cards = "0:4 4:0 7:1 57:4 60:3 64:1"),
                ),
            )
        },
    ),
    CLOTH(
        6, "Cloth for Catan", winning = 14,
        about = "The villages on the small islands, where nobody settles and the robber never goes, trade cloth, and 2 cloth are worth a point. You get one as your ships first join a building of yours to a village, and one each time its number is rolled. " +
            "The ships on the way there stay. The pirate moves only for someone who trades with a village, and takes a card or a cloth. Once only 3 villages have any cloth, whoever has the most points wins.",
        builds = AT_SEA, settlements = 3, awards = listOf(Print.LARGEST_ARMY),
        random = "The small islands are the book's. The lands and numbers of the two large ones are at random, never a 6 or an 8 beside another.",
        charts = {
            val small = Chart(
                """
                f4 p6 h5 p11 g8
                g3 f12 s s f3 m9
                g12 s s a s s s
                s s d s s d s s
                s s s a s s m2
                h9 g2 s s p11 m4
                p10 f6 m5 g10 h8
                """,
                harbors = "0:0 3:5 5:4 10:1 32:1 33:4 38:2 40:3 42:2", pirate = 25, robber = 11, foreign = listOf(14, 20, 23, 29), abroad = Abroad.BARREN,
                begins = cloth(14 to (8 to 11), 20 to (9 to 10), 23 to (5 to 4), 29 to (3 to 6)),
            )

            listOf(
                small, small,
                Chart(
                    """
                    f4 p6 h5 g12 h3 p11 g8
                    g3 f12 s s s s f3 m9
                    g11 s s d s d s s p3
                    s s a s s s s a s s
                    m8 s s d s d s s m2
                    h9 g2 s s s s p11 m4
                    p10 f6 m5 f11 f8 g10 h6
                    """,
                    harbors = "0:0 3:5 5:5 7:4 14:1 42:1 43:4 50:2 52:3 53:2 56:2", pirate = 33, robber = 15, foreign = listOf(18, 20, 26, 31, 37, 39), abroad = Abroad.BARREN,
                    begins = cloth(18 to (5 to 2), 20 to (8 to 10), 26 to (9 to 4), 31 to (5 to 4), 37 to (12 to 6), 39 to (10 to 9)),
                ),
            )
        },
    ),
    PIRATES(
        7, "The Pirate Islands", winning = 10, developments = ::raiders, hasRobber = false, least = 3,
        about = "Your ships are one line, which goes the shortest way to the circle in your color, where you may settle, and on to your fortress. Once they are there, tap the fortress to attack it, which ends your turn. " +
            "With more warships than the die has, you drive a third of the pirates away. With as many you lose the ship nearest the fortress, and with fewer the nearest 2. With all the pirates gone, the fortress is your settlement.",
        builds = AT_SEA, awards = emptyList(), goal = { "Whoever has taken their fortress from the pirates and has $it points on their own turn wins." },
        laid = "The map is the book's, with its harbors at random and a settlement and a ship of everyone's on it.", random = null,
        charts = {
            val small = Chart(
                """
                a11 m6 s s g4 h5
                h s s d s m9 f10
                g4 s s d s f3 p8 f5
                s s m8 s s g6 h9 p12 s
                g10 s s d s p11 f8 p9
                h s s p s m5 f2
                a3 m6 s s g10 h4
                """,
                harbors = "4:5 5:1 5:5 12:1 28:1 37:2 44:2 49:2", pirate = 48, foreign = listOf(0, 1, 6, 9, 13, 16, 23, 30, 33, 38, 41, 45, 46), abroad = Abroad.BARREN,
                begins = pirates(
                    round = listOf(48, 47, 40, 32, 24, 15, 8, 2, 3, 10, 17, 25, 34, 42), calm = null,
                    Color.ORANGE to "45:3, 46:2, 49:0, 49:5", Color.BLUE to "38:0, 23:3, 26:3, 26:3", Color.WHITE to "13:1, 23:0, 26:0, 26:5", Color.RED to "0:0, 1:1, 4:3, 4:3",
                ),
            )

            listOf(
                small, small,
                Chart(
                    """
                    a3 s m6 s s p5 g4 h9
                    s s s s d s m3 h10 f11
                    a11 d m8 s s s f12 f6 p4 f10
                    s s s s d s g6 g4 m5 p8 s
                    a11 d m6 s s s p2 p10 h3 p5
                    s s s s d s g11 m9 h8
                    a3 s m8 s s f9 g5 f4
                    """,
                    harbors = "6:5 7:1 7:5 16:1 36:1 56:1 63:3 64:1 64:3", pirate = 60, foreign = listOf(0, 2, 12, 17, 18, 19, 31, 38, 39, 40, 52, 57, 59), abroad = Abroad.BARREN,
                    begins = pirates(
                        round = listOf(60, 51, 41, 30, 20, 11, 3, 4, 13, 22, 32, 43, 53, 61), calm = 30,
                        Color.BROWN to "57:4, 59:2, 62:4, 61:2", Color.GREEN to "57:0, 59:0, 62:0, 62:5", Color.ORANGE to "38:1, 40:1, 33:3, 33:3",
                        Color.BLUE to "17:2, 19:2, 33:0, 33:5", Color.WHITE to "0:3, 2:3, 5:3, 5:3", Color.RED to "0:5, 2:1, 5:5, 4:0",
                    ),
                ),
            )
        },
    ),
    WONDERS(
        8, "The Wonders of Catan", winning = 10, reward = 1,
        about = "Everyone may build one wonder. Once you have what its card asks for, play one of your ships onto the card, and that wonder is yours alone. Then tap the card to pay for a level, as many a turn as you can. " +
            "You start on the main island, but on no corner with a mark. Your first settlement on each small island is worth 1 more point.",
        builds = AT_SEA, goal = { "Whoever finishes the 4th level of a wonder on their own turn wins, as does anyone there with $it points and more levels than anyone else." },
        random = "The small islands and the deserts are the book's. The rest of the main island is at random, never with a 6 or an 8 beside another or the last of the deserts.",
        charts = {
            val small = Chart(
                """
                a8 h2 s m10 s s
                s s s f11 s d s
                m12 g6 h11 g10 p3 f9 d s
                s m3 g4 m6 p5 h4 d s s
                h8 p9 s s h10 s s a6
                s f3 s f8 g9 s f4
                m5 s p11 p2 s g5
                """,
                harbors = "14:5 16:5 17:0 22:4 23:2 39:4 42:0 42:2 47:2", pirate = null, robber = 19, foreign = listOf(0, 1, 37, 44, 50), abroad = Abroad.FIXED,
                barred = listOf(18, 26) to setOf(6, 8), begins = wonders(strait = "39:2 47:5", wasteland = "18:0 18:1 18:2 26:1 26:2", others = "39:1 39:3 47:0 47:4"),
            )

            listOf(
                small, small,
                Chart(
                    """
                    a8 s p10 s g12 s s s
                    s s h11 s f11 s s d d
                    s h2 p5 g6 h5 g3 p8 f11 d s
                    s s g9 m3 f4 m6 g10 p9 h10 d s
                    s s h8 p5 s h4 f8 m12 s s
                    a6 s f10 m3 s m9 g4 s f4
                    s m5 f9 s p2 p11 s a6
                    """,
                    harbors = "18:4 19:5 20:0 22:0 31:2 40:4 45:2 50:4 54:2 58:2 61:2", pirate = null, robber = 16, foreign = listOf(0, 48, 56, 64), abroad = Abroad.FIXED,
                    barred = listOf(24, 35) to setOf(6, 8),
                    begins = wonders(strait = "2:2 12:5 51:2 61:5", wasteland = "24:0 24:1 24:2 35:1 35:2", others = "2:1 2:3 12:0 12:4 51:1 51:3 61:0 61:4"),
                ),
            )
        },
    ),
    NEW_WORLD(
        9, "New World", winning = 12, reward = 1, about = "Wherever you start is home, on one island or two. Your first settlement on each other island is worth 1 more point.", builds = AT_SEA,
        laid = "The map is new each time, never with a 6 or an 8 beside another or on gold. In turn, everyone places its harbors, never right beside each other.", random = null,
        charts = {
            val small = Uncharted(rows = listOf(5, 6, 7, 8, 7, 6, 5), "f5 p5 g5 h4 m4 s19", numbers = listOf(1, 3, 3, 3, 2, 2, 3, 3, 2, 1), harbors = 9)

            listOf(small, small, Uncharted(rows = listOf(8, 9, 10, 11, 10, 9, 8), "f7 p7 g7 h7 m7 d3 a4 s21", numbers = listOf(2, 3, 4, 5, 5, 5, 5, 4, 4, 3), harbors = 11))
        },
    ),
    ;

    /** Of Explorers & Pirates, where crews are for its [missions] alone. */
    constructor(number: Int, title: String, winning: Int, missions: List<Mission>, most: Int?, charts: () -> List<Waters>) : this(
        number, title, winning, missions = missions, builds = if (missions.isEmpty()) ABROAD else ABROAD + Build.CREW, settlements = 1, awards = emptyList(), kinds = Resource.RAW + Resource.GOLD, developments = { emptyList() }, hasRobber = false, most = most, random = null, charts = charts,
    )

    /** What of that lies on the sides of the hexes. */
    val routes: List<Build> = listOf(Build.ROAD, Build.SHIP).filter(builds::contains)

    /** What a settlement becomes. */
    val city: Build = if (Build.HARBOR_SETTLEMENT in builds) Build.HARBOR_SETTLEMENT else Build.CITY

    val hasGold: Boolean get() = Resource.GOLD in kinds
    val hasCommodities: Boolean get() = Resource.COMMODITIES.any(kinds::contains)

    val hasDevelopments: Boolean by lazy { developments(3).isNotEmpty() }

    fun waters(players: Int): Waters = charts()[minOf(players, 5) - 3]
}

/** Where a scenario is played, by so many players. */
interface Waters {
    val hasPirate: Boolean get() = true

    /** With its harbors at random, or where it [isVaried] all of it. */
    fun dealt(random: Random, isVaried: Boolean): Island

    /** With what only this scenario lays out before play. */
    fun begun(state: CatanState): CatanState = state
}

/** What becomes of the lands abroad where a map is varied: they are shuffled too, or stay as they are, in some scenarios with nobody ever settling there. */
enum class Abroad { VARIED, FIXED, BARREN }

private val POOR_NUMBERS = setOf(2, 3, 11, 12)

/** What so many harbors trade: each resource, with wool twice where there are more than ten, and any for the rest. */
private fun trades(harbors: Int): List<Resource?> = (Resource.RAW + listOfNotNull(Resource.WOOL.takeIf { harbors > 10 })).let { kinds -> kinds + List(harbors - kinds.size) { null } }

/**
 * No map at all: so many of each of the [hexes] anywhere in these [rows], whose longest has a hex of the frame's sea at either end, where the robber and
 * the pirate wait, and so many of each of the [numbers] but 7 on the lands. Its harbors are for the players to place.
 */
class Uncharted(private val rows: List<Int>, private val hexes: String, private val numbers: List<Int>, private val harbors: Int) : Waters {
    override fun dealt(random: Random, isVaried: Boolean): Island {
        val all = rows(rows)
        val (pirate, robber) = all.filter { it.down == 0 }.run { first() to last() }
        val terrain = (all - pirate - robber).zip(hexes.split(' ').flatMap { each -> List(each.drop(1).toInt()) { Terrain.of(each[0]) } }.shuffled(random)).toMap()
        val places = terrain.values.count { it.isNumbered }
        val each = ((2..12) - 7).zip(numbers).flatMap { (number, count) -> List(count) { number } }.shuffled(random).take(places)

        return Island(
            all.associateWith { terrain[it] ?: Terrain.SEA }, random.laid(terrain, each), harbors = emptyMap(),
            areas = masses(terrain.filterValues { it.isLand }.keys), robber = robber, pirate = pirate, unplaced = trades(harbors).shuffled(random),
        )
    }
}

/** Each by which hex it is at, and which of its [parts], as its sides or its corners. */
internal fun <T> List<Hex>.at(each: String, parts: (Hex) -> List<T>): List<T> = each.split(' ').map { it.split(':').map(String::toInt) }.map { (hex, part) -> parts(this[hex])[part] }

/**
 * A map of the book: its hexes in rows, from the top left of the page as it lies with its right side up, each by its terrain's letter and its number, or a
 * dot where the island of the box itself goes. Each harbor is on one side of a hex, and the pirate starts on one, if there is one, as does the [robber], on whichever has its
 * number where that is at random, or else on a desert or a 12.
 *
 * Settlements start on what is not [foreign], and where nothing is, anywhere. The [areas] that a first settlement earns points in are so many hexes each,
 * or if none are said, each island there is, or that deserts make of one. What is [hidden] is shuffled, lands and numbers apart. Where its numbers are
 * at random, and it [isFair], those that seldom come up keep off the forests and pastures, and in any case off some hexes the numbers [barred] there. The
 * scenario then [begins] with whatever else it lays out.
 */
class Chart(
    map: String, harbors: String, private val pirate: Int?, private val robber: Int? = null, private val foreign: List<Int> = emptyList(), private val abroad: Abroad = Abroad.VARIED,
    private val areas: List<List<Int>> = emptyList(), private val hidden: String = "", private val isFair: Boolean = false,
    private val barred: Pair<List<Int>, Set<Int>> = emptyList<Int>() to emptySet(), private val begins: Chart.(CatanState) -> CatanState = { it },
) : Waters {
    private val rows = map.trim().lines().map { it.trim().split(' ') }
    internal val hexes = rows(rows.map { it.size })
    private val printed = hexes.zip(rows.flatten())
    private val harbors = sides(harbors)
    private val away = foreign.mapTo(mutableSetOf(), hexes::get)
    private val poor = barred.first.map(hexes::get)

    override val hasPirate get() = pirate != null

    internal fun sides(each: String) = hexes.at(each, Hex::sides)

    internal fun corners(each: String) = hexes.at(each, Hex::corners)

    override fun begun(state: CatanState) = begins(state)

    /** As it is printed, or where it is varied, with the lands at home and those abroad, with the sea around them, each shuffled among themselves, and then the numbers, but not those abroad that stay as they are. The harbors are always shuffled. */
    override fun dealt(random: Random, isVaried: Boolean): Island {
        val rest = printed.filter { it.second != "." }.associate { (hex, it) -> hex to Terrain.of(it[0]) }
        // Both are laid out around the same middle, so its hexes are where the dots are
        val main = if (rest.size == hexes.size) null else Box.EXTENDED.layout.dealt(random, shuffled = isVaried)
        val numbers = printed.mapNotNull { (hex, it) -> it.drop(1).toIntOrNull()?.let { number -> hex to number } }.toMap()
        // The deserts that part one land from another stay where they are, as does the sea about the islands
        val home = rest.keys.filter { it !in away && rest.getValue(it).isLand && it !in parting(rest) }
        val groups = if (!isVaried) emptyList() else if (abroad == Abroad.VARIED) listOf(home, away.toList()) else listOf(home.filter { it in numbers })
        val terrain = rest + groups.flatMap { group -> group.zip(group.map(rest::getValue).shuffled(random)) }
        val laid = groups.fold(numbers - groups.flatten().toSet()) { laid, group ->
            laid + random.laid(terrain.filterKeys(group::contains), group.mapNotNull(numbers::get)) { hex, number -> isApt(terrain.getValue(hex), number) && (hex !in poor || number !in barred.second) }
        }

        val all = hexes.associateWith { terrain[it] ?: main!!.terrain.getValue(it) }
        val land = all.filterValues { it.isLand }.keys

        return Island(
            all, laid + main?.numbers.orEmpty(), harbors.zip(trades(harbors.size).shuffled(random)).toMap(),
            start = land - away - parting(all),
            areas = areas.map { area -> area.map(hexes::get).filterTo(mutableSetOf(), land::contains) }.ifEmpty { masses(if (away.isEmpty()) land else land intersect away) },
            robber = robber?.let(hexes::get)?.let { marked -> if (isVaried && marked in numbers) home.first { laid[it] == numbers[marked] } else marked } ?: rest.keys.firstOrNull { terrain[it] == Terrain.DESERT } ?: rest.keys.first { laid[it] == 12 },
            pirate = pirate?.let(hexes::get),
            hidden = all.filterValues { it == Terrain.FOG }.keys.zip(under(random)).toMap(),
            barren = if (abroad == Abroad.BARREN) away else emptySet(),
        )
    }

    private fun isApt(terrain: Terrain, number: Int) = !isFair || number !in POOR_NUMBERS || terrain != Terrain.FOREST && terrain != Terrain.PASTURE

    /** What lies under the fog. */
    private fun under(random: Random): List<Pair<Terrain, Int?>> {
        val all = hidden.split(' ').filter { it.isNotEmpty() }
        val lands = all.map { Terrain.of(it[0]) }.shuffled(random)
        val numbers = all.mapNotNull { it.drop(1).toIntOrNull() }.shuffled(random).iterator()

        return lands.map { it to if (it.isNumbered) numbers.next() else null }
    }

    /** The deserts between home and what lies abroad. */
    private fun parting(terrain: Map<Hex, Terrain>) = terrain.filter { (hex, it) -> it == Terrain.DESERT && hex.beside.any(away::contains) }.keys
}

/** Each part of these hexes that hangs together. */
private fun masses(hexes: Set<Hex>): List<Set<Hex>> = hexes.map { it.region(hexes::contains) }.distinct()
