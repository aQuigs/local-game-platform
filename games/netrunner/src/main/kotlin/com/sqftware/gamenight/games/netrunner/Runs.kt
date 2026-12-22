package com.sqftware.gamenight.games.netrunner

private val GO_ON = Pick.Word("Go on")
private val LET_IT = Pick.Word("Let it happen")
private val LEAVE_IT = Pick.Word("Leave it")

/** All of a run, which begins as [how] has it. The numbers are those of its steps in the rules. */
suspend fun Doing.runs(how: Run) {
    mark(Mark.RAN)
    table = table.copy(run = how.copy(credits = how.credits + table.badPublicity, ahead = table.ice(how.server).map { it.number }))

    if (reachesServer()) succeeds()
    table = table.copy(run = null)
}

private val Doing.run: Run get() = checkNotNull(table.run)

// [2] to [5.3]: whether they get to the server
private suspend fun Doing.reachesServer(): Boolean {
    var hasMetIce = false

    while (true) {
        val ice = run.ahead.lastOrNull() ?: break
        if (hasMetIce && jacksOut("Approach the next ice")) return false
        hasMetIce = true
        changeRun { copy(at = ice, ahead = ahead.dropLast(1)) }

        corpActs(Moment.APPROACH, table[ice])
        if (!run.isOver && table[ice]?.isUp == true) meets(checkNotNull(table[ice]))
        // A remote server is gone with the last card in it or before it
        if (run.isOver || run.server !in table.servers) return false
    }
    changeRun { copy(at = null) }
    if (hasMetIce && jacksOut("Approach ${run.server.serverName}")) return false
    corpActs(Moment.SUCCESS)

    return !run.isOver
}

private suspend fun Doing.jacksOut(goOn: String) = !wants(Side.RUNNER, "Go on with the run?", yes = goOn, no = "Jack out")

/** Whether it is worth asking the Corp at that [moment]: only what the Runner sees, and what they know of its deck, may tell. */
private fun Table.asksCorp(moment: Moment, ice: Thing?): Boolean {
    if (ice?.isUp == false) return true
    val server = checkNotNull(run).server
    val hidden = faceDown.filter { it.at is Spot.Root && (moment == Moment.SUCCESS || it.server == server) }

    return hidden.isNotEmpty() && corpMayHave { moment in it.does.matters } || waysAt(Side.CORP, moment).isNotEmpty()
}

/** Lets the Corp turn cards up and use them until it is done, and whether it did anything. */
suspend fun Doing.corpActs(moment: Moment, ice: Thing? = null): Boolean {
    var hasActed = false

    while (table.run?.isOver != true && table.asksCorp(moment, ice?.now)) {
        val hidden = if (moment == Moment.ENCOUNTER) emptyList() else table.faceDown.filter { it.at is Spot.Root || it.number == ice?.number }
        val options = hidden.filter(table::canRez).map { Pick.It(it.number) } + table.waysAt(Side.CORP, moment)
        val says = if (ice?.now?.isUp == false) "The Runner approaches this ice" else "The Runner is about to go on"

        when (val answer = ask(Side.CORP, says, options + if (ice?.now?.isUp == false) LEAVE_IT else GO_ON)) {
            is Pick.It -> rez(checkNotNull(table[answer.number]))
            is Pick.Uses -> uses(answer)
            else -> return hasActed
        }
        hasActed = true
    }

    return hasActed
}

// [3]
private suspend fun Doing.meets(ice: Thing) {
    changeRun { copy(encounter = Encounter(ice.number, change = chum, bites = chum > 0), chum = 0) }
    wither()
    if (ice.now != null && !bypasses(ice)) {
        ice.does.onEncounter?.let { act -> act(ice) }
        if (!run.isOver) breaks(ice)
        if (!run.isOver) fires(ice)
    }

    val met = checkNotNull(run.encounter)
    changeRun { copy(encounter = null) }
    met.used.mapNotNull { table[it] }.filter { it.does.breaker?.wearsOut == true }.forEach { if (it.counters > 0) change(it) { copy(counters = counters - 1) } else uninstall(it) }
    if (met.bites && met.broken.size < ice.card.subroutines.size) hurts(net = CHUM_BITE)
}

private suspend fun Doing.bypasses(ice: Thing): Boolean {
    if (run.bypasses) {
        changeRun { copy(bypasses = false) }
        return true
    }

    return table.activeOf(Side.RUNNER).any { it.does.bypasses?.let { act -> act(it, ice) } == true }
}

// [3.1]
private suspend fun Doing.breaks(ice: Thing) {
    while (!run.isOver && ice.now != null) {
        // Once all of it is broken, how strong it is matters to a Parasite alone
        val isDone = table.unbroken().isEmpty() && table.hostedOn(ice).none { it.does.eatsHost }
        val options = if (isDone) emptyList() else table.waysToBreak() + table.waysAt(Side.RUNNER, Moment.ENCOUNTER)
        val answer = if (options.isEmpty()) LET_IT else ask(Side.RUNNER, "Break ${ice.card.name}?", options + LET_IT)

        when (answer) {
            is Pick.Breaks -> breaks(answer)
            is Pick.Uses -> uses(answer)
            else -> if (!corpActs(Moment.ENCOUNTER)) return
        }
        wither()
    }
}

