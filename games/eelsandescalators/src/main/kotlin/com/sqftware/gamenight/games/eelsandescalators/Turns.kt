package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.named

/** What [seat] may do while nobody is asked anything, what would cost it most first and what it does most last. */
internal fun EelsState.acts(seat: Seat): List<Act> = when {
    isLaying -> if (seat == active) layings() else emptyList()
    else -> cardsOf(seat) + powersOf(seat) + if (seat == active) inTurn() else emptyList()
}

/** Where whoever is in turn may lay the next of those that are laid out before the game: where there are cards, no eel nearer to START than the “You Lose” one. */
private fun EelsState.layings(): List<Act> {
    val ride = toLay.first()
    val first = laid.firstOrNull { it.ride == Ride.YOU_LOSE && hasCards }?.entry ?: START

    return squaresFor(ride).filter { if (ride == Ride.YOU_LOSE && hasCards) rowOf(it) == 0 else !ride.isEel || it > first }.map { Act.Lays(ride, it) }
}

private fun EelsState.cardsOf(seat: Seat): List<Act.Plays> = this[seat].run {
    if (isOut || seat == active && turn.hasPlayed) emptyList() else hand.flatMap { copy -> aims(seat, copy.card).map { Act.Plays(copy, it) } }
}

private fun EelsState.inTurn(): List<Act> = when {
    turn.phase == Phase.BEFORE -> listOf(Act.Rolls)
    isOver -> emptyList()
    turn.phase == Phase.ROLLED -> destinations().let { spaces -> (if (spaces.isEmpty() || turn.throws.any(::maySitOut)) listOf(STAY) else emptyList()) + spaces.map { Act.Goes(active, it) } }
    else -> listOf(Act.EndsTurn)
}

/** Whether the turn ends by itself: its player is out, or has moved and has nothing left that they could do, as far as everyone can see. */
internal val EelsState.isOver: Boolean get() = this[active].run { turn.phase > Phase.BEFORE && (isOut || turn.phase == Phase.AFTER && (hand.isEmpty() || turn.hasPlayed) && powersOf(active).isEmpty()) }

/** One of each is only ever a space that may be gone, and a number may come to none. */
private fun EelsState.maySitOut(thrown: Throw): Boolean = thrown.isMixed || thrown.hasNumber && thrown.total + this[active].extra <= 0

/** The spaces that whoever is in turn may move to by any of what they rolled. */
internal fun EelsState.destinations(): Set<Int> = turn.throws.flatMap { destinations(it) }.toSet()

private fun EelsState.destinations(thrown: Throw): List<Int> {
    val space = this[active].space

    return when {
        thrown.isMixed -> if (hasCards) listOf(space + 1, space - 1).filter { it >= START } else emptyList()
        thrown.hasNumber -> byNumber(space, thrown.total + this[active].extra) + thrown.towardEel?.let { toward(space, it) }.orEmpty()
        else -> listOfNotNull(nearest(space, isEel = thrown == Throw.TWO_EELS)?.takeIf { it.ride.isEel || runs(it) }?.entry)
    }
}

/** So many spaces ahead, or back where there are cards, and up an escalator on the way while that is allowed. */
private fun EelsState.byNumber(space: Int, number: Int): List<Int> {
    if (number <= 0) return emptyList()
    val ends = listOfNotNull(ahead(space, number), (space - number).takeIf { hasCards }).filter { it >= START }
    val passed = if (isInForce(Card.PASSING_BY)) laid.filter { ride -> !ride.ride.isEel && runs(ride) && ends.any { ride.entry in between(space, it) } }.map { it.entry } else emptyList()

    return ends + passed
}

/** The spaces that are passed from one to another. */
internal fun between(from: Int, to: Int): IntRange = minOf(from, to) + 1..<maxOf(from, to)

/** One space toward the nearest eel or escalator that [space] is not that of, which may be either way. */
private fun EelsState.toward(space: Int, isEel: Boolean): List<Int> {
    val entries = laid.filter { it.ride.isEel == isEel && it.entry != space }.map { it.entry }
    val least = entries.minOfOrNull { apart(space, it) }

    return entries.filter { apart(space, it) == least }.map { if (it > space) space + 1 else space - 1 }
}

/** All that comes of what a seat does while nobody is asked anything. */
internal suspend fun Doing.begins(answer: Answer) {
    val (by, act) = answer

    when (act) {
        is Act.Lays -> {
            put(Laid.of(act.ride, act.square))
            if (turns(by, act.ride, mayMove = true)) isLaidOut(act.ride) else remove(act.ride)
        }
        is Act.Rolls -> if (table[by].isOut) rollsToReturn(by) else {
            throwsDice(by, "rolls")
            settles(by)
        }
        is Act.Plays -> plays(by, act.copy, act.on)
        is Act.Uses -> usesPower(by, act.on)
        is Act.Goes -> movesTo(by, act.space)
        STAY -> isMoved(by)
        is Act.EndsTurn -> endsTurn()
        else -> error("$by can't begin with $act")
    }
}

