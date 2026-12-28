package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.cover
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.inOneRow
import com.sqftware.gamenight.table.inRows
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.over

/**
 * The middle of the table is so many cells across and down, each as wide for its height as a card, with the decks at its sides so wide.
 * Nothing lies in the last row, since cards that are fanned there would have the table take all the height that others need.
 */
private const val ACROSS = 48
private const val DOWN = 29
private const val SIDE = 7

/** How high a card is at most that is laid out to be picked, for a word at its foot to stay a small one. */
private const val LAID = 17

/** The room that such a word has over the row below. */
private const val FOOT = 2

/** Between the decks, how high the monsters lie, and at most how wide each, over what each side comes to and what was played for it. */
private const val FOES = 16
internal const val FOE = 13
private const val SCORE = 4
private const val SCORE_WIDE = 14

/** How large the die is where it has the middle to itself. */
private const val DIE = 10

private const val SWORDS = "⚔\uFE0E"

private val room = PileId("room")
private val diePile = PileId("die")
private fun shownPile(index: Int) = PileId("shown $index")

/** Of the seat it is for, or someone who watches would be shown where two of them have the same laid out. */
private fun laidPile(index: Int, by: Seat) = PileId("laid out $index", by)
private fun handPile(seat: Seat) = PileId("hand", seat)

internal fun deckPile(areDoors: Boolean) = PileId(if (areDoors) "Door deck" else "Treasure deck")
internal fun discardPile(areDoors: Boolean) = PileId(if (areDoors) "Door discard" else "Treasure discard")
internal fun ownedPile(seat: Seat) = PileId("owned", seat)
internal fun foePile(number: Int) = PileId("monster $number")
internal fun sidePile(isAgainst: Boolean) = PileId(if (isAgainst) "played against" else "played for")

/** What [by] is shown. */
internal fun Table.seen(by: Seat): TableView = TableView(
    inMiddle(by) + around(by).map(::inFrontOf) + PileView(handPile(by), "", PileLayout.SPREAD, this[by].hand.map { it.piece }, deck = Deck.DUNGEON_DOORS),
    notice = told,
    facts = around(by).flatMap { factsOf(it, by) },
    ask = asking(by),
    deck = Deck.DUNGEON_DOORS,
    silence = asked?.question?.silence?.let { (it.option as? Option.Word)?.says } ?: if (fight?.claim != null) OKAY.says else "",
)

// Where all of it lies

internal fun lying(id: PileId, pieces: List<Piece?>, cell: PilePlace.Cell, label: String = "", deck: Deck = Deck.DUNGEON_DOORS, layout: PileLayout = PileLayout.STACK, kind: PieceKind = PieceKind.CARD) =
    PileView(id, label, layout, pieces, cell, kind = kind, deck = deck)

private fun Table.inMiddle(by: Seat): List<PileView> {
    val decks = listOf(true to 0, false to ACROSS - SIDE).flatMap { (areDoors, column) ->
        val (deck, discard) = stock(areDoors)
        val name = if (areDoors) "Door" else "Treasure"

        listOf(
            lying(deckPile(areDoors), deck.map { null }, bare(column, 0, SIDE, SIDE), "$name deck", if (areDoors) Deck.DUNGEON_DOORS else Deck.DUNGEON_TREASURES),
            lying(discardPile(areDoors), discard.map { it.piece }, bare(column, SIDE, SIDE, SIDE), "$name discards"),
        )
    }
    val isFree = fight == null && shown.isEmpty()
    val dieCell = if (isFree) bare((ACROSS - DIE) / 2, (DOWN - DIE) / 2, DIE, DIE) else bare(0, SIDE * 2, SIDE, SIDE)
    val die = lying(diePile, listOfNotNull(thrown?.let { Die(it.face) }), dieCell.copy(shade = Shade.SPACE), layout = PileLayout.SPREAD, kind = PieceKind.DIE).copy(rolls = listOfNotNull(thrown?.number))

    return listOf(lying(room, emptyList(), bare(0, 0, ACROSS, DOWN))) + decks + die + fight?.let(::battle).orEmpty() + turnedUp() + laidOut(by)
}

