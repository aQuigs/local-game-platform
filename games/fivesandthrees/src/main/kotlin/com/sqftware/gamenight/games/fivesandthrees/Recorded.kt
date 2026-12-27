package com.sqftware.gamenight.games.fivesandthrees

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** One hand of Fives and Threes, in which Ann makes 15, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 1542, still = 11, "Score when the two ends of the line add up to a multiple of 5 or 3. The first to 61 wins.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"start"}}""", "Any tile can start. Ann's double 3 makes 6, which is two threes, for 2 points."),
    moved(0, """{"type":"say","word":"Peg 2","at":[{"name":"board"}]}""", "She counts them with her red pegs on the board."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"left"}}""", "Bea adds the 3-0, 3 against 3. The blank and the double 3 still make 6: 2 points."),
    moved(1, """{"type":"say","word":"Peg 2","at":[{"name":"board"}]}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"right"}}""", "Cy covers the double's other side with the 6-3. A blank and a 6 make 6 as well."),
    moved(2, """{"type":"say","word":"Peg 2","at":[{"name":"board"}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"left"}}""", "With Ann's 6-0, both ends are a 6. They make 12: four threes, for 4 points."),
    moved(0, """{"type":"say","word":"Peg 4","at":[{"name":"board"}]}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"left"}}""", "Bea's 6-2 makes 8. That's no multiple of 5 or 3, so it scores nothing."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"right"}}""", "A double counts both halves, so Cy's double 6 and the 2 make 14. Nothing again."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"left"}}""", "Ann turns the 2 into a 3. That makes 15: three fives and five threes, for 8 points!"),
    moved(0, """{"type":"say","word":"Peg 8","at":[{"name":"board"}]}""", "No other total scores as much, so everyone hopes to make 15."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[2],"to":{"name":"left"}}""", "Bea's 3-4 makes 16, for nothing."),
    moved(2, """{"type":"say","word":"Knock"}""", "Cy has no 4 and no 6, and knocks to pass. Nobody draws tiles in this game."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"right"}}""", "Ann covers the double 6 with her 6-1. A 4 and a 1 make 5: one five, for 1 point."),
    moved(0, """{"type":"say","word":"Peg 1","at":[{"name":"board"}]}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"right"}}""", "Bea's 1-3 makes 7."),
    moved(2, """{"type":"say","word":"Knock"}""", "Cy has to knock again."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"left"},"most":1,"word":"Domino!"}""", "Ann's last tile makes 5, for 1 point. Going out is worth another."),
    moved(0, """{"type":"say","word":"Peg 2","at":[{"name":"board"}]}""", "The hand is over, and Ann has 17. They deal again until someone has exactly 61."),
))
