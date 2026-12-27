package com.sqftware.gamenight.games.abalone

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Abalone, up to the first marble pushed off, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 18, "Push six of the other player's marbles off the board. Each has 14 to start with.", listOf(
    moved(0, """{"type":"play","from":{"name":"0,4"},"positions":[0],"to":{"name":"0,1"}}""", "Ann moves three marbles in a row, each one hole. That's one turn, and three is the most."),
    moved(1, """{"type":"play","from":{"name":"2,-4"},"positions":[0],"to":{"name":"-1,-1"}}""", "Bea moves three toward the middle too. Whoever holds it can push outward."),
    moved(0, """{"type":"play","from":{"name":"-2,4"},"positions":[0],"to":{"name":"-2,1"}}""", "Ann brings up three more on the left. Marbles that stay together are hard to push."),
    moved(1, """{"type":"play","from":{"name":"4,-4"},"positions":[0],"to":{"name":"1,-1"}}""", "Bea does the same from her corner."),
    moved(0, """{"type":"play","from":{"name":"-3,4"},"positions":[0],"to":{"name":"-3,2"}}""", "Ann moves two this time. It could also be just one."),
    moved(1, """{"type":"play","from":{"name":"3,-4"},"positions":[0],"to":{"name":"3,-2"}}""", "Bea closes up on the right."),
    moved(0, """{"type":"play","from":{"name":"-4,4"},"positions":[0],"to":{"name":"-1,1"}}""", "This row slants the other way, toward the middle."),
    moved(1, """{"type":"play","from":{"name":"1,-4"},"positions":[0],"to":{"name":"-1,-2"}}""", "Bea takes one off the edge, since only a marble there can be pushed off."),
    moved(0, """{"type":"play","from":{"name":"-4,3"},"positions":[0],"to":{"name":"-1,0"}}""", "Ann does as well, and gets close to the center."),
    moved(1, """{"type":"play","from":{"name":"4,-3"},"positions":[0],"to":{"name":"2,-1"}}""", "Bea takes the last one on the right off the edge too."),
    moved(0, """{"type":"play","from":{"name":"-1,4"},"positions":[0],"to":{"name":"1,2"}}""", "Ann fills in behind her front ones."),
    moved(1, """{"type":"play","from":{"name":"0,-4"},"positions":[0],"to":{"name":"0,-1"}}""", "Bea's row comes right up to them."),
    moved(0, """{"type":"play","from":{"name":"-3,3"},"positions":[0],"to":{"name":"0,0"}}""", "Ann takes the center."),
    moved(1, """{"type":"play","from":{"name":"1,-3"},"positions":[0],"to":{"name":"1,0"}}""", "Bea's three go in beside it."),
    moved(0, """{"type":"play","from":{"name":"1,3"},"positions":[0],"to":{"name":"1,1"}}""", "Ann puts two in their way, so it takes all three of Bea's to push them."),
    moved(1, """{"type":"play","from":{"name":"0,-3"},"positions":[0],"to":{"name":"-2,-1"}}""", "Bea moves two to the left. But that leaves a hole behind two of her others."),
    moved(0, """{"type":"play","from":{"name":"0,2"},"positions":[0],"to":{"name":"0,-1"}}""", "So Ann can push. It takes more marbles than are in the way, and here it's three to two."),
    moved(1, """{"type":"play","from":{"name":"0,-2"},"positions":[0],"to":{"name":"-2,0"}}""", "Bea goes around on the left. It's a mistake, as three of Ann's are lined up there."),
    moved(0, """{"type":"play","from":{"name":"-2,3"},"positions":[0],"to":{"name":"-2,0"}}""", "Ann pushes again, three against two. Now one of Bea's is at the edge."),
    moved(1, """{"type":"play","from":{"name":"1,-2"},"positions":[0],"to":{"name":"1,1"}}""", "Bea pushes back on the right, also three against two."),
    moved(0, """{"type":"play","from":{"name":"-2,2"},"positions":[0],"to":{"name":"-2,-1"}}""", "One more push, and the marble at the edge is off. That's the first of six."),
))
