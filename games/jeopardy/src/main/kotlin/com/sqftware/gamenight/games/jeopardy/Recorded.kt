package com.sqftware.gamenight.games.jeopardy

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.waited

/** The first five clues of a game of Jeopardy!, a Daily Double among them, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 23, still = 10, "Each amount hides a clue. Be the first to know the answer, and win the most money.", listOf(
    moved(0, """{"type":"flip","from":{"name":"price10"},"to":{"name":"price10"},"word":"Pick it"}""", "Ann picks the capitals, for \$200. Everyone reads the clue before anyone may answer."),
    moved(1, """{"type":"say","word":"Buzz in","at":[{"name":"clue"}]}""", "The light under it comes on, and Bea is the first to buzz in."),
    moved(1, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"PARIS"}""", "She's right, and wins the \$200. So Bea picks the next clue."),
    moved(1, """{"type":"flip","from":{"name":"price13"},"to":{"name":"price13"},"word":"Pick it"}""", "Bea stays with the capitals, but goes for \$800. The more it's worth, the harder it is."),
    moved(0, """{"type":"say","word":"Buzz in","at":[{"name":"clue"}]}""", "This time Ann is first."),
    moved(0, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"TORONTO"}""", "Toronto is wrong. That costs Ann \$800, and the others can still buzz in."),
    moved(2, """{"type":"say","word":"Buzz in","at":[{"name":"clue"}]}""", "Cy does."),
    moved(2, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"OTTAWA"}""", "Ottawa is right. Cy wins \$800, and picks next."),
    waited(1),
    moved(1, """{"type":"say","word":"Next clue"}""", ""),
    moved(2, """{"type":"flip","from":{"name":"price17"},"to":{"name":"price17"},"word":"Pick it"}""", "A Daily Double! Only Cy plays it, and has to wager before seeing the clue."),
    moved(2, """{"type":"write","word":"Wager","least":1,"most":4,"signs":"1234567890","letters":false,"text":"1000"}""", "Cy has \$800, but may wager up to \$1,000, as much as the hardest clues are worth."),
    moved(2, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"AMAZON"}""", "The Amazon is right, so the bold wager pays. Cy leads with \$1,800."),
    moved(2, """{"type":"flip","from":{"name":"price29"},"to":{"name":"price29"},"word":"Pick it"}""", "Cy goes for \$1,000 again, and this one is hard."),
    waited(1, "Nobody buzzes in. It's Persephone, but a wrong guess would have cost \$1,000."),
    moved(2, """{"type":"flip","from":{"name":"price4"},"to":{"name":"price4"},"word":"Pick it"}""", "Nobody got it, so Cy picks again. After two such boards comes one last clue."),
    moved(0, """{"type":"say","word":"Buzz in","at":[{"name":"clue"}]}""", "Ann is far behind, but she knows this one."),
    moved(0, """{"type":"write","word":"Answer","least":1,"most":40,"spaced":true,"signs":"1234567890","text":"GO"}""", "Go is right. Ann is above \$0 again, as she must be to play for the last clue."),
))
