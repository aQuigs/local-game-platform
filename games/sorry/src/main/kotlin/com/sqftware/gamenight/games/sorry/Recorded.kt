package com.sqftware.gamenight.games.sorry

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of a game of Sorry!, up to its second Sorry! card, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 21805, still = 30, "Whoever gets all four pawns Home first wins. Ann is yellow, and Bea is red.", listOf(
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Bea goes first, and draws a 1."),
    moved(1, """{"type":"play","from":{"name":"Red Start"},"positions":[0],"to":{"name":"Space 5"}}""", "Only a 1 or a 2 takes a pawn out of Start, so that's a good card."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Ann draws a Sorry! card."),
    moved(0, """{"type":"play","from":{"name":"Yellow Start"},"positions":[0],"to":{"name":"Space 5"}}""", "Her pawn takes the place of Bea's, which goes back to Start. Sorry!"),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Bea draws another 1."),
    moved(1, """{"type":"play","from":{"name":"Red Start"},"positions":[0],"to":{"name":"Space 5"}}""", "Whoever lands on a pawn sends it back too. So Ann's is at Start again."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Ann draws a 1 as well."),
    moved(0, """{"type":"play","from":{"name":"Yellow Start"},"positions":[0],"to":{"name":"Space 35"}}""", "That gets a pawn out on her own side."),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Bea draws a 4, which goes backward."),
    moved(1, """{"type":"play","from":{"name":"Space 5"},"positions":[0],"to":{"name":"Space 1"}}""", "That helps her. Home is now a few spaces ahead, not a whole lap."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Ann draws a 2. It could start a pawn, but her own is in the way."),
    moved(0, """{"type":"play","from":{"name":"Space 35"},"positions":[0],"to":{"name":"Space 37"}}""", "So that one goes 2. After a 2, she draws again."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "It's another 2."),
    moved(0, """{"type":"play","from":{"name":"Yellow Start"},"positions":[0],"to":{"name":"Space 35"}}""", "Now she can start a second pawn, and then draw again."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Ann draws a 12."),
    moved(0, """{"type":"play","from":{"name":"Space 35"},"positions":[0],"to":{"name":"Space 47"}}""", "Her pawn lands on the triangle of a slide, so it slides to the end."),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Bea draws a 2."),
    moved(1, """{"type":"play","from":{"name":"Red Start"},"positions":[0],"to":{"name":"Space 5"}}""", "She starts another pawn, and draws again."),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "It's an 8, exactly what her other pawn needs."),
    moved(1, """{"type":"play","from":{"name":"Space 1"},"positions":[0],"to":{"name":"Red Home"}}""", "Bea has a pawn Home. It takes the exact number to get in."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Ann draws a 7, the only card that two pawns can share."),
    moved(0, """{"type":"play","from":{"name":"Space 50"},"positions":[0],"to":{"name":"Space 55"}}""", "One goes 5, since that takes it to another slide."),
    moved(0, """{"type":"play","from":{"name":"Space 37"},"positions":[0],"to":{"name":"Space 39"}}""", "The other goes the 2 that are left."),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Bea draws a 10, which goes 10 forward or 1 back."),
    moved(1, """{"type":"play","from":{"name":"Space 5"},"positions":[0],"to":{"name":"Space 15"}}""", "Forward takes her closer to Home."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Ann draws a 3."),
    moved(0, """{"type":"play","from":{"name":"Space 59"},"positions":[0],"to":{"name":"Space 2"}}""", "That's just enough for one more slide."),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Bea draws a 7."),
    moved(1, """{"type":"play","from":{"name":"Space 15"},"positions":[0],"to":{"name":"Space 22"}}""", "She has only one pawn on the track, so it goes all 7."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"card"}}""", "Ann draws another Sorry! card."),
    moved(0, """{"type":"play","from":{"name":"Yellow Start"},"positions":[0],"to":{"name":"Space 22"}}""", "Sorry, Bea! That pawn has to start all over, and Ann's is well on its way."),
))
