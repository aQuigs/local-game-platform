package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.toggled
import kotlinx.serialization.Serializable

const val LEVEL_PRICE = 1000

/** What a player sets out for themselves while the others play on. */
@Serializable
sealed interface Desk {
    val goods: Set<Copy> get() = emptySet()

    /** Items to sell for levels, from the hand too. */
    @Serializable
    data class Selling(override val goods: Set<Copy> = emptySet()) : Desk

    /** Items of their own and of another's, each to go to the other. Once it is [offered][isOffered] that one says yes or no. */
    @Serializable
    data class Trading(val with: Seat, override val goods: Set<Copy> = emptySet(), val isOffered: Boolean = false) : Desk

    /** Nothing yet, but someone to trade with. */
    @Serializable
    data object Pointing : Desk

    /** What they would help with a fight for. */
    @Serializable
    data class Pricing(val price: Price = Price(picksFirst = true)) : Desk {
        override val goods get() = price.items
    }

    /** The discards of one deck, for the Wand of Dowsing to find a card among. */
    @Serializable
    data class Browsing(val areDoors: Boolean) : Desk
}

/** Whether [seat] may be at [desk] as things are, which is put away as soon as they may not. */
fun Table.mayBeAt(seat: Seat, desk: Desk): Boolean = when (desk) {
    is Desk.Selling -> seat == active && fight == null
    Desk.Pointing -> others(seat).any { mayBeAt(seat, Desk.Trading(it)) }
    is Desk.Trading -> !this[desk.with].isDead && !isFighting(desk.with) && !isFighting(seat) && !isAskedOfClaim(seat) && (this[seat].items() + this[desk.with].items()).isNotEmpty()
    is Desk.Pricing -> !isAskedOfClaim(seat) && fight?.run { isAsking && seat !in prices && seat != fighter } == true
    is Desk.Browsing -> stock(desk.areDoors).discard.isNotEmpty() && this[seat].cards.any { it.card == Card.WAND_OF_DOWSING }
}

/** Whether they are asked if a fight is won, which they have to see, but for what they could look up to change it. */
fun Table.isAskedOfClaim(seat: Seat): Boolean = fight?.claim?.run { seat !in okayed } == true

/** Whoever offers [seat] a trade, unless they are busy with something of their own or have a win to look at. */
fun Table.offerTo(seat: Seat): Seat? = others(seat).firstOrNull { (this[it].desk as? Desk.Trading)?.run { isOffered && with == seat } == true }.takeIf { this[seat].desk == null && !isAskedOfClaim(seat) }

/** What [seat] may do to trade or sell, or to look for a card. */
fun Table.trades(seat: Seat): List<Deed> {
    val browsing = listOf(true, false).map(Desk::Browsing).firstOrNull { mayBeAt(seat, it) }
    val from = offerTo(seat)
    val trading = Desk.Pointing.takeIf { from == null && mayBeAt(seat, it) }
    val selling = Desk.Selling().takeIf { from == null && mayBeAt(seat, it) && canSell(seat) }

    return listOfNotNull(browsing, trading, selling).map { Deed.SitsDown(seat, it) } +
        from?.let { listOf(false, true).filter { isAgreed -> !isAgreed || isTradable(from, seat) }.map { Deed.Trades(seat, from, isAgreed = it) } }.orEmpty()
}

/** What [seat] may do at the [desk] where they are. */
fun Table.deedsAt(desk: Desk, seat: Seat): List<Deed> = listOf(Deed.SitsDown(seat, null)) + when (desk) {
    Desk.Pointing -> others(seat).map { Desk.Trading(it) }.filter { mayBeAt(seat, it) }.map { Deed.SitsDown(seat, it) }

    is Desk.Selling -> this[seat].cards.filter { it.card.item != null }.map { Deed.SitsDown(seat, desk.copy(goods = desk.goods.toggled(it))) } + listOf(Deed.Sells(seat)).filter { worthOf(seat, desk.goods) >= LEVEL_PRICE }

    is Desk.Trading -> if (desk.isOffered) emptyList() else (this[seat].items() + this[desk.with].items()).map { Deed.SitsDown(seat, desk.copy(goods = desk.goods.toggled(it))) } +
        listOf(Deed.SitsDown(seat, desk.copy(isOffered = true))).filter { desk.goods.isNotEmpty() && isTradable(seat, desk.with) }

    is Desk.Pricing -> pricing(seat, checkNotNull(fight), desk.price)

    is Desk.Browsing -> listOf(Desk.Browsing(!desk.areDoors)).filter { mayBeAt(seat, it) }.map { Deed.SitsDown(seat, it) } +
        this[seat].cards.first { it.card == Card.WAND_OF_DOWSING }.let { wand -> stock(desk.areDoors).discard.map { Deed.Plays(seat, wand, Aim.OfCard(it)) } }
}

