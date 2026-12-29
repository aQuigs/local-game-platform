package com.sqftware.gamenight.games.priceisright

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrizeWheel
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Wedge
import com.sqftware.gamenight.table.WedgeColor
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.twoDigits
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** Those [inLine] spin in turn, once or twice, to come as near to a dollar as they can without going over. The best two go on to the Showcase. */
@Serializable
data class BigWheel(
    /** Feeds the next spin. */
    val seed: Long,
    val inLine: List<Seat>,
    /** What each has come to, in cents, and then in every spin-off they were in. */
    val results: Map<Seat, List<Int>> = emptyMap(),
    /** What whoever is first in line has spun so far. */
    val sums: List<Int> = emptyList(),
    /** Where the wheel stands, and how far it turned to get there. */
    val stop: Int = 0,
    val turned: Int = 0,
    val spins: Int = 0,
    val isSpinning: Boolean = false,
    /** Whether whoever is first in line has a dollar, and spins for money now. */
    val isBonus: Boolean = false,
    override val winnings: Map<Seat, Int> = emptyMap(),
    /** Once they are known, the best first. */
    val finalists: List<Seat> = emptyList(),
    override val notice: Notice = Notice("It's time to spin the Big Wheel!", sound = Sound.CHEER),
) : Act {
    private val seat get() = inLine.first()
    private val isSpinOff get() = seat in results

    override val turn get() = inLine.firstOrNull().takeIf { !isSpinning }
    override val ask get() = if (isBonus) "Spin for a bonus" else if (sums.isEmpty()) "Spin the wheel" else "Spin again, or stay?"
    override val pause get() = if (isSpinning) 4.seconds else if (finalists.isEmpty()) 3.seconds else 5.seconds

    override fun choices(): List<Choice<Act>> = if (sums.isEmpty()) listOf(spin.then { spinning() }) else listOf(again.then { spinning() }, stay.then { ended(sums.sum(), "stays at ${sums.sum().inCents}") })

    private fun spinning(): BigWheel {
        val random = Random(seed)
        val to = random.nextInt(wheel.size)

        return copy(seed = random.nextLong(), stop = to, turned = wheel.size * 2 + (stop - to).mod(wheel.size), spins = spins + 1, isSpinning = true, notice = Notice("gives it a spin…", seat))
    }

    override fun onward(): Act? = when {
        isSpinning -> copy(isSpinning = false).stopped(wheel[stop])
        inLine.isEmpty() && finalists.isEmpty() -> ranked()
        else -> null
    }

    private fun stopped(sum: Int): BigWheel {
        val all = sums + sum

        return when {
            isBonus -> won(bonuses[sum] ?: 0, "gets ${sum.inCents}").copy(isBonus = false, inLine = inLine.drop(1))
            all.sum() == DOLLAR -> copy(results = results + (seat to results[seat].orEmpty() + DOLLAR), sums = emptyList(), isBonus = true).won(PERFECT, "has a dollar")
            isSpinOff || all.size == 2 && all.sum() < DOLLAR -> ended(all.sum(), "has ${all.sum().inCents}")
            all.sum() > DOLLAR -> ended(0, "is over, with ${all.sum().inCents}", Sound.BUST)
            else -> copy(sums = all, notice = Notice("has ${sum.inCents}", seat))
        }
    }

    private fun won(sum: Int, told: String) =
        copy(winnings = winnings + (seat to (winnings[seat] ?: 0) + sum), notice = if (sum == 0) Notice("$told, and no bonus", seat) else Notice("$told, and wins ${sum.dollars}!", seat, Sound.CHEER))

    private fun ended(result: Int, told: String, sound: Sound? = null) =
        copy(results = results + (seat to results[seat].orEmpty() + result), inLine = inLine.drop(1), sums = emptyList(), notice = Notice(told, seat, sound))

    /** Those who are tied for either place spin once more each. */
    private fun ranked(): BigWheel {
        val tied = results.entries.groupBy({ it.value }, { it.key }).entries.sortedWith { one, other -> compare(other.key, one.key) }.map { it.value }
        val spinOff = if (tied.first().size > 1) tied.first() else tied[1].takeIf { it.size > 1 }

        return if (spinOff != null) {
            copy(inLine = spinOff, notice = Notice("A tie! One more spin each"))
        } else {
            tied.flatten().take(2).let { copy(finalists = it, notice = Notice("${it.joinToString(" and ") { seat -> seat.named }} go to the Showcase!", sound = Sound.CHEER)) }
        }
    }

    private fun compare(one: List<Int>, other: List<Int>): Int = one.zip(other).map { (a, b) -> a.compareTo(b) }.firstOrNull { it != 0 } ?: one.size.compareTo(other.size)

    override fun set(): List<PileView> {
        val everyone = (results.keys + inLine).sortedBy { it.index }
        // On either side of the wheel, one beside another where they would be too low to read
        val beside = if (everyone.size > 20) 2 else 1
        val down = (everyone.size - 1) / (2 * beside) + 1
        val each = minOf(EACH, ROWS / down)
        val top = (ROWS - down * each) / 2
        val spun = PileView(place, "Big Wheel", PileLayout.STACK, listOf(PrizeWheel(wedges, stop, turned, isOnEdge = true)), bare(25, 0, 34, ROWS), kind = PieceKind.WHEEL, rolls = listOf(spins))

        return listOf(spun) + everyone.mapIndexed { at, seat ->
            val sum = if (seat == inLine.firstOrNull() && sums.isNotEmpty()) sums.sum() else results[seat]?.last()

            lectern(at, bare(at / beside % 2 * 60 + at % beside * 12, top + at / (2 * beside) * each, 24 / beside, each - 1), sum?.let { if (it == 0) "Over" else it.inCents }.orEmpty(), seat.named, isFaded = finalists.isNotEmpty() && seat !in finalists)
        }
    }

    companion object {
        /** As they come down the front of it, the first at the top. */
        val wheel = listOf(80, 15, 100, 5, 90, 25, 70, 45, 10, 65, 30, 85, 50, 95, 55, 75, 40, 20, 60, 35)

        private const val DOLLAR = 100

        /** How tall the set is, and the most that each two players have of that beside the wheel. */
        private const val ROWS = 92
        private const val EACH = 23

        /** In dollars, for a dollar on the wheel, and for what comes up in the spin that it's worth. */
        const val PERFECT = 1_000
        val bonuses = mapOf(DOLLAR to 25_000, 5 to 10_000, 15 to 10_000)

        private val wedges = wheel.map { Wedge("$it", if (it == DOLLAR) WedgeColor.RED else if (it in bonuses) WedgeColor.GREEN else WedgeColor.WHITE) }
        private val place = PileId("wheel")

        val spin = Move.Say("Spin", at = listOf(place))
        val again = Move.Say("Spin again", at = listOf(place))
        val stay = Move.Say("Stay")
    }
}

/** So many cents in dollars, as the wheel and a grocer have them. */
internal val Int.inCents get() = "$${this / 100}.${(this % 100).twoDigits}"
