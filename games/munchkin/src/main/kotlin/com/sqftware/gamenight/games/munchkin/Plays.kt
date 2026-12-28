package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.named

/** What a card does as it is played. One played into a fight stays there until that is over. */
suspend fun Doing.plays(me: Seat, copy: Copy, at: Aim?) {
    val card = copy.card
    val seat = (at as? Aim.OfPlayer)?.seat
    val foe = (at as? Aim.OfFoe)?.number

    take(me, copy)
    tell(me, "plays ${card.title}${seat?.let { if (it == me) "" else " on ${it.named}" }.orEmpty()}")

    when (val kind = card.kind) {
        is Kind.Curse -> strikes(copy, checkNotNull(seat))
        is Kind.Enhancer -> changesFoe(checkNotNull(foe)) { copy(enhancers = enhancers + copy) }
        is Kind.Monster -> joins(copy)

        is Kind.LevelUp -> {
            discard(listOf(copy))
            if (card == Card.KILL_THE_HIRELING) table.around().forEach { owner -> lose(owner, table[owner].laid.map { it.copy }.filter { it.card == Card.HIRELING }) }
            raise(checkNotNull(seat))
        }

        is Kind.Item -> usesUp(me, copy, at)
        else -> doesItsOwn(me, copy, at)
    }
}

private fun Doing.changesFoe(number: Int, change: Foe.() -> Foe) = changeFight { copy(foes = foes.map { if (it.number == number) it.change() else it }) }

private fun Doing.isPlayed(by: Seat, copy: Copy, isAgainst: Boolean = false) = changeFight { copy(played = played + Played(by, copy, isAgainst)) }

private suspend fun Doing.usesUp(me: Seat, copy: Copy, at: Aim?) {
    val foe = (at as? Aim.OfFoe)?.number
    val seat = (at as? Aim.OfPlayer)?.seat

    when (copy.card) {
        Card.DOPPLEGANGER, Card.YUPPIE_WATER -> isPlayed(me, copy)

        Card.POTION_OF_HALITOSIS -> if (foe == null) isPlayed(me, copy, (at as Aim.OfSide).isAgainst) else {
            // This kills it, which counts once the rest are dead too, but adds nothing against those
            discard(listOf(copy))
            vanishes(foe, leaves = true, earns = 1)
        }

        Card.POLLYMORPH_POTION -> {
            isPlayed(me, copy)
            vanishes(checkNotNull(foe), leaves = true)
        }

        Card.MAGIC_LAMP -> {
            isPlayed(me, copy)
            vanishes(checkNotNull(foe), leaves = fight?.foes?.sumOf { it.many } == 1)
        }

        Card.FRIENDSHIP_POTION -> {
            isPlayed(me, copy)
            changeFight { copy(lootsAfter = true) }
            val earned = checkNotNull(fight).earned
            ends(earned, slain = earned, treasures = 0)
        }

        Card.TRANSFERRAL_POTION -> {
            isPlayed(me, copy)
            // What is dead or gone already is not for the new fighter
            changeFight { copy(fighter = checkNotNull(seat), helper = null, price = null, isAsking = false, left = 0, earned = 0, owed = owed + Owed(fighter, earned, left), lootsAfter = true) }
        }

        Card.INSTANT_WALL -> {
            isPlayed(me, copy)
            isWalledOff(me)
        }

        Card.WAND_OF_DOWSING -> {
            val found = (at as Aim.OfCard).copy
            changeStock(found.card.isDoor) { copy(discard = discard - found) }
            discard(listOf(copy))
            receive(me, listOf(found))
        }

        Card.WISHING_RING -> {
            discard(listOf(copy))
            chooseCard(me, "Lift which curse?", "Lift", table.lyingCurses)?.let { curse -> table.ownerOf(curse)?.let { lose(it, listOf(curse)) } }
        }

        else -> isPlayed(me, copy, (at as Aim.OfSide).isAgainst)
    }
}

/** One or both of those who still have to run are away from all that can be got away from. */
private suspend fun Doing.isWalledOff(me: Seat) {
    val running = checkNotNull(fight?.chases).map { it.seat }.distinct()
    val both = Option.Word("Both")
    val whom = if (running.size == 1) running else when (val choice = choose(me, "Who gets away?", listOf(both) + running.map(Option::OfPlayer))) {
        is Option.OfPlayer -> listOf(choice.seat)
        else -> running
    }

    for (seat in whom) {
        val behind = checkNotNull(fight?.chases).filter { it.seat == seat && fight?.foe(it.foe)?.card?.cannotBeFled == false }
        changeFight { copy(chases = chases.orEmpty() - behind.toSet()) }
        tell(seat, "gets away behind a wall")
        if (isGlued(seat)) {
            changeFight { copy(chases = chases.orEmpty() + behind.map { it.copy(mustRoll = true) }) }
        } else {
            behind.forEach { chase -> fight?.foe(chase.foe)?.let { paysForFleeing(seat, it) } }
        }
    }
}

