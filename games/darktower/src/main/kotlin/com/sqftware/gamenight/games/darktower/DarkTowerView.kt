package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Point
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.closeTo

internal val tower = PileId("Tower")

/** So many cells across: a space to touch, and the picture of what stands on one. */
private const val SPACE = 10
private const val TALL = 26

/** How much of that picture is above its foot. */
private const val HEAD = 22

/** How wide the foot of the tower is. */
private const val TOWER = 50

private val middle = Point(500, 500).cell(TOWER, TOWER, up = TOWER / 2)

/** Clear of the corner that all of a board is seen from. */
private val denCell = with(PrintedBoard.DARKTOWER) { bare(0, rows - TALL, TALL, TALL) }

private fun token(index: Int, name: String) = Token(TokenSheet.DARKTOWERPAWNS.picture(index), name)

private val Kingdom.pawn get() = token(ordinal, "Warrior of $title")
private val Kingdom.flag get() = token(Kingdom.entries.size + ordinal, "Flag of $title")
internal val Key.token get() = token(2 * Kingdom.entries.size + ordinal, "$title Key")
private val pegasus = token(11, "Pegasus")
private val dragon = token(12, "Dragon")

/** The real tower is turned to face whoever's turn it is, for them alone to see what it shows. Everyone else sees the board, hears the tower and is told only what they hear. */
internal fun DarkTowerState.seenBy(viewer: Seat): TableView {
    val isOut = isTowerOut && viewer == turn
    val (board, piles) = if (isOut) PrintedBoard.TOWERPAD to Keypad.entries.map { it.pile } else PrintedBoard.DARKTOWER to board(viewer)
    val said = if (viewer == turn) now.said else now.heard

    return TableView(listOf(standing(isOut)) + piles + held(), said, facts(viewer), board = board, ask = ask(viewer), turned = facing(viewer), closely = closely(viewer))
}

/** For the kingdom that its pawn is in to be the nearest. */
private fun DarkTowerState.facing(viewer: Seat) = world.bands[viewer]?.kingdom?.ordinal ?: 0

/**
 * All that the pawn of [viewer] may step to from where it was as the turn began, which stays the same while it steps about. A player alone sees that of their next
 * turn as soon as the tower is down, rather than all of the board for a moment.
 */
private fun DarkTowerState.closely(viewer: Seat): PilePlace.Cell? = when (phase) {
    is Phase.Stepping if viewer == turn -> PrintedBoard.DARKTOWER.closeTo((inReach(viewer) + phase.from).flatMap { it.center.turned(facing(viewer)).run { listOf(standing(), around()) } })
    is Phase.Showing if isAlone && !isTowerOut -> passed().closely(viewer)
    else -> null
}

/** The tower, which is all there is to see beside its keys while it [isOut], or else dark in its place on the board, turned to the foot of its player's. */
private fun DarkTowerState.standing(isOut: Boolean): PileView {
    // Once it is at rest, whoever comes back is not to hear what it last played
    val tune = now.tower.tune.takeIf { isTowerOut || phase is Phase.Showing }
    val seen = (if (isOut) now.tower else now.tower.unlit).copy(tune = tune, isOut = isOut, faces = (-facing(turn)).mod(4))

    return PileView(tower, "Tower", PileLayout.STACK, listOf(seen), if (isOut) PilePlace.Looming else middle, kind = PieceKind.PROP, rolls = listOf(shown))
}

/** The tokens that each seat has, for all to see. */
private fun DarkTowerState.held() = world.bands.mapNotNull { (seat, band) ->
    val tokens = band.keys.map { it.token } + listOf(pegasus).filter { Item.PEGASUS in band.items }

    tokens.takeIf { it.isNotEmpty() }?.let { PileView(PileId("tokens", seat), "Tokens", PileLayout.ROW, it, kind = PieceKind.TOKEN) }
}

/** Only what holds something, or can be gone to, is there, and for every seat alike: whoever watches would keep what only some have as all of them last saw it. */
private fun DarkTowerState.board(viewer: Seat): List<PileView> {
    fun Point.seen() = turned(facing(viewer))

    val flags = world.bands.values.map { it.home }.map { home -> pile(PileId("${home.title} flag"), home.flag.name, listOf(home.flag), checkNotNull(Realm.space(Place.CITADEL, home).flag).seen().standing()) }
    val waiting = listOf(pile(den, dragon.name, listOf(dragon), denCell)).filter { world.dragon == null }
    val spaces = (world.bands.values.map { it.at } + listOfNotNull(world.dragon) + seats.flatMap(::inReach)).distinct()

    return flags + waiting + spaces.map { space ->
        val standing = pawnsOn(space).map { world.bands.getValue(it).home.pawn } + listOf(dragon).filter { space == world.dragon }

        pile(space.pile, space.title, standing, space.center.seen().run { if (standing.isEmpty()) around() else standing(standing.size) })
    }
}

internal fun pile(id: PileId, label: String, pieces: List<Token>, place: PilePlace.Cell) = PileView(id, label, PileLayout.SPREAD, pieces, place.copy(shade = Shade.OUTLINED), kind = PieceKind.TOKEN)

/** So many side by side, with their feet on this point, as close as they stand. */
internal fun Point.standing(count: Int = 1) = cell((TALL * TokenSheet.DARKTOWERPAWNS.wide(count)).toInt(), TALL, up = HEAD)

internal fun Point.around() = cell(SPACE, SPACE, up = SPACE / 2)

private fun Point.cell(columns: Int, rows: Int, up: Int): PilePlace.Cell = with(PrintedBoard.DARKTOWER) {
    fun cells(thousandths: Int) = thousandths * this.columns / 1_000

    bare((cells(x) - columns / 2).coerceIn(0, this.columns - columns), this.rows - this.columns + cells(y) - up, columns, rows)
}

private fun DarkTowerState.facts(viewer: Seat): List<Fact> {
    val level = "Level ${rules[DarkTower.level]}"
    val round = if (phase == Phase.Choosing) Fact(level) else Fact("Round", "$round · $level")

    return listOf(round) + seats.flatMap { seat -> told(seat, isOwn = seat == viewer).map { it.copy(seats = setOf(seat)) } }
}

/** Only its own player is told what a band carries. */
private fun DarkTowerState.told(seat: Seat, isOwn: Boolean): List<Fact> {
    val band = world.bands[seat] ?: return listOf(Fact("choosing"))

    return when {
        phase is Phase.Over && phase.score != null -> listOf(Fact("Score", "${phase.score} in $round rounds")).filter { seat == turn }
        phase == Phase.Choosing -> listOf(Fact(band.home.title))
        isOwn -> listOf("Warriors" to band.warriors, "Gold" to band.gold, "Food" to band.food).map { (what, count) -> Fact(what, "$count") } +
            (band.items - Item.PEGASUS).sorted().map { Fact(it.picture.word) }
        else -> emptyList()
    }
}

private fun DarkTowerState.ask(viewer: Seat): String = when {
    phase == Phase.Choosing -> if (viewer in world.bands) "" else "Tap a Citadel"
    viewer != turn -> ""
    else -> when (phase) {
        is Phase.Stepping -> when {
            band.curse != null -> ""
            band.at != phase.from -> "Press ${place.key}, or step elsewhere"
            band.at.place == Place.FRONTIER -> "Step into ${band.kingdom.title}"
            Item.PEGASUS in band.items -> "Step, or fly with Pegasus"
            else -> "Step to a space, or stay"
        }
        Phase.Banishing -> "Put the Dragon in someone's way"
        else -> ""
    }
}
