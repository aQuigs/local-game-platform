package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.cards.trickLesson
import com.sqftware.gamenight.games.whist.ClassicWhist.BOOK
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned

internal fun classicLessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Take more tricks than the other side. You play two against two, with partners across from each other, and the first side to ${rules[ClassicWhist.targetOption]} points wins."),
    Lesson(
        "The whole deck is dealt out, 13 cards each. The last card, which is the dealer's, is turned up, and its suit is trump for that hand. The dealer takes it up on their first turn.",
        title = "The trump suit",
    ),
    trickLesson("The player to the dealer's left leads the first trick. "),
    Lesson("After all 13 tricks, count the ones your side took. The first $BOOK score nothing, and each one after that scores a point.", title = "Scoring", shows = scoring),
)

private val scoring get() = listOf(
    Scene(fan(9), "9 tricks: ${ClassicWhist.pointsFor(9)} points."),
    Scene(fan(4), "4 tricks: nothing."),
).captioned()
