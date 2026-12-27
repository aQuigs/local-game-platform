package com.sqftware.gamenight.games.rummikub

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Rummikub, up to one that takes two runs apart, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1314, still = 16, "The tiles go from 1 to 13 in four colors. Both players draw one to see who starts.", listOf(
    moved(0, """{"type":"flip","from":{"name":"pool"},"to":{"name":"drawn","seat":0},"word":"Draw a tile"}""", "Ann draws an 11."),
    moved(1, """{"type":"flip","from":{"name":"pool"},"to":{"name":"drawn","seat":1},"word":"Draw a tile"}""", "Bea draws a 7. Ann's tile is higher, so she goes first."),
    moved(0, """{"type":"flip","from":{"name":"pool"},"to":{"name":"hand","seat":0},"word":"Draw 14 tiles"}""", "Now both draw 14 tiles, and keep them hidden."),
    moved(1, """{"type":"flip","from":{"name":"pool"},"to":{"name":"hand","seat":1},"word":"Draw 14 tiles"}""", "The first to get rid of all their tiles wins."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0,4,5,7],"to":{"name":"set1"},"word":"New set"}""", "Three or more numbers in a row, all one color, are a run. Ann lays one from 6 to 9."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3,5,6,8],"to":{"name":"set2"},"word":"New set"}""", "Those add up to 30, the least that first sets may be worth. She lays another run too."),
    moved(0, """{"type":"say","word":"Done"}""", "None of her other tiles make a set, so she's done."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1,6,11],"to":{"name":"set3"},"word":"New set"}""", "Three or four of one number, each a different color, are a group. Bea has three 10s."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[4,8,9],"to":{"name":"set4"},"word":"New set"}""", "They're worth 30, and she has a run as well."),
    moved(1, """{"type":"say","word":"Done"}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2,4],"to":{"name":"set4"}}""", "Ann has laid her first sets, so she can use every set. Her 1 and 5 go on Bea's run."),
    moved(0, """{"type":"say","word":"Done"}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[7],"to":{"name":"set4"}}""", "Bea adds a 6 to it."),
    moved(1, """{"type":"say","word":"Done"}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"set4"}}""", "Ann has the 7. But she'd like to get rid of her orange 4 too."),
    moved(0, """{"type":"play","from":{"name":"set4"},"positions":[4,5,6],"to":{"name":"set5"},"word":"New set"}""", "She may also take sets apart. She splits the run, and makes one of the 5, 6 and 7."),
    moved(0, """{"type":"play","from":{"name":"set4"},"positions":[3],"to":{"name":"set6"},"word":"New set"}""", "The 1, 2 and 3 are still a run without the 4, so she can take that."),
    moved(0, """{"type":"play","from":{"name":"set2"},"positions":[0],"to":{"name":"set6"}}""", "The black run can do without its 4 as well."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"set6"}}""", "With her own, that's a group of 4s. Every set is right again, as it has to be."),
    moved(0, """{"type":"say","word":"Done"}""", "Ann has two tiles left. When she can't play any, she'll have to draw one from the pool."),
))
