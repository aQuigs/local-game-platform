package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat

// What gold there is, in every scenario that has some

internal val CatanState.goldRow get() = GoldRow(frame.printed)

/** The bank's, of which there is always more, and what the mover asks for of it. */
internal fun CatanState.bankGold(): List<PileView> = if (!scenario.hasGold) emptyList() else listOf(
    pile(Piles.stack(Resource.GOLD), Resource.GOLD.word, coinToken, goldRow.bank),
    counted(Piles.goldAsked, coinToken, trade.asked.gold, PileLayout.STACK, goldRow.asked),
)

/** The coins of [seat], which everyone else is told the number of, and those it has set out. */
internal fun CatanState.goldPiles(seat: Seat, isOwn: Boolean): List<PileView> = if (!scenario.hasGold) emptyList() else listOfNotNull(
    counted(Piles.gold(seat), coinToken, hand(seat).gold, PileLayout.STACK, goldRow.own).takeIf { isOwn },
    counted(Piles.goldOut(seat), coinToken, setOutBy(seat).gold, PileLayout.STACK, if (isOwn) goldRow.out else PilePlace.InMiddle),
)
