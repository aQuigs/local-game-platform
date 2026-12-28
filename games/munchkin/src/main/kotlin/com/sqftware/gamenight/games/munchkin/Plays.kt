package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.named

/** On what [seat] may play [copy] now, null for one that is played on nothing. */
fun Table.aims(seat: Seat, copy: Copy): List<Aim?> {
    val living = around().filter { !this[it].isDead }
    val now = openFight
    val holdsMonster = this[seat].hand.any { it.card.monster != null }
    fun foes(are: (Foe) -> Boolean = { true }) = now?.foes.orEmpty().filter(are).map { Aim.OfFoe(it.number) }
    fun either(isSo: Boolean): List<Aim?> = if (isSo) listOf(null) else emptyList()

    return when (val kind = copy.card.kind) {
        is Kind.Curse -> living.map(Aim::OfPlayer)
        is Kind.Enhancer -> foes()
        is Kind.Monster -> either(kind.isUndead && foes { it.monster.isUndead }.isNotEmpty())
        is Kind.LevelUp -> living.filter { canBeRaised(it, copy.card) }.map(Aim::OfPlayer)

        is Kind.Item -> when (copy.card) {
            Card.DOPPLEGANGER -> either(now != null && now.fighter == seat && now.helper == null)
            Card.YUPPIE_WATER -> either(now != null && now.fighters.any { this[it].isA(Trait.ELF) })
            Card.POTION_OF_HALITOSIS -> if (now != null) SIDES + foes { it.card == Card.FLOATING_NOSE } else emptyList()
            Card.POLLYMORPH_POTION -> foes()
            // From a monster that they run from, too
            Card.MAGIC_LAMP -> if (seat == active) fight?.foes.orEmpty().map { Aim.OfFoe(it.number) } else emptyList()
            Card.FRIENDSHIP_POTION -> either(now != null)
            Card.TRANSFERRAL_POTION -> if (now != null) (living - now.fighter).map(Aim::OfPlayer) else emptyList()
            Card.INSTANT_WALL -> either(fight?.escapable.orEmpty().isNotEmpty())
            Card.WISHING_RING -> either(lyingCurses.isNotEmpty())
            // The Wand of Dowsing is used at a desk, and the rest as someone rolls or gets away, when its player is asked
            else -> if (now != null && kind.swing > 0) SIDES else emptyList()
        }

        else -> when (copy.card) {
            Card.CHEAT -> either(!isFighting(seat) && cheatable(seat).isNotEmpty())
            Card.MATE -> foes { it.mate == null }
            Card.ILLUSION -> if (holdsMonster) foes() else emptyList()
            Card.WANDERING_MONSTER -> either(now != null && holdsMonster)
            Card.OUT_TO_LUNCH -> either(now != null)
            Card.HELP_ME_OUT_HERE -> either(now != null && seat in now.fighters && !isWinning(now) && snatchable(seat).isNotEmpty())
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
private val Table.lyingCurses: List<Copy> get() = around().flatMap { this[it].laidCards }.filter { it.card.kind is Kind.Curse }

/** What [seat] could not use, before them or in a hand that they may play it from. */
fun Table.cheatable(seat: Seat): List<Copy> = this[seat].run {
    val inHand = hand.filter { it.card.item?.once == false && (seat == active || it in fresh) }
    val before = laid.filter { it.card.item?.once == false && it.by == null && !isInUse(it) }.map { it.copy }

    before + inHand.filter { copy -> !canCarry(copy) || copy.card.item?.let(::fits) == false }
}

/** What a card does as it is played. One played into a fight stays there until that is over. */
suspend fun Doing.plays(me: Seat, copy: Copy, at: Aim?) {
    val card = copy.card

    take(me, copy)
    tell(me, "plays ${card.title}${(at as? Aim.OfPlayer)?.let { if (it.seat == me) "" else " on ${it.seat.named}" }.orEmpty()}")

    when (card.kind) {
        is Kind.Curse -> strikes(copy, at.player)
        is Kind.Enhancer -> changesFoe(at.foe) { copy(enhancers = enhancers + copy) }
        is Kind.Monster -> joins(copy)

        is Kind.LevelUp -> {
            discard(copy)
            if (card == Card.KILL_THE_HIRELING) table.around().forEach { owner -> lose(owner, table[owner].laidCards.filter { it.card == Card.HIRELING }) }
            raise(at.player)
        }

        is Kind.Item -> usesUp(me, copy, at)
        else -> doesItsOwn(me, copy, at)
    }
}

private fun Doing.changesFoe(number: Int, change: Foe.() -> Foe) = changeFight { copy(foes = foes.map { if (it.number == number) it.change() else it }) }

/** Has [copy] lie in the fight, until that is over. */
private fun Doing.puts(by: Seat, copy: Copy, isAgainst: Boolean = false) = changeFight { copy(played = played + Played(by, copy, isAgainst)) }

private suspend fun Doing.usesUp(me: Seat, copy: Copy, at: Aim?) {
    when (copy.card) {
        Card.DOPPLEGANGER, Card.YUPPIE_WATER -> puts(me, copy)

        Card.POTION_OF_HALITOSIS -> if (at is Aim.OfSide) puts(me, copy, at.isAgainst) else {
            // This kills it, which counts once the rest are dead too, but adds nothing against those
            discard(copy)
            vanishes(at.foe, leaves = true, earns = 1)
        }

        Card.POLLYMORPH_POTION -> {
            puts(me, copy)
            vanishes(at.foe, leaves = true)
        }

        Card.MAGIC_LAMP -> {
            puts(me, copy)
            vanishes(at.foe, leaves = fight?.many == 1)
        }

        Card.FRIENDSHIP_POTION -> {
            puts(me, copy)
            changeFight { copy(lootsAfter = true) }
            ends(isWon = false, hasTreasures = false)
        }

        Card.TRANSFERRAL_POTION -> {
            puts(me, copy)
            // What is dead or gone already is not for the new fighter
            changeFight { copy(fighter = at.player, helper = null, price = null, isAsking = false, left = 0, earned = 0, owed = owed + Owed(fighter, earned, left), lootsAfter = true) }
        }

        Card.INSTANT_WALL -> {
            puts(me, copy)
            wallsOff(me)
        }

        Card.WAND_OF_DOWSING -> {
            val found = (at as Aim.OfCard).copy
            changeStock(found.card.isDoor) { copy(discard = discard - found) }
            discard(copy)
            receive(me, listOf(found))
        }

        Card.WISHING_RING -> {
            discard(copy)
            chooseCard(me, "Lift which curse?", "Lift", table.lyingCurses)?.let { curse -> table.ownerOf(curse)?.let { lose(it, curse) } }
        }

        else -> puts(me, copy, (at as Aim.OfSide).isAgainst)
    }
}

/** One or both of those who still have to run are away from all that can be got away from. */
private suspend fun Doing.wallsOff(me: Seat) {
    val running = checkNotNull(fight?.chases).map { it.seat }.distinct()
    val both = Option.Word("Both")
    val whom = if (running.size == 1) running else when (val choice = choose(me, "Who gets away?", listOf(both) + running.map(Option::OfPlayer))) {
        is Option.OfPlayer -> listOf(choice.seat)
        else -> running
    }

    for (seat in whom) {
        val behind = fight?.escapable.orEmpty().filter { it.seat == seat }
        changeFight { copy(chases = chases.orEmpty() - behind.toSet()) }
        tell(seat, "gets away behind a wall")
        if (glues(seat)) {
            changeFight { copy(chases = chases.orEmpty() + behind.map { it.copy(mustRoll = true) }) }
        } else {
            behind.forEach { chase -> fight?.foe(chase.foe)?.let { paysForFleeing(seat, it) } }
        }
    }
}

private suspend fun Doing.doesItsOwn(me: Seat, copy: Copy, at: Aim?) {
    when (copy.card) {
        Card.CHEAT -> {
            val item = checkNotNull(chooseCard(me, "Cheat with which item?", "Use it", table.cheatable(me)))
            if (item in table[me].hand) lay(me, take(me, item))
            lay(me, copy)
            attach(me, item, by = copy)
        }

        Card.MATE -> changesFoe(at.foe) { copy(mate = copy) }

        Card.ILLUSION -> {
            puts(me, copy)
            sendsIn(me, "Replace it with which monster?")
            vanishes(at.foe, leaves = false)
        }

        Card.WANDERING_MONSTER -> {
            puts(me, copy)
            sendsIn(me, "Which monster wanders in?")
        }

        Card.OUT_TO_LUNCH -> {
            puts(me, copy)
            val fighter = checkNotNull(fight).fighter
            ends(isWon = false)
            if (table.winners.isEmpty()) gains(fighter, many = 2)
        }

        Card.HELP_ME_OUT_HERE -> {
            puts(me, copy)
            val item = chooseCard(me, "Take what?", "Take", table.snatchable(me)) ?: return
            val ways = table.waysToSnatch(me, item)
            val either = chooseCard(me, "Discard what for it?", "Discard", ways.mapNotNull { way -> way.firstOrNull { copy -> ways.any { copy !in it } } })
            snatches(me, item, ways.first { either == null || either in it })
            if (item.card == Card.KNEEPADS_OF_ALLURE && !table.isWinning(checkNotNull(fight))) {
                choosePlayer(me, "Who has to help?", table.compellable(me).filter { table.wouldWinWith(it) })?.let { takesHelp(me, it, isCompelled = true) }
            }
        }

        Card.STEAL_A_LEVEL -> {
            discard(copy)
            lower(at.player)
            raise(me)
        }

        else -> discard(copy)
    }
}

/** Has a monster from [me]'s hand in the fight. */
private suspend fun Doing.sendsIn(me: Seat, says: String) {
    chooseCard(me, says, "Send in", table[me].hand.filter { it.card.monster != null })?.let { joins(take(me, it)) }
}

// Help Me Out Here!

/** Has [me] take [item] from whoever it lies before, and use it [instead] of what they discard for it. */
private fun Doing.snatches(me: Seat, item: Copy, instead: Set<Copy>) {
    take(checkNotNull(table.ownerOf(item)), item)
    lose(me, instead.toList())
    lay(me, item)
}

/** What of the others' would make the difference for [me] between losing the fight and winning it. */
fun Table.snatchable(me: Seat): List<Copy> = others(me).flatMap { this[it].laidCards }.filter { it.card.item?.once == false && waysToSnatch(me, it).isNotEmpty() }

/** Each choice of what [me] could discard for [item] to make that difference, and no more than they have to. */
private fun Table.waysToSnatch(me: Seat, item: Copy): List<Set<Copy>> {
    val tooBig = if (this[me].canCarry(item)) emptyList() else this[me].bigItems
    val ways = this[me].waysToUse(checkNotNull(item.card.item)).map { way -> way.map { it.copy }.toSet() + tooBig }

    return ways.filter { way ->
        val after = Doing(this, emptyList()).apply { snatches(me, item, way) }.table
        val makesIt = after.isWinning(checkNotNull(after.fight)) || item.card == Card.KNEEPADS_OF_ALLURE && after.compellable(me).any { after.wouldWinWith(it) }

        makesIt && ways.none { it != way && way.containsAll(it) }
    }
}

// Abilities

private const val STOLEN_ON = 4

/** What [me] does for the cards that they discard. */
suspend fun Doing.uses(me: Seat, power: Power, copies: List<Copy>, at: Aim?) {
    fun spends(on: Seat? = null) = changeFight { copy(spent = spent + Spent(me, power, on)) }
    // Whoever steals may still think better of it
    if (power != Power.THEFT) lose(me, copies)

    when (power) {
        Power.BERSERK -> {
            spends()
            tell(me, "goes berserk")
        }

        Power.TURNING -> {
            spends()
            tell(me, "turns the undead")
        }

        Power.BACKSTAB -> {
            spends(on = at.player)
            tell(me, "stabs ${at.player.named} in the back")
        }

        Power.THEFT -> steals(me, copies)

        Power.CHARM -> {
            vanishes(at.foe, leaves = true)
            tell(me, "charms a monster")
        }
    }
}

/** Has [me] try to steal something for the cards that they discard. */
private suspend fun Doing.steals(me: Seat, copies: List<Copy>) {
    val things = table.stealable(me).map { Option.OfCard(it, "Steal from ${table.ownerOf(it)?.named}") }
    val item = (choose(me, "Steal what?", listOf(Option.Word("Never mind")) + things) as? Option.OfCard ?: return).copy
    lose(me, copies)

    val owner = checkNotNull(table.ownerOf(item))
    if (roll(me, "Steal ${item.card.called} on a $STOLEN_ON or more", "tries to steal from ${owner.named}") >= STOLEN_ON) {
        lay(me, take(owner, item))
        tell(me, "steals ${item.card.called}")
    } else {
        lower(me)
        tell(me, "is caught stealing and loses a level", Sound.JEER)
    }
}
