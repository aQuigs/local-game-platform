package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.part
import kotlin.math.PI
import kotlin.math.roundToInt

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Settle the island of Catan. Settlements are worth 1 point and cities 2, and the first to 10 points on their own turn wins."),
    Lesson(
        when (rules[Catan.board]) {
            Catan.BEGINNER -> "The island is laid out as for a first game, with everyone's first two settlements and roads on it and their starting cards dealt."
            Catan.RANDOM_NUMBERS -> "The island is laid out at random, and so are its numbers, but never a 6 or an 8 beside another. $PLACING"
            else -> "The island is laid out at random, with its numbers in a spiral from a corner. $PLACING"
        },
        title = "Setting up",
    ),
    Lesson(
        "Start your turn by rolling the dice. Every land with the number rolled gives a card to each settlement at its corners, and two cards to each city, whoever's turn it is.",
        title = "What the lands give",
        shows = yields,
    ),
    Lesson(
        "After the roll, trade and build as you like. Set out cards and tap the bank's stacks to ask for what you want. Tap a player to offer it to them, or wait for someone to accept and tap them. " +
            "Or trade with the bank: 4 of a kind for 1, 3 for 1 with a settlement on a 3:1 harbor, and 2 for 1 on a harbor of that resource.",
        title = "Trading",
    ),
    Lesson(
        "Build a road beside your own road or building, and a settlement where a road of yours reaches, but never right beside another settlement. A city replaces one of your settlements. The building costs show what each takes.",
        title = "Building",
        shows = sites,
    ),
    Lesson(
        "On a 7, anyone with more than 7 cards gives back half. Then the roller moves the robber to another land, which yields nothing while the robber is there, and takes a card at random from someone with a building beside it." +
            if (rules[Catan.friendly]) " The robber never goes beside anyone with only 2 points that everyone can see." else "",
        title = "The robber",
    ),
    Lesson("A development card can be played on your turn, one a turn and never the turn you bought it. A knight moves the robber. Victory point cards stay hidden and count at once.", title = "Development cards"),
    Lesson("The first with a road of 5 or more in a row gets the Longest Road, and the first to play 3 knights the Largest Army, each worth 2 points until someone else has more.", title = "Longest Road and Largest Army"),
    Lesson(
        listOfNotNull(
            if (rules[Catan.allBuild]) {
                "Between turns, everyone else with at least 2 cards may build and buy development cards, in turn. They can't trade or play a card then, and nobody wins before their own turn."
            } else {
                "The stone with the 1 marks whoever's turn it is. The third player to their left gets the 2 and goes next, in the same turn. They don't roll, and trade only with the bank, but they can build, play a development card and even win."
            },
            "With 5, the color nobody plays keeps its settlements on the island, where they get nothing.".takeIf { rules[Catan.board] == Catan.BEGINNER },
        ).joinToString(" "),
        title = "With 5 or 6 players",
        shows = pairs.takeIf { !rules[Catan.allBuild] },
    ),
)

private const val PLACING = "Everyone then places a settlement and a road beside it, in turn and then back the other way. The second settlement earns a card of each land around it."

private val me = Seat(0)

/** The beginner map with nothing built on it, once its first player has rolled. */
private val bareIsland get() = Catan.start(Catan.players.first, Rules.DEFAULT.with(Catan.board, Catan.BEGINNER), seed = 0).run {
    copy(buildings = emptyMap(), roads = emptyMap(), hands = hands.map { emptyList() }, hasRolled = true, phase = Phase.Playing)
}

private val yields: Illustration get() {
    val lands = Terrain.entries.filter { it.resource != null }

    return Illustration(
        lands.map { yielding(it, it.title) } + yielding(Terrain.MOUNTAINS, "To a city", isCity = true),
        lands.joinToString(", ", postfix = ". A city gets two cards.") { "${it.title} ${if (it.title.endsWith("s")) "give" else "gives"} ${it.resource!!.word.lowercase()}" },
    )
}

/** A land of this [terrain], and the cards that its number brings whoever has built at its top. */
private fun yielding(terrain: Terrain, caption: String, isCity: Boolean = false): Scene = bareIsland.run {
    val hex = island.land.first { island.terrain[it] == terrain }
    val built = copy(buildings = mapOf(hex.corners.first() to Building(me, isCity)))
    val cards = built.copy(dice = listOf(island.numbers.getValue(hex))).produced().hand(me).map { it.card }
    val gained = cards.mapIndexed { at, card -> PileView(PileId("gained $at"), "", PileLayout.STACK, listOf(card), bare(CARD_WIDE / 2 * at, 0, CARD_WIDE, CARD_WIDE)) }

    Scene(built.part(setOf(Piles.tile(hex), Piles.number(hex), Piles.corner(hex.corners.first()))), caption, next = TableView(gained, deck = Deck.RESOURCE))
}

/** Three lands that meet, with a settlement and two roads from it to where they do. */
private val sites: Illustration get() = bareIsland.run {
    val hexes = listOf(3, 4, 8).map(island.land.toList()::get)
    val around = hexes.flatMapTo(mutableSetOf()) { hex -> hex.corners.map(Piles::corner) + hex.sides.map(Piles::side) }
    val built = copy(buildings = mapOf(hexes[0].corners[0] to Building(me)), roads = hexes[0].sides.take(2).associateWith { me })
    val standing = hexes.map(Piles::tile) + built.buildings.keys.map(Piles::corner) + built.roads.keys.map(Piles::side)

    Illustration(
        listOf(Build.ROAD, Build.SETTLEMENT, Build.CITY).map { build ->
            val goes = built.spots().filter { it.build == build && it.to in around }.mapTo(mutableSetOf()) { it.to }

            Scene(built.part(goes + standing), build.title, goes = goes)
        },
        "From a settlement with two roads in a row, the next road can go on from any of their ends, a settlement can go only at the far end of the second road, and a city can go only where the settlement is.",
    )
}

/** Everyone around a table, whose turns go clockwise, with the stones before the first of them and whoever that pairs them with. */
private val pairs: Illustration get() = Illustration(
    listOf(5, 6).map { players ->
        val state = Catan.start(players, Rules.DEFAULT, seed = 0)

        Scene(
            TableView(
                state.seats.flatMap { seat ->
                    fun place(away: Int) = Vector(0.0, away.toDouble()).spun(2 * PI * seat.index / players)
                        .let { (x, y) -> PilePlace.Cell((ROUND + x).roundToInt(), (ROUND + y).roundToInt(), Shade.SPACE, TOKEN, TOKEN) }

                    listOfNotNull(
                        PileView(PileId("player", seat), "", PileLayout.STACK, listOf(piece(state.color(seat), Build.SETTLEMENT)), place(ROUND), kind = PieceKind.TOKEN),
                        state.stone(seat)?.let { PileView(Piles.stone(seat), "", PileLayout.STACK, listOf(it), place(ROUND / 2), kind = PieceKind.TOKEN) },
                    )
                },
            ),
            "$players players",
        )
    },
    "The player with the 2 is the third in turn after the player with the 1.",
)

/** How far the players sit from the middle of that table, in cells. */
private const val ROUND = 30

/** Only these [places] on the island, as a board of their own. */
private fun CatanState.part(places: Set<PileId>): TableView {
    val view = seenBy(me).run { copy(piles = piles.filter { it.id in places }, board = null) }
    val cells = view.piles.map { it.place as PilePlace.Cell }

    return view.part(cells.minOf { it.column }..cells.maxOf { it.column }, cells.minOf { it.row }..cells.maxOf { it.row })
}