/** The monsters, and under them what each side comes to over what was played for it. */
internal fun Table.battle(fight: Fight): List<PileView> {
    val between = ACROSS - SIDE * 2 - 2
    val wide = minOf(FOE, between / fight.foes.size.coerceAtLeast(1))
    val foes = fight.foes.mapIndexed { index, foe -> lying(foePile(foe.number), foe.pieces, bare((ACROSS - wide * fight.foes.size) / 2 + wide * index, 0, wide, FOES), "Monster", layout = PileLayout.FAN) }
    val isAhead = isWinning(fight)
    val sides = listOf(false, true).flatMap { isAgainst ->
        val (who, total) = if (isAgainst) (if (fight.many == 1) "Monster" else "Monsters") to theirs(fight) else fight.fighters.named to ours(fight)
        val score = Phrase("$total", who, if (isAgainst == isAhead) Paper.RED else Paper.GREEN)
        val slip = if (isAgainst) ACROSS / 2 + 1 else ACROSS / 2 - 1 - SCORE_WIDE
        val played = fight.played.filter { it.isAgainst == isAgainst }.map { it.copy.piece }
        // Under the middle of the slip, for as long as they fit in their half of the table
        val room = (SIDE * played.size).coerceIn(SIDE, ACROSS / 2)
        val half = if (isAgainst) ACROSS / 2 else 0
        val from = (slip + (SCORE_WIDE - room) / 2).coerceIn(half, half + ACROSS / 2 - room)

        listOf(
            lying(PileId("strength of ${if (isAgainst) "monsters" else "players"}"), listOf(score), bare(slip, FOES, SCORE_WIDE, SCORE + 1), kind = PieceKind.SLIP),
            lying(sidePile(isAgainst), played, bare(from, FOES + SCORE + 1, room, SIDE), "Played ${if (isAgainst) "against" else "for"} them", layout = PileLayout.FAN),
        )
    }

    return foes + sides
}

/** What changes the monster shows over it, for it to lie whole. */
private val Foe.pieces: List<Piece> get() = (enhancers + listOfNotNull(mate) + copy).map { it.piece }

/** What is turned up for everyone to see, over a fight if there is one. */
private fun Table.turnedUp(): List<PileView> {
    val from = SIDE + 1
    val cells = inOneRow(shown.size, from, ACROSS - from, 0, DOWN)

    return shown.zip(cells).mapIndexed { index, (copy, cell) -> lying(shownPile(index), listOf(copy.piece), if (fight == null || winners.isNotEmpty()) cell else cell.over()) }
}

/** A card laid out for one player over the middle, with a word at its foot for what becomes of it. */
private class Spread(val copy: Copy, val tag: String? = null)

private const val GET = "you get"
private const val GIVE = "you give"

/** What [by] is shown there to pick from that lies nowhere else that they could touch it, in rows. */
private fun Table.spread(by: Seat): List<List<Spread>> {
    val desk = this[by].desk
    fun row(cards: List<Copy>, tag: String? = null) = cards.map { copy -> Spread(copy, tag.takeIf { copy in desk?.goods.orEmpty() }) }
    val offer = offerTo(by)

    return when {
        winners.isNotEmpty() -> emptyList()
        asked != null -> asked.question.asks[by]?.run { options.cards + laid }.orEmpty().filter { it !in this[by].cards && it !in shown }.groupBy(::ownerOf).values.map(::row)
        offer != null -> this[offer].desk?.goods.orEmpty().partition { it in this[offer].cards }.let { (got, given) -> listOf(got.map { Spread(it, GET) }, given.map { Spread(it, GIVE) }) }
        desk is Desk.Trading -> if (desk.isOffered) emptyList() else listOf(row(this[desk.with].items(), GET), row(this[by].items(), GIVE))
        desk is Desk.Selling -> listOf(this[by].laidCards, this[by].hand).map { cards -> row(cards.filter { it.card.item != null }, "for sale") }
        desk is Desk.Pricing -> listOf(row(fight?.let { this[it.fighter].items() }.orEmpty(), GET))
        desk is Desk.Browsing -> listOf(row(stock(desk.areDoors).discard.asReversed()))
        else -> emptyList()
    }.filter { it.isNotEmpty() }
}

private fun Table.laidOut(by: Seat): List<PileView> {
    val rows = spread(by).ifEmpty { return emptyList() }

    // Kept before any card has a word too, for none to move as it gets one
    val apart = if (this[by].desk is Desk.Browsing) 0 else FOOT

    return rows.flatten().zip(inRows(rows.map { it.size }, ACROSS, DOWN, most = LAID, apart = apart)).mapIndexed { index, (card, cell) ->
        lying(laidPile(index, by), listOf(card.copy.piece), cell.over()).copy(tags = card.tag?.let { mapOf(0 to Tag(it)) }.orEmpty())
    } + cover(ACROSS, DOWN).copy(id = PileId("laid out", by))
}

/** What lies before a player, with whatever lets them use an item beside it. */
private val Player.inOrder: List<Laid> get() = laid.filter { it.by == null }.flatMap { one -> listOf(one) + laid.filter { it.by == one.copy } }

internal fun Table.inFrontOf(seat: Seat): PileView = this[seat].run {
    val cards = inOrder

    PileView(
        ownedPile(seat), "", PileLayout.ROW, cards.map { it.copy.piece }, deck = Deck.DUNGEON_DOORS,
        // As in the rulebook, what is only carried lies sideways
        sideways = cards.indices.filter { index -> cards[index].let { it.card.item?.once == false && !isInUse(it) } }.toSet(),
    )
}

