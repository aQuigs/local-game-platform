package com.sqftware.gamenight.games.clue

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A short game of Clue up to its solution, by what the others can't show, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 1164, still = 6, "Who did it, where, and with what? A card for each is hidden, and the rest are dealt out.", listOf(
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann is Miss Scarlet. She rolls 9, and wants to get to a room."),
    moved(0, """{"type":"play","from":{"name":"q25"},"positions":[0],"to":{"name":"LOUNGE"}}""", "The Lounge is close enough. In a room, she suggests who did it there, and with what."),
    moved(0, """{"type":"take","from":{"name":"pick PLUM"},"to":{"name":"picked"}}""", "She picks Professor Plum. She doesn't have that card, so it could be him."),
    moved(0, """{"type":"take","from":{"name":"pick REVOLVER"},"to":{"name":"picked"}}""", "She doesn't have the Revolver either."),
    moved(0, """{"type":"say","word":"Suggest"}""", "The others are asked in turn for one of the three cards. Bea has none, but Cy does."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"shown"}}""", "Cy shows the Lounge, and only Ann sees it. So it didn't happen there."),
    moved(0, """{"type":"say","word":"End turn"}""", "She also knows now that Bea has neither Professor Plum nor the Revolver."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea is Colonel Mustard. She rolls 10."),
    moved(1, """{"type":"play","from":{"name":"x18"},"positions":[0],"to":{"name":"DINING_ROOM"}}""", "She goes into the Dining Room, and picks what to suggest."),
    moved(1, """{"type":"take","from":{"name":"pick PLUM"},"to":{"name":"picked"}}""", ""),
    moved(1, """{"type":"take","from":{"name":"pick REVOLVER"},"to":{"name":"picked"}}""", ""),
    moved(1, """{"type":"say","word":"Suggest"}""", "It's Professor Plum and the Revolver again. This time, Cy has none of the three."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"shown"}}""", "Ann has the Dining Room, so she has to show it to Bea."),
    moved(1, """{"type":"say","word":"End turn"}""", "So nobody has Professor Plum or the Revolver. Ann is sure that both are hidden."),
    moved(2, """{"type":"roll","pile":{"name":"dice"}}""", "Cy is Mrs. White, and rolls 10."),
    moved(2, """{"type":"play","from":{"name":"o1"},"positions":[0],"to":{"name":"q9"}}""", "Cy stops in the hallway, so there's no suggestion this turn."),
    moved(2, """{"type":"say","word":"End turn"}""", ""),
    moved(0, """{"type":"say","word":"Secret passage"}""", "Ann only needs the room now. A secret passage takes her to the Conservatory."),
    moved(0, """{"type":"take","from":{"name":"pick PLUM"},"to":{"name":"picked"}}""", "She suggests the same two again, to find out about this room."),
    moved(0, """{"type":"take","from":{"name":"pick REVOLVER"},"to":{"name":"picked"}}""", ""),
    moved(0, """{"type":"say","word":"Suggest"}""", "Whoever has the Conservatory would have to show it now. But nobody does!"),
    moved(0, """{"type":"say","word":"Accuse"}""", "So Ann accuses. If she were wrong, she'd be out, but now she knows."),
    moved(0, """{"type":"take","from":{"name":"pick PLUM"},"to":{"name":"picked"}}""", "It was Professor Plum, with the Revolver, in the Conservatory."),
    moved(0, """{"type":"take","from":{"name":"pick REVOLVER"},"to":{"name":"picked"}}""", ""),
    moved(0, """{"type":"take","from":{"name":"pick CONSERVATORY"},"to":{"name":"picked"}}""", ""),
    moved(0, """{"type":"say","word":"Accuse"}""", "The hidden cards say the same. Ann has solved it, and wins!"),
))
