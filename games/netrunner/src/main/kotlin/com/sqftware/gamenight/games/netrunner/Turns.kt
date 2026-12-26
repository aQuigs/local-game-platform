package com.sqftware.gamenight.games.netrunner

import kotlin.random.Random
import kotlinx.serialization.Serializable

/** Something that is done from its beginning to its end, whatever is asked in between. */
@Serializable
sealed interface Deed {
    @Serializable
    data object Deals : Deed
}

/** What a player may do in their own turn, with what they may at other times too, as [Pick.Uses]. */
@Serializable
sealed interface Action : Deed {
    /** Takes a credit, draws a card, removes a tag or purges the virus counters. */
    @Serializable
    data object Gains : Action
    @Serializable
    data object Draws : Action
    @Serializable
    data object RemovesTag : Action
    @Serializable
    data object Purges : Action
    @Serializable
    data object EndsTurn : Action
    @Serializable
    data class Plays(val card: Card) : Action

    /** A card of the Corp's may go in the place of the one numbered [over], which is trashed first. */
    @Serializable
    data class Installs(val card: Card, val at: Spot, val over: Int? = null) : Action
    @Serializable
    data class Advances(val number: Int) : Action
    @Serializable
    data class TrashesResource(val number: Int) : Action
    @Serializable
    data class Runs(val server: Int) : Action
}

internal const val TAG_COST = 2
private const val CORP_CLICKS = 3
private const val RUNNER_CLICKS = 4

/** Both pick an identity at once, and nothing else happens before. */
fun opened(seed: Long): Table = Table(Player(), Player(), emptyList(), Turn(Side.CORP), born = 0, seed = seed, opening = emptyMap())

fun Table.picked(identity: Card): Table {
    val picks = checkNotNull(opening) + (identity.side to identity)

    return if (picks.size < Side.entries.size) copy(opening = picks) else dealt(picks)
}

private fun Table.dealt(picks: Map<Side, Card>): Table {
    val random = Random(seed)
    val decks = picks.mapValues { deckOf(it.value).shuffled(random) }
    val identities = Side.entries.mapIndexed { index, side -> Thing(index, picks.getValue(side), Spot.Before) }

    return Table(
        Player(deck = decks.getValue(Side.CORP)), Player(deck = decks.getValue(Side.RUNNER)), identities.map { it.copy(credits = it.does.recurring?.many ?: 0) },
        turn, born = identities.size, seed = random.nextLong(), sides = sides,
    ).does(Deed.Deals)
}

/** The Runner has nothing left to do once their clicks are gone, while the Corp may still score. */
fun Table.settled(): Table = if (asked == null && end == null && turn.side == Side.RUNNER && turn.clicks == 0) does(Action.EndsTurn) else this

fun Table.after(action: Action): Table = does(action).settled()
fun Table.afterAnswer(pick: Pick): Table = checkNotNull(asked).run { from.does(deed, said + pick) }.settled()

/** Who has something to do now. */
val Table.waitsFor: Set<Side> get() = when {
    end != null -> emptySet()
    opening != null -> Side.entries.toSet() - opening.keys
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
            faceDown.filter { it.at is Spot.Root }.forEach { if (canRez(it)) add(Pick.Rezzes(it.number)) else if (canScore(it)) add(Pick.Scores(it.number)) }
            if (turn.clicks == 0) add(Action.EndsTurn)
        }
        activeOf(side).forEach { thing -> thing.does.abilities.indices.filter { canUse(thing, thing.does.abilities[it]) }.forEach { add(Pick.Uses(thing.number, it)) } }
    }
}

private fun Table.clicksOfCorp() = buildList {
    if (corp.credits >= 1) things.filter(::canAdvance).forEach { add(Action.Advances(it.number)) }
    if (tags > 0 && corp.credits >= TAG_COST) rig.filter { it.card.kind == Kind.RESOURCE }.forEach { add(Action.TrashesResource(it.number)) }
    if (turn.clicks >= CORP_CLICKS && viruses.isNotEmpty()) add(Action.Purges)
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
        is Spot.Ice -> listOf(alone).filter { corp.credits >= ice(at.server).size } + ice(at.server).map { alone.copy(over = it.number) }

        // An agenda or an asset takes the place of the one that is there
        is Spot.Root -> root(at.server).let { there -> if (card.kind == Kind.UPGRADE) emptyList() else there.filter { it.card.kind != Kind.UPGRADE } }.map { alone.copy(over = it.number) }.ifEmpty { listOf(alone) }

        else -> listOf(alone).filter { funds(Side.RUNNER, Spending.Installs(card)) >= priceToInstall(card) }
    }
}

/** Whether [spot] is among the Runner's own cards. */
fun Table.isInRig(spot: Spot): Boolean = spot == Spot.Rig || spot is Spot.On && this[spot.number]?.isIce == false

/** Where [card] may go, whatever that costs, and whatever has to be trashed to make room for it. */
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

    return spots.filter { card.does.installsOn?.let { act -> act(it) } ?: (it !is Spot.On || hasRoomFor(card, it)) }.filter { isOnDaemon(it) || card.memory <= memory }
}