/** The lines of the ice being met that are not broken. */
fun Table.unbroken(): List<Int> = run?.encounter?.let { met -> this[met.ice]?.card?.subroutines?.indices?.minus(met.broken) }.orEmpty()

private fun Table.waysToBreak(): List<Pick> {
    val ice = this[checkNotNull(run?.encounter).ice] ?: return emptyList()
    val left = unbroken()
    if (left.isEmpty()) return emptyList()
    val withClicks = if ("bioroid" in ice.card.words && turn.clicks > 0) left.map { Pick.Breaks(ice.number, it) } else emptyList()

    return withClicks + activeOf(Side.RUNNER).filter { it.does.breaker?.canBreak(ice) == true }.flatMap { with ->
        val funds = funds(Side.RUNNER, Spending.Uses(with.card))
        val one = if (priceToBreak(with, 1) <= funds) left.map { Pick.Breaks(with.number, it) } else emptyList()
        val all = listOf(Pick.Breaks(with.number, null)).filter { left.size > 1 && priceToBreak(with, left.size) <= funds }

        one + all
    }
}

private fun Breaker.canBreak(ice: Thing) = kind == null || ice.isOf(kind)

/** How often [with] has to be made stronger for the ice being met, or null where it never is enough. */
private fun Table.boosts(with: Thing): Int? {
    val breaker = checkNotNull(with.does.breaker)
    val lacking = strength(checkNotNull(this[checkNotNull(run?.encounter).ice])) - strength(with)

    return when {
        lacking <= 0 -> 0
        breaker.stronger == 0 -> null
        else -> (lacking + breaker.stronger - 1) / breaker.stronger
    }
}

/** What it takes to break so [many] lines, the strength it needs for that included. */
fun Table.priceToBreak(with: Thing, many: Int): Int {
    val breaker = checkNotNull(with.does.breaker)
    val met = checkNotNull(run?.encounter)
    val boosts = boosts(with) ?: return NEVER
    val weakening = (breaker.weakens ?: 0) * strength(checkNotNull(this[met.ice])).coerceAtLeast(0)

    return boosts * breaker.boost + weakening + breaker.buys(many - (met.spare[with.number] ?: 0)) * breaker.price
}

/** How often it is paid for to break so many [lines]. */
private fun Breaker.buys(lines: Int) = (lines.coerceAtLeast(0) + many - 1) / many

private fun Doing.breaks(how: Pick.Breaks) {
    val with = checkNotNull(table[how.with])
    val lines = how.line?.let(::setOf) ?: table.unbroken().toSet()
    val breaker = with.does.breaker

    if (breaker == null) {
        click(-1)
    } else {
        val boost = checkNotNull(table.boosts(with)) * breaker.stronger
        val lacking = lines.size - (run.encounter?.spare?.get(with.number) ?: 0)
        val spare = breaker.buys(lacking) * breaker.many - lacking
        val strength = table.strength(checkNotNull(table[checkNotNull(run.encounter).ice]))
        pay(Side.RUNNER, table.priceToBreak(with, lines.size), Spending.Uses(with.card))

        fun Map<Int, Int>.boosted() = this + (with.number to (this[with.number] ?: 0) + boost)
        if (breaker.lasts) changeRun { copy(boosts = boosts.boosted()) } else changeEncounter { copy(boosts = boosts.boosted()) }
        if (breaker.weakens != null) changeEncounter { copy(change = change - strength.coerceAtLeast(0)) }
        changeEncounter { copy(spare = this.spare + (with.number to spare), used = used + with.number) }
    }
    changeEncounter { copy(broken = broken + lines) }
}

// [3.2]
private suspend fun Doing.fires(ice: Thing) {
    for (line in table.unbroken()) {
        changeEncounter { copy(firing = line) }
        beat()
        val act = lines.getValue(ice.card.subroutines[line])
        act(ice)
        if (run.isOver || ice.now == null) return
    }
}

// [5.4]
private suspend fun Doing.succeeds() {
    if (run.endsOnHq && run.server == ARCHIVES) changeRun { copy(server = HQ) }
    changeRun { copy(isSuccessful = true) }
    table.activeOf(Side.RUNNER).forEach { it.does.onSuccess?.let { act -> act(it) } }
    mark(Mark.SUCCEEDED)
    if (run.server == HQ) mark(Mark.SUCCEEDED_ON_HQ)

    if (!happensInstead()) looks()
}

