package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** One hand of Dominoes, in which Ann makes Bea draw and goes out, for a newcomer to watch. */
internal val recordedDominoes = Recording(seats = 3, seed = 18405, still = 11, "Everyone has seven tiles. The first to play all of theirs wins the hand.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[6],"to":{"name":"start"}}""", "The highest double goes first. That's Ann's double 6, so she starts the line with it."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[6],"to":{"name":"left"}}""", "Bea adds the 6-5. The halves that touch have to match, so its 6 goes against a 6."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[6],"to":{"name":"right"}}""", "Cy plays on the other end. The line now ends in a 5 and a blank."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"left"}}""", "Of Ann's tiles, only the double 5 fits. A double lies across the line."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"right"}}""", "Bea plays the 4-0 on the blank."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[5],"to":{"name":"left"}}""", "Cy plays the 5-0, so there's a blank at that end again."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"right"}}""", "Ann's 6-4 fits the 4. It leaves a blank and a 6 open."),
    moved(1, """{"type":"flip","from":{"name":"boneyard"},"to":{"name":"hand","seat":1},"word":"Draw a tile"}""", "Bea has neither, so she has to draw a tile. Now everyone knows she has no 6s."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"left"}}""", "It's the double blank, so she can play it at once."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"left"}}""", "Cy's 2-0 makes that end a 2."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"left"}}""", "Ann hasn't forgotten: with the 6-2, she makes both ends a 6."),
    moved(1, """{"type":"flip","from":{"name":"boneyard"},"to":{"name":"hand","seat":1},"word":"Draw a tile"}""", "Bea still has none, and has to draw again."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"left"}}""", "She finds a 6 right away. But Ann has only three tiles left now, and Bea has five."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"left"}}""", "Cy's 4-3 goes on the 3, so that end is a 4 now."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"right"}}""", "Ann can't use the 4, but her 6-1 fits the other end."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"right"}}""", "Bea's 5-1 goes against Ann's 1."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"left"}}""", "Cy plays the 4-2. That makes this end a 2, which Ann can use."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"left"}}""", "She plays the double 2, and has a single tile left."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"right"}}""", "That one needs a 3 or a 1 to go against. Bea can't know that, and leaves a 3."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"left"}}""", "Cy even makes both ends a 3."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"left"},"most":1,"word":"Domino!"}""", "Her last tile wins Ann the hand, and the others' 21 dots as points. First to 100 wins."),
))