/** Goes on to the next to be laid, by the next player once one has laid an escalator and an eel, and then to the first turn. */
private fun Doing.isLaidOut(ride: Ride) {
    table = table.copy(toLay = table.toLay - ride)
    if (table.toLay.isNotEmpty()) {
        // Whoever lays an escalator lays an eel too
        if (ride.isEel) changeTurn { copy(seat = seat.after(table.players.size)) }
        return
    }

    if (table.hasCards) for (seat in table.around()) returns(seat)
    table = table.copy(turn = Turn(table.first))
    tell(table.first, "curses most like a dolphin, and goes first")
}

internal suspend fun Doing.throwsDice(seat: Seat, how: String) {
    val (green, orange) = random { random -> List(2) { Face.entries.random(random) } }
    shows(Throw(green, orange))
    tell(seat, how)
    beat()
}

private fun Doing.shows(thrown: Throw) {
    table = table.copy(dice = thrown, rolls = table.rolls + 1)
}

/** What comes of the dice before [seat] moves by them. */
internal suspend fun Doing.settles(seat: Seat) {
    val thrown = checkNotNull(table.dice)
    changeTurn { copy(phase = Phase.ROLLED, throws = throws + thrown) }

    if (thrown.isMixed) {
        if (!table.hasCards) return isMoved(seat)
        drawsOne(seat, Pack.BIKINI_BOTTOM)
    }
    mayBeTurned()
}

/** Leaves whoever else has cards a moment to change two alike, before their player moves. */
private suspend fun Doing.mayBeTurned() {
    if (table.dice?.isTwin != true) return
    val (by, act) = moment(table.others(table.active).filter { table[it].hand.isNotEmpty() }, "Change the dice?") { seat -> table.changes(seat) } ?: return

    if (act is Act.Plays) plays(by, act.copy, act.on)
}

/** The cards of [seat] that turn what was rolled into something else. */
private fun EelsState.changes(seat: Seat): List<Act> = cardsOf(seat).filter { it.copy.card == Card.EELS_TO_ESCALATORS || it.copy.card == Card.ESCALATORS_TO_EELS }

/** Turns the dice over to [thrown] in place of what they show, which others may turn into something else again. */
internal suspend fun Doing.turnsTo(thrown: Throw) {
    shows(thrown)
    changeTurn { copy(throws = throws.dropLast(1) + thrown) }
    mayBeTurned()
}

private suspend fun Doing.movesTo(seat: Seat, space: Int) {
    val from = table[seat].space
    changeTurn { copy(phase = Phase.AFTER, passed = table.others(seat).filter { table[it].space in between(from, space) }.toSet()) }

    goes(seat, space, walks = true)
    lands(seat)
    isMoved(seat)
    if (space == from) return
    for (friend in table.inForce.filter { it.copy.card == Card.BUBBLE_BUDDY && it.by != seat }.map { it.by }) {
        if (!table[friend].isOut) steps(friend, friend, apart(from, space), "Move along with ${seat.named}?", listOf(STAY))
    }
}

/** Ends the move, which uses up what a number was to be more or less, and after which whoever rolled two alike puts back what was taken off the board until then. */
internal suspend fun Doing.isMoved(seat: Seat) {
    changeTurn { copy(phase = Phase.AFTER) }
    if (table.turn.throws.any { it.hasNumber }) change(seat) { copy(extra = 0) }
    val card = when (table.dice) {
        Throw.TWO_EELS -> Card.LOST_EEL
        Throw.TWO_ESCALATORS -> Card.OUT_OF_ORDER
        else -> return
    }

    for (gone in table.inForce.filter { it.copy.card == card }) {
        val ride = checkNotNull(gone.ride)
        lays(seat, if (ride.isEel) "Return the Eel" else "Return the Escalator", listOf(ride))
        lapses { it == gone }
    }
}

/** Two pictures bring back whoever is out. */
private suspend fun Doing.rollsToReturn(seat: Seat) {
    throwsDice(seat, "rolls to get back in")
    val isBack = table.dice?.hasNumber == false
    if (isBack) {
        returns(seat)
        tell(seat, "is back as ${table[seat].sailor?.title}")
    } else {
        tell(seat, "is still out")
    }
    isMoved(seat)
    beat()
    endsTurn()
}

/** Has the next player begin, or the same one again, with a card for everyone once each has had a turn. */
internal suspend fun Doing.endsTurn() {
    val seat = table.active
    // Whoever is knocked out before they move has rolled all the same
    if (table.turn.phase == Phase.ROLLED) isMoved(seat)
    change(seat) { if (hasClimbed) copy(hasClimbed = false) else copy(climbs = 0) }

    if (table[seat].again > 0) {
        change(seat) { copy(again = again - 1) }
        tell(seat, "takes another turn")
        return begins(seat)
    }

    val next = seat.after(table.players.size)
    if (next == table.first && table.hasCards) for (each in table.playing(next)) drawsOne(each, Pack.BIKINI_BOTTOM)
    lapses { it.during == next && it.copy.card.timing == Timing.FOR_A_ROUND }
    begins(next)
}

private suspend fun Doing.begins(seat: Seat) {
    table = table.copy(turn = Turn(seat))
    if (table[seat].isOut && !table.hasCards) return endsTurn()
    if (table[seat].misses == 0) return

    change(seat) { copy(misses = misses - 1) }
    tell(seat, "misses this turn")
    beat()
    endsTurn()
}
