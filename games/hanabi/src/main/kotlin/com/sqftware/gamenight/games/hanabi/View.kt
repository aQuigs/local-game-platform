package com.sqftware.gamenight.games.hanabi

import com.sqftware.gamenight.games.hanabi.Hanabi.CLUES
import com.sqftware.gamenight.games.hanabi.Hanabi.discards
import com.sqftware.gamenight.games.hanabi.Hanabi.firework
import com.sqftware.gamenight.games.hanabi.Hanabi.pastCluesOption
import com.sqftware.gamenight.games.hanabi.Hanabi.stormsOption
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats

private val cluePile = PileId("clue tokens")
private val stormPile = PileId("storm tokens")

/** How wide the table's middle is, and how high in it the deck, a hand and the name over it, and the discards may be. */
private const val ACROSS = 60
private const val DECK = 7
private const val NAME = 3
private const val DISCARDS = 13

/**
 * The middle of the table as one of its [players] sees it: the hands of the others, each under its name where there are several, so that they are as large as they can be, then the deck
 * and the tokens, and the fireworks side by side, with the discards of each color under its own.
 */
internal class Ground(private val players: Int, private val colors: List<FireworkColor>) {
    private val name = if (players > 2) NAME else 0
    private val abreast = if (players > 3) 2 else 1
    private val room = ACROSS / abreast
    private val high = minOf((room - 1) / Hanabi.held(players), TALLEST)

    private val top = (players - 1 + abreast - 1) / abreast * (name + high + 1)
    private val step = ACROSS / colors.size
    private val card = minOf(step - 1, TALLEST)

    /** Where the hand lies of whoever has the [place]th turn after this player's. A last one alone in its row is in the middle of it. */
    fun hand(place: Int): PilePlace.Cell {
        val left = if (place == players - 2 && place % abreast == 0) (ACROSS - room) / 2 else place % abreast * room

        return bare(left, place / abreast * (name + high + 1) + name, room, high)
    }

    fun name(place: Int) = hand(place).run { bare(column, row - name, columns, name) }

    val deck = bare(0, top, DECK, DECK)
    val played = bare(DECK + 1, top, DECK, DECK)
    val turnsLeft = bare(0, top, DECK * 2, DECK)
    val clues = PilePlace.Cell(DECK * 2 + 4, top, Shade.SPACE, columns = 20, rows = DECK)
    val storms = PilePlace.Cell(ACROSS - 17, top + 1, Shade.SPACE, columns = 16, rows = DECK - 2)

    fun firework(color: FireworkColor) = bare(step * colors.indexOf(color) + (step - card) / 2, top + DECK + 1, card, card)

    fun discards(color: FireworkColor) = firework(color).run { bare(column, row + rows + 1, columns, DISCARDS) }

    private companion object {
        const val TALLEST = 10
    }
}

internal val HanabiState.ground get() = Ground(players, Hanabi.colors(rules))

/** Every pile but the tokens as [seat] sees it, with the others' hands before them in turn. */
internal fun HanabiState.laidOut(piles: List<PileView>, seat: Seat): List<PileView> {
    val others = seats.inTurnAfter(seat) - seat
    val lying = piles.filter { it.id != Hanabi.deck || it.pieces.isNotEmpty() }.map { pile -> marked(if (pile.id.seat in others) pile.copy(place = ground.hand(others.indexOf(pile.id.seat))) else pile) }
    val names = if (others.size == 1) emptyList() else others.mapIndexed { place, other -> Panel(PanelMake.PLAIN, other.named).at(ground.name(place), PileId("name", other)) }
    // Where the deck was
    val left = turnsLeft?.takeIf { it > 0 && table[Hanabi.played].isEmpty() && !isOver }?.let { Panel(PanelMake.PLAIN, if (it == 1) "Last turn" else "$it turns left").at(ground.turnsLeft, PileId("turns left")) }

    return lying + names + listOfNotNull(left)
}

internal val HanabiState.players get() = told.size
internal val HanabiState.seats: List<Seat> get() = seats(players)

/** The points of the show so far, which a storm too many leaves with none. */
internal val HanabiState.score get() = if (isLost) 0 else built

private val HanabiState.built get() = Hanabi.colors(rules).sumOf { table[firework(it)].size }

private val HanabiState.isLost get() = storms == rules[stormsOption]

private val HanabiState.isPerfect get() = built == Hanabi.colors(rules).size * HIGHEST

internal val HanabiState.isOver get() = isLost || isPerfect || turnsLeft == 0

/** What the crowd makes of it. */
internal val HanabiState.verdict: String get() = if (isLost) "The storm breaks, so the show is off: 0 points" else (if (score == 1) "1 point: " else "$score points: ") + when {
    isPerfect -> "legendary, with stars in everyone's eyes!"
    score > 20 -> "amazing, they'll talk about it for weeks!"
    score > 15 -> "excellent, the crowd is pleased"
    score > 10 -> "honorable, but quickly forgotten"
    score > 5 -> "mediocre, with a hint of applause"
    else -> "horrible, the crowd boos"
}

/** [pile] with all there is to tell of its cards that they do not show. */
private fun HanabiState.marked(pile: PileView): PileView {
    val seat = pile.id.seat

    return pile.copy(
        glow = lit?.takeIf { it.first == pile.id }?.second.orEmpty().associateWith { Glow.MOVED },
        // How many are left to draw is in play, as the last of them begins the end
        counters = if (pile.id == Hanabi.deck && pile.pieces.isNotEmpty()) mapOf(pile.pieces.lastIndex to pile.pieces.size) else emptyMap(),
        tags = if (seat == null || !rules[pastCluesOption] || isOver) emptyMap() else told.getValue(seat).withIndex().mapNotNull { (position, told) -> told.tag?.let { position to it } }.toMap(),
    )
}

internal val HanabiState.tokens get() = listOf(
    tokens(cluePile, CLUES, clues, "Clue token", "Used clue token", 0, ground.clues),
    tokens(stormPile, rules[stormsOption], rules[stormsOption] - storms, "Storm token", "Lightning", 2, ground.storms),
)

/** So [many] tokens, of which some are [left] with the first of their two pictures up. */
private fun tokens(id: PileId, many: Int, left: Int, name: String, spent: String, picture: Int, place: PilePlace.Cell): PileView {
    val each = List(many) { if (it < left) Token(TokenSheet.HANABITOKENS.picture(picture), name) else Token(TokenSheet.HANABITOKENS.picture(picture + 1), spent) }

    return PileView(id, "${name}s", PileLayout.SPREAD, each, place, kind = PieceKind.TOKEN)
}
