package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named

/** On whom [by] may play [card] now: on someone, or for a card that is played on nobody, null alone. Empty where it does nothing now. */
internal fun EelsState.aims(by: Seat, card: Card): List<Seat?> {
    val others = others(by)
    val eels = laid.filter { it.ride.isEel }
    val escalators = laid - eels.toSet()
    val isTheirs = by == active
    val isRolled = turn.phase == Phase.ROLLED
    val isToMove = isTheirs && turn.phase != Phase.AFTER
    fun alone(where: Boolean): List<Seat?> = if (where) listOf(null) else emptyList()

    return when (card) {
        // Everyone takes turns with them on whoever they like, themselves as well, since an escalator behind is no favor
        Card.DOLPHIN, Card.SCREECH, Card.TOUGH_LUCK, Card.DOWN_THE_NEAREST -> if (eels.isEmpty()) emptyList() else others + by
        Card.RIDE_UP, Card.WOOOO, Card.RIDE_THE_NEAREST, Card.RIDE_AND_DRAW -> if (escalators.isEmpty()) emptyList() else listOf(by) + others
        Card.REALLY_LOVE -> if (escalators.isEmpty()) emptyList() else others
        Card.LAST_RIDES -> if (escalators.isEmpty()) emptyList() else trailing
        Card.ALL_RIDE -> alone(escalators.isNotEmpty())
        Card.DOWN_ANY -> if (eels.isEmpty()) emptyList() else others
        Card.EEL_UNDER -> others.filter { seat -> eels.any { this[seat].space in squaresFor(it.ride) } }
        Card.SAME_ROW -> alone(laid.isNotEmpty() && inRowOf(by).isNotEmpty())

        Card.LITTER_BOX, Card.TWO_LESS, Card.CHUM_BUCKET -> others
        Card.BOATING_SCHOOL -> alone(isToMove)
        Card.COLLISION -> sharing(by)
        Card.TOO_BAD -> if (isTheirs) others.filter { it in turn.passed } else emptyList()
        Card.VISIT, Card.SWAP_PLACES -> others.filter { this[it].space != this[by].space }
        Card.ONE_SPACE -> listOf(null)
        Card.LAST_PLACE -> alone(by in trailing)
        Card.ONE_OF_EACH, Card.PLANKTONS_REVENGE, Card.GAME_OVER, Card.BUBBLE_BUDDY -> listOf(null)
        Card.JELLYFISH_JAM -> alone(isTheirs)

        Card.EELS_TO_ESCALATORS -> alone(isRolled && dice == Throw.TWO_EELS)
        Card.ESCALATORS_TO_EELS -> alone(isRolled && dice == Throw.TWO_ESCALATORS)
        Card.HIYA -> alone(isTheirs && isRolled && dice == Throw.TWO_EELS)

        Card.LOST_EEL, Card.EELS_BY_ONE, Card.EELS_BY_TWO, Card.EELS_BY_SIX, Card.ONE_EEL, Card.EVERY_EEL, Card.ANOTHER_ROW, Card.SWEET_VICTORY -> alone(eels.isNotEmpty())
        Card.OUT_OF_ORDER, Card.ESCALATORS_BY_ONE, Card.ESCALATORS_BY_TWO, Card.ESCALATORS_BY_THREE, Card.ESCALATORS_BY_FOUR, Card.EACH_ESCALATOR, Card.PASSING_BY, Card.OUT_OF_SERVICE -> alone(escalators.isNotEmpty())
        Card.SWAP_RIDES -> alone(eels.isNotEmpty() && escalators.isNotEmpty())

        // Never in a hand
        Card.POOR_OLD_HEART, Card.EELS_FOR_THE_REST, Card.THIRTEEN_WORDS, Card.GO_BACKWARD -> emptyList()
    }
}

private fun EelsState.inRowOf(seat: Seat): List<Seat> = this[seat].space.let { space -> if (space in SQUARES) others(seat).filter { this[it].space in SQUARES && rowOf(this[it].space) == rowOf(space) } else emptyList() }

