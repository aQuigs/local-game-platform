package com.sqftware.gamenight.games.werewolf

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A night and a day of a game of Werewolf, for a newcomer to watch. */
internal val recorded = Recording(seats = 6, seed = 216, still = 9, "Everyone peeks at their card. One of these six is a werewolf, and the rest are villagers.", listOf(
    moved(2, """{"type":"point","seat":3}""", "Cy is the werewolf. At night, Cy picks Dee to kill."),
    moved(0, """{"type":"point","seat":2}""", "Ann is the seer, and picks Cy, to find out in the morning if that's a werewolf."),
    moved(1, """{"type":"point","seat":0}""", "Bea is the doctor, and picks Ann to save, so Dee gets no help."),
    moved(3, """{"type":"point","seat":4}""", "The others have nothing to do, but pick someone too, so that nobody can tell."),
    moved(4, """{"type":"point","seat":5}""", ""),
    moved(5, """{"type":"point","seat":1}""", "In the morning, the card of whoever was killed is turned up."),
    moved(0, """{"type":"point","seat":2}""", "Now everyone talks. Ann says Cy is the werewolf, and accuses Cy."),
    moved(2, """{"type":"point","seat":0}""", "You can lie, of course: Cy says the werewolf is Ann."),
    moved(1, """{"type":"point","seat":2}""", "Bea believes Ann. Once two players accuse the same one, everyone votes."),
    moved(0, """{"type":"say","word":"Yes"}""", "Ann votes yes."),
    moved(2, """{"type":"say","word":"No"}""", "Cy votes no."),
    moved(1, """{"type":"say","word":"Yes"}""", "Bea votes yes."),
    moved(4, """{"type":"say","word":"No"}""", "Eve believes Cy, and votes no."),
    moved(5, """{"type":"say","word":"Yes"}""", "Finn votes yes: 3 to 2. Cy was the werewolf, so the village wins!"),
))
