package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.table.DeedGroup
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.with
import kotlin.random.Random

/** How many letters of a trade are easy to read on the one line that a small phone has for them. */
private const val LINE = 40

/** What comes next by itself, one step at a time for all to see, once nothing is left to pay or bid on. */
internal fun MonopolyState.step(): MonopolyState? = when {
    outcome != null || isOwing || auction != null || desk != null -> null
    phase is Phase.Rolled -> walkedOrJailed()
    phase is Phase.Moved -> landed(phase.isNearest)
    phase is Phase.Drawn -> followed(phase.pile)
    else -> null
}

internal fun MonopolyState.rolled() = thrown().run {
    copy(
        doubles = if (isDouble && player(turn).jailed == null) doubles + 1 else 0,
        phase = Phase.Rolled,
        notice = Notice(if (isDouble) "rolls doubles: ${dice.sum()}" else "rolls ${dice.sum()}", turn),
    )
}

internal fun MonopolyState.bailed() = freed().fined(BAIL)

internal fun MonopolyState.pardoned(): MonopolyState {
    val pile = pardonsOf(turn).first()

    return freed().returned(pile).copy(notice = Notice("uses a card to get out of jail", turn))
}

internal fun MonopolyState.bought(property: Property, by: Seat, price: Int) =
    earned(by, -price).copy(holdings = holdings + (property to Holding(by)), notice = Notice("buys ${property.heading} for ${price.dollars}", by))

/** With the rest of the turn still to come. */
internal fun MonopolyState.resolved() = copy(phase = if (doubles > 0) Phase.Starting else Phase.Ending)

internal fun MonopolyState.turnOver() = copy(
    turn = stillIn.inTurnAfter(turn).first(),
    doubles = 0,
    phase = Phase.Starting,
    holdings = holdings.mapValues { (_, holding) -> if (holding.owner == turn) holding.copy(hasPaidInterest = false) else holding },
)

internal fun MonopolyState.auctioned(property: Property) = bidding(Auction(property, stillIn.inTurnAfter(turn)))

/** As [auction] stands once those who can't beat its high bid are out of it, which may be the end of it. */
internal fun MonopolyState.bidding(auction: Auction): MonopolyState {
    val left = auction.bidders.filter { it == auction.by || cash(it) > auction.high }

    return when {
        left.isEmpty() -> copy(auction = null, notice = Notice("Nobody buys ${auction.property.heading}")).goneOn()
        auction.by != null && left.size == 1 -> copy(auction = null).bought(auction.property, left.single(), auction.high).goneOn()
        else -> copy(auction = auction.copy(bidders = left))
    }
}

/** With all of [new] paid that can be at once, and the rest owed. */
internal fun MonopolyState.owing(new: List<Debt>): MonopolyState {
    val state = new.filter { it.amount > 0 }.fold(this) { state, debt -> if (state.cash(debt.from) >= debt.amount) state.paid(debt) else state.copy(debts = state.debts + debt) }
    val debt = state.debts.firstOrNull() ?: return state

    return state.copy(notice = Notice("owes ${state.toldOf(debt)}", debt.from))
}

/** The debt that is now to be paid is, and so are those after it as far as they can be. */
internal fun MonopolyState.settled() = copy(debts = emptyList()).owing(debts).goneOn()

/** Whoever has the first debt is out, and all they have left is their creditor's. */
internal fun MonopolyState.bankrupted(): MonopolyState {
    val (seat, creditor) = debts.first()
    val theirs = ownedBy(seat)
    val left = cash(seat) + theirs.sumOf { builds(it) * it.group.house / 2 }
    val out = theirs.fold(changed(seat) { copy(cash = 0) }) { state, property -> state.held(property) { copy(houses = 0) } }
        .copy(debts = debts.filter { it.from != seat && it.to != seat }, contenders = contenders.without(setOf(seat)))
    val cleared = if (creditor == null) out.seized(seat) else out.earned(creditor, left).given(theirs, pardonsOf(seat), creditor)

    return cleared.copy(notice = Notice("is bankrupt", seat)).goneOn()
}

internal fun MonopolyState.traded(trade: Desk.Trading): MonopolyState {
    val with = trade.with
    val from = mover
    val told = listOf(false, true).map { isBrief -> terms(trade, isBrief).let { (ours, theirs) -> "gives ${with.named} ${ours.second} for ${theirs.second}" } }

    return listOf(from to with, with to from).fold(earned(from, -trade.cash).earned(with, trade.cash)) { state, (giver, taker) ->
        state.given(ownedBy(giver).filter { it in trade.properties }, pardonsOf(giver) intersect trade.pardons, taker)
    }.copy(desk = null, notice = Notice(told.find { it.length <= LINE } ?: told.last(), from))
}