/** Does what [copy] says, which everyone has read, for [by], who played it [on] someone or nobody. Those it was played on and struck are what comes back. */
internal suspend fun Doing.happens(copy: Copy, by: Seat, on: Seat?): List<Seat> {
    val eels = table.laid.filter { it.ride.isEel }.map { it.ride }
    val escalators = table.laid.filter { !it.ride.isEel }.map { it.ride }

    when (copy.card) {
        Card.DOLPHIN, Card.SCREECH, Card.DOWN_THE_NEAREST -> return strikes(by, on, { falls(it, isEel = true) }) { rides(it, isEel = true) }
        Card.TOUGH_LUCK -> return strikes(by, on) { rides(it, isEel = true, times = 2) }
        Card.RIDE_UP, Card.WOOOO, Card.RIDE_THE_NEAREST, Card.REALLY_LOVE, Card.LAST_RIDES -> return strikes(by, on, { falls(it, isEel = false) }) { rides(it, isEel = false) }
        Card.RIDE_AND_DRAW -> return strikes(by, on, { falls(it, isEel = false) }) {
            rides(it, isEel = false)
            draws(it, Pack.ESCALATORS)
        }
        Card.ALL_RIDE -> for (seat in faces(by, table.playing(by)) { falls(it, isEel = false) }) rides(seat, isEel = false)
        Card.DOWN_ANY -> chooseRide(by, "Which Eel?", eels)?.let { ride ->
            val laid = table.laid.first { it.ride == ride }
            return strikes(by, on, { falls(it, laid) }) { isSentTo(it, laid) }
        }
        Card.EEL_UNDER -> {
            val space = table[checkNotNull(on)].space
            val ride = lays(by, "Which Eel?", eels) { it == space }
            if (ride != null) return strikes(by, on) { seat -> isSentTo(seat, table.laid.first { it.ride == ride }) }
        }
        Card.SAME_ROW -> for (seat in faces(by, table.inRowOf(by)) { falls(it, isEel = null) }) {
            table.nearest(table[seat].space, isEel = null)?.let { isSentTo(seat, it) }
        }
        Card.GO_BACKWARD -> {
            val space = table[by].space
            val behind = table.nearest(space, isEel = false) { it.entry <= space }

            if (behind != null) isSentTo(by, behind) else {
                tell(by, "has no Escalator behind them")
                beat()
            }
        }

        Card.LITTER_BOX -> return strikes(by, on) { rollsLess(it, 3) }
        Card.TWO_LESS -> return strikes(by, on) { rollsLess(it, 2) }
        Card.CHUM_BUCKET -> return strikes(by, on) { rollsLess(it, 1) }
        Card.BOATING_SCHOOL -> change(by) { copy(extra = extra + 3) }
        Card.COLLISION -> return strikes(by, on) { seat ->
            val face = random { Die.faces.random(it) }
            table = table.copy(sponge = face, spongeRolls = table.spongeRolls + 1)
            tell(by, "rolls $face to move ${seat.named}")
            beat()
            steps(by, seat, face, "Which way does ${seat.named} go?")
        }
        Card.TOO_BAD -> return strikes(by, on) { losesTurn(it) }
        Card.VISIT -> {
            goes(by, table[checkNotNull(on)].space)
            lands(by)
        }
        Card.SWAP_PLACES -> return strikes(by, on, { table[by].space < table[it].space || table.enteredAt(table[by].space)?.ride?.isEel == true }) { seat ->
            if (seat == by) return@strikes
            val (mine, theirs) = table[by].space to table[seat].space
            change(seat) { copy(space = mine) }
            goes(by, theirs)
            lands(by)
            lands(seat)
        }
        Card.ONE_SPACE -> steps(by, by, 1, "Which way?")
        Card.LAST_PLACE -> (choose(by, "Which deck?", Pack.entries.map(Act::DrawsFrom)) as? Act.DrawsFrom)?.let { drawsOne(by, it.pack) }
        Card.ONE_OF_EACH -> {
            draws(by, Pack.EELS)
            draws(by, Pack.ESCALATORS)
        }
        Card.JELLYFISH_JAM -> change(by) { copy(again = again + 1) }

        Card.PLANKTONS_REVENGE -> goBack(faces(by, table.playing(by)) { table[it].space > START })
        Card.GAME_OVER -> {
            val back = faces(by, table.playing(by)) { table[it].space > START }
            for (seat in table.around().filter { table[it].isOut }) returns(seat)
            goBack(back)
        }
        Card.THIRTEEN_WORDS -> {
            val seat = (choose(by, "Who goes back to START with you?", table.others(by).map(Act::PicksSeat)) as? Act.PicksSeat)?.seat
            goBack(listOf(by) + if (seat == null) emptyList() else faces(by, listOf(seat)) { table[it].space > START })
        }

        Card.EELS_TO_ESCALATORS -> turnsTo(Throw.TWO_ESCALATORS)
        Card.ESCALATORS_TO_EELS -> turnsTo(Throw.TWO_EELS)
        Card.HIYA -> {
            tell(by, "blocks the Eels")
            isMoved(by)
        }

        Card.EELS_FOR_THE_REST -> for (seat in table.playing(by) - table.leading.toSet()) {
            if (table[seat].isOut) continue
            val ride = lays(seat, "Move an Eel?", eels, may = NO) ?: continue
            val entry = table.laid.first { it.ride == ride }.entry
            for (other in faces(seat, table.others(seat).filter { table[it].space == entry })) if (table[other].space == entry) lands(other)
        }
        Card.ONE_EEL -> lays(by, "Move one Eel", eels)
        Card.EVERY_EEL -> laysEach(by, eels)
        Card.EACH_ESCALATOR -> laysEach(by, escalators)
        Card.ANOTHER_ROW -> for (ride in eels) {
            val row = rowOf(table.laid.first { it.ride == ride }.entry)
            lays(by, "Move this Eel to another row", listOf(ride)) { rowOf(it) != row }
        }
        Card.EELS_BY_ONE -> shifts(by, eels, 1)
        Card.EELS_BY_TWO -> shifts(by, eels, 2)
        Card.EELS_BY_SIX -> shifts(by, eels, 6)
        Card.ESCALATORS_BY_ONE -> shifts(by, escalators, 1)
        Card.ESCALATORS_BY_TWO -> shifts(by, escalators, 2)
        Card.ESCALATORS_BY_THREE -> shifts(by, escalators, 3)
        Card.ESCALATORS_BY_FOUR -> shifts(by, escalators, 4)
        Card.SWAP_RIDES -> {
            val eel = chooseRide(by, "Which Eel?", eels)
            val escalator = chooseRide(by, "And which Escalator?", escalators)
            if (eel != null && escalator != null) swaps(eel, escalator)
        }

        Card.LOST_EEL -> chooseRide(by, "Which Eel goes?", eels)?.let {
            remove(it)
            stays(by, it)
        }
        Card.OUT_OF_ORDER -> chooseRide(by, "Which Escalator goes?", escalators)?.let {
            remove(it)
            stays(by, it)
        }
        Card.SWEET_VICTORY -> chooseRide(by, "Which Eel falls asleep?", eels)?.let { stays(by, it) }
        Card.POOR_OLD_HEART, Card.BUBBLE_BUDDY, Card.PASSING_BY, Card.OUT_OF_SERVICE -> stays(by)
    }

    return emptyList()
}

