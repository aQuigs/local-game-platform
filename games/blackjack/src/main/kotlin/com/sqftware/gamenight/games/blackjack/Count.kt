package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank

/** The most a hand can be worth. */
internal const val BEST = 21

/** What a card counts, with an ace as 1. */
internal val Card.count get() = rank.aceLow.coerceAtMost(10)

private val List<Card>.low get() = sumOf { it.count }

/** Whether an ace counts as 11. */
internal val List<Card>.isSoft get() = low + 10 <= BEST && any { it.rank == Rank.ACE }

internal val List<Card>.total get() = if (isSoft) low + 10 else low

internal val List<Card>.isBust get() = total > BEST

internal val List<Card>.isBlackjack get() = size == 2 && total == BEST
