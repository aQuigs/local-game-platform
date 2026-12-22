package com.sqftware.gamenight.games.netrunner

import kotlin.random.Random

/** Something that is done from its beginning to its end, whatever is asked in between. */
sealed interface Deed {
    data object Deals : Deed
    data object Begins : Deed
    data object Ends : Deed
}

/** What a player may do in their own turn. */
sealed interface Action : Deed {
    /** Takes a credit, draws a card, removes a tag or purges the virus counters. */
    data object Gains : Action
    data object Draws : Action
    data object RemovesTag : Action
    data object Purges : Action
    data object EndsTurn : Action
    data class Plays(val card: Card) : Action

    /** A card of the Corp's may go in the place of the one numbered [over], which is trashed first. */
    data class Installs(val card: Card, val at: Spot, val over: Int? = null) : Action
    data class Advances(val number: Int) : Action
    data class TrashesResource(val number: Int) : Action
    data class Runs(val server: Int) : Action
    data class Rezzes(val number: Int) : Action
    data class Scores(val number: Int) : Action
    data class Uses(val number: Int, val ability: Int) : Action
}

internal const val TAG_COST = 2
private const val CORP_CLICKS = 3
private const val RUNNER_CLICKS = 4

/** Both pick an identity at once, and nothing else happens before. */
fun opened(seed: Long): Table = Table(Player(), Player(), emptyList(), Turn(Side.CORP), born = 0, seed = seed, opening = Opening())

fun Table.picked(identity: Card): Table {
    val picks = checkNotNull(opening).picks + (identity.side to identity)
    if (picks.size < Side.entries.size) return copy(opening = Opening(picks))

    return dealt(picks)
}

private fun Table.dealt(picks: Map<Side, Card>): Table {
    val random = Random(seed)
    val decks = picks.mapValues { deckOf(it.value).shuffled(random) }
    val identities = Side.entries.mapIndexed { index, side -> Thing(index, picks.getValue(side), Spot.Before) }

    return Table(
        Player(deck = decks.getValue(Side.CORP)), Player(deck = decks.getValue(Side.RUNNER)), identities.map { it.copy(credits = it.does.recurring?.many ?: 0) },
        turn, born = identities.size, seed = random.nextLong(), sides = sides,
    ).does(Deed.Deals).settled()
}

/** The table once nothing more happens by itself, but for what is to be seen first. */
fun Table.settled(): Table {
    var table = this
    while (table.asked == null && table.end == null) {
        table = table.does(
            when {
                table.turn.phase == Phase.BEGINS -> Deed.Begins
                table.turn.side == Side.RUNNER && table.turn.clicks == 0 -> Deed.Ends
                else -> return table
            },
        )
    }

    return table
}

fun Table.after(action: Action): Table = does(action).settled()
fun Table.afterAnswer(pick: Pick): Table = answered(pick).settled()

/** Who has something to do now. */
val Table.waitsFor: Set<Side> get() = when {
    end != null -> emptySet()
    opening != null -> Side.entries.toSet() - opening.picks.keys
    asked != null -> setOfNotNull(asked.question.by)
    else -> setOf(turn.side)
}

/** All that whoever's turn it is can do, while nobody is asked anything. */
fun Table.actions(): List<Action> {
    if (asked != null || end != null || opening != null) return emptyList()
    val side = turn.side

    return buildList {
        if (turn.clicks > 0) {
            add(Action.Gains)
            if (this@actions[side].deck.isNotEmpty() || side == Side.CORP) add(Action.Draws)
            this@actions[side].hand.distinct().forEach { card -> if (card.does.play == null) addAll(waysToInstall(card)) else if (canPlay(card)) add(Action.Plays(card)) }
            if (side == Side.CORP) addAll(clicksOfCorp()) else addAll(clicksOfRunner())
        }
        if (side == Side.CORP) {
            faceDown.filter { it.at is Spot.Root }.forEach { if (canRez(it)) add(Action.Rezzes(it.number)) else if (canScore(it)) add(Action.Scores(it.number)) }
            if (turn.clicks == 0) add(Action.EndsTurn)
        }
        activeOf(side).forEach { thing -> thing.does.abilities.indices.filter { canUse(thing, thing.does.abilities[it]) }.forEach { add(Action.Uses(thing.number, it)) } }
    }
}

private fun Table.clicksOfCorp() = buildList {
    if (corp.credits >= 1) things.filter(::canAdvance).forEach { add(Action.Advances(it.number)) }
    if (tags > 0 && corp.credits >= TAG_COST) rig.filter { it.card.kind == Kind.RESOURCE }.forEach { add(Action.TrashesResource(it.number)) }
    if (turn.clicks >= CORP_CLICKS && rig.any { it.counters > 0 }) add(Action.Purges)
}

private fun Table.clicksOfRunner() = buildList {
    servers.forEach { add(Action.Runs(it)) }
    if (tags > 0 && funds(Side.RUNNER, Spending.Tags) >= TAG_COST) add(Action.RemovesTag)
}