/** The next of its color to build on is then picked, if there is one. */
internal fun MonopolyState.built(property: Property): MonopolyState {
    val built = earned(mover, -property.group.house).held(property) { copy(houses = if (houses == mostHouses) HOTEL else houses + 1) }
    val others = property.group.properties.let { it.dropWhile { each -> each != property }.drop(1) + it }

    return built.copy(desk = Desk.Managing(others.firstOrNull(built::canBuild)), notice = Notice("builds a ${if (houses(property) == mostHouses) "hotel" else "house"} on ${property.heading}", mover))
}

internal fun MonopolyState.sold(property: Property): MonopolyState {
    val left = if (isStuck(property)) property.group.properties.associateWith { 0 } else mapOf(property to builds(property) - 1)

    return left.entries.fold(this) { state, (each, houses) -> state.held(each) { copy(houses = houses) } }
        .earned(mover, saleOf(property)).copy(notice = Notice("sells buildings on ${property.heading}", mover))
}

/** What the next to be sold on [property] brings in. */
internal fun MonopolyState.saleOf(property: Property) = property.group.house / 2 * if (isStuck(property)) property.group.properties.sumOf { builds(it) } else 1

internal fun MonopolyState.mortgaged(property: Property) =
    earned(mover, property.mortgage).held(property) { copy(isMortgaged = true) }.copy(notice = Notice("mortgages ${property.heading}", mover))

internal fun MonopolyState.lifted(property: Property) =
    earned(mover, -costToLift(property)).held(property) { copy(isMortgaged = false, hasPaidInterest = false) }.copy(notice = Notice("pays off ${property.heading}", mover))

/** To what is next once something has been paid or bid on: what else is, then the turn, unless its seat is out. */
private fun MonopolyState.goneOn(): MonopolyState = when {
    outcome != null || isOwing || auction != null -> this
    toAuction.isNotEmpty() -> copy(toAuction = toAuction.drop(1)).auctioned(toAuction.first())
    turn !in stillIn -> turnOver()
    else -> this
}

private fun MonopolyState.thrown(): MonopolyState {
    val random = Random(seed)

    return copy(dice = dice.map { Die.faces.random(random) }, seed = random.nextLong(), rolls = rolls + 1)
}

private fun MonopolyState.walkedOrJailed(): MonopolyState {
    val tries = player(turn).jailed

    return when {
        doubles == 3 -> jailed()
        tries == null -> walked((player(turn).spot + dice.sum()) % Board.spaces.size)
        isDouble -> freed().walkedOrJailed()
        tries + 1 < mostTries -> changed(turn) { copy(jailed = tries + 1) }.copy(phase = Phase.Ending, notice = Notice("stays in jail", turn))
        else -> bailed()
    }
}

private fun MonopolyState.walked(to: Int, isNearest: Boolean = false): MonopolyState = when {
    to >= player(turn).spot -> stood(to, isNearest)
    to == 0 && rules[Monopoly.doubleGo] -> earned(turn, 400).stood(to, isNearest).copy(notice = Notice("lands on GO and collects $400", turn))
    to == 0 -> earned(turn, 200).stood(to, isNearest)
    else -> earned(turn, 200).stood(to, isNearest, "passes GO to")
}

private fun MonopolyState.stood(on: Int, isNearest: Boolean = false, how: String = "lands on"): MonopolyState {
    val space = Board.spaces[on]
    val price = (space as? Space.Lot)?.property?.takeIf { it !in holdings }?.let { ", for sale at ${it.price.dollars}" }.orEmpty()

    return changed(turn) { copy(spot = on) }.copy(lastMoved = turn, phase = Phase.Moved(isNearest), notice = Notice("$how ${space.title}$price", turn))
}

private fun MonopolyState.landed(isNearest: Boolean): MonopolyState = when (val space = Board.spaces[player(turn).spot]) {
    is Space.Lot -> visited(space.property, isNearest)
    is Space.Draw -> copy(phase = Phase.Drawn(space.pile), notice = Notice("draws a card", turn))
    is Space.Tax -> resolved().fined(space.amount)
    Space.Corner.TO_JAIL -> jailed()
    Space.Corner.PARKING -> resolved().earned(turn, pot).copy(pot = 0, notice = if (pot > 0) Notice("collects ${pot.dollars}", turn) else notice)
    Space.Corner.GO, Space.Corner.JAIL -> resolved()
}

