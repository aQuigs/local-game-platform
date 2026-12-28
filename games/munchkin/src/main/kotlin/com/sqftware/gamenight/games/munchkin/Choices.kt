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
    this[seat].desk != null -> atDesk(seat, this[seat].desk)
    else -> trades(seat) + withGear(seat) + withPowers(seat) + withCards(seat) + inFight(seat) + inTurn(seat)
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
    Phase.AFTER -> listOf(Deed.Loots(seat)) + if (turn.onlyLoots) emptyList() else this[seat].hand.filter { it.card.monster != null }.map { Deed.LooksForTrouble(seat, it) }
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
        is Kind.Both -> isTheirs && !has(copy.card) && (if (kind.areRaces) races else classes).isNotEmpty()
        is Kind.Item -> isTheirs && isFree && (canCarry(kind) || idleHireling != null)
        else -> copy.card == Card.HIRELING && !has(copy.card) || copy.card == Card.REALLY_IMPRESSIVE_TITLE && isTheirs && isFree
    }
}

private fun Table.withGear(seat: Seat): List<Deed> = this[seat].laid.flatMap { laid ->
    val item = laid.card.item?.takeIf { !it.once }

    when {
        laid.card.being != null || laid.card.kind is Kind.Both -> listOf(Deed.Drops(seat, laid.copy))
        item == null || isFighting(seat) || laid.by?.card == Card.CHEAT -> emptyList()
        laid.by != null -> listOf(Deed.Turns(seat, laid.copy)).filter { this[seat].canCarry(item) }
        else -> listOf(Deed.Turns(seat, laid.copy)).filter { laid.isUsed || this[seat].mayUse(item) } + listOf(Deed.HandsOver(seat, laid.copy)).filter { this[seat].idleHireling != null }
    }
}

// Cards

private fun Table.withCards(seat: Seat): List<Deed> = this[seat].run { hand + laid.filter { it.card.item?.once == true }.map { it.copy } }.flatMap { copy ->
    val lays = if (copy in this[seat].hand && canLay(seat, copy)) listOf(Deed.Lays(seat, copy)) else emptyList()

    lays + aims(seat, copy).map { Deed.Plays(seat, copy, it) }
}

/** On what [seat] may play [copy] now, null for one that is played on nothing. */
private fun Table.aims(seat: Seat, copy: Copy): List<Aim?> {
    val living = around().filter { !this[it].isDead }
    val now = fight
    val isOn = now != null && now.chases == null
    val foes = now?.foes.orEmpty().map { Aim.OfFoe(it.number) }
    val monsters = this[seat].hand.filter { it.card.monster != null }
    fun either(isSo: Boolean): List<Aim?> = if (isSo) listOf(null) else emptyList()

    return when (val kind = copy.card.kind) {
        is Kind.Curse -> living.map(Aim::OfPlayer)
        is Kind.Enhancer -> if (isOn) foes else emptyList()
        is Kind.Monster -> either(isOn && kind.isUndead && checkNotNull(now).foes.any { it.monster.isUndead })
        is Kind.LevelUp -> living.filter { canBeRaised(it, copy.card) }.map(Aim::OfPlayer)

        is Kind.Item -> when (copy.card) {
            Card.DOPPLEGANGER -> either(isOn && now.fighter == seat && now.helper == null)
            Card.YUPPIE_WATER -> either(isOn && now.fighters.orEmpty().any { this[it].isA(Trait.ELF) })
            Card.POTION_OF_HALITOSIS -> if (isOn) SIDES + now.foes.orEmpty().filter { it.card == Card.FLOATING_NOSE }.map { Aim.OfFoe(it.number) } else emptyList()
            Card.POLLYMORPH_POTION -> if (isOn) foes else emptyList()
            Card.MAGIC_LAMP -> if (seat == active) foes else emptyList()
            Card.FRIENDSHIP_POTION -> either(isOn)
            Card.TRANSFERRAL_POTION -> if (isOn) (living - checkNotNull(now).fighter).map(Aim::OfPlayer) else emptyList()
            Card.INSTANT_WALL -> either(now?.chases.orEmpty().any { chase -> now?.foe(chase.foe)?.card?.cannotBeFled == false })
            Card.WISHING_RING -> either(lyingCurses.isNotEmpty())
            // The wand is used at a desk, and each of the others as someone rolls or gets away, when its player is asked
            Card.WAND_OF_DOWSING,
            Card.FLASK_OF_GLUE, Card.INVISIBILITY_POTION, Card.LOADED_DIE -> emptyList()
            else -> if (isOn && kind.once) SIDES else emptyList()
        }

        else -> when (copy.card) {
            Card.CHEAT -> either(!isFighting(seat) && cheatable(seat).isNotEmpty())
            Card.MATE -> if (isOn) now.foes.orEmpty().filter { it.mate == null }.map { Aim.OfFoe(it.number) } else emptyList()
            Card.ILLUSION -> if (isOn && monsters.isNotEmpty()) foes else emptyList()
            Card.WANDERING_MONSTER -> either(isOn && monsters.isNotEmpty())
            Card.OUT_TO_LUNCH -> either(isOn)
            Card.HELP_ME_OUT_HERE -> either(isOn && isFighting(seat) && !isWinning(checkNotNull(now)) && snatchable(seat).isNotEmpty())
            Card.STEAL_A_LEVEL -> if (this[seat].level < Table.WINNING - 1) living.filter { it != seat && this[it].level > 1 }.map(Aim::OfPlayer) else emptyList()
            else -> emptyList()
        }
    }
}

