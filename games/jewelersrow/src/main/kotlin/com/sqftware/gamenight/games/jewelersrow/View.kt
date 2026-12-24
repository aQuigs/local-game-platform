package com.sqftware.gamenight.games.jewelersrow

import com.sqftware.gamenight.games.jewelersrow.JewelersRow.DIFFERENT
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.ENOUGH_FOR_TWO
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.MOST_GEMS
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.bank
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.bought
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.canOnlyPass
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.gems
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.shown
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.visitors
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.counted
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats

/**
 * The middle of the table, in cells as wide for their height as a card is: the patrons over the three shops, the dearest first, the bank down the side
 * of them all, and under them a line for each seat with what it has bought and holds of each gem.
 */
internal object Ground {
    private const val CARD = 20
    private const val APART = 1
    private const val PATRON = 15
    private const val COIN = 15
    private const val COIN_HIGH = 12

    private const val NAME = 21
    private const val OWNED = 7
    private const val HELD = 8

    private const val LINES = PATRON + APART + 3 * (CARD + APART)

    fun patron(place: Int) = space(place * (CARD + APART), 0, CARD, PATRON)
    fun deck(shop: Shop) = bare(0, top(shop), CARD, CARD)
    fun shown(shop: Shop, place: Int) = bare(place * (CARD + APART), top(shop), CARD, CARD)
    fun bank(gem: Gem) = space(5 * (CARD + APART), gem.ordinal * (COIN_HIGH + APART), COIN, COIN_HIGH)

    fun name(seat: Seat) = bare(0, line(seat), NAME, OWNED)
    fun bought(seat: Seat, gem: Gem) = bare(across(gem.ordinal), line(seat), OWNED, OWNED)
    fun held(seat: Seat, gem: Gem) = space(if (gem == Gem.SEAL) across(gem.ordinal) else across(gem.ordinal) + OWNED, line(seat), HELD, OWNED)
    fun visitors(seat: Seat) = space(across(Gem.entries.size) - OWNED + APART, line(seat), HELD + APART, OWNED)

    /** Where what is no card is as large as it can be. */
    private fun space(column: Int, row: Int, columns: Int, rows: Int) = PilePlace.Cell(column, row, Shade.SPACE, columns, rows)

    private fun top(shop: Shop) = PATRON + APART + (Shop.entries.lastIndex - shop.ordinal) * (CARD + APART)
    private fun line(seat: Seat) = LINES + seat.index * (OWNED + APART)
    private fun across(gem: Int) = NAME + APART + gem * (OWNED + HELD + APART)
}

internal val JewelersRowState.seats: List<Seat> get() = seats(players)

internal fun JewelersRowState.held(pile: PileId) = table[pile].size

internal fun JewelersRowState.jewels(seat: Seat): List<Jewel> = Gem.stones.flatMap { table[bought(seat, it)] }.map { (it as ScannedCard).jewel }

internal fun JewelersRowState.points(seat: Seat) = jewels(seat).sumOf { it.points } + PATRON_POINTS * held(visitors(seat))

/** Every card on show, and where. */
internal val JewelersRowState.onShow: List<Pair<PileId, Jewel>>
    get() = Shop.entries.flatMap { shop -> JewelersRow.places.map { shown(shop, it) } }.mapNotNull { pile -> (table[pile].singleOrNull() as? ScannedCard)?.let { pile to it.jewel } }

/** The first empty place that its shop still has a card for. */
internal val JewelersRowState.gap: Pair<Shop, Int>?
    get() = Shop.entries.filter { held(JewelersRow.deck(it)) > 0 }.firstNotNullOfOrNull { shop -> JewelersRow.places.firstOrNull { held(shown(shop, it)) == 0 }?.let { shop to it } }

/** Whether whoever has the turn has more gems than anyone may keep, and whether they are giving some back at the end of it. */
internal val JewelersRowState.isOverfull get() = gemsOf(turn) > MOST_GEMS
internal val JewelersRowState.isGivingBack get() = hasActed && (isOverfull || given.isNotEmpty())

internal fun JewelersRowState.gemsOf(seat: Seat) = Gem.entries.sumOf { held(gems(seat, it)) }

/** Up to three different stones, or two of one there were enough of when the turn began. */
internal fun JewelersRowState.canTake(gem: Gem): Boolean = held(bank(gem)) > 0 &&
    if (gem in taken) taken.size == 1 && held(bank(gem)) + 1 >= ENOUGH_FOR_TWO else taken.size < DIFFERENT && taken.distinct().size == taken.size

/** Two alike, or as many different ones as there are. From the limit on, any more could only be given back again, so nobody has to take them first. */
internal val JewelersRowState.hasTakenEnough get() = taken.isNotEmpty() && (gemsOf(turn) >= MOST_GEMS || Gem.stones.none { it !in taken && canTake(it) })

/** What whoever has the turn would pay for [jewel], with a seal for each stone they lack, or null if they can't. */
internal fun JewelersRowState.payment(jewel: Jewel): Price? {
    val due = jewel.price.mapValues { (gem, count) -> maxOf(count - held(bought(turn, gem)), 0) }
    val paid = due.mapValues { (gem, count) -> minOf(count, held(gems(turn, gem))) }
    val seals = due.values.sum() - paid.values.sum()

    return if (seals > held(gems(turn, Gem.SEAL))) null else (paid + (Gem.SEAL to seals)).filterValues { it > 0 }
}

/** The patrons who like what whoever has the turn has bought, and where they wait. They come once the shops are full again, and only one in a turn. */
internal val JewelersRowState.welcome: List<Pair<PileId, Patron>>
    get() = if (gap != null) emptyList() else (0..players).map(JewelersRow::patron).mapNotNull { pile -> (table[pile].singleOrNull() as? Token)?.let { pile to it.patron } }
        .filter { (_, patron) -> patron.likes.all { (gem, count) -> held(bought(turn, gem)) >= count } }

internal val JewelersRowState.ask get() = when {
    isGivingBack -> if (isOverfull) "Give back ${gemsOf(turn) - MOST_GEMS}: you can keep $MOST_GEMS" else "Tap Done"
    hasActed -> if (welcome.size > 1) "Pick a patron" else ""
    hasTakenEnough -> if (Gem.stones.any(::canTake)) "Take another gem, or tap Done" else "Tap Done"
    taken.isNotEmpty() -> "Take another gem"
    canOnlyPass -> "You can only pass"
    else -> "Take gems, or tap a card"
}

/** The piles as they lie, with how many there are in a stack that anyone may count, each seat's under its name. */
internal fun JewelersRowState.arranged(piles: List<PileView>): List<PileView> {
    val lying = piles.map { pile ->
        val shop = Shop.entries.firstOrNull { pile.id == JewelersRow.deck(it) }

        when {
            shop != null -> pile.copy(deck = shop.deck).counted()
            pile.layout != PileLayout.STACK || pile.pieces.size < 2 -> pile
            pile.kind.isCard -> pile.copy(tally = "${pile.pieces.size}")
            else -> pile.counted()
        }.copy(playsAtTouch = pile.kind == PieceKind.TOKEN)
    }

    return lying + seats.map { Panel(PanelMake.PLAIN, it.named).at(Ground.name(it), PileId("name", it)) }
}
