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
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** Everyone [inLine] bids on the [prize] in turn, and whoever does best of those still [due] on stage plays a pricing game next. */
@Serializable
data class ContestantsRow(
    val prize: Product,
    val inLine: List<Seat>,
    val due: Set<Seat>,
    override val notice: Notice,
    val stage: Stage = Stage.SHUT,
    val bids: Map<Seat, Int> = emptyMap(),
    /** What bids have to be under, once all of them were over. */
    val below: Int? = null,
    /** Why what was typed last is no bid. */
    val refusal: String? = null,
) : Act {
    enum class Stage { SHUT, OPEN, PRICED }

    /** The closest without going over first, and then the least over. */
    private val ranked get() = bids.keys.sortedWith(compareBy({ bids.getValue(it) > prize.dollars }, { abs(bids.getValue(it) - prize.dollars) }))

    private val bonus get() = if (bids.getValue(ranked.first()) == prize.dollars) EXACT else 0

    /** Who comes on stage. */
    val next: Seat get() = ranked.first { it in due }

    override val turn get() = inLine.firstOrNull { stage == Stage.OPEN && it !in bids }
    override val ask get() = refusal ?: below?.let { "Bid again, under ${it.dollars}" } ?: "What does it cost?"
    override val winnings get() = if (stage == Stage.PRICED) mapOf(ranked.first() to prize.dollars + bonus) else emptyMap()
    override val pause get() = if (stage == Stage.PRICED) 6.seconds else 2.seconds

    override fun choices(): List<Choice<Act>> = listOf(bid.then { made: Move.Write -> bidding(made.text.toInt()) })

    private fun bidding(bid: Int): Act {
        val refusal = when {
            bid == 0 -> "Bid a dollar at least"
            bid in bids.values -> "${bid.dollars} is taken. Bid something else"
            below != null && bid >= below -> "Everyone was over. Bid under ${below.dollars}"
            else -> null
        }

        return if (refusal != null) copy(refusal = refusal) else copy(bids = bids + (turn!! to bid), refusal = null, notice = Notice("bids ${bid.dollars}", turn))
    }

    override fun onward(): Act? = when {
        stage == Stage.SHUT -> copy(stage = Stage.OPEN, notice = Notice("It's a new prize!", sound = Sound.CHEER))
        stage == Stage.PRICED || turn != null -> null
        bids.values.all { it > prize.dollars } -> bids.values.min().let { copy(bids = emptyMap(), below = it, notice = Notice("All over! Bid again, under ${it.dollars}", sound = Sound.BUST)) }
        else -> copy(stage = Stage.PRICED, notice = Notice(told(), ranked.first(), Sound.CHEER))
    }

    private fun told() = (if (bonus > 0) "is exactly right, for ${bonus.dollars} more!" else "wins it.") + if (next == ranked.first()) " Come on up!" else " ${next.named}, come on up!"

    override fun set() = onStage(prize, isShut = stage == Stage.SHUT) + lecterns() + doors() +
        if (stage == Stage.PRICED) listOf(tag("price", bare(14, (doors + BOTTOM - 21) / 2, 56, 21), prize.price, lead = "The price is")) else emptyList()

    private fun lecterns(): List<PileView> {
        val abreast = if (inLine.size > ABREAST * 2) (inLine.size + 1) / 2 else ABREAST
        val (wide, high) = 84 / minOf(inLine.size, abreast) to if (inLine.size > ABREAST) 19 else 24

        return inLine.sortedBy { it.index }.mapIndexed { at, seat ->
            lectern(at, bare(at % abreast * wide, 22 + at / abreast * 20, wide, high), bids[seat]?.dollars.orEmpty(), seat.named, isFaded = stage == Stage.PRICED && seat != ranked.first())
        }
    }

    /** The row that they start at. The rest of the show is behind them. */
    private val doors get() = if (inLine.size > ABREAST) 62 else 47

    private fun doors() = List(3) { Panel(PanelMake.DOORS).at(bare(it * 28, doors, 28, BOTTOM - doors), PileId("door$it")) }

    companion object {
        val bid = number("Bid", 5)

        const val EXACT = 500
        internal const val ABREAST = 4
        private const val BOTTOM = 92
    }
}