/** Does this to whoever it was played [on], or was sent on to by them, unless they blocked it. */
private suspend inline fun Doing.strikes(by: Seat, on: Seat?, noinline harms: (Seat) -> Boolean = { true }, does: (Seat) -> Unit): List<Seat> = faces(by, listOf(checkNotNull(on)), harms).onEach(does)

/** Has whoever a card was used against draw two more, if a card says so. */
internal suspend fun Doing.breaksHeart(seat: Seat) {
    val card = table.inForce.firstOrNull { it.copy.card == Card.POOR_OLD_HEART } ?: return
    if (table[seat].isOut) return

    tell(seat, "draws two for Mrs. Krabs's poor old heart")
    beat()
    lapses { it == card }
    repeat(2) { draws(seat, Pack.BIKINI_BOTTOM) }
}

private fun Doing.rollsLess(seat: Seat, by: Int) {
    change(seat) { copy(extra = extra - by) }
    tell(seat, "rolls $by less")
}

internal fun Doing.losesTurn(seat: Seat) {
    change(seat) { copy(misses = misses + 1) }
    tell(seat, "loses a turn")
}

/** Has [by] choose which way the pawn of [seat] goes so many spaces, as any of those [acts] that there are besides. */
internal suspend fun Doing.steps(by: Seat, seat: Seat, many: Int, says: String, acts: List<Act> = emptyList()) {
    val from = table[seat].space
    val to = listOf(table.ahead(from, many), from - many).distinct().filter { it >= START }.map { Act.Goes(seat, it) }
    val act = choose(by, says, acts + to) as? Act.Goes ?: return
    goes(seat, act.space, walks = true)
    lands(seat)
}

/** Has [by] move each of [rides] where they like, one after the other, until they have had enough. */
private suspend fun Doing.laysEach(by: Seat, rides: List<Ride>) {
    var left = rides
    while (left.isNotEmpty()) left = left - (lays(by, if (left.first().isEel) "Move the Eels" else "Move the Escalators", left, may = DONE) ?: return)
}

/** Moves each of [rides] so many spaces along, all the same way. One that can't lie there stays where it is. */
private suspend fun Doing.shifts(by: Seat, rides: List<Ride>, many: Int) {
    val isAhead = choose(by, "Which way do they go?", listOf(BACKWARD, FORWARD)) == FORWARD
    val inOrder = table.laid.filter { it.ride in rides }.sortedBy { if (isAhead) -it.entry else it.entry }

    for (laid in inOrder) {
        val entry = laid.entry + if (isAhead) many else -many
        if (entry in table.squaresFor(laid.ride)) put(laid.at(entry))
    }
    beat()
}

/** Puts each where the other lies, the mouth of the eel at the top of the escalator, or as near as there is room. */
private suspend fun Doing.swaps(eel: Ride, escalator: Ride) {
    val (down, up) = listOf(eel, escalator).map { ride -> table.laid.first { it.ride == ride } }
    remove(eel)
    remove(escalator)
    put(table.closest(eel, checkNotNull(up.exit), up.entry))
    put(table.closest(escalator, down.exit ?: down.entry, down.entry))
    beat()
}

/** How [ride] can lie that is nearest to being entered at one space and leading to another. */
private fun EelsState.closest(ride: Ride, entry: Int, exit: Int): Laid {
    fun off(one: Int, other: Int) = (middle(one) - middle(other)).let { it dot it }

    return squaresFor(ride).flatMap { from -> ride.exits(from).map { Laid(ride, from, it) }.ifEmpty { listOf(Laid(ride, from)) } }.minBy { off(it.entry, entry) + (it.exit?.let { to -> off(to, exit) } ?: 0.0) }
}
