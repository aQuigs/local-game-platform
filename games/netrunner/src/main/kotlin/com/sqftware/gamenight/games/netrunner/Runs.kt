package com.sqftware.gamenight.games.netrunner

private val GO_ON = Pick.Word("Go on")
private val LET_IT = Pick.Word("Let it happen")
private val LEAVE_IT = Pick.Word("Leave it")
private val ACCESS = Pick.Word("Access cards")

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
        if (!run.isOver && table[ice]?.isUp == true) meets(table.thing(ice))
        // A remote server is gone with the last card in it or before it
        if (run.isOver || run.server !in table.servers) return false
    }
    changeRun { copy(at = null) }
    if (hasMetIce && jacksOut("Approach ${run.server.serverName}")) return false
    corpActs(Moment.SUCCESS)

    return !run.isOver
}

private suspend fun Doing.jacksOut(goOn: String) = !wants(Side.RUNNER, "Go on with the run?", yes = goOn, no = "Jack out")

/** Whether it is worth asking the Corp at that [moment], as a card may be [about] to be passed: only what the Runner sees, and what they know of its deck, may tell. */
private fun Table.asksCorp(moment: Moment, about: Thing?): Boolean {
    val hidden = faceDown.filter { it.at is Spot.Root }
    val isNear = moment == Moment.APPROACH || moment == Moment.ENCOUNTER

    return when {
        moment == Moment.TURN_STARTS -> hidden.isNotEmpty()
        moment == Moment.APPROACH && about?.isUp == false -> true
        else -> hidden.any { !isNear || it.server == run?.server } && corpMayHave { moment in it.does.matters } || waysAt(Side.CORP, moment).isNotEmpty()
    }
}

/** What the Corp may turn up, score or use then. */
private fun Table.waysOfCorp(moment: Moment, about: Thing?): List<Pick> {
    val hidden = when (moment) {
        Moment.ENCOUNTER -> emptyList()
        Moment.EXPOSE -> faceDown.filter { moment in it.does.matters }
        else -> faceDown.filter { it.at is Spot.Root || it.number == about?.number }
    }

    return hidden.filter(::canRez).map { Pick.Rezzes(it.number) } + hidden.filter { moment == Moment.TURN_STARTS && canScore(it) }.map { Pick.Scores(it.number) } + waysAt(Side.CORP, moment)
}

/** Lets the Corp do all that it may at that [moment], until it says that it is done or that [isEnough], and whether it did anything. */
suspend fun Doing.corpActs(moment: Moment, about: Thing? = null, isEnough: () -> Boolean = { table.run?.isOver == true }): Boolean {
    var hasActed = false

    while (!isEnough() && table.asksCorp(moment, about?.now)) {
        val (says, done) = when {
            moment == Moment.TURN_STARTS -> "Your turn begins" to Pick.Word("Draw")
            moment == Moment.EXPOSE -> "The Runner exposes this" to Pick.Word("Let them")
            about?.now?.isUp == false -> "Rez this ice?" to LEAVE_IT
            else -> "Rez or use anything first?" to GO_ON
        }
        val answer = ask(Side.CORP, says, table.waysOfCorp(moment, about) + done, about = about)
        if (answer !is Action) return hasActed

        acts(answer)
        hasActed = true
    }

    return hasActed
}

