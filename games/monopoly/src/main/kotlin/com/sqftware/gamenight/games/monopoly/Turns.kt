package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.games.monopoly.MonopolyState.Companion.BAIL
import com.sqftware.gamenight.games.monopoly.MonopolyState.Companion.HOTEL
import com.sqftware.gamenight.table.DeedGroup
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import kotlin.random.Random

/** What comes next by itself, one step at a time for all to see, once nothing is left to pay or bid on. */
internal fun MonopolyState.step(): MonopolyState? = when {
    isOwing || auction != null || desk != null -> null
    phase is Phase.Rolled -> walkedOrJailed()
    phase is Phase.Moved -> landed(phase.charge)
    phase is Phase.Drawn -> followed(phase)
    else -> null
}

internal fun MonopolyState.rolled(): MonopolyState {
    val thrown = thrown()
    val isDouble = thrown.dice.distinct().size == 1

    return thrown.copy(
        doubles = if (isDouble && player(turn).jailed == null) doubles + 1 else 0,
        phase = Phase.Rolled,
        notice = Notice(if (isDouble) "rolls doubles: ${thrown.dice.sum()}" else "rolls ${thrown.dice.sum()}", turn),
    )
}

internal fun MonopolyState.bailed() = freed().paid(Debt(turn, null, BAIL))

internal fun MonopolyState.pardoned(): MonopolyState {
    val pile = pardonsOf(turn).first()

    return freed().returned(pile).copy(notice = Notice("uses a card to get out of jail", turn))
}

internal fun MonopolyState.bought(property: Property, by: Seat, price: Int) =
    earned(by, -price).copy(holdings = holdings + (property to Holding(by)), notice = Notice("buys ${property.title} for ${price.dollars}", by))

/** With the rest of the turn still to come. */
internal fun MonopolyState.resolved() = copy(phase = if (doubles > 0) Phase.Starting else Phase.Ending)

internal fun MonopolyState.turnOver() = copy(turn = stillIn.inTurnAfter(turn).first(), doubles = 0, phase = Phase.Starting)

internal fun MonopolyState.auctioned(property: Property) = bidding(Auction(property, stillIn.inTurnAfter(turn)))

/** As [auction] stands once those who can't beat its high bid are out of it, which may be the end of it. */
internal fun MonopolyState.bidding(auction: Auction): MonopolyState {
    val left = auction.bidders.filter { it == auction.by || cash(it) > auction.high }

    return when {
        left.isEmpty() -> copy(auction = null, notice = Notice("Nobody buys ${auction.property.title}")).goneOn()
        auction.by != null && left.size == 1 -> copy(auction = null).bought(auction.property, auction.by, auction.high).goneOn()
        else -> copy(auction = auction.copy(bidders = left))
    }
}

/** With all of [new] paid that can be at once, and the rest owed. */
internal fun MonopolyState.owing(new: List<Debt>) = new.filter { it.amount > 0 }.fold(this) { state, debt ->
    if (state.cash(debt.from) >= debt.amount) state.paid(debt) else state.copy(debts = state.debts + debt)
}

/** The debt that is now to be paid is, and so are those after it as far as they can be. */
internal fun MonopolyState.settled() = paid(debts.first()).copy(debts = emptyList()).owing(debts.drop(1)).goneOn()

/** Whoever has the first debt is out, and all they have left is their creditor's. */
internal fun MonopolyState.bankrupted(): MonopolyState {
    val (seat, creditor) = debts.first()
    val theirs = ownedBy(seat)
    val sold = earned(seat, theirs.sumOf { houses(it) * it.group.house / 2 }).copy(
        holdings = holdings + theirs.associateWith { holdings.getValue(it).copy(houses = 0) },
        debts = debts.filter { it.from != seat && it.to != seat },
        contenders = contenders.without(setOf(seat)),
    )
    val cleared = if (creditor == null) sold.seized(seat) else sold.earned(creditor, sold.cash(seat)).given(theirs, pardonsOf(seat), creditor)

    return cleared.earned(seat, -sold.cash(seat)).copy(notice = Notice("is bankrupt", seat)).goneOn()
}

internal fun MonopolyState.traded(trade: Desk.Trading): MonopolyState {
    val with = checkNotNull(trade.with)
    val from = mover

    return listOf(from to with, with to from).fold(earned(from, -trade.cash).earned(with, trade.cash)) { state, (giver, taker) ->
        state.given(ownedBy(giver).filter { it in trade.properties }, pardonsOf(giver) intersect trade.pardons, taker)
    }.copy(desk = null, notice = Notice("trades with ${with.named}", from))
}

internal fun MonopolyState.built(property: Property) =
    earned(mover, -property.group.house).held(property) { copy(houses = houses + 1) }.copy(notice = Notice("builds a ${if (houses(property) == HOTEL - 1) "hotel" else "house"} on ${property.title}", mover))

internal fun MonopolyState.sold(property: Property): MonopolyState {
    val cleared = (if (isStuck(property)) property.group.properties else listOf(property)).associateWith { if (isStuck(property)) 0 else houses(it) - 1 }

    return cleared.entries.fold(this) { state, (each, left) -> state.held(each) { copy(houses = left) } }
        .earned(mover, saleOf(property)).copy(notice = Notice("sells buildings on ${property.title}", mover))
}

/** What the next to be sold on [property] brings in. */
internal fun MonopolyState.saleOf(property: Property) = property.group.house / 2 * if (isStuck(property)) property.group.properties.sumOf { houses(it) } else 1

