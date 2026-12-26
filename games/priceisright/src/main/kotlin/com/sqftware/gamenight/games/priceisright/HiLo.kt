package com.sqftware.gamenight.games.priceisright

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.then
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** To win the [prize], the [HIGH] dearest of twice as many [groceries] have to be picked: the cheapest of them has to cost more than any of the others. */
@Serializable
data class HiLo(
    val groceries: List<Product>,
    val prize: Product,
    override val contestant: Seat = Seat(0),
    val picks: List<Product> = emptyList(),
    /** How many prices have been told, of the [picks] first. */
    val told: Int = 0,
    override val notice: Notice = Notice("plays Hi Lo for a prize!", contestant),
) : PricingGame {
    override val products get() = groceries + prize

    private val order get() = picks + (groceries - picks.toSet())
    private val lowest get() = picks.minBy { it.cents }
    private val isLost get() = told > HIGH && order[told - 1].cents > lowest.cents
    private val isWon get() = told == groceries.size && !isLost

    override val turn get() = contestant.takeIf { picks.size < HIGH }
    override val ask get() = "Pick the $HIGH that cost the most"
    override val pause get() = if (isLost || isWon) 6.seconds else 1_700.milliseconds
    override val winnings get() = if (isWon) mapOf(contestant to prize.dollars) else emptyMap()

    override fun playedBy(seat: Seat) = copy(contestant = seat, notice = notice.copy(seat = seat))

    override fun choices(): List<Choice<Act>> = (groceries - picks.toSet()).map { flip(place(it)).then { _ -> copy(picks = picks + it, notice = Notice("picks: ${it.name}", contestant)) } }

    override fun onward(): Act? = if (turn != null || isLost || isWon) null else copy(told = told + 1).run { copy(notice = priced()) }

    private fun priced(): Notice {
        val last = order[told - 1]

        return when {
            isLost -> Notice("${last.price} is over ${lowest.price}, so no prize", sound = Sound.BUST)
            isWon -> Notice("All under ${lowest.price}. You win it!", sound = Sound.CHEER)
            told == HIGH -> Notice("The others have to be under ${lowest.price}")
            else -> Notice("${last.name}: ${last.price}")
        }
    }

    override fun set() = onStage(prize) + groceries.flatMapIndexed { at, grocery ->
        val (column, row) = at % 2 * 42 to 23 + at / 2 * 23
        val words = if (order.indexOf(grocery) < told) grocery.price else if (grocery in picks) "High" else null

        listOfNotNull(
            Panel(PanelMake.SHELF, grocery.name).at(bare(column, row, 42, 16), place(grocery), isFaded = turn == null && words == null),
            Panel(PanelMake.PLAIN, grocery.line).at(bare(column + 1, row + 16, 40, 7), PileId("line$at")),
            words?.let { tag("price$at", bare(column + 8, row + 8, 26, 8), it) },
        )
    }

    private fun place(grocery: Product) = PileId("grocery${groceries.indexOf(grocery)}")

    companion object {
        const val HIGH = 3

        /** By how many cents the cheapest that should be picked and the dearest that shouldn't differ at least. Closer than that, and it's only luck. */
        private const val APART = 50

        fun isFair(groceries: List<Product>): Boolean = groceries.map { it.cents }.sortedDescending().let { it.distinct() == it && it[HIGH - 1] - it[HIGH] >= APART }
    }
}
