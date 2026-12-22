package com.sqftware.gamenight.table

/** As little as may be played for, for a test to count in single chips. */
val Limits.lowStakes: Rules get() = Rules.DEFAULT.with(buyInOption, buyInOption.choices.first()).with(smallestBetOption, smallestBetOption.choices.first())
