package com.sqftware.gamenight.games.millionaire

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first questions of a game of Who Wants to Be a Millionaire, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 4, still = 7, "Fifteen questions, each harder than the last, are worth up to $1,000,000.", listOf(
    moved(0, """{"type":"play","from":{"name":"answer0"},"positions":[0],"to":{"name":"seat"},"word":"Final answer"}""", "Everyone answers the same question at the same time. Ann locks in an answer."),
    moved(1, """{"type":"play","from":{"name":"answer0"},"positions":[0],"to":{"name":"seat"},"word":"Final answer"}""", "So do the others. Nobody sees what anyone picked until all the answers are in."),
    moved(2, """{"type":"play","from":{"name":"answer0"},"positions":[0],"to":{"name":"seat"},"word":"Final answer"}""", "All three are right, and go on to a harder question for more money."),
    moved(0, """{"type":"play","from":{"name":"answer0"},"positions":[0],"to":{"name":"seat"},"word":"Final answer"}""", "Ann says Toto."),
    moved(1, """{"type":"play","from":{"name":"answer0"},"positions":[0],"to":{"name":"seat"},"word":"Final answer"}""", "So does Bea."),
    moved(2, """{"type":"play","from":{"name":"answer2"},"positions":[0],"to":{"name":"seat"},"word":"Final answer"}""", "Cy says Lassie, which is wrong. Cy's out with nothing."),
    moved(0, """{"type":"play","from":{"name":"HALVES"},"positions":[0],"to":{"name":"seat"},"word":"50:50"}""", "Ann isn't sure, and uses a lifeline. 50:50 takes away two of the wrong answers."),
    moved(0, """{"type":"play","from":{"name":"answer2"},"positions":[0],"to":{"name":"seat"},"word":"Final answer"}""", "Ann says Shakespeare. You can also walk away with what you've won so far."),
    moved(1, """{"type":"play","from":{"name":"answer2"},"positions":[0],"to":{"name":"seat"},"word":"Final answer"}""", "Bea says the same."),
    moved(2, """{"type":"play","from":{"name":"answer0"},"positions":[0],"to":{"name":"seat"},"word":"Final answer"}""", "Cy is in the audience now, but can still answer. The most money wins."),
))