private val SIDES = listOf(Aim.OfSide(isAgainst = false), Aim.OfSide(isAgainst = true))

private fun Table.canBeRaised(seat: Seat, by: Card): Boolean = this[seat].level < Table.WINNING - 1 && when (by) {
    Card.KILL_THE_HIRELING -> players.any { it.has(Card.HIRELING) }
    Card.MUTILATE_THE_BODIES -> turn.hasFought && fight == null
    Card.WHINE_AT_THE_GM -> this[seat].level < players.maxOf { it.level }
    else -> true
}

/** The curses that lie before anyone, for as long as they last. */
val Table.lyingCurses: List<Copy> get() = around().flatMap { this[it].laid }.map { it.copy }.filter { it.card.kind is Kind.Curse }

/** What [seat] could not use, before them or in a hand that they may play it from. */
fun Table.cheatable(seat: Seat): List<Copy> = this[seat].run {
    val inHand = hand.filter { it.card.item?.once == false && (seat == active || it in fresh) }
    val before = laid.filter { it.card.item?.once == false && it.by == null && !isInUse(it) }.map { it.copy }

    before + inHand.filter { copy -> checkNotNull(copy.card.item).let { !mayUse(it) || !canCarry(it) || inTheWayOf(it).isNotEmpty() } }
}

// Abilities

/** The small items of those who are not fighting. */
fun Table.stealable(by: Seat): List<Copy> = others(by).filter { !isFighting(it) }.flatMap { this[it].laid }.map { it.copy }.filter { it.card.item?.isBig == false }

private fun Table.withPowers(seat: Seat): List<Deed> = Power.entries.filter { this[seat].isA(it.trait) }.flatMap { power ->
    val fuel = fuel(seat, power.trait)
    val now = fight?.takeIf { it.chases == null }
    val isIn = now != null && seat in now.fighters
    fun with(aim: Aim?) = fuel.map { Deed.Uses(seat, power, listOf(it), aim) }

    when (power) {
        Power.BERSERK -> if (isIn && checkNotNull(now).powersOf(seat).berserk < MOST_DISCARDS) with(null) else emptyList()
        Power.TURNING -> if (isIn && checkNotNull(now).foes.any { it.monster.isUndead } && now.powersOf(seat).turning < MOST_DISCARDS) with(null) else emptyList()
        Power.BACKSTAB -> now?.fighters.orEmpty().filter { it != seat && seat to it !in now?.stabbed.orEmpty() }.flatMap { with(Aim.OfPlayer(it)) }
        Power.THEFT -> if (isFighting(seat) || stealable(seat).isEmpty()) emptyList() else with(null)
        Power.CHARM -> if (isIn && this[seat].hand.size >= LEAST_CHARMING) checkNotNull(now).foes.map { Deed.Uses(seat, power, this[seat].hand, Aim.OfFoe(it.number)) } else emptyList()
    }
}

// A fight

private fun Table.inFight(seat: Seat): List<Deed> {
    val now = fight ?: return emptyList()
    now.chases?.let { chases -> return chases.filter { it.seat == seat }.distinctBy { it.foe }.flatMap { chase -> runsFrom(seat, checkNotNull(now.foe(chase.foe)), chase) } }

    val answers = when {
        now.claim != null && seat !in now.claim.okayed -> listOfNotNull(Deed.Waits(seat).takeIf { seat !in now.claim.holding }, Deed.SaysOkay(seat))
        now.isAsking && seat != now.fighter && seat !in now.prices -> listOf(Deed.NamesPrice(seat, null), Deed.SitsDown(seat, Desk.Pricing()))
        else -> emptyList()
    }

    return answers + if (seat in now.fighters) dismissals(seat, now) + (if (seat == now.fighter) fighting(seat, now) else emptyList()) else emptyList()
}

