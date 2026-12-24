package com.sqftware.gamenight.games.jewelersrow

import com.sqftware.gamenight.games.jewelersrow.JewelersRow.buy
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.done
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.hand
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.reserve
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.shown
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.take
import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Seat

private val ann = Seat(0)
private val bea = Seat(1)

/** Takes each gem, of so many there are, and is then done. */
private fun Seat.takes(said: String, vararg gems: Pair<Gem, Int>) =
    gems.mapIndexed { at, (gem, of) -> Recorded(this, take(this, gem, of), if (at == 0) said else "") } + Recorded(this, done, "")

/** Two who save up for a card each, one with a seal and one with what an earlier card takes off its price. */
internal val recorded = Recording(
    seats = 2, seed = 43, still = 22, "Each card costs the gems along its foot. The number at the top is its points.",
    ann.takes("Ann takes three different gems.", Gem.GARNET to 4, Gem.AMBER to 4, Gem.PEARL to 4) +
        bea.takes("Bea takes two alike, as there are at least 4 of them.", Gem.JADE to 4, Gem.JADE to 3) +
        ann.takes("Ann takes three more.", Gem.GARNET to 3, Gem.AMBER to 3, Gem.JADE to 2) +
        Recorded(bea, reserve(shown(Shop.STALL, 2)), "Bea reserves the lapis ring, so nobody else can buy it, and gets a seal.") +
        Recorded(ann, buy(shown(Shop.STALL, 4)), "Ann buys the garnet ring for 1 amber, 1 jade and 1 pearl.") +
        bea.takes("Bea now has all that the lapis ring costs, but for 1 pearl.", Gem.PEARL to 4, Gem.JADE to 2, Gem.GARNET to 2) +
        ann.takes("Ann saves up for the lapis brooch.", Gem.GARNET to 1, Gem.AMBER to 3, Gem.JADE to 1) +
        Recorded(bea, buy(hand(bea)), "Bea buys the ring for 1 point, and the seal pays for the missing pearl.") +
        Recorded(ann, buy(shown(Shop.PARLOR, 4)), "The brooch costs 4 garnet. Ann's garnet ring counts as 1, so Ann pays only 3."),
)