fun Table.canPlay(card: Card): Boolean = this[card.side].credits >= (card.cost ?: 0) && card.does.canPlay(this)
fun Table.canScore(thing: Thing): Boolean = thing.card.kind == Kind.AGENDA && thing.at is Spot.Root && thing.advanced >= requirement(thing)

/** Whether it can be used by its player now, in their own turn. */
fun Table.canUse(thing: Thing, ability: Ability): Boolean = turn.clicks >= ability.clicks && (ability.clicks > 0 || ability.moments.isEmpty() || Moment.TURN_STARTS in ability.moments) && canPay(thing, ability)

private fun Table.canPay(thing: Thing, ability: Ability) = funds(thing.card.side, Spending.Uses(thing.card)) >= ability.credits && thing.counters >= ability.counters && ability.can(this, thing)

/** What [side] may use at that [moment], outside of its actions. */
fun Table.waysAt(side: Side, moment: Moment): List<Pick> = activeOf(side).flatMap { thing ->
    thing.does.abilities.withIndex().filter { (_, ability) -> moment in ability.moments && ability.clicks == 0 && canPay(thing, ability) }.map { Pick.Uses(thing.number, it.index) }
}

/** Where among the Runner's own cards one goes is asked once it is on its way there, if it matters. */
fun Table.waysToInstall(card: Card): List<Action.Installs> = spotsFor(card).flatMap { at -> waysToInstall(card, at) }.map { if (isInRig(it.at)) it.copy(at = Spot.Rig) else it }.distinct()

private fun Table.waysToInstall(card: Card, at: Spot): List<Action.Installs> {
    val alone = Action.Installs(card, at)

    return when (at) {
        is Spot.Ice -> listOf(alone).filter { corp.credits >= ice(at.server).size } + ice(at.server).filter { corp.credits >= ice(at.server).size - 1 }.map { alone.copy(over = it.number) }

        // An agenda or an asset takes the place of the one that is there
        is Spot.Root -> root(at.server).let { there -> if (card.kind == Kind.UPGRADE) emptyList() else there.filter { it.card.kind != Kind.UPGRADE } }.map { alone.copy(over = it.number) }.ifEmpty { listOf(alone) }

        else -> listOf(alone).filter { funds(Side.RUNNER, Spending.Installs(card)) >= priceToInstall(card) }
    }
}

/** Whether [spot] is among the Runner's own cards. */
fun Table.isInRig(spot: Spot): Boolean = spot == Spot.Rig || spot is Spot.On && this[spot.number]?.isIce == false

/** Where [card] may go, whatever that costs. */
fun Table.spotsFor(card: Card): List<Spot> {
    val remote = servers.filter { it.isRemote } + nextServer
    val spots = when (card.kind) {
        Kind.ICE -> (servers + nextServer).map { Spot.Ice(it) }
        Kind.UPGRADE -> (servers + nextServer).map { Spot.Root(it) }
        Kind.AGENDA, Kind.ASSET -> remote.map { Spot.Root(it) }
        Kind.PROGRAM -> listOf(Spot.Rig) + things.map { Spot.On(it.number) }
        Kind.HARDWARE -> if ("console" in card.words && rig.any { "console" in it.card.words }) emptyList() else listOf(Spot.Rig) + things.map { Spot.On(it.number) }
        Kind.RESOURCE -> listOf(Spot.Rig)
        else -> emptyList()
    }

    return spots.filter { card.does.installsOn?.let { act -> act(it) } ?: (it !is Spot.On || hasRoomFor(card, it)) }.filter { card.kind != Kind.PROGRAM || couldFit(card, it) }
}

/** Only programs that are no icebreakers may be hosted on a program that hosts others. */
private fun Table.hasRoomFor(card: Card, on: Spot.On) = card.kind == Kind.PROGRAM && "icebreaker" !in card.words && this[on.number]?.let { it.does.hosts != null && room(it) >= card.memory } == true

/** Whether it fits once enough programs are trashed. */
private fun Table.couldFit(card: Card, at: Spot) = isOnDaemon(at) || card.memory <= memory

/** All that [deed] does. */
suspend fun Doing.happens(deed: Deed) {
    when (deed) {
        Deed.Deals -> deals()
        Deed.Begins -> begins()
        Deed.Ends, Action.EndsTurn -> ends()
        is Action -> acts(deed)
    }
}

private suspend fun Doing.deals() {
    Side.entries.forEach { draw(it, Table.HAND) }
    for (side in Side.entries) {
        if (!wants(side, "Keep these five cards?", yes = "Keep", no = "Mulligan")) {
            table = table.with(side) { copy(hand = emptyList(), deck = hand + deck) }
            shuffle(side)
            draw(side, Table.HAND)
        }
    }
}