private fun Table.fighting(seat: Seat, now: Fight): List<Deed> = if (isWinning(now)) listOf(Deed.Claims(seat)).filter { now.claim == null } else {
    val takes = now.prices.filterValues { it != null }.keys.map { Deed.TakesHelp(seat, it) }.filter { canHaveHelp(now) }
    // It stays where it was, for a second tap there to do no more than take it back
    val asks = listOf(Deed.AsksForHelp(seat)).filter { canHaveHelp(now) && takes.isEmpty() && others(seat).any { !this[it].isDead } }

    listOf(Deed.Flees(seat)) + asks + compellable(seat).map { Deed.TakesHelp(seat, it, isCompelled = true) } + takes
}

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

// At a desk of their own

private fun Table.trades(seat: Seat): List<Deed> {
    val found = this[seat].cards.filter { it.card == Card.WAND_OF_DOWSING && (doors.discard + treasures.discard).isNotEmpty() }.map { Deed.SitsDown(seat, Desk.Browsing(areDoors = doors.discard.isNotEmpty())) }
    if (isFighting(seat) || isAskedOfClaim(seat)) return found
    val from = offerTo(seat)
    if (from != null) return found + listOf(false, true).filter { !it || isTradable(from, seat) }.map { Deed.Trades(seat, from, isAgreed = it) }

    return found + listOf(Deed.SitsDown(seat, Desk.Pointing)).filter { others(seat).any { canTrade(seat, it) } } + listOf(Deed.SitsDown(seat, Desk.Selling())).filter { seat == active && fight == null && canSell(seat) }
}

private fun Table.isAskedOfClaim(seat: Seat) = fight?.claim?.run { seat !in okayed } == true

/** Whoever offers [seat] a trade, unless they are busy with something of their own or have a win to look at. */
fun Table.offerTo(seat: Seat): Seat? = others(seat).firstOrNull { (this[it].desk as? Desk.Trading)?.run { isOffered && with == seat } == true }.takeIf { this[seat].desk == null && !isAskedOfClaim(seat) }

private fun Table.atDesk(seat: Seat, desk: Desk?): List<Deed> = listOf(Deed.SitsDown(seat, null)) + when (desk) {
    null -> emptyList()
    Desk.Pointing -> others(seat).filter { canTrade(seat, it) }.map { Deed.SitsDown(seat, Desk.Trading(it)) }
    is Desk.Selling -> this[seat].cards.filter { it.card.item != null }.map { Deed.SitsDown(seat, desk.copy(goods = desk.goods.toggled(it))) } + listOf(Deed.Sells(seat)).filter { worthOf(seat, desk.goods) >= LEVEL_PRICE }

    is Desk.Trading -> if (desk.isOffered) emptyList() else (tradable(seat) + tradable(desk.with)).map { Deed.SitsDown(seat, desk.copy(goods = desk.goods.toggled(it))) } +
        listOf(Deed.SitsDown(seat, desk.copy(isOffered = true))).filter { desk.goods.isNotEmpty() && isTradable(seat, desk.with) }

    is Desk.Pricing -> fight?.let { pricing(seat, it, desk.price) }.orEmpty()
    is Desk.Browsing -> listOf(Deed.SitsDown(seat, Desk.Browsing(!desk.areDoors))).filter { stock(!desk.areDoors).discard.isNotEmpty() } +
        this[seat].cards.first { it.card == Card.WAND_OF_DOWSING }.let { wand -> stock(desk.areDoors).discard.map { Deed.Plays(seat, wand, Aim.OfCard(it)) } }
}

/** What to help for: so many of the Treasures there would be, picked first or last, and any of the fighter's items that they could carry. */
private fun Table.pricing(seat: Seat, now: Fight, price: Price): List<Deed> {
    val items = tradable(now.fighter).filter { it in price.items || this[seat].canCarry(checkNotNull(it.card.item)) }
    val treasures = treasuresFor(now)

    return items.map { Deed.SitsDown(seat, Desk.Pricing(price.copy(items = price.items.toggled(it)))) } +
        listOf(Deed.SitsDown(seat, Desk.Pricing(price.copy(picksFirst = !price.picksFirst)))).filter { treasures > 1 } +
        (0..treasures).map { Deed.NamesPrice(seat, price.copy(treasures = it)) }
}

private fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item

fun Table.tradable(seat: Seat): List<Copy> = this[seat].laid.map { it.copy }.filter { it.card.item != null }

private fun Table.canTrade(seat: Seat, with: Seat): Boolean = !this[with].isDead && !isFighting(with) && (tradable(seat) + tradable(with)).isNotEmpty()

/** Whether both could carry what they would then have. */
private fun Table.isTradable(from: Seat, with: Seat): Boolean {
    val goods = this[from].desk?.goods.orEmpty()

    return listOf(from to with, with to from).all { (one, other) ->
        val left = goods.filter { it in this[one].cards }.fold(this[one]) { player, copy -> player.without(copy) }
        !left.copy(laid = left.laid + goods.filter { it in this[other].cards }.map { Laid(it) }).hasTooManyBigItems
    }
}