/** Whether they do something else than look at cards. */
private suspend fun Doing.happensInstead(): Boolean {
    val siphon = Pick.Word("Take the Corp's credits").takeIf { run.siphons && run.server == HQ }
    val others = table.activeOf(Side.RUNNER).filter { it.does.insteadOfAccess?.invoke(table, it) == true }
    if (siphon == null && others.isEmpty()) return false

    when (val answer = ask(Side.RUNNER, "The run is successful", listOfNotNull(siphon) + others.map { Pick.It(it.number) } + Pick.Word("Access cards"))) {
        siphon -> siphons()
        is Pick.It -> checkNotNull(table[answer.number]).let { it.does.instead?.let { act -> act(it) } }
        else -> return false
    }

    return true
}

private suspend fun Doing.siphons() {
    val lost = lose(Side.CORP, chooseNumber(Side.RUNNER, "How many credits does the Corp lose?", 0..minOf(table.corp.credits, SIPHONED)))
    gain(Side.RUNNER, 2 * lost)
    hurts(tags = 2)
}

// [5.5] and [5.6]
private suspend fun Doing.looks() {
    val server = run.server
    if (server == ARCHIVES) table = table.with(Side.CORP) { copy(trash = trash.map { it.copy(isUp = true) }) }

    val roots = table.root(server).map { it.number }.toMutableList()
    var inside = when (server) {
        HQ -> 1
        RND -> 1 + run.more + table.activeOf(Side.RUNNER).sumOf { thing -> thing.does.moreOfRnd?.invoke(thing)?.takeIf { it > 0 }?.let { chooseNumber(Side.RUNNER, "${thing.card.name}: look at how many more cards?", 0..it) } ?: 0 }
        ARCHIVES -> table.corp.trash.count { it.card.kind == Kind.AGENDA }
        else -> 0
    }
    // Those of the deck that were looked at and stay where they are
    var passed = 0

    while (roots.isNotEmpty() || inside > 0) {
        val places = roots.map(Pick::It) + listOfNotNull(Pick.Place(Spot.Root(server)).takeIf { inside > 0 })
        val next = places.singleOrNull() ?: ask(Side.RUNNER, "Look at which card next?", places)

        if (next is Pick.It) {
            roots -= next.number
            table[next.number]?.let { looksAt(it.card, it) }
        } else {
            inside--
            if (looksInside(server, passed) == true) passed++
        }
    }
    changeRun { copy(access = null) }
}

/** The next card of a central server, whether it stays there, and null where there is none left. */
private suspend fun Doing.looksInside(server: Int, passed: Int): Boolean? {
    val corp = table.corp
    val card = when (server) {
        HQ -> corp.hand.takeIf { it.isNotEmpty() }?.let { hand -> random { hand.random(it) } }
        RND -> corp.deck.getOrNull(passed)
        else -> corp.trash.map { it.card }.filter { it.kind == Kind.AGENDA }.getOrNull(passed)
    } ?: return null

    return !looksAt(card, null) {
        table = table.with(Side.CORP) {
            when (server) {
                HQ -> copy(hand = hand - card)
                RND -> copy(deck = deck.take(passed) + deck.drop(passed + 1))
                else -> copy(trash = trash - trash.last { it.card == card })
            }
        }
    }
}

/** The Runner looks at [card], the [thing] where it was installed, and whether it leaves for good, as [leaves] has it. */
private suspend fun Doing.looksAt(card: Card, thing: Thing?, leaves: Doing.() -> Unit = { table = table.copy(things = table.things.filter { it.number != thing?.number }) }): Boolean {
    changeRun { copy(access = Access(card, thing?.number)) }
    card.does.onAccess?.let { act -> act(thing) }
    val price = table.priceToSteal(run.server)

    val steal = Pick.Word(if (price == 0) "Steal it" else "Steal it for $price")
    val trash = Pick.Word(if (run.trashesAll) "Trash it" else "Trash it for ${card.trash}")
    val canTrash = run.server != ARCHIVES || thing != null
    val options = buildList {
        if (card.kind == Kind.AGENDA && table.funds(Side.RUNNER, Spending.Else) >= price) add(steal)
        if (canTrash && (run.trashesAll || card.trash?.let { it <= table.funds(Side.RUNNER, Spending.Else) } == true)) add(trash)
        // An agenda is left only by one who will not pay
        if (card.kind != Kind.AGENDA || price > 0) add(if (isEmpty()) GO_ON else LEAVE_IT)
    }
    val answer = ask(Side.RUNNER, card.name, options, listOf(card))

    when (answer) {
        steal -> {
            pay(Side.RUNNER, price)
            leaves()
            steal(card)
        }

        trash -> {
            if (!run.trashesAll) pay(Side.RUNNER, checkNotNull(card.trash))
            if (thing?.isActive == true) changeRun { copy(herrings = herrings + thing.does.taxesSteals) }
            if (thing == null) leaves().also { toTrash(card) } else uninstall(thing, isSeen = true)
        }

        else -> return false
    }

    return true
}

private const val CHUM_BITE = 3
private const val SIPHONED = 5

/** More than anyone could pay. */
private const val NEVER = Int.MAX_VALUE