/** Where [by] touches [copy], which has to lie where they can. */
internal fun Table.placeOf(by: Seat, copy: Copy): PiecePlace {
    val laid = spread(by).flatten().indexOfFirst { it.copy == copy }

    return when {
        laid >= 0 -> PiecePlace(laidPile(laid, by), 0)
        copy in shown -> PiecePlace(shownPile(shown.indexOf(copy)), 0)
        copy in this[by].hand -> PiecePlace(handPile(by), this[by].hand.indexOf(copy))
        else -> PiecePlace(ownedPile(by), this[by].inOrder.indexOfFirst { it.copy == copy }.also { check(it >= 0) { "$by can't touch $copy" } })
    }
}

// What is said of it

private fun Table.factsOf(seat: Seat, by: Seat): List<Fact> = this[seat].run {
    val strength = level + bonus
    val price = fight?.prices?.takeIf { seat in it }?.let { it[seat]?.run { "helps for $words" } ?: "won't help" }

    listOf(Fact("Level", "$level", setOf(seat))) + listOfNotNull(
        when (sex) { Trait.FEMALE -> "♀\uFE0E"; Trait.MALE -> "♂\uFE0E"; else -> null },
        "$SWORDS $strength".takeIf { strength != level },
        "dead".takeIf { isDead },
        "${Count(hand.size, "card", "cards")}".takeIf { seat != by },
        "ready".takeIf { opening?.run { seat in ready && rolling.isEmpty() } == true },
        opening?.rolls?.get(seat)?.let { "rolled $it" },
        price,
        "Wait!".takeIf { fight?.claim?.run { seat in holding } == true },
        "offers a trade".takeIf { (desk as? Desk.Trading)?.isOffered == true },
    ).map { Fact(it, seats = setOf(seat)) }
}

/** What a helper asks for, in words. */
internal val Price.words: String get() {
    val shared = if (treasures == 0) null else "${Count(treasures, "Treasure", "Treasures")}, ${if (picksFirst) "first" else "last"} pick"

    return (listOfNotNull(shared) + items.map { it.card.title }).joinToString(" and ").ifEmpty { "free" }
}

/** What [by] is to do, where that is not plain from its buttons. */
private fun Table.asking(by: Seat): String {
    val desk = this[by].desk
    val offer = offerTo(by)
    val theirs = fight?.chases.orEmpty().filter { it.seat == by }.map { it.foe }.distinct()

    return when {
        winners.isNotEmpty() -> ""
        asked != null -> asked.question.asks[by]?.says.orEmpty()
        opening != null -> if (by !in waitsFor) "" else if (this[by].sex == null) "Who will you be?" else if (by in opening.rolling) "Roll to go first" else "Lay down what you like"
        desk != null -> atDesk(by, desk)
        offer != null -> "Trade with ${offer.named}?"
        theirs.size > 1 -> "Touch what you run from first"
        theirs.size == 1 -> "Get away from ${fight?.foe(theirs.single())?.card?.called}"
        fight != null -> inFight(by, fight)
        by != active || this[by].isDead -> ""
        turn.phase == Phase.AFTER -> "Look for trouble, or loot the room"
        turn.phase == Phase.LOOTING -> "Loot the room"
        turn.phase == Phase.END && this[by].tooMany > 0 -> Count(this[by].tooMany, "card", "cards").let { if (neediest().isEmpty()) "Discard $it: you have the lowest Level" else "Give $it to the lowest Level" }
        else -> ""
    }
}

/** Nothing of the score, which is there to see over it. */
private fun Table.inFight(by: Seat, fight: Fight): String = when {
    fight.claim != null -> if (by in fight.claim.okayed) "" else "${fight.fighter.named} wins. All right?"
    by == fight.fighter -> when {
        isWinning(fight) -> "You're winning"
        fight.isAsking && fight.prices.values.all { it == null } -> "Waiting for help"
        ours(fight) == theirs(fight) -> "You lose a tie"
        else -> "You're losing"
    }
    fight.isAsking && by !in fight.prices -> "Help ${fight.fighter.named}?"
    else -> ""
}

private fun Table.atDesk(by: Seat, desk: Desk): String = when (desk) {
    Desk.Pointing -> "Trade with whom?"
    is Desk.Selling -> "${worthOf(by, desk.goods).grouped} of ${LEVEL_PRICE.grouped} for a level"
    is Desk.Trading -> if (desk.isOffered) "Waiting for ${desk.with.named}" else "Pick what to trade"
    is Desk.Pricing -> "What would you help for?"
    is Desk.Browsing -> "Take which card?"
}