// [3]
private suspend fun Doing.meets(ice: Thing) {
    changeRun { copy(encounter = Encounter(ice.number, change = next?.stronger ?: 0, unlessBroken = next?.unlessBroken ?: 0), next = null) }
    wither()
    if (ice.now != null && !bypasses(ice)) {
        ice.does.onEncounter?.let { act -> act() }
        if (!run.isOver) breaks(ice)
        if (!run.isOver) fires(ice)
    }

    val met = checkNotNull(run.encounter)
    changeRun { copy(encounter = null) }
    met.spare.keys.mapNotNull { table[it] }.filter { it.does.breaker?.wearsOut == true }.forEach { if (it.counters > 0) change(it) { copy(counters = counters - 1) } else trash(listOf(it)) }
    if (met.broken.size < ice.card.subroutines.size) hurts(net = met.unlessBroken)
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
fun Table.unbroken(): List<Int> = met?.card?.subroutines?.indices?.minus(checkNotNull(run?.encounter).broken).orEmpty()

private fun Table.waysToBreak(): List<Pick> {
    val ice = met ?: return emptyList()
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
    val lacking = strength(checkNotNull(met)) - strength(with)

    return when {
        lacking <= 0 -> 0
        breaker.stronger == 0 -> null
        else -> (lacking + breaker.stronger - 1) / breaker.stronger
    }
}

/** What it takes to break so [many] lines, the strength it needs for that included. */
fun Table.priceToBreak(with: Thing, many: Int): Int {
    val breaker = checkNotNull(with.does.breaker)
    val boosts = boosts(with) ?: return NEVER
    val weakening = (breaker.weakens ?: 0) * strength(checkNotNull(met)).coerceAtLeast(0)

    return boosts * breaker.boost + weakening + breaker.buys(many - (run?.encounter?.spare?.get(with.number) ?: 0)) * breaker.price
}

/** How often it is paid for to break so many [lines]. */
private fun Breaker.buys(lines: Int) = (lines.coerceAtLeast(0) + many - 1) / many

private fun Doing.breaks(how: Pick.Breaks) {
    val with = table.thing(how.with)
    val lines = how.line?.let(::setOf) ?: table.unbroken().toSet()
    val breaker = with.does.breaker

    if (breaker == null) {
        click(-1)
    } else {
        val boost = checkNotNull(table.boosts(with)) * breaker.stronger
        val lacking = lines.size - (run.encounter?.spare?.get(with.number) ?: 0)
        val spare = breaker.buys(lacking) * breaker.many - lacking
        val strength = table.strength(checkNotNull(table.met))
        pay(Side.RUNNER, table.priceToBreak(with, lines.size), Spending.Uses(with.card))

        fun Map<Int, Int>.boosted() = this + (with.number to (this[with.number] ?: 0) + boost)
        if (breaker.lasts) changeRun { copy(boosts = boosts.boosted()) } else changeEncounter { copy(boosts = boosts.boosted()) }
        if (breaker.weakens != null) changeEncounter { copy(change = change - strength.coerceAtLeast(0)) }
        changeEncounter { copy(spare = this.spare + (with.number to spare)) }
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
    if (run.endsOnHq) changeRun { copy(server = HQ) }
    changeRun { copy(isSuccessful = true) }
    table.activeOf(Side.RUNNER).forEach { it.does.onSuccess?.let { act -> act(it) } }
    mark(Mark.SUCCEEDED)
    if (run.server == HQ) mark(Mark.SUCCEEDED_ON_HQ)

    if (!happensInstead()) looks()
}

/** Whether they do something else than look at cards. */
private suspend fun Doing.happensInstead(): Boolean {
    fun Card.isOffered() = does.insteadOfAccess?.invoke(table) == true
    val played = table.playing?.takeIf { it.isOffered() }
    val others = table.activeOf(Side.RUNNER).filter { it.card.isOffered() }
    if (played == null && others.isEmpty()) return false

    val answer = ask(Side.RUNNER, "The run is successful", listOfNotNull(played?.let { Pick.Word(it.name) }) + others.map { Pick.It(it.number) } + ACCESS)
    if (answer == ACCESS) return false
    val by = (answer as? Pick.It)?.let { table.thing(it.number) }
    (by?.card ?: played)?.does?.instead?.let { act -> act(by) }

    return true
}

// [5.5] and [5.6]
private suspend fun Doing.looks() {
    val server = run.server
    if (server == ARCHIVES) table = table.with(Side.CORP) { copy(trash = trash.map { it.copy(isUp = true) }) }

    val roots = table.root(server).map { it.number }.toMutableList()
    var inside = when (server) {
        HQ -> minOf(table.corp.hand.size, 1)
        RND -> minOf(1 + run.more + looksDeeper(), table.corp.deck.size)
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
            if (looksInside(server, passed)) passed++
        }
    }
    changeRun { copy(access = null) }
}

/** How many more cards of R&D their cards let them see, for as many of those as they like. */
private suspend fun Doing.looksDeeper(): Int = table.activeOf(Side.RUNNER).sumOf { thing -> thing.does.moreOfRnd?.invoke(thing)?.takeIf { it > 0 }?.let { chooseNumber(Side.RUNNER, "Look at how many more?", 0..it) { many -> "$many more" } } ?: 0 }

/** The next card of a central server, if there is any left, and whether it stays there. */
private suspend fun Doing.looksInside(server: Int, passed: Int): Boolean {
    val corp = table.corp
    val card = when (server) {
        HQ -> corp.hand.takeIf { it.isNotEmpty() }?.let { hand -> random { hand.random(it) } }
        RND -> corp.deck.getOrNull(passed)
        else -> corp.trash.map { it.card }.filter { it.kind == Kind.AGENDA }.getOrNull(passed)
    } ?: return false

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

    val steal = Pick.Word(if (price == 0) "Steal it" else "Steal it $price¢")
    val trash = Pick.Word(if (run.trashesAll) "Trash it" else "Trash it ${card.trash}¢")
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

/** More than anyone could pay. */
private const val NEVER = Int.MAX_VALUE
