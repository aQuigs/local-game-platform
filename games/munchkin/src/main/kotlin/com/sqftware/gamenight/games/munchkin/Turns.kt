package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.named

/** How many cards of each deck everyone starts with. */
const val DEALT = 4

suspend fun Doing.happens(deed: Deed) {
    val me = deed.by

    when (deed) {
        is Deed.PicksSex -> change(me) { copy(sex = deed.sex) }
        is Deed.SaysReady -> saysReady(me)
        is Deed.RollsToStart -> rollsToStart(me)

        is Deed.KicksDoor -> kicksDoor(me, deed.raises)
        is Deed.LooksForTrouble -> meets(me, take(me, deed.monster))
        is Deed.Loots -> loots(me)
        is Deed.Gives -> gives(me, deed.copy, deed.to ?: choosePlayer(me, "Give it to whom?", table.neediest()))
        is Deed.EndsTurn -> endsTurn(me)

        is Deed.Lays -> lays(me, deed.copy)
        is Deed.Turns -> turns(me, deed.copy)
        is Deed.HandsOver -> table[me].idleHireling?.let { hireling -> attach(me, deed.copy, hireling) }
        is Deed.Drops -> lose(me, deed.copy)

        is Deed.Plays -> plays(me, deed.copy, deed.at)
        is Deed.Uses -> uses(me, deed.power, deed.copies, deed.at)

        is Deed.AsksForHelp -> asksForHelp(me)
        is Deed.NamesPrice -> changeFight { copy(prices = prices + (me to deed.price)) }
        is Deed.TakesHelp -> takesHelp(me, deed.helper, deed.isCompelled)
        is Deed.Claims -> claims(me)
        is Deed.SaysOkay -> okays(me)
        is Deed.Waits -> changeFight { copy(claim = claim?.run { copy(holding = holding + me) }) }
        is Deed.Dismisses -> dismisses(me, deed.foe, deed.paying)
        is Deed.Flees -> flees(me)
        is Deed.Runs -> runs(me, deed.foe, deed.leaving)

        is Deed.SitsDown -> change(me) { copy(desk = deed.desk) }
        is Deed.Sells -> sells(me, table[me].desk?.goods.orEmpty())
        is Deed.Trades -> trades(me, deed.with, deed.isAgreed)
    }

    tidy()
}

// Before the first turn

private suspend fun Doing.saysReady(me: Seat) {
    val opening = checkNotNull(table.opening)
    table = table.copy(opening = opening.copy(ready = opening.ready + me))
    if (table.opening?.ready?.size != table.players.size) return

    // It has been there to see since the deal, for anyone to become a Cleric
    table.shown.singleOrNull()?.let { intervene(it) }
    table = table.copy(opening = table.opening?.copy(rolling = table.around().toSet()))
}

private suspend fun Doing.rollsToStart(me: Seat) {
    throwDie(me, "rolls for who goes first")
    val thrown = checkNotNull(table.thrown)
    val opening = checkNotNull(table.opening).let { it.copy(rolls = it.rolls + (me to thrown.face)) }
    table = table.copy(opening = opening)
    if (opening.rolls.keys != opening.rolling) return

    beat()
    val highest = opening.rolls.filterValues { it == opening.rolls.values.max() }.keys
    if (highest.size > 1) {
        table = table.copy(opening = opening.copy(rolling = highest, rolls = emptyMap()))
    } else {
        table = table.copy(opening = null)
        begins(highest.single())
    }
}

// A turn

/** Whoever died is back, and whose turn it is gets new cards if they did. */
private suspend fun Doing.begins(seat: Seat) {
    table = table.copy(players = table.players.map { it.copy(isDead = false) }, turn = Turn(seat), thrown = null)
    tell(seat, "is up")

    if (table[seat].isReborn) {
        change(seat) { copy(isReborn = false) }
        receive(seat, draw(areDoors = true, DEALT) + draw(areDoors = false, DEALT))
    }
    if (table.listens) receive(seat, draw(areDoors = true, many = 1))
}

private suspend fun Doing.endsTurn(me: Seat) = begins(me.after(table.players.size))

private suspend fun Doing.kicksDoor(me: Seat, raises: Boolean) {
    // What was just given had its moment
    table = table.copy(players = table.players.map { it.copy(fresh = emptySet()) }, turn = table.turn.copy(phase = Phase.AFTER))
    val copy = if (raises) raised(areDoors = true) else draw(areDoors = true)

    if (raises) discardForRaised(me, many = 1)
    if (copy != null) meets(me, copy, isAtDoor = true)
}

