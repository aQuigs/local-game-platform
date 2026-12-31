package com.sqftware.gamenight.games.regicide

import com.sqftware.gamenight.games.regicide.Regicide.castle
import com.sqftware.gamenight.games.regicide.Regicide.discards
import com.sqftware.gamenight.games.regicide.Regicide.enemy
import com.sqftware.gamenight.games.regicide.Regicide.jesters
import com.sqftware.gamenight.games.regicide.Regicide.played
import com.sqftware.gamenight.games.regicide.Regicide.tavern
import com.sqftware.gamenight.games.regicide.Regicide.used
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.written

/** In cells, each shaped as a card is: how large a deck with its name over it, the enemy, and what there is to know of it are. */
private const val NAME = 1
private const val CARD = 4
private const val DECK = NAME + CARD
private const val ENEMY = 8
private const val PANEL = 3
internal const val ACROSS = CARD + 1 + ENEMY + 1 + CARD

/** The decks to the left of the enemy and what there is to know of it to the right, over what was played against it. */
internal val places: Map<PileId, PilePlace.Cell> = mapOf(
    castle to bare(0, NAME, CARD, CARD),
    tavern to bare(0, DECK + NAME, CARD, CARD),
    enemy to bare(CARD + 1, 0, ENEMY, DECK * 2),
    played to bare(0, DECK * 2 + NAME, ACROSS - CARD - 1, CARD),
    discards to bare(ACROSS - CARD, DECK * 2 + NAME, CARD, CARD),
    jesters to bare(0, DECK * 3 + NAME, CARD, CARD),
    used to bare(CARD + 1, DECK * 3 + NAME, CARD, CARD),
)

private val named = setOf(castle, tavern, discards, jesters)

private fun PileView.name() = Panel(PanelMake.PLAIN, "$label ${pieces.size}").at((place as PilePlace.Cell).run { bare(column, row - NAME, columns, NAME) }, PileId("${id.name} name"))

private fun panel(at: Int, lead: String, words: String) = Panel(PanelMake.PLAIN, words, lead).at(bare(ACROSS - CARD, at * PANEL, CARD, PANEL), PileId(lead))

/** [piles] with how many cards there are in each deck, and what the enemy has left, hits for and is immune to. */
internal fun RegicideState.arranged(piles: List<PileView>): List<PileView> {
    val lying = piles.filter { it.id != used || it.pieces.isNotEmpty() }.map { if (it.id == enemy) it.copy(tally = dealt?.let { damage -> (-damage).written }.orEmpty()) else it }

    return lying + lying.filter { it.id in named }.map { it.name() } + listOf(
        panel(0, "Health", "${health.coerceAtLeast(0)}"),
        panel(1, "Attack", "$threat"),
        panel(2, "Immune to", if (isImmune) foe.suit.word else "Nothing"),
    )
}

/** The damage of the last attack, once it is done and until the next move. */
private val RegicideState.dealt get() = attack?.takeIf { stage !in Stage.HEAL..Stage.STRIKE }?.let(::damageOf)

/** All that is left to do for whoever plays alone and has no cards that would do. */
private const val NEW_HAND = "Use a Jester"

internal val RegicideState.ask: String get() = when (stage) {
    Stage.ATTACK -> if (hand.isEmpty()) (if (mayYield) "Yield" else NEW_HAND) else if (mayYield) "Attack, or yield" else "Attack"
    Stage.DEFEND -> if (canCover) "Discard $threat or more" else NEW_HAND
    Stage.NAME -> "Choose who goes next"
    else -> ""
}
