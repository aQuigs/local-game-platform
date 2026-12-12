package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then

internal object Say {
    val bail = pay(BAIL)
    val useCard = Move.Say("Use card")
    val auction = Move.Say("Auction")
    val leave = Move.Say("Don't buy")
    val pass = Move.Say("Pass")
    val bankrupt = Move.Say("Go bankrupt")
    val done = Move.Say("Done")
    val trade = Move.Say("Trade")
    val offer = Move.Say("Offer")
    val cancel = Move.Say("Cancel")
    val accept = Move.Say("Accept")
    val decline = Move.Say("Decline")

    fun deeds(of: Seat) = Move.Say("Deeds", at = listOf(Piles.deeds(of)))

    /** The same with no button. */
    fun deedsTouched(of: Seat) = Move.Flip(Piles.deeds(of), Piles.deeds(of), word = "Deeds")

    fun buy(property: Property) = Move.Say("Buy ${property.price.dollars}")

    fun bid(amount: Int) = Move.Say(amount.dollars)

    fun pay(amount: Int) = Move.Say("Pay ${amount.dollars}")

    fun build(property: Property) = Move.Say("Build ${property.group.house.dollars}")

    fun sell(what: String, amount: Int) = Move.Say("Sell $what ${amount.dollars}")

    fun mortgage(property: Property) = Move.Say("Mortgage ${property.mortgage.dollars}")

    fun lift(cost: Int) = Move.Say("Pay off ${cost.dollars}")
}

internal object Piles {
    val dice = PileId("dice")

    /** Where a property lies once it is picked to do something with. */
    val picked = PileId("picked")

    fun deeds(of: Seat) = PileId("deeds", of)

    /** A property, or the pile of a jail card. */
    fun of(each: Enum<*>) = PileId("pick ${each.name}")

    /** Adds so much to what is paid in a trade, or where it is less than nothing, to what is asked for. */
    fun cash(amount: Int) = PileId("cash $amount")

    /** What [seat] pays in a trade, which is touched to pay nothing. */
    fun paid(seat: Seat) = PileId("paid ${seat.index}")
}

/** What can be added to a bid at a touch, and all but the first to a trade. */
private val raises = listOf(1, 10, 100)
internal val notes = raises.drop(1)

/** All that the seat to act may do. */
internal fun MonopolyState.choices(): List<Choice<MonopolyState>> {
    val debt = debts.firstOrNull()

    return when {
        desk is Desk.Managing -> managing(desk)
        desk is Desk.Pointing -> (stillIn - mover).map { seat -> Move.Point(seat).then { copy(desk = Desk.Trading(seat)) } } + Say.cancel.then { copy(desk = null) }
        desk is Desk.Trading -> trading(desk)
        debt != null -> paying(debt)
        auction != null -> bids(auction)
        else -> playing()
    }
}

/** Whoever has offered a trade may think better of it, as when the other has left. */
internal fun MonopolyState.withdrawing(seat: Seat): List<Choice<MonopolyState>> =
    if (seat == mover && (desk as? Desk.Trading)?.isOffered == true) listOf(Say.cancel.then { copy(desk = null, notice = Notice("takes it back", mover)) }) else emptyList()

private fun MonopolyState.playing(): List<Choice<MonopolyState>> = when (phase) {
    // With a card to leave jail by too, a button for the deeds would be one more than fit in a line
    Phase.Starting -> desks(if (player(turn).jailed != null && pardonsOf(turn).isNotEmpty()) Say.deedsTouched(turn) else Say.deeds(turn)) + leavingJail() + Move.Roll(Piles.dice).then { rolled() }
    is Phase.Buying -> desks() + buying(phase.property)
    Phase.Ending -> desks() + endTurn.then { turnOver() }
    Phase.Rolled, is Phase.Moved, is Phase.Drawn -> emptyList()
}

private fun MonopolyState.leavingJail() = if (player(turn).jailed == null) emptyList() else listOfNotNull(
    Say.bail.then { bailed() }.takeIf { cash(turn) >= BAIL },
    Say.useCard.then { pardoned() }.takeIf { pardonsOf(turn).isNotEmpty() },
)

