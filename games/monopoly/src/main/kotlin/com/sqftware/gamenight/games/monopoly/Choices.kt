package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.then

internal object Say {
    val bail = pay(BAIL)
    val useCard = Move.Say("Use card")
    val auction = Move.Say("Auction")
    val leave = Move.Say("Don't buy")
    val pass = Move.Say("Pass")
    val bankrupt = Move.Say("Go bankrupt")
    val deeds = Move.Say("Deeds")
    val done = Move.Say("Done")
    val trade = Move.Say("Trade")
    val offer = Move.Say("Offer")
    val cancel = Move.Say("Cancel")
    val accept = Move.Say("Accept")
    val decline = Move.Say("Decline")

    fun buy(property: Property) = Move.Say("Buy for ${property.price.dollars}")

    fun bid(amount: Int) = Move.Say(amount.dollars)

    fun pay(amount: Int) = Move.Say("Pay ${amount.dollars}")

    fun build(property: Property) = Move.Say("Build ${property.group.house.dollars}")

    fun sell(amount: Int, isAll: Boolean = false) = Move.Say("${if (isAll) "Sell all" else "Sell"} for ${amount.dollars}")

    fun mortgage(property: Property) = Move.Say("Mortgage for ${property.mortgage.dollars}")

    fun lift(property: Property) = Move.Say("Pay off ${(property.mortgage + property.interest).dollars}")
}

internal object Piles {
    val dice = PileId("dice")

    /** Where a property lies once it is picked to do something with. */
    val picked = PileId("picked")

    /** A property, or the pile of a jail card. */
    fun of(each: Enum<*>) = PileId("pick ${each.name}")

    /** Adds so much to what is traded for, or where it is less than nothing, to what is asked for. */
    fun cash(amount: Int) = PileId("cash $amount")
}

/** What can be added to a trade at a touch. */
internal val notes = listOf(1, 10, 100)

/** All that the seat to act may do. */
internal fun MonopolyState.choices(): List<Choice<MonopolyState>> {
    val debt = debts.firstOrNull()

    return when {
        desk is Desk.Managing -> managing(desk)
        desk is Desk.Pointing -> (stillIn - mover).map { seat -> Move.Point(seat).then { copy(desk = Desk.Trading(seat)) } } + Say.cancel.then { copy(desk = null) }
        desk is Desk.Trading -> trading(desk)
        debt != null -> paying(debt) + desks()
        auction != null -> bids(auction)
        else -> playing()
    }
}

/** Whoever has offered a trade may think better of it, as when the other has left. */
internal fun MonopolyState.withdrawing(seat: Seat): List<Choice<MonopolyState>> =
    if (seat == mover && (desk as? Desk.Trading)?.isOffered == true) listOf(Say.cancel.then { copy(desk = null) }) else emptyList()

private fun MonopolyState.playing(): List<Choice<MonopolyState>> = when (phase) {
    Phase.Starting -> listOf(Move.Roll(Piles.dice).then { rolled() }) + leavingJail() + desks().filter { pardonsOf(turn).isEmpty() || player(turn).jailed == null }
    is Phase.Buying -> buying(phase.property) + desks()
    Phase.Ending -> listOf(endTurn.then { turnOver() }) + desks()
    Phase.Rolled, is Phase.Moved, is Phase.Drawn -> emptyList()
}

private fun MonopolyState.leavingJail() = if (player(turn).jailed == null) emptyList() else listOfNotNull(
    Say.bail.then { bailed() }.takeIf { cash(turn) >= BAIL },
    Say.useCard.then { pardoned() }.takeIf { pardonsOf(turn).isNotEmpty() },
)

private fun MonopolyState.buying(property: Property) = listOfNotNull(
    Say.buy(property).then { resolved().bought(property, turn, property.price) }.takeIf { cash(turn) >= property.price },
    if (rules[Monopoly.auctions]) Say.auction.then { resolved().auctioned(property) } else Say.leave.then { resolved() },
)

private fun MonopolyState.bids(auction: Auction): List<Choice<MonopolyState>> {
    val seat = auction.bidders.first()
    val others = auction.bidders.drop(1)

    return notes.map { auction.high + it }.filter { it <= cash(seat) }.map { amount -> Say.bid(amount).then { bidding(auction.copy(bidders = others + seat, high = amount)) } } +
        Say.pass.then { bidding(auction.copy(bidders = others)) }
}

private fun MonopolyState.paying(debt: Debt) = listOfNotNull(
    Say.pay(debt.amount).then { settled() }.takeIf { cash(debt.from) >= debt.amount },
    Say.bankrupt.then { bankrupted() }.takeIf { raisable(debt.from) < debt.amount },
)

private fun MonopolyState.desks(): List<Choice<MonopolyState>> {
    val others = stillIn - mover

    return listOfNotNull(
        Say.deeds.then { copy(desk = Desk.Managing()) }.takeIf { ownedBy(mover).isNotEmpty() },
        Say.trade.then { copy(desk = others.singleOrNull()?.let { Desk.Trading(it) } ?: Desk.Pointing) }.takeIf { stillIn.any { tradable(it).isNotEmpty() || pardonsOf(it).isNotEmpty() } },
    )
}

private fun MonopolyState.managing(desk: Desk.Managing): List<Choice<MonopolyState>> {
    val picks = (ownedBy(mover) - setOfNotNull(desk.picked)).map { property -> Move.Take(Piles.of(property), Piles.picked).then { copy(desk = Desk.Managing(property)) } }

    return picks + desk.picked?.let { work(it) }.orEmpty() + Say.done.then { copy(desk = null) }
}

private fun MonopolyState.work(property: Property) = listOfNotNull(
    Say.build(property).then { built(property) }.takeIf { canBuild(property) },
    Say.sell(saleOf(property), isStuck(property)).then { sold(property) }.takeIf { canSell(property) },
    Say.mortgage(property).then { mortgaged(property) }.takeIf { canMortgage(property) },
    Say.lift(property).then { lifted(property) }.takeIf { canLift(property) },
)

private fun MonopolyState.trading(trade: Desk.Trading): List<Choice<MonopolyState>> = if (trade.isOffered) {
    listOf(
        Say.accept.then { traded(trade) },
        Say.decline.then { copy(desk = trade.copy(isOffered = false)) },
    )
} else {
    buildList {
        for (property in tradable(mover) + tradable(trade.with)) add(touching(Piles.of(property), trade.copy(properties = trade.properties.toggled(property))))
        for (pile in pardonsOf(mover) + pardonsOf(trade.with)) add(touching(Piles.of(pile), trade.copy(pardons = trade.pardons.toggled(pile))))
        for (amount in notes + notes.map { -it }) {
            if (trade.cash + amount in -cash(trade.with)..cash(mover)) add(touching(Piles.cash(amount), trade.copy(cash = trade.cash + amount)))
        }

        if (trade.properties.isNotEmpty() || trade.pardons.isNotEmpty()) add(Say.offer.then { copy(desk = trade.copy(isOffered = true)) })
        add(Say.cancel.then { copy(desk = null) })
    }
}

private fun MonopolyState.touching(pile: PileId, next: Desk) = Move.Flip(pile, pile).then { copy(desk = next) }

private fun <T> Set<T>.toggled(each: T) = if (each in this) this - each else this + each
