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
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

private const val CHEAPER = 5_000

/** Safety from the next quiz for the first of those [left] to take it, at a [cost] that falls for as long as they all wait. */
@Serializable
internal data class TheOffer(val left: List<Seat>, override val cost: Int = WORTH, override val safe: Seat? = null) : Challenge {
    @Transient
    override val title = "The Offer"
    @Transient
    override val brief = "Whoever taps first is safe from the next quiz. That costs the pot ${WORTH.dollars} at first, and ${CHEAPER.dollars} less every few seconds. If everyone waits until it's gone, it costs nothing. The Mole may take it early, and say that they were scared."

    override val isOver get() = safe != null || cost == 0
    override val ask get() = if (!isOver) "Whoever is first to tap Take it is safe from the next quiz" else safe?.let { "${it.named} is safe from the next quiz" } ?: "Nobody took it!"

    override val notice get() = safe?.let { Notice("takes the offer!", it, Sound.KNOCK) }

    /** The prompt stays as it was when the price falls, so that a tap just then still counts. */
    override fun choices(seat: Seat): List<Choice<Challenge>> = if (seat in left) listOf(Move.Say("Take it").then(prompt = title) { copy(safe = seat) }) else emptyList()

    override val timer get() = 7.seconds

    override fun timeUp(random: Random) = copy(cost = cost - CHEAPER)

    override fun piles(seat: Seat?) = listOf(Panel(PanelMake.SUM, cost.dollars, lead = if (isOver) "It cost" else "It costs").at(bare(0, TOP + 14, WIDE, 20), PileId("price")))

    override fun questions(left: List<Seat>) = listOfNotNull(safe?.let { taker -> Question.yesOrNo("Did the Mole take the offer?", left) { it == taker } })
}
