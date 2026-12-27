package com.sqftware.gamenight.games.catchphrase

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.waited

/** One round of Catch Phrase, up to when the time runs out, and the start of the next, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 67, still = 10, "Ann and Cy play for Teal, Bea and Dee for Purple. The first team to go 7 spaces wins.", listOf(
    moved(0, """{"type":"say","word":"New word","at":[{"name":"button"}]}""", "Ann gets a word only she can see. She says, “It's Italian. Spaghetti is one kind.”"),
    moved(0, """{"type":"say","word":"They got it!"}""", "Cy says it, so the disc goes to Purple. Nobody wants it when the timer goes off."),
    moved(1, """{"type":"say","word":"New word","at":[{"name":"button"}]}""", "Bea has to get Dee to say her word: “A singer holds it up to her mouth.”"),
    moved(1, """{"type":"say","word":"They got it!"}""", "Dee gets it, and Cy takes the disc."),
    moved(2, """{"type":"say","word":"New word","at":[{"name":"button"}]}""", "Cy says, “It's the king of the jungle.”"),
    moved(2, """{"type":"say","word":"They got it!"}""", "Ann knows that one."),
    waited(1, "The timer ticks faster now, but nobody knows when it will go off."),
    moved(3, """{"type":"say","word":"New word","at":[{"name":"button"}]}""", "Dee says, “You wear it on your foot at the beach.”"),
    moved(3, """{"type":"say","word":"They got it!"}""", "Bea gets that right away."),
    moved(0, """{"type":"say","word":"New word","at":[{"name":"button"}]}""", "Ann can't rhyme or give a first letter. She says, “She works with a doctor.”"),
    moved(0, """{"type":"say","word":"They got it!"}""", "Cy gets it, so she's rid of the disc in time."),
    waited(1, "Now the timer ticks faster still."),
    moved(1, """{"type":"say","word":"New word","at":[{"name":"button"}]}""", "Bea says, “It hangs by the window.”"),
    waited(1, "Time's up! Bea is stuck with the disc. Teal moves up a space, and gets one guess."),
    moved(1, """{"type":"say","word":"They guessed it"}""", "Ann heard Bea's clue too, and says “curtain.” She's right, for another space."),
    moved(3, """{"type":"say","word":"New word","at":[{"name":"button"}]}""", "Purple lost the round, so they start the next. Dee says, “It starts with a C.”"),
    moved(0, """{"type":"say","word":"Stop! Broke a rule","at":[{"name":"timer"}]}""", "That's the first letter, which nobody may give. Ann stops the timer, for a third space."),
))