private fun MonopolyState.buying(property: Property) = listOfNotNull(
    if (rules[Monopoly.auctions]) Say.auction.then { resolved().copy(notice = Notice("puts ${property.heading} up for auction", turn)).auctioned(property) } else Say.leave.then { resolved() },
    Say.buy(property).then { resolved().bought(property, turn, property.price) }.takeIf { cash(turn) >= property.price },
)

private fun MonopolyState.bids(auction: Auction): List<Choice<MonopolyState>> {
    val seat = auction.bidders.first()
    val others = auction.bidders.drop(1)

    return raises.map { auction.high + it }.filter { it <= cash(seat) }.map { amount -> Say.bid(amount).then { copy(notice = Notice("bids ${amount.dollars}", seat)).bidding(auction.copy(bidders = others + seat, high = amount)) } } +
        Say.pass.then { copy(notice = Notice("passes", seat)).bidding(auction.copy(bidders = others)) }
}

private fun MonopolyState.paying(debt: Debt) =
    listOf(Say.bankrupt.then { bankrupted() }).filter { raisable(debt.from) < debt.amount } + desks() + listOf(Say.pay(debt.amount).then { settled() }).filter { cash(debt.from) >= debt.amount }

private fun MonopolyState.desks(deeds: Move = Say.deeds(mover)): List<Choice<MonopolyState>> {
    val others = stillIn - mover
    val owned = ownedBy(mover)

    return listOfNotNull(
        deeds.then { copy(desk = Desk.Managing(owned.firstOrNull(::canBuild) ?: owned.first())) }.takeIf { owned.isNotEmpty() },
        Say.trade.then { copy(desk = others.singleOrNull()?.let { Desk.Trading(it) } ?: Desk.Pointing) }.takeIf { stillIn.any { tradable(it).isNotEmpty() || pardonsOf(it).isNotEmpty() } },
    )
}

private fun MonopolyState.managing(desk: Desk.Managing): List<Choice<MonopolyState>> {
    val picks = (ownedBy(mover) - setOfNotNull(desk.picked)).map { property -> Move.Take(Piles.of(property), Piles.picked).then { copy(desk = Desk.Managing(property)) } }

    return picks + desk.picked?.let { work(it) }.orEmpty() + Say.done.then { copy(desk = null) }
}

private fun MonopolyState.work(property: Property) = listOfNotNull(
    Say.sell(if (isStuck(property)) "all" else if (houses(property) == HOTEL) "hotel" else "house", saleOf(property)).then { sold(property) }.takeIf { canSell(property) },
    Say.mortgage(property).then { mortgaged(property) }.takeIf { canMortgage(property) },
    Say.lift(costToLift(property)).then { lifted(property) }.takeIf { canLift(property) },
    Say.build(property).then { built(property) }.takeIf { canBuild(property) },
)

private fun MonopolyState.trading(trade: Desk.Trading): List<Choice<MonopolyState>> = if (trade.isOffered) {
    listOf(
        Say.decline.then { copy(desk = trade.copy(isOffered = false), notice = Notice("declines", trade.with)) },
        Say.accept.then { traded(trade) },
    )
} else {
    buildList {
        for (property in tradable(mover) + tradable(trade.with)) add(touching(Piles.of(property), trade.copy(properties = trade.properties.toggled(property))))
        for (pile in pardonsOf(mover) + pardonsOf(trade.with)) add(touching(Piles.of(pile), trade.copy(pardons = trade.pardons.toggled(pile))))
        for (amount in notes + notes.map { -it }) {
            if (trade.cash + amount in -cash(trade.with)..cash(mover)) add(touching(Piles.cash(amount), trade.copy(cash = trade.cash + amount)))
        }

        if (trade.cash != 0) add(touching(Piles.paid(if (trade.cash > 0) mover else trade.with), trade.copy(cash = 0)))

        add(Say.cancel.then { copy(desk = null) })
        if (trade.properties.isNotEmpty() || trade.pardons.isNotEmpty()) add(Say.offer.then { copy(desk = trade.copy(isOffered = true), notice = Notice("offers ${trade.with.named} a trade", mover)) })
    }
}

private fun MonopolyState.touching(pile: PileId, next: Desk) = Move.Flip(pile, pile).then { copy(desk = next) }

private fun <T> Set<T>.toggled(each: T) = if (each in this) this - each else this + each