private fun MonopolyState.visited(property: Property, isNearest: Boolean): MonopolyState {
    val holding = holdings[property] ?: return copy(phase = Phase.Buying(property))
    if (holding.owner == turn) return resolved()
    if (holding.isMortgaged) return resolved().copy(notice = Notice("lands on ${property.heading}, which is mortgaged", turn))
    if (rules[Monopoly.noJailRent] && player(holding.owner).jailed != null) return resolved().copy(notice = Notice("lands on ${property.heading}, whose owner is in jail", turn))

    val (state, rent) = when {
        !isNearest -> this to rent(property)
        property.group == DeedGroup.UTILITY -> thrown().let { it to it.dice.sum() * 10 }
        else -> this to rent(property) * 2
    }

    return state.resolved().owing(listOf(Debt(turn, holding.owner, rent, on = property)))
}

/** The card on top of [pile] then goes under it, unless it is kept. */
private fun MonopolyState.followed(pile: DrawPile): MonopolyState {
    val others = stillIn - turn
    val cards = piles.getValue(pile)

    return when (val card = cards.first()) {
        is MonopolyCard.Gain -> resolved().earned(turn, card.amount).copy(notice = Notice("collects ${card.amount.dollars}", turn))
        is MonopolyCard.Fine -> resolved().fined(card.amount)
        is MonopolyCard.Collect -> resolved().owing(others.map { Debt(it, turn, card.amount) })
        is MonopolyCard.Treat -> resolved().owing(others.map { Debt(turn, it, card.amount) })
        is MonopolyCard.Repairs -> resolved().fined(ownedBy(turn).sumOf { if (houses(it) == HOTEL) card.hotel else houses(it) * card.house })
        is MonopolyCard.GoTo -> walked(card.spot)
        is MonopolyCard.Nearest -> walked(Board.nearest(card.group, player(turn).spot), isNearest = true)
        is MonopolyCard.Back -> stood(player(turn).spot - card.spaces)
        MonopolyCard.Arrest -> jailed()
        MonopolyCard.Pardon -> resolved().copy(pardons = pardons + (pile to turn), notice = Notice("keeps the card", turn))
    }.copy(piles = piles + (pile to cards.drop(1) + (cards.take(1) - MonopolyCard.Pardon)))
}

private fun MonopolyState.jailed() = changed(turn) { copy(spot = Board.jail, jailed = 0) }.copy(lastMoved = turn, doubles = 0, phase = Phase.Ending, notice = Notice("goes to jail", turn))

private fun MonopolyState.freed() = changed(turn) { copy(jailed = null) }

private fun MonopolyState.fined(amount: Int) = owing(listOf(Debt(turn, null, amount)))

private fun MonopolyState.toldOf(debt: Debt) = payment(debt) + debt.on?.let { " rent for ${it.heading}" }.orEmpty()

private fun MonopolyState.paid(debt: Debt): MonopolyState {
    val paid = earned(debt.from, -debt.amount).copy(notice = Notice("pays ${toldOf(debt)}", debt.from))

    return when {
        debt.to != null -> paid.earned(debt.to, debt.amount)
        rules[Monopoly.parkingPot] -> paid.copy(pot = pot + debt.amount)
        else -> paid
    }
}

/** Whoever is given a mortgaged property owes the bank for it. */
private fun MonopolyState.given(properties: List<Property>, cards: Set<DrawPile>, to: Seat) =
    properties.fold(this) { state, property -> state.held(property) { copy(owner = to, hasPaidInterest = isMortgaged) } }
        .copy(pardons = pardons + cards.associateWith { to })
        .owing(listOf(Debt(to, null, properties.filter { isMortgaged(it) }.sumOf { it.interest })))

private fun MonopolyState.seized(seat: Seat): MonopolyState {
    val theirs = ownedBy(seat)
    val cleared = copy(holdings = holdings - theirs.toSet(), toAuction = toAuction + theirs.filter { rules[Monopoly.auctions] })

    return pardonsOf(seat).fold(cleared) { state, pile -> state.returned(pile) }
}

private fun MonopolyState.returned(pile: DrawPile) = copy(pardons = pardons - pile, piles = piles + (pile to piles.getValue(pile) + MonopolyCard.Pardon))

private fun MonopolyState.held(property: Property, change: Holding.() -> Holding) = copy(holdings = holdings + (property to holdings.getValue(property).change()))

private fun MonopolyState.earned(seat: Seat, amount: Int) = changed(seat) { copy(cash = cash + amount) }

internal fun MonopolyState.changed(seat: Seat, change: Player.() -> Player) = copy(players = players.with(seat, player(seat).change()))
