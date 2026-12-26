package com.sqftware.gamenight.games.priceisright

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** The two [finalists] bid on one of two [showcases] each, of which the better of them may pass on the first. */
@Serializable
data class Showcases(
    val finalists: List<Seat>,
    val showcases: List<List<Product>>,
    /** Whose each is. */
    val owners: List<Seat> = emptyList(),
    val bids: List<Int> = emptyList(),
    /** How much has been shown of the one that is bid on next. */
    val shown: Int = 0,
    /** How many prices have been told. */
    val told: Int = 0,
    val isOver: Boolean = false,
    override val notice: Notice = Notice("Here comes the first showcase…"),
) : Act {
    private val prices get() = showcases.map { showcase -> showcase.sumOf { it.dollars } }

    /** How much each bid is under. */
    private val under get() = prices.zip(bids) { price, bid -> price - bid }

    /** Which showcase is on stage. */
    private val now get() = if (bids.size < showcases.size) bids.size else (told - 1).coerceAtLeast(0)
    private val isShown get() = bids.size == showcases.size || shown == showcases[now].size

    override val turn get() = if (bids.size == showcases.size || !isShown) null else owners.getOrElse(bids.size) { finalists.first() }
    override val ask get() = if (owners.isEmpty()) "Is it the one for you?" else "What does all of it cost?"
    override val pause get() = if (isOver) 8.seconds else if (isShown) 4.seconds else 3.seconds

    override val winnings: Map<Seat, Int> get() {
        val best = under.filter { it >= 0 }.minOrNull()
        val won = owners.indices.filter { isOver && under[it] == best }

        return won.associate { owners[it] to if (won.size == 1 && under[it] <= BOTH) prices.sum() else prices[it] }
    }

    override fun choices(): List<Choice<Act>> = if (owners.isEmpty()) {
        listOf(
            mine.then { copy(owners = finalists, notice = Notice("bids on this one", finalists.first())) },
            yours.then { copy(owners = finalists.reversed(), notice = Notice("passes it on", finalists.first())) },
        )
    } else {
        listOf(bid.then { made: Move.Write -> made.text.toInt().let { copy(bids = bids + it, shown = 0, notice = Notice("bids ${it.dollars}", turn)) } })
    }

    override fun onward(): Act? = when {
        isOver || turn != null -> null
        !isShown -> showcases[now][shown].let { copy(shown = shown + 1, notice = Notice("${it.called}: ${it.name}!", sound = Sound.CHEER.takeIf { _ -> it.kind == Kind.CAR })) }
        told < showcases.size -> copy(told = told + 1, notice = Notice("${owners[told].named}'s showcase costs ${prices[told].dollars}"))
        else -> copy(isOver = true).run { copy(notice = ended()) }
    }

    private fun ended(): Notice {
        val (winner, sum) = winnings.entries.firstOrNull() ?: return Notice("Both are over. Nobody wins", sound = Sound.BUST)

        return if (winnings.size > 1) Notice("Both as close! Each wins their own", sound = Sound.CHEER) else Notice(if (sum == prices.sum()) "is so close, and wins both!" else "wins the showcase!", winner, Sound.CHEER)
    }

    override fun set() = showcases[now].flatMapIndexed { at, prize ->
        onStage(prize, row = at * 16, tall = 10, of = "$at", isShut = !isShown && at >= shown)
    } + finalists.sortedBy { it.index }.flatMapIndexed(::podium)

    private fun podium(at: Int, seat: Seat): List<PileView> {
        val column = at * 43
        val own = owners.indexOf(seat)
        val bid = lectern(at * 2 + 1, bare(column, 49, 41, 15), bids.getOrNull(own)?.dollars.orEmpty(), seat.named, isFaded = isOver && seat !in winnings)
        if (own !in 0 until told) return listOf(bid)

        return listOf(
            bid,
            tag("price$at", bare(column, 65, 41, 15), prices[own].dollars, lead = "The price is"),
            Panel(PanelMake.PLAIN, if (under[own] < 0) "Over by ${(-under[own]).dollars}" else "${under[own].dollars} under").at(bare(column, 81, 41, 10), PileId("under$at")),
        )
    }

    companion object {
        val mine = Move.Say("Bid on it")
        val yours = Move.Say("Pass it on")
        val bid = number("Bid", 6)

        /** Within so many dollars both are won. */
        const val BOTH = 250
    }
}

private val Product.called get() = when (kind) {
    Kind.CAR -> "And a new car"
    Kind.TRIP -> "You're off on a trip"
    else -> "It starts with this"
}
