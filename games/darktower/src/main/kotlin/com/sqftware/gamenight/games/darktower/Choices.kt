package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.games.darktower.Phase.Trading
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.ORDINALS
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then

/** So many are asked for at once where there are many to ask for. */
private const val SEVERAL = 5

/** The keys that do something other than name a place. */
internal object Say {
    val retreat = Keypad.NO.says("Retreat")
    val buy = Keypad.YES.says("Buy")
    val haggle = Keypad.HAGGLE.says("Haggle")
    val next = Keypad.NO.says("Next")
    val leave = Keypad.CLEAR.says("Leave")
    val more = Keypad.YES.says("+1")
    val several = Keypad.REPEAT.says("+$SEVERAL")
    val back = Keypad.CLEAR.says("Back")
    val done = Move.Say("Done")

    fun pay(sum: Int) = Keypad.NO.says("Pay $sum")
    fun order(at: Int) = Keypad.YES.says(capitalized(ORDINALS[at]))
}

/** Where the Dragon lies until it is first set down. */
internal val den = PileId("Dragon")

internal fun DarkTowerState.choices(seat: Seat): List<Choice<DarkTowerState>> = when {
    phase == Phase.Choosing -> inReach(seat).map { citadel -> Move.Flip(citadel.pile, citadel.pile).then { settled(seat, citadel.kingdom) } }
    seat != turn -> emptyList()
    canRetreat -> listOf(Say.retreat.then { retreating() })
    else -> when (phase) {
        is Phase.Stepping -> stepping()
        is Trading -> trading(phase)
        is Phase.Riddle -> listOf(Say.order(phase.at).then { show { accepted(phase) } }, Say.next.then { show { riddle(phase.at, phase.offered.next) } })
        Phase.Cursing -> (seats - turn).map { victim -> Move.Say("Curse ${victim.named}").then { show("curses ${victim.named}") { enriched(victim) } } }
        Phase.Banishing -> banishing()
        else -> emptyList()
    }
}

/** The pawn may step on from wherever it has stepped to, but only as far as it could when the turn began. */
private fun DarkTowerState.stepping(): List<Choice<DarkTowerState>> {
    val key = Keypad.of(place).then { show(place.does) { pressed() } }
    val pawn = listOf(pawnsOn(band.at).indexOf(turn))
    val steps = (inReach(turn) - band.at).map { to -> Move.Play(band.at.pile, pawn, to.pile).then { with(world.with(turn, band.copy(at = to))) } }

    return steps + listOf(key).filter { band.curse != null || band.at in inReach(turn) }
}

private fun DarkTowerState.trading(trade: Trading): List<Choice<DarkTowerState>> {
    val more = trade.more(band)

    return if (trade.count == 0) listOfNotNull(
        more?.let { Say.buy.then { show { if (trade.goods.item == null) offered(more) else paid(more) } } },
        Say.haggle.then { show { haggled(trade) } }.takeIf { trade.price > 1 },
        Say.next.then { show { offeredNext(trade) } },
        Say.leave.then { show("leaves the Bazaar") { over() } },
    ) else listOfNotNull(
        more?.let { Say.more.then { show { offered(more) } } },
        trade.more(band, SEVERAL)?.let { several -> Say.several.then { show { offered(several) } } },
        Say.pay(trade.sum).then { show { paid(trade) } },
        Say.back.then { show { offered(trade.copy(count = 0)) } },
    )
}

private fun DarkTowerState.banishing(): List<Choice<DarkTowerState>> {
    val from = world.dragon?.pile ?: den
    val places = inReach(turn).map { to -> Move.Play(from, listOf(0), to.pile).then { with(world.copy(dragon = to)) } }

    return places + listOf(Say.done.then { show { over() } }).filter { world.dragon != null }
}

internal fun DarkTowerState.pawnsOn(space: Space) = seats.filter { world.bands[it]?.at == space }