internal fun MonopolyState.mortgaged(property: Property) =
    earned(mover, property.mortgage).held(property) { copy(isMortgaged = true) }.copy(notice = Notice("mortgages ${property.title}", mover))

internal fun MonopolyState.lifted(property: Property) =
    earned(mover, -property.mortgage - property.interest).held(property) { copy(isMortgaged = false) }.copy(notice = Notice("lifts the mortgage on ${property.title}", mover))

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
    val isDouble = dice.distinct().size == 1

    return when {
        doubles == 3 -> jailed()
        tries == null -> walked((player(turn).spot + dice.sum()) % Board.spaces.size)
        isDouble -> freed().walkedOrJailed()
        tries < 2 -> changed(turn) { copy(jailed = tries + 1) }.copy(phase = Phase.Ending, notice = Notice("stays in jail", turn))
        else -> freed().owing(listOf(Debt(turn, null, BAIL)))
    }
}

private fun MonopolyState.walked(to: Int, charge: Charge = Charge.USUAL): MonopolyState {
    val passesGo = to < player(turn).spot

    return stood(to, charge).earned(turn, if (passesGo) 200 else 0).copy(notice = Notice("${if (passesGo) "collects $200 and " else ""}lands on ${Board.spaces[to].title}", turn))
}

private fun MonopolyState.stood(on: Int, charge: Charge = Charge.USUAL) =
    changed(turn) { copy(spot = on) }.copy(phase = Phase.Moved(charge), notice = Notice("lands on ${Board.spaces[on].title}", turn))

private fun MonopolyState.landed(charge: Charge): MonopolyState = when (val space = Board.spaces[player(turn).spot]) {
    is Space.Lot -> visited(space.property, charge)
    is Space.Draw -> drawn(space.pile)
    is Space.Tax -> resolved().owing(listOf(Debt(turn, null, space.amount)))
    Space.Corner.TO_JAIL -> jailed()
    Space.Corner.PARKING -> resolved().earned(turn, pot).copy(pot = 0, notice = if (pot > 0) Notice("collects ${pot.dollars}", turn) else notice)
    Space.Corner.GO, Space.Corner.JAIL -> resolved()
}

private fun MonopolyState.visited(property: Property, charge: Charge): MonopolyState {
    val holding = holdings[property] ?: return copy(phase = Phase.Buying(property))
    if (holding.owner == turn || holding.isMortgaged) return resolved()

    val (state, rent) = when (charge) {
        Charge.USUAL -> this to rent(property)
        Charge.DOUBLE -> this to rent(property) * 2
        Charge.TENFOLD -> thrown().let { it to it.dice.sum() * 10 }
    }

    return state.resolved().owing(listOf(Debt(turn, holding.owner, rent)))
}

private fun MonopolyState.drawn(pile: DrawPile): MonopolyState {
    val cards = piles.getValue(pile)
    val card = cards.first()
    val back = listOf(card).filter { it != MonopolyCard.Pardon }

    return copy(piles = piles + (pile to cards.drop(1) + back), phase = Phase.Drawn(pile, card), notice = Notice("draws a card", turn))
}

private fun MonopolyState.followed(drawn: Phase.Drawn): MonopolyState {
    val others = stillIn - turn

    return when (val card = drawn.card) {
        is MonopolyCard.Gain -> resolved().earned(turn, card.amount).copy(notice = Notice("collects ${card.amount.dollars}", turn))
        is MonopolyCard.Fine -> resolved().owing(listOf(Debt(turn, null, card.amount)))
        is MonopolyCard.Collect -> resolved().owing(others.map { Debt(it, turn, card.amount) })
        is MonopolyCard.Treat -> resolved().owing(others.map { Debt(turn, it, card.amount) })
        is MonopolyCard.Repairs -> resolved().owing(listOf(Debt(turn, null, ownedBy(turn).sumOf { if (houses(it) == HOTEL) card.hotel else houses(it) * card.house })))
        is MonopolyCard.GoTo -> walked(card.spot)
        is MonopolyCard.Nearest -> walked(Board.nearest(card.group, player(turn).spot), if (card.group == DeedGroup.UTILITY) Charge.TENFOLD else Charge.DOUBLE)
        is MonopolyCard.Back -> stood(player(turn).spot - card.spaces)
        MonopolyCard.Arrest -> jailed()
        MonopolyCard.Pardon -> resolved().copy(pardons = pardons + (drawn.pile to turn), notice = Notice("keeps the card", turn))
    }
}

private fun MonopolyState.jailed() = changed(turn) { copy(spot = Board.jail, jailed = 0) }.copy(doubles = 0, phase = Phase.Ending, notice = Notice("goes to jail", turn))

private fun MonopolyState.freed() = changed(turn) { copy(jailed = null) }

private fun MonopolyState.paid(debt: Debt): MonopolyState {
    val paid = earned(debt.from, -debt.amount).copy(notice = Notice("pays ${debt.to?.let { "${it.named} " }.orEmpty()}${debt.amount.dollars}", debt.from))

    return when {
        debt.to != null -> paid.earned(debt.to, debt.amount)
        rules[Monopoly.parkingPot] -> paid.copy(pot = pot + debt.amount)
        else -> paid
    }
}

/** Whoever is given a mortgaged property owes the bank for it. */
private fun MonopolyState.given(properties: List<Property>, cards: Set<DrawPile>, to: Seat) =
    properties.fold(this) { state, property -> state.held(property) { copy(owner = to) } }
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

private fun MonopolyState.changed(seat: Seat, change: Player.() -> Player) = copy(players = players.mapIndexed { index, player -> if (index == seat.index) player.change() else player })
