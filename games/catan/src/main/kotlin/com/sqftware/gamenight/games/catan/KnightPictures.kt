package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Piece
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
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.later

private val me = Seat(0)
private val other = Seat(1)

/** The size of an improvement or a die in these, in cells, and of the row it is in. */
private const val SIDE = 12
private const val ROW = 14

/** The first map with nothing built on it, once its first player has rolled. */
private val bareRealm get() = CitiesKnights.start(CitiesKnights.players.first, Rules.DEFAULT.with(Catan.board, Catan.BEGINNER), seed = 0).bare

/** What each land gives a city. */
internal val cityYields: Illustration get() = Illustration(
    later { LANDS.map { bareRealm.yielding(it, it.title, isCity = true) } },
    LANDS.joinToString("; ", postfix = ".") { it.giving(bareRealm.own.yields(Building(me, isCity = true), it).filterNotNull()) },
)

/** The numbers of the red die that a gate opens with, a level to a row. */
internal val gates: Illustration get() = Illustration(
    later { listOf(Scene(TableView((1..Area.GREATEST).flatMap(::row)))) },
    "With the first level of an area a red 1 or 2 draws a card, and each level adds the next number, until the fifth draws with any.",
)

private fun row(level: Int): List<PileView> {
    val top = (level - 1) * ROW
    val dice = (1..6).filter { drawsWith(level, red = it) }.map { OddDie(DieShape.LARGE, Dye.RED, "$it") }

    return listOf(beside("level $level", marker(Area.TRADE, level), 0, top)) + dice.mapIndexed { at, die -> beside("die $level $at", die, (at + 1) * ROW, top, PieceKind.DIE) }
}

/** What the third level of each area is good for. */
internal val abilities: Illustration get() = Illustration(
    later {
        listOf(
            able(Area.TRADE, "trades any 2 alike", from = List(2) { Resource.CLOTH.card }, to = Resource.BRICK.card),
            able(Area.POLITICS, "makes strong knights mighty", from = listOf(ready(rank = 2)), to = ready(rank = 3)),
            able(Area.SCIENCE, "gives any resource when a roll gives you nothing", from = emptyList(), to = Resource.WOOL.card),
        )
    },
    "The Merchant Guild trades 2 of any commodity for 1 card. The Fortress makes a strong knight mighty. The Aqueduct gives any resource when a roll gives you nothing.",
)

private fun ready(rank: Int) = bareRealm.token(Knight(me, rank, isActive = true))

private fun able(area: Area, does: String, from: List<Piece>, to: Piece) = Scene(
    TableView(listOf(beside("marker", marker(area, Area.ABLE), 0, 0)) + inRow(from), deck = Deck.RESOURCE),
    "${area.titles[Area.ABLE - 1]} $does",
    next = TableView(inRow(listOf(to)), deck = Deck.RESOURCE),
)

private fun inRow(pieces: List<Piece>) = pieces.mapIndexed { at, piece -> beside("piece $at", piece, (at + 1) * ROW, 0, if (piece is Token) PieceKind.TOKEN else PieceKind.CARD) }

internal fun beside(name: String, piece: Piece, column: Int = 0, row: Int = 0, kind: PieceKind = PieceKind.TOKEN, wide: Int = SIDE, tall: Int = wide) =
    PileView(PileId(name), "", PileLayout.STACK, listOf(piece), PilePlace.Cell(column, row, Shade.SPACE, wide, tall), kind = kind)

/** A city at the fourth level of an area, before and after. */
internal val founding: Illustration get() = Illustration(later { listOf(bareRealm.founding) }, "A city gets a gate around it, and is worth 4 points in all.")

private val CatanState.founding: Scene get() {
    val city = island.land.flatMap { it.corners }.first { corner -> corner.hexes.all(island.land::contains) }
    val able = copy(buildings = mapOf(city to Building(me, isCity = true))).holding(me, List(Area.GREAT) { Resource.CLOTH })
        .ruled { copy(levels = levels.map { it + (Area.TRADE to Area.ABLE) }) }
    val shown = (city.hexes.map(Piles::tile) + Piles.corner(city) + Piles.metropolis(Area.TRADE)).toSet()

    return Scene(able.part(shown), next = able.improving().single().run { effect(move) }.part(shown))
}

/** Each rank, inactive and active, and then all that an active one can do. */
internal val knighthood: Illustration get() = Illustration(
    later { listOf("Basic" to 1, "Strong" to 2, "Mighty" to 3).map { (name, rank) -> ranked(name, rank) } + bareRealm.marches },
    "A basic knight has a strength of 1, a strong one 2 and a mighty one 3. An inactive one is gray and an active one is in color. " +
        "An active strong knight where two roads meet can go to the end of one, or to the end of the other in place of the basic knight there, or drive the robber from the land beside it.",
)

private fun ranked(name: String, rank: Int) = Knight(me, rank).let { knight ->
    fun seen(knight: Knight) = TableView(listOf(beside("knight", bareRealm.token(knight), 0, 0)))

    Scene(seen(knight), "$name, strength $rank", next = seen(knight.activated))
}

private val CatanState.marches: Scene get() {
    val hex = robber!!
    val roads = hex.sides.take(2)
    val from = roads[0].ends.single { it in roads[1].ends }
    val ready = copy(routes = roads.associateWith { Laid(me, Build.ROAD) }).ruled { copy(hasLanded = true, knights = mapOf(from to Knight(me, rank = 2, isActive = true), roads[1].other(from) to Knight(other))) }
    val goes = ready.acting().mapTo(mutableSetOf()) { (it.move as Move.Play).to }

    return Scene(ready.part(goes + Piles.tile(hex) + Piles.corner(from) + roads.map(Piles::side)), "What an active one may do", goes = goes)
}

/** Two cities as the barbarians land, held by too few knights and by enough. */
internal val landing: Illustration get() = later {
    listOf(bareRealm.landing(1, "2 barbarians beat 1"), bareRealm.landing(2, "They don't beat 2"))
}.captioned("The barbarians are as strong as the 2 cities on the island. Against a strength of 1 the city of whoever gave nothing falls. Against 2 it stands, and whoever gave them is a Defender of Catan. Either way the knight is inactive after that.")

private fun CatanState.landing(rank: Int, caption: String): Scene {
    val hex = island.land.first()
    val (mine, theirs, post) = listOf(0, 2, 4).map(hex.corners::get)
    val before = copy(buildings = mapOf(mine to Building(me, isCity = true), theirs to Building(other, isCity = true)), phase = Landed)
        .ruled { copy(knights = mapOf(post to Knight(other, rank, isActive = true))) }
    val shown = (listOf(mine, theirs, post).map(Piles::corner) + Piles.tile(hex)).toSet()

    return Scene(before.part(shown), caption, next = before.eventful().part(shown))
}
