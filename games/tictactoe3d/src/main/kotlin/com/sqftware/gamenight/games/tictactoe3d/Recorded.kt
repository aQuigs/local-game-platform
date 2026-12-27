package com.sqftware.gamenight.games.tictactoe3d

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of 3D Tic-Tac-Toe, decided by its last lines, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 13, "Make more lines of three than the other player, on one shelf or through all three.", listOf(
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[13],"to":{"name":"111"}}""", "Ann is red. The first marble can go in any space but the very center."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[12],"to":{"name":"222"}}""", "So Bea takes the center. More lines go through it than through any other space."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[12],"to":{"name":"133"}}""", "Ann has two corners of the top shelf. One in between would make a line."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[11],"to":{"name":"122"}}""", "Bea blocks it with a blue one. Now she has two on top of each other."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[11],"to":{"name":"322"}}""", "A third below them would make a line too, so Ann blocks that."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[10],"to":{"name":"323"}}""", "Lines can also go at a slant, as from this one through the center to the top shelf."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[10],"to":{"name":"121"}}""", "Ann blocks it there."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[9],"to":{"name":"131"}}""", "Now Ann has two along the left of the top shelf, so Bea fills the third space."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[9],"to":{"name":"313"}}""", "Ann blocks a line from corner to corner, and has three ways to make one herself."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[8],"to":{"name":"113"}}""", "But Bea is the first to make one, across the top shelf."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[8],"to":{"name":"331"}}""", "Ann makes hers, across the bottom shelf. The same marble also blocks Bea's next."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[7],"to":{"name":"232"}}""", "Ann has four ways to make another line. Bea can only block one of them."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[7],"to":{"name":"212"}}""", "So Ann makes one. It goes one space to the right on each shelf down. Two to one."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[6],"to":{"name":"333"}}""", "Bea makes one like it at the front. Two each."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[6],"to":{"name":"223"}}""", "Ann answers at the right. Three to two."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[5],"to":{"name":"221"}}""", "Bea has no line to make now, so she blocks one at the left."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[5],"to":{"name":"311"}}""", "Neither does Ann. She blocks one of Bea's, in a back corner of the bottom shelf."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[4],"to":{"name":"312"}}""", "Ann has three ways to make a line again. Bea blocks one."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[4],"to":{"name":"211"}}""", "Ann makes another, straight down at the back. Four to two."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[3],"to":{"name":"132"}}""", "Bea makes one through the center. Four to three."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[3],"to":{"name":"213"}}""", "Ann fills the back row of the middle shelf. Five to three."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[2],"to":{"name":"332"}}""", "Bea makes one straight down at the front. Five to four."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[2],"to":{"name":"233"}}""", "Ann makes one along the right of the middle shelf. Six to four."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[1],"to":{"name":"112"}}""", "One marble, two lines! Both count, so it's six each."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[1],"to":{"name":"321"}}""", "Ann has one more, along the left of the bottom shelf. Seven to six."),
    moved(1, """{"type":"play","from":{"name":"marbles","seat":1},"positions":[0],"to":{"name":"123"}}""", "Two spaces are left, and neither makes a line."),
    moved(0, """{"type":"play","from":{"name":"marbles","seat":0},"positions":[0],"to":{"name":"231"}}""", "The shelves are full. Ann has the most lines, so she wins."),
))
