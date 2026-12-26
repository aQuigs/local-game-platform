package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable

/** How a game starts: everyone picks one of the characters they were [offered], then rolls for who goes first, those who tied for the lowest again. */
@Serializable
data class Opening(val offered: List<List<Card>>, val picked: List<Card?>, val rolling: Set<Seat>, val rolls: Map<Seat, Int> = emptyMap())

/** The turn's next step once nothing waits, or null where that is up to whoever's turn it is. */
internal fun Table.nextPhase(): Table? = when {
    this[active].isDead && turn.phase < Phase.END -> withoutFight().run(Act.EndsPhase(active))
    turn.fight != null && (foe == null || turn.fight.isEnding) -> withoutFight()
    helperToRoll != null -> run(Act.RollsAttack(checkNotNull(helperToRoll)))
    turn.phase == Phase.START -> Doing(copy(turn = turn.copy(phase = Phase.LOOT)), Cause(active)).apply { loot(1 + table.sum(Stat.LOOT_STEP, me.target)) }.table.run { copy(turn = turn.copy(phase = Phase.ACTION)) }
    turn.phase == Phase.ACTION -> null
    turn.phase == Phase.END -> run(Act.LeavesRoom(active))
    else -> run(Act.EndsTurn(active))
}

private val Table.helperToRoll: Seat? get() = turn.fight?.toRoll?.firstOrNull { !this[it].isDead }

/** Goes on to the end of the turn, as which begins what of the shop is borrowed until the next. */
internal suspend fun Doing.endsPhase() {
    borrows(whoeverTurnItIs, until = Until.THEIR_TURN)
    table = table.run { copy(turn = turn.copy(phase = Phase.END)) }.happens(Event.TurnEnded(whoeverTurnItIs))
}

/** Has all that [seat] has that takes after the shop have the abilities of an item there, [until] then. */
private suspend fun Doing.borrows(seat: Seat, until: Until) {
    for (thing in items(seat).filter { it.card.does.borrowsFromShop }) {
        val item = choose(table.shop, by = seat, says = "${thing.card.name}: have the abilities of which item?", about = thing.copy)
        table = table.with(thing.number) { copy(gained = gained + listOfNotNull(item).map { Borrowed(it.card, until) }, isUsed = isUsed && until == Until.TURN_ENDS) }
    }
}

/** Whoever's turn it was keeps no more than so large a hand, and may have another room where a monster died. */
internal suspend fun Doing.leavesRoom() {
    discard(hand(me).size - table.things(me).minOf { it.card.does.handAtMost }, isPrice = true)
    if (table.turn.hasMonsterDied) every(aRoom).filter { wants("Leave", "A monster died: leave this room?", not = "Stay") }.forEach(::putInDiscard)

    table = table.run { copy(turn = turn.copy(phase = Phase.ROOM)) }
}

/** Everyone heals, the dead too, what lasted till the end of the turn ends, and the next turn begins. */
internal suspend fun Doing.endsTurn() {
    table = table.rested()

    begins(passes())
}

private fun Table.rested(): Table = copy(
    seats = seats.map { it.copy(isDead = false, played = 0, hasPlayed = false, hasUsed = false) },
    things = things.map { it.copy(hurt = 0, timesHurt = 0, lastHit = null, isDone = false).returned(Until.TURN_ENDS) },
    lasting = lasting.filter { it.outlastsTurn },
)

/** Whose turn is next. */
private fun Doing.passes(): Seat {
    // An extra turn is their next, and so the one they skip if they are to
    while (table[me].extraTurns > 0) {
        table = table.with(me) { copy(extraTurns = extraTurns - 1) }
        if (table[me].skips == 0) return me
        table = table.with(me) { copy(skips = skips - 1) }
    }

    var next = toTheLeft(me)
    while (table[next].skips > 0) {
        table = table.with(next) { copy(skips = skips - 1) }
        next = toTheLeft(next)
    }

    return next
}

/** [seat]'s turn, with all of theirs upright again but for what something keeps sideways. */
private suspend fun Doing.begins(seat: Seat) {
    val isTired = table.sum(Stat.RECHARGES_ONE, seat.target) > 0
    val stays = items(seat).filter { isTired } + listOf(character(seat)).filter { table.things(seat).any { it.card.does.keepsCharacterUsed } }

    table = table.copy(turn = Turn(seat), things = table.things.map { if (it.at.seat == seat) it.returned(Until.THEIR_TURN) else it })
    (table.things(seat) + souls(seat) - stays.toSet()).forEach(::recharge)
    if (isTired) recharge(choose(items(seat).filter { it.isUsed && it.isTapped }, by = seat, says = "Turn which item upright?"))
    borrows(seat, until = Until.TURN_ENDS)
    table = table.copy(isShowing = true).happens(Event.TurnStarted(seat))
}

