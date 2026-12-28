package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat

/** Sets right whatever can not stay as it is, once something has happened. */
suspend fun Doing.tidy() {
    if (table.winners.isNotEmpty()) return

    for (seat in table.around()) {
        losesWhatNeedsAnother(seat)
        staysOneOfThem(seat)
        dropsTooBig(seat)
    }
    standsOff()
    lapses()
    clearsDesks()
}

private fun Doing.losesWhatNeedsAnother(seat: Seat) = table[seat].run {
    lose(seat, laidCards.filter { copy -> (copy.card.kind as? Kind.Both)?.let { beings(it.areRaces).isEmpty() } == true })
}

/** Whoever no longer has the card that let them be of two races or classes stays one of them. */
private suspend fun Doing.staysOneOfThem(seat: Seat) {
    for (areRaces in listOf(true, false)) {
        val beings = table[seat].beings(areRaces)
        if (beings.size > 1 && !table[seat].canBeBoth(areRaces)) chooseCard(seat, "You can be only one of them", "Stay it", beings)?.let { lose(seat, beings - it) }
    }
}

/** Whoever has more Big items than they can carry keeps one, and the rest go to those of the lowest Level who can. */
private suspend fun Doing.dropsTooBig(seat: Seat) {
    if (!table[seat].hasTooManyBigItems) return
    if (seat == table.active && fight == null) sellsTooBig(seat)
    if (!table[seat].hasTooManyBigItems) return
    val kept = chooseCard(seat, "You can carry only one Big item", "Keep", table[seat].bigItems)

    for (copy in table[seat].bigItems - setOfNotNull(kept)) {
        val takers = table.rivals(seat).filter { table[it].canCarry(copy) }
        val to = choosePlayer(seat, "Who gets ${copy.card.called}?", takers.filter { taker -> table[taker].level == takers.minOf { table[it].level } })

        if (to == null) lose(seat, copy) else lay(to, take(seat, copy))
    }
}

/** On their own turn, they may first sell some, with whatever else makes up the price of a level. */
private suspend fun Doing.sellsTooBig(seat: Seat) {
    val goods = mutableSetOf<Copy>()
    fun others() = table[seat].cards.filter { it.card.item != null && it !in goods }
    if (!table.canSell(seat) || choose(seat, "You can carry only one Big item", listOf(Option.Word("Keep one"), Option.Word("Sell some"))) == Option.Word("Keep one")) return

    while (others().isNotEmpty()) {
        val isEnough = table.worthOf(seat, goods) >= LEVEL_PRICE
        goods += (if (isEnough) mayChooseCard(seat, "Sell what else?", "Sell", "That's all", others()) else chooseCard(seat, "Sell what?", "Sell", others())) ?: break
    }
    sells(seat, goods)
}