private suspend fun Doing.doesItsOwn(me: Seat, copy: Copy, at: Aim?) {
    val foe = (at as? Aim.OfFoe)?.number

    when (copy.card) {
        Card.CHEAT -> {
            val item = checkNotNull(chooseCard(me, "Cheat with which item?", "Use it", table.cheatable(me)))
            if (item in table[me].hand) lay(me, take(me, item))
            lay(me, copy)
            attach(me, item, by = copy)
        }

        Card.MATE -> changesFoe(checkNotNull(foe)) { copy(mate = copy) }

        Card.ILLUSION -> {
            isPlayed(me, copy)
            val monster = chooseCard(me, "Replace it with which monster?", "Send in", table[me].hand.filter { it.card.monster != null }) ?: return
            joins(take(me, monster))
            vanishes(checkNotNull(foe), leaves = false)
        }

        Card.WANDERING_MONSTER -> {
            isPlayed(me, copy)
            val monster = chooseCard(me, "Which monster wanders in?", "Send in", table[me].hand.filter { it.card.monster != null }) ?: return
            joins(take(me, monster))
        }

        Card.OUT_TO_LUNCH -> {
            isPlayed(me, copy)
            val now = checkNotNull(fight)
            ends(now.earned, slain = now.earned, treasures = now.left)
            if (table.winners.isEmpty()) gains(now.fighter, many = 2)
        }

        Card.HELP_ME_OUT_HERE -> {
            isPlayed(me, copy)
            val item = chooseCard(me, "Take what?", "Take", table.snatchable(me)) ?: return
            val ways = table.waysToSnatch(me, item)
            val either = chooseCard(me, "Discard what for it?", "Discard", ways.mapNotNull { way -> way.firstOrNull { copy -> ways.any { copy !in it } } })
            snatches(me, item, ways.first { either == null || either in it })
            if (item.card == Card.KNEEPADS_OF_ALLURE && !table.isWinning(checkNotNull(fight))) {
                choosePlayer(me, "Who has to help?", table.compellable(me).filter { table.wouldWinWith(it) })?.let { takesHelp(me, it, isCompelled = true) }
            }
        }

        Card.STEAL_A_LEVEL -> {
            discard(listOf(copy))
            lower((at as Aim.OfPlayer).seat)
            raise(me)
        }

        else -> discard(listOf(copy))
    }
}

// Help Me Out Here!

/** Has [me] take [item] from whoever it lies before, and use it [instead] of what they discard for it. */
private fun Doing.snatches(me: Seat, item: Copy, instead: Set<Copy>) {
    take(checkNotNull(table.ownerOf(item)), item)
    lose(me, instead.toList())
    lay(me, item)
}

/** What of the others' would make the difference for [me] between losing the fight and winning it. */
fun Table.snatchable(me: Seat): List<Copy> = others(me).flatMap { this[it].laid }.map { it.copy }.filter { it.card.item?.once == false && waysToSnatch(me, it).isNotEmpty() }

/** Each choice of what [me] could discard for [item] to make that difference, and no more than they have to. */
private fun Table.waysToSnatch(me: Seat, item: Copy): List<Set<Copy>> {
    val kind = checkNotNull(item.card.item)
    val tooBig = if (this[me].canCarry(kind)) emptyList() else this[me].bigItems
    val ways = this[me].waysToUse(kind).map { way -> (way + tooBig).map { it.copy }.toSet() }

    return ways.filter { way ->
        val after = Doing(this, emptyList()).apply { snatches(me, item, way) }.table
        val makesIt = after.isWinning(checkNotNull(after.fight)) || item.card == Card.KNEEPADS_OF_ALLURE && after.compellable(me).any { after.wouldWinWith(it) }

        makesIt && ways.none { it != way && way.containsAll(it) }
    }
}

/** Who can not refuse [me], as those of a higher Level can't whoever wears the Kneepads of Allure, unless it is for the win. */
fun Table.compellable(me: Seat): List<Seat> {
    val now = fight ?: return emptyList()
    if (this[me].used.none { it.card == Card.KNEEPADS_OF_ALLURE } || !canHaveHelp(now) || isForTheWin(now)) return emptyList()

    return others(me).filter { !this[it].isDead && this[it].level > this[me].level }
}

fun Table.wouldWinWith(helper: Seat): Boolean = isWinning(checkNotNull(fight).copy(helper = helper))

fun canHaveHelp(fight: Fight): Boolean = fight.helper == null && !fight.has(Card.GAZEBO)

// Abilities

private const val STOLEN_ON = 4

/** What [me] does for the cards that they discard. */
suspend fun Doing.uses(me: Seat, power: Power, copies: List<Copy>, at: Aim?) {
    if (power == Power.THEFT) {
        val item = choose(me, "Steal what?", listOf(Option.Word("Never mind")) + table.stealable(me).map { Option.OfCard(it, "Steal from ${table.ownerOf(it)?.named}") }) as? Option.OfCard ?: return
        lose(me, copies)
        return steals(me, item.copy)
    }

    lose(me, copies)
    fun counts(change: Powers.() -> Powers) = changeFight { copy(powers = powers + (me to powersOf(me).change())) }

    when (power) {
        Power.BERSERK -> counts { copy(berserk = berserk + copies.size) }
        Power.TURNING -> counts { copy(turning = turning + copies.size) }
        Power.BACKSTAB -> changeFight { copy(stabbed = stabbed + (me to (at as Aim.OfPlayer).seat)) }
        Power.CHARM -> vanishes((at as Aim.OfFoe).number, leaves = true)
        Power.THEFT -> Unit
    }
    tell(me, when (power) {
        Power.BERSERK -> "goes berserk"
        Power.TURNING -> "turns the undead"
        Power.BACKSTAB -> "stabs ${(at as Aim.OfPlayer).seat.named} in the back"
        else -> "charms a monster"
    })
}

private suspend fun Doing.steals(me: Seat, item: Copy) {
    val owner = checkNotNull(table.ownerOf(item))
    val isTaken = roll(me, "Steal ${item.card.called} on a $STOLEN_ON or more", "tries to steal from ${owner.named}") >= STOLEN_ON

    if (isTaken) lay(me, take(owner, item)) else lower(me)
    if (isTaken) tell(me, "steals ${item.card.called}") else tell(me, "is caught stealing and loses a level", Sound.JEER)
}