/** Only programs that are no icebreakers may be hosted on a program that hosts others. */
private fun Table.hasRoomFor(card: Card, on: Spot.On) = card.kind == Kind.PROGRAM && "icebreaker" !in card.words && this[on.number]?.let { it.does.hosts != null && room(it) >= card.memory } == true

/** All that [deed] does. */
suspend fun Doing.happens(deed: Deed) {
    when (deed) {
        Deed.Deals -> deals()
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
    begins()
}

suspend fun Doing.acts(action: Action) {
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
            table = table.copy(things = table.things.map { if (it.card.isVirus) it.copy(counters = 0) else it })
        }

        is Action.Plays -> click(-1).also { plays(action.card) }

        is Action.Installs -> if (side == Side.CORP) installsOfCorp(action) else installsOfRunner(action)

        is Action.Advances -> {
            click(-1)
            pay(side, 1)
            advance(table.thing(action.number))
        }

        is Action.TrashesResource -> {
            click(-1)
            pay(side, TAG_COST)
            trash(listOf(table.thing(action.number)))
        }

        is Action.Runs -> click(-1).also { runs(Run(action.server)) }
        is Pick.Rezzes -> rez(table.thing(action.number))
        is Pick.Scores -> score(table.thing(action.number))
        is Pick.Uses -> uses(action)
        Action.EndsTurn -> ends()
    }
}

private suspend fun Doing.installsOfCorp(action: Action.Installs) {
    val over = action.over?.let(table::thing)
    // Of fewer, it could not pay for the ice that is left
    val due = if (action.at is Spot.Ice) table.ice(action.at.server).size - table.corp.credits else 1
    val isAgreed = when {
        over == null -> true
        due > 1 -> wants(Side.CORP, "Trash $due there first?", yes = "Trash them", no = "Keep them")
        else -> wants(Side.CORP, "Trash the card there first?", yes = "Trash it", no = "Keep it")
    }
    if (!isAgreed) return
    click(-1)
    removeFromHand(action.card)
    installs(action.card, action.at, over)
}

private suspend fun Doing.installsOfRunner(action: Action.Installs) {
    val card = action.card
    val hand = table.runner.hand
    removeFromHand(card)
    table = table.copy(installing = card)

    val at = if (action.at == Spot.Rig) chooseSpot(card, table.spotsFor(card).filter { table.isInRig(it) }) else action.at
    if (!table.isOnDaemon(at) && !fitsMemory(card.memory, not = "Keep them")) {
        table = table.with(Side.RUNNER) { copy(hand = hand) }.copy(installing = null)
        return
    }
    click(-1)
    installs(card, at)
}

private suspend fun Doing.plays(card: Card) {
    val side = card.side
    pay(side, card.cost ?: 0)
    removeFromHand(card)
    table = table.copy(playing = card)
    card.does.play?.let { act -> act() }
    table.activeOf(side).forEach { it.does.onPlayed?.let { act -> act(card) } }
    table = table.copy(playing = null)
    toTrash(card)
}

/** Pays for what a card can do, and does it. */
suspend fun Doing.uses(what: Pick.Uses) {
    val thing = table.thing(what.number)
    val ability = thing.does.abilities[what.ability]

    click(-ability.clicks)
    pay(thing.card.side, ability.credits, Spending.Uses(thing.card))
    if (ability.counters > 0) change(thing) { copy(counters = counters - ability.counters) }
    if (ability.isTrashed) uninstall(thing)
    ability.does(this, thing)
}

private suspend fun Doing.begins() {
    val side = table.turn.side
    table = table.copy(turn = table.turn.copy(clicks = if (side == Side.CORP) CORP_CLICKS else RUNNER_CLICKS))
    // For what it turns up to pay at once
    if (side == Side.CORP) corpActs(Moment.TURN_STARTS)

    table.activeOf(side).forEach { thing -> thing.does.recurring?.let { change(thing) { copy(credits = it.many) } } }
    for (thing in table.activeOf(side).sortedByDescending { it.does.beginsFirst }) thing.now?.let { now -> now.does.onTurn?.let { act -> act(now) } }
    if (side == Side.CORP) draw(side, 1)
}

private suspend fun Doing.ends() {
    val side = table.turn.side
    if (table.handSize(side) < 0) wins(Side.CORP, "The Runner is flatlined")
    while (table[side].hand.size > table.handSize(side)) {
        val card = (ask(side, "Discard down to ${table.handSize(side)}", table[side].hand.distinct().map(Pick::InHand)) as Pick.InHand).card
        removeFromHand(card)
        // The Corp's go face down
        toTrash(card, isUp = side == Side.RUNNER)
    }

    table.scored(Side.CORP).filter { it.scoredIn == table.turn.number }.forEach { it.does.onTurnScoredIn?.let { act -> act() } }
    table = table.copy(
        things = table.things.map { it.copy(lent = 0, everyKindBy = null) },
        turn = Turn(if (side == Side.CORP) Side.RUNNER else Side.CORP, before = table.turn.marks, number = table.turn.number + 1),
    )
    wither()
    begins()
}
