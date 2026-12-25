package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sheet
import com.sqftware.gamenight.table.SheetLine
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.counted
import com.sqftware.gamenight.table.inRows
import com.sqftware.gamenight.table.seats

/** The kingdom lies in two rows of five on the table, over the seven basic cards, a little smaller, and what its player has, over its names. A cell is as wide for its height as a card. */
private const val ACROSS = 70
private const val LARGE = 14
private const val SMALL = 10
private const val NAME = 2
private const val BASIC_ROW = LARGE * 2
private const val OWN_ROW = BASIC_ROW + SMALL
private const val NAME_ROW = OWN_ROW + SMALL
private const val DOWN = NAME_ROW + NAME

internal val playedPile = PileId("played")
internal val trashPile = PileId("trash")
internal fun supplyPile(card: Card) = PileId("supply of ${card.title}")
internal fun handPile(seat: Seat) = PileId("hand", seat)
internal fun deckPile(seat: Seat) = PileId("deck", seat)
internal fun discardPile(seat: Seat) = PileId("discard", seat)
internal fun laidPile(at: Int) = PileId("laid out $at")

/** What lies in the last row, by where it does and how many cards wide. */
private enum class Own(val title: String, val at: Int, val wide: Int = 1) {
    DECK("Deck", 0), PLAYED("In play", 1, wide = 4), DISCARDS("Discard", 5), TRASH("Trash", 6);

    val place get() = bare(at * SMALL, OWN_ROW, wide * SMALL, SMALL)
    val sign get() = Panel(PanelMake.PLAIN, title).at(bare(at * SMALL, NAME_ROW, wide * SMALL, NAME), PileId("name of $title"))
}

private fun pile(id: PileId, label: String, layout: PileLayout, cards: List<Card?>, place: PilePlace = PilePlace.AtSeat) = PileView(id, label, layout, cards.map { it?.piece }, place)

internal fun Realm.seen(seat: Seat): TableView = TableView(
    supplies() + mine(seat) + others(seat) + laidOut(seat) + pile(handPile(seat), "", PileLayout.SPREAD, this[seat].hand).copy(picked = treasuresPicked(seat)),
    notice = if (isOver) Notice(ending) else told?.run { Notice(text, this.seat) },
    facts = seats(players.size).filter { isOver || it != seat }.map { Fact(factOf(it), seats = setOf(it)) } + listOfNotNull(left(seat).takeIf { !isOver }?.let { Fact(it) }),
    ask = askOf(seat),
    sheet = if (isOver) sheet() else null,
    deck = Deck.KINGDOM,
)

private fun Realm.supplies(): List<PileView> = supply.entries.partition { it.key.isBasic }.let { (basics, kingdom) ->
    // The dearest first, as the rulebook lays them out
    fun List<Map.Entry<Card, Int>>.laid(high: Int, across: Int, top: Int) = mapIndexed { at, (card, left) ->
        pile(supplyPile(card), card.title, PileLayout.SUPPLY, listOf(card), bare(at % across * high, top + at / across * high, high, high)).copy(counts = listOf(left), faded = if (left == 0) setOf(0) else emptySet())
    }

    kingdom.sortedBy { it.key.cost }.laid(LARGE, ACROSS / LARGE, 0) + basics.laid(SMALL, ACROSS / SMALL, BASIC_ROW)
}

/** All that lies before the player who looks: their deck, which they may count, what is in play, the discards, which nobody may count, and the trash. */
private fun Realm.mine(seat: Seat) = listOf(
    pile(deckPile(seat), "Deck", PileLayout.STACK, this[seat].deck.map { null }, Own.DECK.place).counted(),
    pile(playedPile, "In play", PileLayout.SPREAD, current.inPlay, Own.PLAYED.place),
    pile(discardPile(seat), "Discard", PileLayout.STACK, this[seat].discard.takeLast(1), Own.DISCARDS.place),
    pile(trashPile, "Trash", PileLayout.STACK, trash, Own.TRASH.place),
) + Own.entries.map { it.sign }

/** The top of the discards of everyone else, or in its place what they show, for the table to stay where it is. More of them would leave a small phone no room for the board, and are only seen to show something. */
private fun Realm.others(seat: Seat) = seats(players.size).filter { it != seat }.mapNotNull { other ->
    this[other].run {
        when {
            shown.isNotEmpty() -> pile(PileId("shown", other), "Shown", PileLayout.ROW, shown)
            players.size <= Card.USUAL -> pile(discardPile(other), "Discard", PileLayout.ROW, discard.takeLast(1))
            else -> null
        }
    }
}

/** What they alone pick from, or show everyone, in place of the board. */
private fun Realm.laidOut(seat: Seat): List<PileView> {
    val ask = asked?.question?.asks?.get(seat)
    val laid = ask?.laid.orEmpty().ifEmpty { this[seat].shown.takeIf { ask != null || asked?.question?.isRead == true }.orEmpty() }.ifEmpty { return emptyList() }

    return laid.zip(inRows(listOf(laid.size), ACROSS, DOWN)).mapIndexed { at, (card, cell) -> pile(laidPile(at), "", PileLayout.STACK, listOf(card), cell.copy(shade = Shade.CHOICE)) } +
        // As large as what they lie over, for them to be in the middle of that
        pile(PileId("cover"), "", PileLayout.STACK, emptyList(), bare(0, 0, ACROSS, DOWN).copy(shade = Shade.CHOICE))
}

private fun Realm.treasuresPicked(seat: Seat): Set<Int> = if (seat == turn.seat && asked == null && turn.isBuying) toLay.toSet() else emptySet()

private fun Realm.factOf(seat: Seat): String = if (isOver) "${Count(this[seat].points, "point", "points")}" else "${Count(this[seat].hand.size, "card", "cards")}"

/** What the turn still has, but for the coins where its player is told what they have with those in hand. */
private fun Realm.left(seat: Seat): String = turn.run {
    listOfNotNull(Count(actions, "action", "actions").takeIf { !isBuying }, Count(buys, "buy", "buys"), Count(coins, "coin", "coins").takeIf { askOf(seat) != toSpend }).joinToString(" · ")
}

private val Realm.toSpend: String get() = "${Count(turn.coins + worth(toLay), "coin", "coins")} to spend"

private fun Realm.askOf(seat: Seat): String = when {
    isOver -> ""
    asked != null -> asked.question.asks[seat]?.says.orEmpty()
    seat != turn.seat || isTurnDone -> ""
    turn.isBuying -> toSpend
    else -> "Play an Action"
}

private val Realm.ending: String get() = if (supply.getValue(Card.PROVINCE) == 0) "The Provinces are gone" else "${Count(empties, "pile is", "piles are")} empty"

/** What everyone's points come from. */
private fun Realm.sheet(): Sheet {
    val worth = supply.keys.filter { card -> (card.isVictory || card == Card.CURSE) && players.any { card in it.cards } }.sortedByDescending { it.points }
    fun mark(player: Player, card: Card) = player.cards.count { it == card }.let { if (it == 0) "" else "$it × ${player.worth(card)}"}

    return Sheet(worth.map { card -> SheetLine(card.title, players.map { mark(it, card) }) } + SheetLine("Points", players.map { "${it.points}" }, sum = true))
}
