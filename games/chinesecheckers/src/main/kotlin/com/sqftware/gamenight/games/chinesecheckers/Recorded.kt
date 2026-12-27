package com.sqftware.gamenight.games.chinesecheckers

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Chinese Checkers, up to three marbles that hop all the way across, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 10, "Be the first to get all ten marbles to the point of the star across from yours.", listOf(
    moved(0, """{"type":"play","from":{"name":"-4,6"},"positions":[0],"to":{"name":"-2,4"}}""", "Ann has red. A marble can hop over one beside it, into the empty hole just past that."),
    moved(1, """{"type":"play","from":{"name":"2,-6"},"positions":[0],"to":{"name":"0,-4"}}""", "Bea's blue ones start at the far point, and come the other way."),
    moved(0, """{"type":"play","from":{"name":"-4,8"},"positions":[0],"to":{"name":"-4,4"}}""", "After a hop, a marble may hop on. Ann gets the one that's farthest back out in two."),
    moved(1, """{"type":"play","from":{"name":"4,-8"},"positions":[0],"to":{"name":"2,-4"}}""", "Bea does the same. A marble left behind would have a long way to go alone."),
    moved(0, """{"type":"play","from":{"name":"-4,4"},"positions":[0],"to":{"name":"-3,3"}}""", "A marble can also just move to a hole beside it. Ann sets up a stepping stone."),
    moved(1, """{"type":"play","from":{"name":"0,-4"},"positions":[0],"to":{"name":"0,-3"}}""", "Bea sets one up for her marbles too."),
    moved(0, """{"type":"play","from":{"name":"-3,6"},"positions":[0],"to":{"name":"-3,2"}}""", "Two hops over other red ones, and Ann has a stepping stone farther on."),
    moved(1, """{"type":"play","from":{"name":"3,-6"},"positions":[0],"to":{"name":"-1,-2"}}""", "Bea's goes two hops toward the middle as well."),
    moved(0, """{"type":"play","from":{"name":"-2,5"},"positions":[0],"to":{"name":"-2,1"}}""", "Three hops, with a turn on the way. A hop can go in any direction."),
    moved(1, """{"type":"play","from":{"name":"3,-5"},"positions":[0],"to":{"name":"-1,-1"}}""", "Three hops for Bea too. Now there's a trail of marbles across the middle."),
    moved(0, """{"type":"play","from":{"name":"-2,6"},"positions":[0],"to":{"name":"4,-8"}}""", "Anyone's marble can be hopped over. Ann's goes all the way across, in nine hops!"),
    moved(1, """{"type":"play","from":{"name":"2,-4"},"positions":[0],"to":{"name":"-4,8"}}""", "Bea can use the same trail. Eight hops take hers to the far tip."),
    moved(0, """{"type":"play","from":{"name":"-2,4"},"positions":[0],"to":{"name":"2,-6"}}""", "Another one crosses for Ann. That's two of her ten home, and the race goes on."),
))
