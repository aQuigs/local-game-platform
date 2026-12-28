package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats

/** The most cards that a Warrior or a Cleric can discard in a fight. */
private const val MOST_DISCARDS = 3
private const val LEAST_CHARMING = 3
private const val BRIBE = 200

/** Whom the game waits for. */
val Table.waitsFor: Set<Seat> get() = when {
    winners.isNotEmpty() -> emptySet()
    asked != null -> asked.question.waitsFor
    opening != null -> opening.rolling.ifEmpty { seats(players.size).toSet() - opening.ready } - opening.rolls.keys
    fight?.chases != null -> fight.chases.map { it.seat }.toSet()
    fight?.claim != null -> seats(players.size).toSet() - fight.claim.okayed
    fight != null -> setOf(fight.fighter)
    else -> setOf(active)
}

/** All that [seat] may do now but answer what it is asked, in the order of the buttons for it: what a slip would cost most first, and what is done most last. */
fun Table.deeds(seat: Seat): List<Deed> = when {
    asked != null || winners.isNotEmpty() -> emptyList()
    opening != null -> opening(seat, opening)
    this[seat].isDead -> if (seat == active && fight == null) listOf(Deed.EndsTurn(seat)) else emptyList()
    else -> this[seat].desk?.let { deedsAt(it, seat) } ?: (trades(seat) + withGear(seat) + withPowers(seat) + withCards(seat) + inFight(seat) + inTurn(seat))
}

private fun Table.opening(seat: Seat, opening: Opening): List<Deed> = when {
    this[seat].sex == null -> listOf(Deed.PicksSex(seat, Trait.FEMALE), Deed.PicksSex(seat, Trait.MALE))
    seat !in opening.ready -> withGear(seat) + this[seat].hand.filter { canLay(seat, it) }.map { Deed.Lays(seat, it) } + Deed.SaysReady(seat)
    seat in opening.rolling && seat !in opening.rolls -> listOf(Deed.RollsToStart(seat))
    else -> emptyList()
}

// A turn

private fun Table.inTurn(seat: Seat): List<Deed> = if (seat != active || fight != null) emptyList() else when (turn.phase) {
    Phase.BEFORE -> listOfNotNull(Deed.KicksDoor(seat), Deed.KicksDoor(seat, raises = true).takeIf { this[seat].isA(Trait.CLERIC) && this[seat].hand.isNotEmpty() && doors.discard.isNotEmpty() })
    Phase.AFTER -> listOf(Deed.Loots(seat)) + this[seat].hand.filter { it.card.monster != null }.map { Deed.LooksForTrouble(seat, it) }
    Phase.LOOTING -> listOf(Deed.Loots(seat))
    Phase.END -> if (this[seat].tooMany == 0) listOf(Deed.EndsTurn(seat)) else gifts(seat)
}

/** One card at a time to whoever is to have it, but for one that would be played on them instead by being put there, as a curse. */
private fun Table.gifts(seat: Seat): List<Deed> = neediest().let { needy ->
    this[seat].hand.flatMap { copy ->
        val isPlayed = needy.any { Aim.OfPlayer(it) in aims(seat, copy) }
        if (needy.isEmpty() || isPlayed) listOf(Deed.Gives(seat, copy, to = null)) else needy.map { Deed.Gives(seat, copy, it) }
    }
}

// What lies before a player

/** Whether [seat] may lay down an item or be something else: in their own turn, or as soon as they were given it. */
private fun Table.canLay(seat: Seat, copy: Copy): Boolean = this[seat].run {
    val isTheirs = opening != null || seat == active || copy in fresh
    val isFree = !isFighting(seat)

    when (val kind = copy.card.kind) {
        is Kind.Being -> isTheirs
        is Kind.Both -> isTheirs && !has(copy.card) && beings(kind.areRaces).isNotEmpty()
        is Kind.Item -> isTheirs && isFree && (canCarry(copy) || idleHireling != null)
        else -> copy.card == Card.HIRELING && !has(copy.card) || copy.card == Card.REALLY_IMPRESSIVE_TITLE && isTheirs && isFree
    }
}

private fun Table.withGear(seat: Seat): List<Deed> = this[seat].laid.flatMap { laid ->
    val item = laid.card.item?.takeIf { !it.once }

    when {
        laid.card.being != null || laid.card.kind is Kind.Both -> listOf(Deed.Drops(seat, laid.copy))
        item == null || isFighting(seat) || laid.by?.card == Card.CHEAT -> emptyList()
        laid.by != null -> listOf(Deed.Turns(seat, laid.copy)).filter { this[seat].canCarry(laid.copy) }
        else -> listOf(Deed.Turns(seat, laid.copy)).filter { laid.isUsed || this[seat].mayUse(item) } + listOf(Deed.HandsOver(seat, laid.copy)).filter { this[seat].idleHireling != null }
    }
}

