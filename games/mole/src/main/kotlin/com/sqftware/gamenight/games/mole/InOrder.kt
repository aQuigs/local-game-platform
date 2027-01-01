package com.sqftware.gamenight.games.mole

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

private const val HIGHEST = 100
private const val FEWEST = 8
private val LIMIT = 2.minutes

/** A number that its seat has put down, or that a higher one has [passed][isPassed]. */
@Serializable
internal data class Down(val number: Int, val seat: Seat, val isPassed: Boolean = false)

/** The numbers that seats have in hand, each from the lowest, and those that are [down]. Each that is passed is a [mistake]. */
@Serializable
internal data class InOrder(val mistake: Int, val hands: Map<Seat, List<Int>>, val down: List<Down> = emptyList(), override val notice: Notice? = null) : Challenge {
    private val mistakes get() = down.count { it.isPassed }

    @Transient
    override val title = "In Order"
    @Transient
    override val brief = "Your journal has a number from 1 to $HIGHEST, or two. Together, put them all down from low to high in ${LIMIT.inWholeMinutes} minutes, without a word or a sign! Tap Now when you feel that yours is the lowest one left. Each number that a higher one passes costs ${mistake.dollars}. The Mole may tap too soon, or too late."

    override val cost get() = costOf(mistakes, mistake)
    override val isOver get() = hands.isEmpty()
    override val ask get() = if (!isOver) "No talking! Tap Now when yours is the lowest number left" else tally(mistakes, "number", "passed")

    private val inHand get() = hands.flatMap { (seat, numbers) -> numbers.map { Down(it, seat) } }.sortedBy { it.number }

    /** Prompted by their lowest number, so that a tap meant for one that is passed meanwhile puts down no other. */
    override fun choices(seat: Seat): List<Choice<Challenge>> {
        val lowest = hands[seat]?.first() ?: return emptyList()

        return listOf(Move.Say("Now").then(prompt = lowest) { putDown(Down(lowest, seat)) })
    }

    private fun putDown(each: Down): InOrder {
        val passed = inHand.filter { it.number < each.number }.map { it.copy(isPassed = true) }
        val next = copy(
            hands = hands.mapValues { (_, numbers) -> numbers.filter { it > each.number } }.filterValues { it.isNotEmpty() },
            down = down + passed + each,
            notice = if (passed.isEmpty()) Notice("is at ${each.number}", each.seat) else Notice("went to ${each.number} too soon!", each.seat, Sound.BUST),
        )

        // Whoever is alone with theirs can do nothing wrong
        return if (next.hands.size > 1) next else next.copy(hands = emptyMap(), down = next.down + next.inHand)
    }

    /** They know how long they have, but could count along with a clock. */
    override val showsTimer get() = false
    override val timer get() = LIMIT

    override fun timeUp(random: Random) = copy(hands = emptyMap(), down = down + inHand.map { it.copy(isPassed = true) }, notice = Notice("Time's up!", sound = Sound.BUST))

    override fun secret(seat: Seat) = hands[seat]?.let { "Put down ${it.joinToString(" and ")}" } ?: "You have none left"

    override fun piles(seat: Seat?) = (down.size + inHand.size).let { many ->
        laid(many, across = (many + 1) / 2) { index, place ->
            val each = down.getOrNull(index)
            val make = if (each == null) PanelMake.DARK_SCREEN else if (each.isPassed) PanelMake.RED_SCREEN else PanelMake.GREEN_SCREEN

            Panel(make, each?.number?.toString().orEmpty(), each?.seat?.named.orEmpty()).at(place, PileId("number$index"), "Number")
        }
    }

    override fun questions(left: List<Seat>): List<Question> {
        val numbers = down.groupBy { it.seat }
        fun firstOf(seat: Seat) = numbers.getValue(seat).minOf { it.number }

        return listOf(
            Question.yesOrNo("Was the Mole's first number over ${HIGHEST / 2}?", left) { firstOf(it) > HIGHEST / 2 },
            Question.yesOrNo("Was the Mole's first number even?", left) { firstOf(it) % 2 == 0 },
            Question.yesOrNo("Was a number of the Mole's passed?", left) { mole -> numbers.getValue(mole).any { it.isPassed } },
            Question.yesOrNo("Did the Mole have two numbers?", left) { numbers.getValue(it).size == 2 },
        )
    }

    companion object {
        /** One each, and a second for as many as it takes to make it hard. */
        operator fun invoke(seats: List<Seat>, random: Random): InOrder {
            val numbers = (1..HIGHEST).shuffled(random).take(maxOf(FEWEST, seats.size))
            val hands = seats.shuffled(random).mapIndexed { index, seat -> seat to listOfNotNull(numbers[index], numbers.getOrNull(index + seats.size)).sorted() }

            return InOrder(mistakeAmong(seats.size), hands.toMap())
        }
    }
}
