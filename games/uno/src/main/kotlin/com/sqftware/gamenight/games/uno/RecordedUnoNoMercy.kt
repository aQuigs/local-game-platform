package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole hand of Uno No Mercy that its draw cards and a Discard All decide, for a newcomer to watch. */
internal val recordedUnoNoMercy = Recording(seats = 3, seed = 4428, still = 5, "Everyone has 7 cards. The first to get rid of all of theirs wins.", listOf(
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"discard"},"word":"Play"}""", "The first card is a yellow 5. Cy matches its color with a yellow 6."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"discard"},"word":"Play"}""", "Ann matches it too. Her skip makes Bea miss a turn."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"discard"},"word":"Play"}""", "Cy's wild goes on anything. It turns the order around, and Bea now has to draw 4."),
    moved(2, """{"type":"say","word":"Green","color":"GREEN"}""", "Cy also names the color to match next: green."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"discard"},"word":"Play"}""", "But Bea adds a +4 of her own. Now it's Ann who has to draw, and all 8 of them!"),
    moved(0, """{"type":"say","word":"Draw (8 to go)","at":[{"name":"deck"}]}""", "Only a draw card of 4 or more could pass it on. Ann has none, so she draws."),
    moved(0, """{"type":"say","word":"Draw (7 to go)","at":[{"name":"deck"}]}""", ""),
    moved(0, """{"type":"say","word":"Draw (6 to go)","at":[{"name":"deck"}]}""", ""),
    moved(0, """{"type":"say","word":"Draw (5 to go)","at":[{"name":"deck"}]}""", ""),
    moved(0, """{"type":"say","word":"Draw (4 to go)","at":[{"name":"deck"}]}""", ""),
    moved(0, """{"type":"say","word":"Draw (3 to go)","at":[{"name":"deck"}]}""", ""),
    moved(0, """{"type":"say","word":"Draw (2 to go)","at":[{"name":"deck"}]}""", ""),
    moved(0, """{"type":"say","word":"Draw (1 to go)","at":[{"name":"deck"}]}""", "Ann holds 14 cards now. If she ever has 25, she's out of the game."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"discard"},"word":"Play"}""", "Cy plays another wild. This one makes the next player draw 6, and that's Bea."),
    moved(2, """{"type":"say","word":"Green","color":"GREEN"}""", "Cy names green again."),
    moved(1, """{"type":"say","word":"Draw (6 to go)","at":[{"name":"deck"}]}""", "Bea adds nothing this time, so she draws 6 cards and misses her turn."),
    moved(1, """{"type":"say","word":"Draw (5 to go)","at":[{"name":"deck"}]}""", ""),
    moved(1, """{"type":"say","word":"Draw (4 to go)","at":[{"name":"deck"}]}""", ""),
    moved(1, """{"type":"say","word":"Draw (3 to go)","at":[{"name":"deck"}]}""", ""),
    moved(1, """{"type":"say","word":"Draw (2 to go)","at":[{"name":"deck"}]}""", ""),
    moved(1, """{"type":"say","word":"Draw (1 to go)","at":[{"name":"deck"}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"discard"},"word":"Play"}""", "Ann plays Discard All, which takes every other green card in her hand along."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"discard"},"word":"Play"}""", "Cy has one too, and only green cards left. They all go at once, and Cy wins!"),
))