// Cards

private fun Table.withCards(seat: Seat): List<Deed> = this[seat].run { hand + laid.filter { it.card.item?.once == true }.map { it.copy } }.flatMap { copy ->
    val lays = if (copy in this[seat].hand && canLay(seat, copy)) listOf(Deed.Lays(seat, copy)) else emptyList()

    lays + aims(seat, copy).map { Deed.Plays(seat, copy, it) }
}

// Abilities

/** The small items of those who are not fighting. */
fun Table.stealable(by: Seat): List<Copy> = others(by).filter { !isFighting(it) }.flatMap { this[it].laidCards }.filter { it.card.item?.isBig == false }

private fun Table.withPowers(seat: Seat): List<Deed> = Power.entries.filter { this[seat].isA(it.trait) }.flatMap { power ->
    val fuel = fuel(seat, power.trait)
    val now = openFight
    val isIn = now != null && seat in now.fighters
    fun with(aim: Aim?) = fuel.map { Deed.Uses(seat, power, listOf(it), aim) }

    when (power) {
        Power.BERSERK -> if (isIn && now.times(seat, power) < MOST_DISCARDS) with(null) else emptyList()
        Power.TURNING -> if (isIn && now.foes.any { it.monster.isUndead } && now.times(seat, power) < MOST_DISCARDS) with(null) else emptyList()
        Power.BACKSTAB -> now?.fighters.orEmpty().filter { it != seat && Spent(seat, power, on = it) !in now?.spent.orEmpty() }.flatMap { with(Aim.OfPlayer(it)) }
        Power.THEFT -> if (isFighting(seat) || stealable(seat).isEmpty()) emptyList() else with(null)
        Power.CHARM -> if (isIn && this[seat].hand.size >= LEAST_CHARMING) now.foes.map { Deed.Uses(seat, power, this[seat].hand, Aim.OfFoe(it.number)) } else emptyList()
    }
}

// A fight

private fun Table.inFight(seat: Seat): List<Deed> {
    val now = fight ?: return emptyList()
    now.chases?.let { chases -> return chases.filter { it.seat == seat }.distinctBy { it.foe }.flatMap { chase -> runsFrom(seat, now.foe(chase.foe), chase) } }

    val answers = when {
        now.claim != null && seat !in now.claim.okayed -> listOfNotNull(Deed.Waits(seat).takeIf { seat !in now.claim.holding }, Deed.SaysOkay(seat))
        mayBeAt(seat, Desk.Pricing()) -> listOf(Deed.NamesPrice(seat, null), Deed.SitsDown(seat, Desk.Pricing()))
        else -> emptyList()
    }

    return answers + if (seat in now.fighters) dismissals(seat, now) + (if (seat == now.fighter) fighting(seat, now) else emptyList()) else emptyList()
}

private fun Table.fighting(seat: Seat, now: Fight): List<Deed> = if (isWinning(now)) listOf(Deed.Claims(seat)).filter { now.claim == null } else {
    val takes = now.prices.filterValues { it != null }.keys.map { Deed.TakesHelp(seat, it) }.filter { now.canHaveHelp }
    // It stays where it was, for a second tap there to do no more than take it back
    val asks = listOf(Deed.AsksForHelp(seat)).filter { now.canHaveHelp && takes.isEmpty() && rivals(seat).isNotEmpty() }

    listOf(Deed.Flees(seat)) + asks + compellable(seat).map { Deed.TakesHelp(seat, it, isCompelled = true) } + takes
}

/** The monsters that [seat] could send off by what their cards say. */
private fun Table.dismissals(seat: Seat, now: Fight): List<Deed> = now.foes.flatMap { foe ->
    when (foe.card) {
        Card.WANNABE_VAMPIRE -> if (this[seat].isA(Trait.CLERIC)) listOf(Deed.Dismisses(seat, foe.number)) else emptyList()
        Card.STONED_GOLEM -> if (now.fighters.none { this[it].suffersAs(Trait.HALFLING) }) listOf(Deed.Dismisses(seat, foe.number)) else emptyList()
        Card.FLOATING_NOSE -> this[seat].laid.filter { (it.card.item?.gold ?: 0) >= BRIBE }.map { Deed.Dismisses(seat, foe.number, paying = it.copy) }
        else -> emptyList()
    }
}

private fun Table.runsFrom(seat: Seat, foe: Foe, chase: Chase): List<Deed> =
    listOf(Deed.Runs(seat, foe.number)) + (if (chase.mustRoll) emptyList() else leavable(seat, foe)).map { Deed.Runs(seat, foe.number, leaving = it) }
