package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.with

/** How a game starts: everyone picks one of the characters they were [offered], then rolls for who goes first, those who tied for the lowest again. */
data class Opening(val offered: List<List<Card>>, val picked: List<Card?>, val rolling: Set<Seat>, val rolls: Map<Seat, Int> = emptyMap())

/** The turn's next step once nothing waits, or null where that is up to whoever's turn it is. */
internal fun Table.nextPhase(): Table? = when {
    this[active].isDead && turn.phase < Phase.END -> withoutFight().ending()
    turn.fight != null && monsters.none { it.number == turn.fight } -> withoutFight()
    turn.phase == Phase.START -> Doing(copy(turn = turn.copy(phase = Phase.ACTION)), Cause(active)).apply { loot(1 + table.sum(Stat.LOOT_STEP, me.target)) }.table
    turn.phase == Phase.ACTION -> null
    else -> run(Act.EndsTurn(active))
}

internal fun Table.ending(): Table = copy(turn = turn.copy(phase = Phase.END)).happens(Event.TurnEnded(active))

/** Whoever's turn it was keeps no more than so large a hand, everyone heals, the dead too, what lasted till the end of the turn ends, and the next turn begins. */
internal suspend fun Doing.endsTurn() {
    discard(hand(me).size - (table.things(me).mapNotNull { it.card.does.handAtMost }.minOrNull() ?: Table.HAND))
    val (next, rested) = table.rested().passed()
    table = rested

    begins(next)
}

private fun Table.rested(): Table = copy(
    seats = seats.map { it.copy(isDead = false, played = 0) },
    things = things.map { it.copy(hurt = 0, timesHurt = 0, lastHit = null, isDone = false, copying = it.copying.takeUnless { _ -> it.copiesTonight }, copiesTonight = false) },
    lasting = lasting.filter { it.outlastsTurn },
)

/** Whose turn is next. */
private fun Table.passed(): Pair<Seat, Table> {
    var table = this
    // An extra turn is their next, and so the one they skip if they are to
    while (table[active].extraTurns > 0) {
        table = table.with(active) { copy(extraTurns = extraTurns - 1) }
        if (table[active].skips == 0) return active to table
        table = table.with(active) { copy(skips = skips - 1) }
    }

    var next = active.after(seats.size)
    while (table[next].skips > 0) {
        table = table.with(next) { copy(skips = skips - 1) }
        next = next.after(seats.size)
    }

    return next to table
}

/** [seat]'s turn, with all of theirs upright again but for what something keeps sideways. */
internal suspend fun Doing.begins(seat: Seat) {
    val theirs = table.things(seat).map { it.card.does }
    val most = theirs.mapNotNull { it.rechargesAtMost }.minOrNull()
    val stays = items(seat).filter { most != null } + listOf(character(seat)).filter { theirs.any { it.keepsCharacterUsed } }
    table = table.copy(turn = Turn(seat), things = table.things.map { if ((it.at == Spot.With(seat) || it.at == Spot.SoulOf(seat)) && it !in stays) it.copy(isUsed = false) else it })

    repeat(most ?: 0) { recharge(choose(items(seat).filter { it.isUsed && it.isTapped }, by = seat, says = "Turn which item upright?")) }
    table = table.copy(isShowing = true).happens(Event.TurnStarted(seat))
}

// The start of the game

/** With a card in each slot. An event goes back under its deck, for another in its place. */
internal fun Table.withSlotsFilled(): Table = slots.flatMap { (stock, count) -> List(count) { Spot.Slot(stock, it) } }.fold(this) { table, slot ->
    val deck = table.piles.getValue(slot.stock).deck
    val events = deck.takeLastWhile { it.card.isEvent }

    table.with(slot.stock) { copy(deck = events + deck.dropLast(events.size + 1)) }.placed(deck[deck.lastIndex - events.size], slot).second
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
    val with = listOfNotNull(character, character.startsWith).fold(table) { on, card -> on.placed(Copy(card), Spot.With(seat)) { copy(isUsed = card == character) }.second }
    val (loot, left) = with.drawn(Stock.LOOT, 3)

    left.with(seat) { copy(hand = loot, cents = 3) }
}

private fun Table.starts(first: Seat): Table {
    val picker = around(Seat(0)).firstOrNull { character(it).card.does.startsWithOneOf > 0 }
    val ready = copy(opening = null, turn = Turn(first))

    return ready.run(if (picker == null) Act.BeginsTurn(first) else Act.PicksItem(picker))
}

/** Eden's, from the top of the treasures. The rest go to the bottom. */
internal suspend fun Doing.picksStartingItem() {
    val (cards, left) = table.drawn(Stock.TREASURE, character(me).card.does.startsWithOneOf)
    val item = checkNotNull(choose(cards, says = "Pick your starting item", cards = cards))
    table = left.with(Stock.TREASURE) { copy(deck = (cards - item) + deck) }
    gains(item, me) { copy(isMadeEternal = true) }

    begins(table.active)
}

/** Whoever has the most souls comes first once someone has enough or a card says who wins, and those who came to enough together are tied. */
internal fun Table.outcome(): Outcome? = if (winners.isEmpty()) null else placedByHighest(seats.size) { if (it in winners) Table.SOULS else score(it) }
