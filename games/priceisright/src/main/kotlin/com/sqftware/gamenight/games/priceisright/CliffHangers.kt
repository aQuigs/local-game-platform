package com.sqftware.gamenight.games.priceisright

import com.sqftware.gamenight.table.Climb
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.then
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** A climber goes a step up for each dollar that the prices of the [prizes] are guessed wrong by. The [trip] is won unless he falls. */
@Serializable
data class CliffHangers(
    val prizes: List<Product>,
    val trip: Product,
    override val contestant: Seat = Seat(0),
    val guesses: List<Int> = emptyList(),
    /** Whether he is on his way, and the price yet to be told. */
    val isClimbing: Boolean = false,
    override val notice: Notice = Notice("plays Cliff Hangers for a trip!", contestant),
) : PricingGame {
    override val products get() = prizes + trip

    private val climbed get() = prizes.zip(guesses) { prize, guess -> abs(prize.dollars - guess) }
    private val isFallen get() = climbed.sum() > Climb.STEPS
    private val told get() = guesses.size - if (isClimbing) 1 else 0
    private val isOver get() = !isClimbing && (isFallen || told == prizes.size)

    /** Which of the prizes it is about now. */
    private val now get() = if (turn == null) guesses.lastIndex else guesses.size

    override val turn get() = contestant.takeIf { !isClimbing && !isOver }
    override val ask get() = "What does it cost?"
    override val pause get() = if (isClimbing) climb().rest else 6.seconds

    override val winnings get() = mapOf(contestant to (prizes.take(if (isOver && isFallen) told - 1 else told) + listOfNotNull(trip.takeIf { isOver && !isFallen })).sumOf { it.dollars })

    private fun climb() = Climb(climbed.dropLast(1).sum(), climbed.sum().coerceAtMost(Climb.STEPS + 1))

    override fun playedBy(seat: Seat) = copy(contestant = seat, notice = notice.copy(seat = seat))

    override fun choices(): List<Choice<Act>> = listOf(guess.then { made: Move.Write -> made.text.toInt().let { copy(guesses = guesses + it, isClimbing = true, notice = Notice("says ${it.dollars}", contestant)) } })

    override fun onward(): Act? = if (isClimbing) copy(isClimbing = false).run { copy(notice = priced()) } else null

    private fun priced(): Notice {
        val price = prizes[guesses.lastIndex].run { "$name: $price" }

        return when {
            isFallen -> Notice("$price. He's over the edge!", sound = Sound.BUST)
            isOver -> Notice("$price. You win the trip!", sound = Sound.CHEER)
            else -> Notice("$price. ${Climb.STEPS - climbed.sum()} steps left")
        }
    }

    override fun set() = prizes.mapIndexed { index, prize ->
        tag("price$index", bare(index * 28, 54, 28, 14), if (index < told) prize.price else "?", lead = guesses.getOrNull(index)?.let { "You said ${it.dollars}" }.orEmpty(), isFaded = index > now)
    } + onStage(prizes[now], tall = 12, of = "small") + climb().at(bare(0, 18, 84, 36), "Cliff", climbed.count { it > 0 }) + onStage(trip, row = 69)

    companion object {
        val guess = number("Guess", 3)
    }
}
