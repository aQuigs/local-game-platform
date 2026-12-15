package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.ORDINALS
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.bare

internal val tower = PileId("Tower")

/** So many cells across: a space to touch, and the picture of what stands on one. */
private const val SPACE = 10
private const val TALL = 26

/** How much of that picture is above its foot. */
private const val HEAD = 22

private val everywhere = with(PrintedBoard.DARKTOWER) { bare(0, 0, columns, rows) }
private val middle = Point(500, 500).cell(1, 1, up = 0)
private val denCell = with(PrintedBoard.DARKTOWER) { bare(columns - TALL, rows - TALL, TALL, TALL) }

private fun token(index: Int, name: String) = Token(TokenSheet.DARKTOWERPAWNS.picture(index), name)

private val Kingdom.pawn get() = token(ordinal, "Warrior of $title")
private val Kingdom.flag get() = token(Kingdom.entries.size + ordinal, "Flag of $title")
private val Key.token get() = token(2 * Kingdom.entries.size + ordinal, "$title Key")
private val pegasus = token(11, "Pegasus")
private val dragon = token(12, "Dragon")

/** All see the same, but for the numbers of what they carry and the keys of the riddle. */
internal fun DarkTowerState.seenBy(viewer: Seat) = TableView(listOf(standing(viewer)) + board() + held(), now.said, facts(viewer), board = PrintedBoard.DARKTOWER, ask = ask(viewer))

/** The tower, over the whole board while it is out, or else dark in its place there. */
private fun DarkTowerState.standing(viewer: Seat): PileView {
    val isLit = isTowerOut && (phase !is Phase.Riddle || viewer == turn)
    // Once it is at rest, whoever comes back is not to hear what it last played
    val tune = now.tower.tune.takeIf { isTowerOut || phase is Phase.Showing }
    val seen = (if (isLit) now.tower else now.tower.unlit).copy(tune = tune, isOut = isTowerOut)

    return PileView(tower, "Tower", PileLayout.STACK, listOf(seen), if (isTowerOut) everywhere else middle, kind = PieceKind.PROP, rolls = listOf(shown))
}

/** The tokens that each seat has, for all to see. */
private fun DarkTowerState.held() = world.bands.mapNotNull { (seat, band) ->
    val tokens = band.keys.map { it.token } + listOf(pegasus).filter { Item.PEGASUS in band.items }

    tokens.takeIf { it.isNotEmpty() }?.let { PileView(PileId("tokens", seat), "Tokens", PileLayout.ROW, it, kind = PieceKind.TOKEN) }
}

/** Only what holds something, or can be gone to, is there, and for every seat alike: whoever watches would keep what only some have as all of them last saw it. */
private fun DarkTowerState.board(): List<PileView> {
    val flags = world.bands.values.map { it.home }.map { home -> pile(PileId("${home.title} flag"), home.flag.name, listOf(home.flag), checkNotNull(Realm.space(Place.CITADEL, home).flag).standing()) }
    val waiting = listOf(pile(den, dragon.name, listOf(dragon), denCell)).filter { world.dragon == null }
    val spaces = (world.bands.values.map { it.at } + listOfNotNull(world.dragon) + seats.flatMap(::inReach)).distinct()

    return flags + waiting + spaces.map { space ->
        val standing = pawnsOn(space).map { world.bands.getValue(it).home.pawn } + listOf(dragon).filter { space == world.dragon }

        pile(space.pile, space.title, standing, if (standing.isEmpty()) space.center.around() else space.center.standing(standing.size))
    }
}

private fun pile(id: PileId, label: String, pieces: List<Token>, place: PilePlace) = PileView(id, label, PileLayout.SPREAD, pieces, place, kind = PieceKind.TOKEN)

/** So many side by side, with their feet on this point. */
private fun Point.standing(count: Int = 1) = cell(TALL * count, TALL, up = HEAD)

private fun Point.around() = cell(SPACE, SPACE, up = SPACE / 2)

private fun Point.cell(columns: Int, rows: Int, up: Int): PilePlace.Cell = with(PrintedBoard.DARKTOWER) {
    fun cells(thousandths: Int) = thousandths * this.columns / 1_000

    bare((cells(x) - columns / 2).coerceIn(0, this.columns - columns), this.rows - this.columns + cells(y) - up, columns, rows)
}

private fun DarkTowerState.facts(viewer: Seat): List<Fact> {
    val level = "Level ${rules[DarkTower.level]}"
    val round = if (phase == Phase.Choosing) Fact(level) else Fact("Round", "$round · $level")

    return listOf(round) + seats.flatMap { seat -> told(seat, isOwn = seat == viewer).map { it.copy(seats = setOf(seat)) } }
}

/** Only its own player is told all that a band carries. */
private fun DarkTowerState.told(seat: Seat, isOwn: Boolean): List<Fact> {
    val band = world.bands[seat] ?: return listOf(Fact("choosing"))

    return when {
        phase is Phase.Over && phase.score != null -> listOf(Fact("Score", "${phase.score} in $round rounds")).filter { seat == turn }
        phase == Phase.Choosing -> listOf(Fact(band.home.title))
        isOwn -> listOf("Warriors" to band.warriors, "Gold" to band.gold, "Food" to band.food).map { (what, count) -> Fact(what, "$count") } +
            (band.items - Item.PEGASUS).sorted().map { Fact(it.picture.word) }
        else -> listOf(Fact(band.army))
    }
}

private fun DarkTowerState.ask(viewer: Seat): String = when {
    phase == Phase.Choosing -> if (viewer in world.bands) "" else "Tap a Citadel"
    viewer != turn -> ""
    canRetreat -> "Battle"
    else -> when (phase) {
        is Phase.Stepping -> when {
            band.curse != null -> ""
            band.at != phase.from -> "Press ${place.key}, or step elsewhere"
            band.at.place == Place.FRONTIER -> "Step into ${band.kingdom.title}"
            Item.PEGASUS in band.items -> "Step, or fly with Pegasus"
            else -> "Step to a space, or stay"
        }
        is Phase.Riddle -> "Does this key go ${ORDINALS[phase.at]}?"
        Phase.Cursing -> "Curse whom?"
        Phase.Banishing -> "Put the Dragon in someone's way"
        else -> ""
    }
}