// The start of the game

/** With a card in each slot. An event goes back under its deck, for another in its place, as does what takes no slot there is. */
internal fun Table.withSlotsFilled(): Table = slots.flatMap { (stock, count) -> List(count) { Spot.Slot(stock, it) } }.fold(this) { table, slot ->
    val deck = table.piles.getValue(slot.stock).deck
    val under = deck.takeLastWhile { it.card.isEvent || it.card.isIndomitable }

    table.with(slot.stock) { copy(deck = under + deck.dropLast(under.size + 1)) }.placed(deck[deck.lastIndex - under.size], slot).second
}

internal fun Table.picked(seat: Seat, character: Card): Table = checkNotNull(opening).run { copy(opening = copy(picked = picked.with(seat, character))) }.opened()

internal fun Table.rolledToStart(seat: Seat): Table {
    val (value, left) = thrown()

    return left.copy(opening = checkNotNull(left.opening).run { copy(rolls = rolls + (seat to value)) }).opened()
}

/** The table as far as it opens by itself: whoever was offered one character has it, and everyone is dealt to once all have picked. */
internal fun Table.opened(): Table {
    val opening = opening ?: return this
    val picks = opening.picked.mapIndexed { index, card -> card ?: opening.offered[index].singleOrNull() }
    if (picks.any { it == null }) return copy(opening = opening.copy(picked = picks))

    val dealt = if (things.any { it.card.kind == Kind.CHARACTER }) this else dealt(picks.filterNotNull())
    val first = picks.indexOfFirst { it?.does?.goesFirst == true }.takeIf { it >= 0 }?.let(::Seat)
    if (first != null) return dealt.starts(first)

    if (opening.rolls.size < opening.rolling.size) return dealt.copy(opening = opening.copy(picked = picks))
    val lowest = opening.rolls.filterValues { it == opening.rolls.values.min() }.keys

    return if (lowest.size == 1) dealt.starts(lowest.single()) else dealt.copy(opening = opening.copy(picked = picks, rolling = lowest, rolls = emptyMap()))
}

private fun Table.dealt(characters: List<Card>): Table = characters.foldIndexed(this) { index, table, character ->
    val seat = Seat(index)
    val (loot, left) = table.withCharacter(character, seat) { copy(isUsed = true) }.drawn(Stock.LOOT, 3)

    left.with(seat) { copy(hand = loot, cents = 3) }.run { copy(outside = outside - character) }
}

/** With [character] in front of [seat], as [change] has it, and what that one starts with. */
private fun Table.withCharacter(character: Card, seat: Seat, change: Thing.() -> Thing): Table {
    val with = placed(Copy(character), Spot.With(seat), change).second

    return character.startsWith?.let { with.placed(Copy(it), Spot.With(seat)).second } ?: with
}

private fun Table.starts(first: Seat): Table {
    val picker = around(Seat(0)).firstOrNull { character(it).card.does.startsWithOneOf > 0 } ?: first

    return copy(opening = null, turn = Turn(first)).run(Act.Starts(picker))
}

/** With an item for Eden from the top of the treasures, the rest of which go to the bottom. */
internal suspend fun Doing.starts() {
    picksFirstItem()
    begins(table.active)
}

private suspend fun Doing.picksFirstItem() {
    val (cards, left) = table.drawn(Stock.TREASURE, character(me).card.does.startsWithOneOf)

    choose(cards, says = "Pick your starting item", cards = cards)?.let { item ->
        table = left.with(Stock.TREASURE) { copy(deck = (cards - item) + deck) }
        gains(item, me) { copy(isMadeEternal = true) }
    }
}

/** Has them be [other] from now on, with what that one starts with, as hurt as they were. */
suspend fun Doing.becomes(other: Card) {
    val old = character(me)
    val front = old.copy.card.front
    val pickedItem = old.card.does.startsWithOneOf > 0
    val item = items(me).firstOrNull { if (pickedItem) it.isMadeEternal && !it.copy.card.isEternal else it.copy.card.front == front.startsWith }

    when (item?.copy?.card?.kind) {
        null -> Unit
        Kind.STARTING -> table = table.without(item.number)
        else -> putInDiscard(item)
    }

    table = table.without(old.number).withCharacter(other, me) { copy(hurt = old.hurt, timesHurt = old.timesHurt) }.run { copy(outside = outside - other + front) }
    picksFirstItem()
}

/** Whoever has the most souls comes first once someone has enough or a card says who wins, and those who came to enough together are tied. */
internal fun Table.outcome(): Outcome? = if (winners.isEmpty()) null else placedByHighest(seats.size) { if (it in winners) Table.SOULS else score(it) }
