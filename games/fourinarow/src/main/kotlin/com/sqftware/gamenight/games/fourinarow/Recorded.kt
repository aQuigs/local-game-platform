package com.sqftware.gamenight.games.fourinarow

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A short game of Four in a Row, won with two lines at once, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 12, "Get four discs in a line: across, up and down, or diagonally.", listOf(
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[20],"to":{"name":"column4"}}""", "Ann drops a red disc down the middle, where the most lines cross."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[20],"to":{"name":"column4"}}""", "Bea's yellow disc lands on top of it. A disc always falls as far as it can."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[19],"to":{"name":"column5"}}""", "Two side by side. With three and both ends open, Ann couldn't be stopped."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[19],"to":{"name":"column3"}}""", "So Bea closes one end right away."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[18],"to":{"name":"column4"}}""", "Ann goes for the middle again."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[18],"to":{"name":"column3"}}""", "Bea has two side by side in the second row, and two on top of each other."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[17],"to":{"name":"column3"}}""", "Ann stops Bea's column, and has two side by side in the third row."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[17],"to":{"name":"column5"}}""", "Bea gets three in a row. But there's nothing yet under the spaces at its ends."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[16],"to":{"name":"column5"}}""", "Ann gets three too, one row up. Whoever fills a space under a line helps the other."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[16],"to":{"name":"column5"}}""", "Bea drops one on top. It's a mistake: she misses a diagonal that Ann could get."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[15],"to":{"name":"column7"}}""", "Now Ann has three in the bottom row, with a gap. A disc in the gap would win."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[15],"to":{"name":"column6"}}""", "Bea has to fill it. But now the space on top of it would win for her."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[14],"to":{"name":"column6"}}""", "So Ann takes that one. It gives her two ways to win: the third row, and a diagonal."),
    moved(1, """{"type":"play","from":{"name":"discs","seat":1},"positions":[14],"to":{"name":"column4"}}""", "Bea can only block one of them. She stops the diagonal."),
    moved(0, """{"type":"play","from":{"name":"discs","seat":0},"positions":[13],"to":{"name":"column6"}}""", "Ann fills the third row. That's four in a line, and she wins!"),
))
