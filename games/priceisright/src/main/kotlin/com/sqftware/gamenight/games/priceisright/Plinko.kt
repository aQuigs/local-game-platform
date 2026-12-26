package com.sqftware.gamenight.games.priceisright

import com.sqftware.gamenight.table.ChipDrop
import com.sqftware.gamenight.table.Choice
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
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** A price of two digits that is [shown] with only one of them right, whose place is [right]. */
@Serializable
data class Misprint(val product: Product, val shown: String) {
    val right: Int get() = shown.indices.single { shown[it] == product.dollars.toString()[it] }

    companion object {
        /** With a wrong digit as likely as the right one to look at, and the first not far off. */
        fun of(product: Product, random: Random): Misprint {
            val (tens, ones) = product.dollars / 10 to product.dollars % 10
            val near = listOf(tens - 2, tens - 1, tens + 1, tens + 2).filter { it in 2..9 }

            return Misprint(product, if (random.nextBoolean()) "$tens${((1..9) - ones).random(random)}" else "${near.random(random)}$ones")
        }
    }
}

/** A chip, and one more for each of the [prizes] whose right digit is picked, to let fall through a board of pegs for money. */
@Serializable
data class Plinko(
    val prizes: List<Misprint>,
    /** Feeds which way the next one falls. */
    val seed: Long,
    override val contestant: Seat = Seat(0),
    /** The places of the digits that were picked. */
    val picks: List<Int> = emptyList(),
    val drops: List<ChipDrop> = emptyList(),
    /** Whether what came of the last of those is yet to be told, or, once it [isTold] of a price, its prize is yet to leave the stage. */
    val isPending: Boolean = false,
    val isTold: Boolean = false,
    override val notice: Notice = Notice("plays Plinko, for up to ${(top * 5).dollars}!", contestant),
) : PricingGame {
    override val products get() = prizes.map { it.product }

    private val won get() = prizes.zip(if (isPending && !isTold && drops.isEmpty()) picks.dropLast(1) else picks).filter { (prize, pick) -> prize.right == pick }.map { it.first.product }
    private val money get() = (if (isPending) drops.dropLast(1) else drops).sumOf { it.sum }
    private val chips get() = 1 + won.size - drops.size
    private val isPricing get() = picks.size < prizes.size || isPending && drops.isEmpty()

    override val turn get() = contestant.takeIf { !isPending && (isPricing || chips > 0) }
    override val ask get() = if (isPricing) "Which digit is right?" else "Where do you let it go?"
    override val winnings get() = mapOf(contestant to won.sumOf { it.dollars } + money)
    override val pause get() = if (isTold) 3.seconds else if (!isPending) 5.seconds else drops.lastOrNull()?.rest ?: 1.seconds

    override fun playedBy(seat: Seat) = copy(contestant = seat, notice = notice.copy(seat = seat))

    override fun choices(): List<Choice<Act>> = if (isPricing) {
        List(2) { place -> flip(digit(place)).then { copy(picks = picks + place, isPending = true, notice = Notice("picks the ${prizes[picks.size].shown[place]}", contestant)) } }
    } else {
        List(ChipDrop.SLOTS) { slot -> flip(chip(slot)).then { falling(slot) } }
    }

    /** One way or the other at each peg, but away from the walls. */
    private fun falling(slot: Int): Plinko {
        val random = Random(seed)
        val path = generateSequence(slot * 2) { at -> listOf(at - 1, at + 1).filter { it in ChipDrop.HALVES }.random(random) }.take(ChipDrop.ROWS).toList()

        return copy(seed = random.nextLong(), drops = drops + ChipDrop(path), isPending = true, notice = Notice("lets it go…", contestant))
    }

    override fun onward(): Act? = when {
        !isPending -> null
        isTold -> copy(isPending = false, isTold = false, notice = if (picks.size < prizes.size) Notice("Next up: ${prizes[picks.size].product.name}") else Notice(if (chips == 1) "has one chip" else "has $chips chips", contestant))
        drops.isEmpty() -> copy(isTold = true, notice = priced())
        else -> copy(isPending = false, notice = landed(drops.last().sum))
    }

    private fun priced(): Notice {
        val prize = prizes[picks.lastIndex]
        val isRight = prize.right == picks.last()

        return Notice("${prize.product.name}: ${prize.product.price}. ${if (isRight) "Another chip!" else "No chip"}", sound = if (isRight) Sound.CHEER else Sound.BUST)
    }

    private fun landed(sum: Int) = if (sum == 0) Notice("Nothing!", sound = Sound.BUST) else Notice("${sum.dollars}!", sound = Sound.CHEER.takeIf { sum == top })

    override fun set() = listOf((drops.lastOrNull() ?: ChipDrop()).at(bare(0, 14, 84, 78), "Plinko board", drops.size)) + if (isPricing) pricing() else dropping()

    private fun pricing(): List<PileView> {
        val (product, shown) = prizes[picks.size - if (isPending) 1 else 0]

        return List(2) { place -> tag(digit(place).name, bare(53 + place * 16, 0, 15, 14), "${shown[place]}", isFaded = isPending && picks.last() != place) } +
            Panel(PanelMake.STAGE, product.name).at(bare(0, 0, 52, 14), PileId("stage")) +
            // Over the top of the board, where no chip is before all are priced
            Panel(PanelMake.CAPTION, product.line).at(bare(0, 14, 84, 7), PileId("line"))
    }

    private fun dropping(): List<PileView> {
        val held = if (turn == null) emptyList() else List(ChipDrop.SLOTS) { Panel(PanelMake.CHIP).at(bare(1 + it * 9, 14, 9, 9), chip(it), "Over slot ${it + 1}") }

        return held + lectern(1, bare(0, 0, 41, 14), "$chips", "Chips left") + lectern(3, bare(43, 0, 41, 14), money.dollars, "Won")
    }

    companion object {
        /** As they are printed under the board. */
        private val sums = listOf(100, 500, 1_000, 0, 10_000, 0, 1_000, 500, 100)
        private val top = sums.max()

        val ChipDrop.sum get() = sums[path.last() / 2]

        fun digit(place: Int) = PileId("digit$place")
        fun chip(slot: Int) = PileId("chip$slot")
    }
}