private suspend fun Doing.acts(action: Action) {
    val side = table.turn.side

    when (action) {
        Action.Gains -> click(-1).also { gain(side, 1) }

        Action.Draws -> {
            click(-1)
            draw(side, 1)
        }

        Action.RemovesTag -> {
            click(-1)
            pay(side, TAG_COST, Spending.Tags)
            table = table.copy(tags = table.tags - 1)
        }

        Action.Purges -> {
            click(-CORP_CLICKS)
            table = table.copy(things = table.things.map { if (it.card.side == Side.RUNNER) it.copy(counters = 0) else it })
        }

        is Action.Plays -> click(-1).also { plays(action.card) }

        is Action.Installs -> {
            val over = action.over?.let { checkNotNull(table[it]) }
            if (over != null && !wants(side, "This trashes ${over.card.name}", yes = "Trash it", no = "Keep it")) return
            click(-1)
            removeFromHand(side, action.card)
            if (side == Side.CORP) {
                installs(action.card, action.at, over)
            } else {
                table = table.copy(installing = action.card)
                installs(action.card, if (action.at == Spot.Rig) chooseSpot(action.card, table.spotsFor(action.card).filter { table.isInRig(it) }) else action.at)
            }
        }

        is Action.Advances -> {
            click(-1)
            pay(side, 1)
            advance(checkNotNull(table[action.number]))
        }

        is Action.TrashesResource -> {
            click(-1)
            pay(side, TAG_COST)
            trash(listOf(checkNotNull(table[action.number])))
        }

        is Action.Runs -> click(-1).also { runs(Run(action.server)) }
        is Action.Rezzes -> rez(checkNotNull(table[action.number]))
        is Action.Scores -> score(checkNotNull(table[action.number]))
        is Action.Uses -> uses(Pick.Uses(action.number, action.ability))
        Action.EndsTurn -> error("That is no action of its own")
    }
}

private suspend fun Doing.plays(card: Card) {
    val side = card.side
    pay(side, card.cost ?: 0)
    removeFromHand(side, card)
    table = table.copy(playing = card)
    card.does.play?.let { act -> act() }
    table.activeOf(side).forEach { it.does.onPlayed?.let { act -> act(card) } }
    table = table.copy(playing = null)
    toTrash(card)
}

/** Pays for what a card can do, and does it. */
suspend fun Doing.uses(what: Pick.Uses) {
    val thing = checkNotNull(table[what.number])
    val ability = thing.does.abilities[what.ability]

    click(-ability.clicks)
    pay(thing.card.side, ability.credits, Spending.Uses(thing.card))
    if (ability.counters > 0) change(thing) { copy(counters = counters - ability.counters) }
    if (ability.isTrashed) uninstall(thing)
    ability.does(this, thing)
}

private suspend fun Doing.begins() {
    val side = table.turn.side
    table = table.copy(turn = table.turn.copy(clicks = if (side == Side.CORP) CORP_CLICKS else RUNNER_CLICKS, phase = Phase.ACTS))
    if (side == Side.CORP) corpReadies()

    table.activeOf(side).forEach { thing -> thing.does.recurring?.let { change(thing) { copy(credits = it.many) } } }
    for (thing in table.activeOf(side).sortedByDescending { it.does.beginsFirst }) if (thing.now != null) thing.does.onTurn?.let { act -> act(checkNotNull(thing.now)) }
    if (side == Side.CORP) draw(side, 1)
}

/** What the Corp may do before its turn begins, for what it turns up to pay at once. It is asked whenever a card lies face down where it might. */
private suspend fun Doing.corpReadies() {
    while (table.faceDown.any { it.at is Spot.Root }) {
        val hidden = table.faceDown.filter { it.at is Spot.Root }
        val options = hidden.filter(table::canRez).map { Pick.Rezzes(it.number) } + hidden.filter(table::canScore).map { Pick.Scores(it.number) } + table.waysAt(Side.CORP, Moment.TURN_STARTS)

        when (val answer = ask(Side.CORP, "Your turn begins", options + Pick.Word("Draw"))) {
            is Pick.Rezzes -> rez(checkNotNull(table[answer.number]))
            is Pick.Scores -> score(checkNotNull(table[answer.number]))
            is Pick.Uses -> uses(answer)
            else -> return
        }
    }
}

private suspend fun Doing.ends() {
    val side = table.turn.side
    if (table.handSize(side) < 0) wins(Side.CORP, "The Runner is flatlined")
    while (table[side].hand.size > table.handSize(side)) {
        val card = (ask(side, "Discard down to ${table.handSize(side)}", table[side].hand.distinct().map(Pick::InHand)) as Pick.InHand).card
        removeFromHand(side, card)
        // The Corp's go face down
        toTrash(card, isUp = side == Side.RUNNER)
    }

    if (Mark.SCORED in table.turn.marks) table.scored(Side.CORP).filter { it.scoredIn == table.turn.number }.forEach { it.does.onTurnScoredIn?.let { act -> act() } }
    table = table.copy(
        things = table.things.map { it.copy(lent = 0, isEveryKind = false) },
        turn = Turn(if (side == Side.CORP) Side.RUNNER else Side.CORP, before = table.turn.marks, number = table.turn.number + 1),
    )
}
