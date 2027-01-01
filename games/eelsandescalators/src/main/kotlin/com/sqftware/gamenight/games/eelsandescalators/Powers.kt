package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.Seat

/** How often Pearl may roll again. */
private const val REROLLS = 10

/** Whether [seat] may still use this character, if it is theirs. */
internal fun EelsState.mayUse(seat: Seat, sailor: Sailor): Boolean = this[seat].run { this.sailor == sailor && !hasUsed && !isOut }

/** What [seat] may do by their character while nobody is asked anything. */
internal fun EelsState.powersOf(seat: Seat): List<Act> {
    val player = this[seat]
    // Each time adds to what she has to pick from
    val rollsOn = player.sailor == Sailor.PEARL && turn.throws.size in 2..REROLLS
    if (player.hasUsed && !rollsOn || player.isOut) return emptyList()

    val isTheirs = seat == active
    val isRolled = turn.phase == Phase.ROLLED
    val hasMoved = isTheirs && turn.phase == Phase.AFTER
    fun alone(where: Boolean) = if (where) listOf(Act.Uses()) else emptyList()

    return when (player.sailor) {
        Sailor.SPONGEBOB -> alone(isTheirs && isRolled && dice != Throw.TWO_ESCALATORS)
        Sailor.PEARL -> alone(isTheirs && isRolled)
        Sailor.PUFF -> alone(isTheirs && isRolled && dice == Throw.TWO_EELS && upAnEel(player.space) != null)
        Sailor.SQUIDWARD -> alone(hasMoved)
        Sailor.LARRY -> alone(hasMoved && carried(seat) != null)
        Sailor.SANDY -> if (hasMoved) sharing(seat).map { Act.Uses(it) } else emptyList()
        Sailor.JELLYFISH -> if (hasMoved) others(seat).filter { it in turn.passed }.map { Act.Uses(it) } else emptyList()
        Sailor.KRABS -> alone(!player.drawsEach)
        // These are asked when it comes to that
        Sailor.PATRICK, Sailor.PLANKTON, Sailor.GARY, null -> emptyList()
    }
}

/** The nearest eel that can be slid up. */
private fun EelsState.upAnEel(space: Int): Laid? = nearest(space, isEel = true) { it.exit != null && runs(it) }

/** The nearest escalator, where it can be put down for [seat] to ride. */
private fun EelsState.carried(seat: Seat): Laid? = this[seat].space.let { space -> nearest(space, isEel = false)?.takeIf { runs(it) && space in squaresFor(it.ride) } }

/** All that comes of [seat] using their character, [on] someone where that is done to anyone. */
internal suspend fun Doing.usesPower(seat: Seat, on: Seat?) {
    val sailor = checkNotNull(table[seat].sailor)
    if (!table[seat].hasUsed) uses(seat)

    when (sailor) {
        Sailor.SPONGEBOB -> {
            tell(seat, "gets two Escalators")
            turnsTo(Throw.TWO_ESCALATORS)
        }
        Sailor.PEARL -> {
            throwsDice(seat, "rolls again")
            settles(seat)
        }
        Sailor.PUFF -> table.upAnEel(table[seat].space)?.let { laid ->
            goes(seat, checkNotNull(laid.exit))
            tell(seat, "slides up to ${laid.entry}")
            goes(seat, laid.entry)
            rests(seat)
            isMoved(seat)
        }
        Sailor.SQUIDWARD -> change(seat) { copy(again = again + 1) }
        Sailor.LARRY -> table.carried(seat)?.let { laid ->
            put(laid.at(table[seat].space))
            turns(seat, laid.ride)
            beat()
            rides(seat, isEel = false)
        }
        Sailor.SANDY -> goBack(faces(seat, listOf(checkNotNull(on))))
        Sailor.JELLYFISH -> for (other in faces(seat, listOf(checkNotNull(on)))) losesTurn(other)
        Sailor.KRABS -> change(seat) { copy(drawsEach = true) }
        Sailor.PATRICK, Sailor.PLANKTON, Sailor.GARY -> error("$sailor is asked")
    }
}

/** What [seat] can answer what [by] did to them with: a card that blocks it, or Patrick. */
internal fun EelsState.answersOf(seat: Seat, by: Seat): List<Act> =
    this[seat].hand.filter { it.card == Card.HIYA }.map { Act.Plays(it) } + if (mayUse(seat, Sailor.PATRICK)) others(seat).sortedBy { it == by }.map { Act.Uses(it) } else emptyList()

/** What Plankton may add to an Eel card. */
internal suspend fun Doing.plots(by: Seat, on: Seat) {
    if (!table.mayUse(by, Sailor.PLANKTON)) return
    val more = listOf(TWO_MORE_EELS).takeIf { !table[on].isOut && table.nearest(table[on].space, isEel = true) != null }.orEmpty()

    when (ask(by, "Use Plankton?", listOf(NO) + more + TWO_EEL_CARDS)) {
        TWO_MORE_EELS -> {
            uses(by)
            for (seat in faces(by, listOf(on))) rides(seat, isEel = true, times = 2)
        }

        TWO_EEL_CARDS -> {
            uses(by)
            repeat(2) { draws(by, Pack.EELS) }
        }

        else -> Unit
    }
}

/** Lets Gary's player, who has just slid down an eel, ride up again. */
internal suspend fun Doing.ridesBackUp(seat: Seat) {
    if (!table.mayUse(seat, Sailor.GARY) || table.nearest(table[seat].space, isEel = false, among = table::runs) == null) return
    if (ask(seat, "Ride up the next two Escalators?", listOf(NO, Act.Uses())) == NO) return

    uses(seat)
    ridesOn(seat, isEel = false, times = 2)
}
