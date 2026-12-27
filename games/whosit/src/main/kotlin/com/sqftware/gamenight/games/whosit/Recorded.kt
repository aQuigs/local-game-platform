package com.sqftware.gamenight.games.whosit

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A short game of Whosit? up to its guess, with a character who lies and is found out, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 25990, still = 16, "Everyone is secretly someone on the board. Ann is the Director, as only she can see.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"character","seat":2}}""", "To find out who Cy is, Ann plays a question: are you in a red room?"),
    moved(2, """{"type":"say","word":"Yes"}""", "Cy says yes, so she can ask again."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"character","seat":2}}""", "To see if that's true, she asks Cy about the blue room too."),
    moved(2, """{"type":"say","word":"Yes"}""", "Yes again! Nobody is in two rooms, so Cy lies. That's the Gangster or the Spy."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"character","seat":1}}""", "The Spy is in the red room and would have said no, so Cy is the Gangster. On to Bea."),
    moved(1, """{"type":"say","word":"No"}""", "Bea isn't a child. That was a no, so Ann's turn is over."),
    moved(0, """{"type":"say","word":"End turn"}""", ""),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"character","seat":0}}""", "Bea asks if Ann is in a gold room. She is, but the Director may answer as she likes."),
    moved(0, """{"type":"say","word":"No"}""", "So Ann says no, which ends Bea's turn."),
    moved(1, """{"type":"say","word":"End turn"}""", ""),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[6],"to":{"name":"character","seat":1}}""", "Cy asks Bea: are you wearing a tie or scarf?"),
    moved(1, """{"type":"say","word":"Yes"}""", "She is, and everyone hears it. It's written under her name as well."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"character","seat":1}}""", "A yes, so Cy asks her again: are you female?"),
    moved(1, """{"type":"say","word":"No"}""", "Bea says no, and that's the end of Cy's turn."),
    moved(2, """{"type":"say","word":"End turn"}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"character","seat":1}}""", "Ann asks Bea: do you smoke?"),
    moved(1, """{"type":"say","word":"Yes"}""", "Of all who don't lie, only the Detective smokes and wears a tie."),
    moved(0, """{"type":"say","word":"Guess"}""", "So Ann knows them both, and makes her guess."),
    moved(0, """{"type":"play","from":{"name":"DETECTIVE"},"positions":[0],"to":{"name":"character","seat":1},"word":"The Detective"}""", "Bea is the Detective."),
    moved(0, """{"type":"play","from":{"name":"GANGSTER"},"positions":[0],"to":{"name":"character","seat":2},"word":"The Gangster"}""", "And Cy is the Gangster. If Ann is right about everyone, she wins."),
    moved(1, """{"type":"play","from":{"name":"chip"},"positions":[0],"to":{"name":"yes"}}""", "The Answer Box goes around. Each secretly drops a chip in YES or in NO."),
    moved(2, """{"type":"play","from":{"name":"chip"},"positions":[0],"to":{"name":"yes"}}""", "Even someone who always lies has to be honest here."),
    moved(0, """{"type":"say","word":"Open the box","at":[{"name":"box"}]}""", "Both chips are in YES. Ann was right about everyone, and she wins!"),
))