/** What to help for: so many of the Treasures there would be, picked first or last, and any of the fighter's items that they could carry. */
private fun Table.pricing(seat: Seat, now: Fight, price: Price): List<Deed> {
    val items = this[now.fighter].items().filter { it in price.items || this[seat].canCarry(it) }
    val treasures = treasuresFor(now)

    return items.map { Deed.SitsDown(seat, Desk.Pricing(price.copy(items = price.items.toggled(it)))) } +
        listOf(Deed.SitsDown(seat, Desk.Pricing(price.copy(picksFirst = !price.picksFirst)))).filter { treasures > 1 } +
        (0..treasures).map { Deed.NamesPrice(seat, price.copy(treasures = it)) }
}

/** Whether both could carry what they would then have. */
private fun Table.isTradable(from: Seat, with: Seat): Boolean {
    val goods = this[from].desk?.goods.orEmpty()

    return listOf(from to with, with to from).all { (one, other) ->
        val left = goods.filter { it in this[one].cards }.fold(this[one]) { player, copy -> player.without(copy) }
        !left.copy(laid = left.laid + goods.filter { it in this[other].cards }.map { Laid(it) }).hasTooManyBigItems
    }
}

/** What was set out for a sale or a trade that can no longer be is put back. */
fun Doing.clearsDesks() {
    for (seat in table.around()) {
        val desk = table[seat].desk ?: continue
        val whose = (desk as? Desk.Trading)?.with ?: (desk as? Desk.Pricing)?.let { fight?.fighter }
        val there = table[seat].cards + whose?.let { table[it].laidCards }.orEmpty()

        if (!table.mayBeAt(seat, desk) || !there.containsAll(desk.goods)) change(seat) { copy(desk = null) }
    }
}

/** What the items on a player's desk are worth, one of them double to a Halfling each turn, which is the dearest. */
fun Table.worthOf(seat: Seat, goods: Set<Copy>): Int {
    val worths = goods.map { it.card.item?.gold ?: 0 }

    return worths.sum() + if (this[seat].isA(Trait.HALFLING) && !turn.hasDoubled) worths.maxOrNull() ?: 0 else 0
}

/** Whether [seat] has enough to sell for a level, and can gain one so. */
fun Table.canSell(seat: Seat): Boolean = this[seat].run { level < Table.WINNING - 1 && worthOf(seat, cards.filter { it.card.item != null }.toSet()) >= LEVEL_PRICE }

fun Doing.sells(me: Seat, goods: Set<Copy>) {
    val levels = table.worthOf(me, goods) / LEVEL_PRICE

    if (table[me].isA(Trait.HALFLING)) table = table.copy(turn = table.turn.copy(hasDoubled = true))
    change(me) { copy(desk = null) }
    lose(me, goods.toList())
    raise(me, levels)
    tell(me, "sells ${goods.size} for ${if (levels == 1) "a level" else "$levels levels"}")
}

fun Doing.trades(me: Seat, with: Seat, isAgreed: Boolean) {
    val goods = table[with].desk?.goods.orEmpty()
    val (theirs, mine) = goods.partition { it in table[with].cards }

    change(with) { copy(desk = null) }
    if (!isAgreed) return tell(me, "declines")

    val (given, got) = theirs.map { take(with, it) } to mine.map { take(me, it) }
    given.forEach { lay(me, it) }
    got.forEach { lay(with, it) }
    tell(me, "agrees to trade")
}