/** The top card of the discards, which a Cleric may take instead of drawing one face-up. */
fun Doing.raised(areDoors: Boolean): Copy? = table.stock(areDoors).discard.lastOrNull()?.also { changeStock(areDoors) { copy(discard = discard.dropLast(1)) } }

suspend fun Doing.discardForRaised(me: Seat, many: Int) = repeat(many) {
    chooseCard(me, "Discard a card for the one you raised", "Discard", table[me].hand)?.let { lose(me, it) }
}

/** What comes of [copy], a card turned up at the door, or a monster from the hand. */
private suspend fun Doing.meets(me: Seat, copy: Copy, isAtDoor: Boolean = false) {
    show(listOf(copy))
    tell(me, if (isAtDoor) "kicks open the door: ${copy.card.title}" else "looks for trouble: ${copy.card.title}")

    when {
        copy.card.monster != null -> {
            beat()
            show()
            fights(me, copy)
        }

        copy.card.kind is Kind.Curse -> if (table[me].used.any { it.card == Card.SANDALS_OF_PROTECTION }) {
            beat()
            tell(me, "has the Sandals of Protection")
            show()
            discard(copy)
        } else {
            strikes(copy, me)
        }

        copy.card == Card.DIVINE_INTERVENTION -> intervene(copy)

        else -> {
            beat()
            show()
            receive(me, listOf(copy))
        }
    }
}

private suspend fun Doing.loots(me: Seat) {
    table = table.copy(turn = table.turn.copy(phase = Phase.END))
    tell(me, "loots the room")
    receive(me, draw(areDoors = !table.listens, many = 1))
}

/** Whom the cards go to that are too many for whoever's turn it is, or nobody where they have the lowest Level themselves. Each is to have as many as the others, or one more. */
fun Table.neediest(): List<Seat> {
    val living = around().filter { !this[it].isDead }
    val lowest = living.filter { this[it].level == living.minOf { seat -> this[seat].level } }
    if (active in lowest) return emptyList()
    val least = lowest.minOf { turn.given[it] ?: 0 }

    return lowest.filter { (turn.given[it] ?: 0) == least }
}

private suspend fun Doing.gives(me: Seat, copy: Copy, to: Seat?) {
    if (to == null) {
        lose(me, copy)
        tell(me, "discards a card for having the lowest Level")
    } else {
        table = table.copy(turn = table.turn.run { copy(given = given + (to to (given[to] ?: 0) + 1)) })
        tell(me, "gives ${to.named} a card")
        receive(to, listOf(take(me, copy)))
    }
}

// What lies before a player

private suspend fun Doing.lays(me: Seat, copy: Copy) {
    when (val kind = copy.card.kind) {
        is Kind.Being -> becomes(me, copy, kind)
        is Kind.Item -> {
            // Only the Hireling can carry one Big item more
            val by = table[me].run { if (canCarry(copy)) null else idleHireling }
            lay(me, take(me, copy), by)
        }

        else -> lay(me, take(me, copy))
    }
    tell(me, "lays down ${copy.card.title}")
}

/** Has [copy] beside what they are where a card lets them be both, and otherwise in place of that. */
private suspend fun Doing.becomes(me: Seat, copy: Copy, being: Kind.Being) {
    val now = table[me].beings(being.isRace)
    val both = table[me].canBeBoth(being.isRace)
    val same = now.filter { it.card == copy.card }

    val instead = when {
        same.isNotEmpty() || !both -> same.ifEmpty { now }
        now.size < 2 -> listOfNotNull(mayChooseCard(me, "${copy.card.title} as well, or instead?", "Instead", "As well", now))
        else -> listOfNotNull(chooseCard(me, "In place of which?", "Instead", now))
    }

    // It is laid first, for them never to be without one, which would cost them the card that lets them be both
    lay(me, take(me, copy))
    lose(me, instead)
}

private fun Doing.turns(me: Seat, copy: Copy) {
    val laid = table[me].laid.first { it.copy == copy }
    val item = checkNotNull(copy.card.item)
    // What the Hireling gives back is used if nothing is in its way
    val isUsed = if (laid.by == null) !laid.isUsed else table[me].fits(item)
    val aside = if (isUsed) table[me].inTheWayOf(item).map { it.copy } else emptyList()

    change(me) { copy(laid = this.laid.map { if (it.copy == copy) it.copy(isUsed = isUsed, by = null) else if (it.copy in aside) it.copy(isUsed = false) else it }) }
}

/** Has [by] let them use [copy], whatever else they have. */
fun Doing.attach(me: Seat, copy: Copy, by: Copy) = change(me) { copy(laid = laid.map { if (it.copy == copy) it.copy(isUsed = true, by = by) else it }) }
