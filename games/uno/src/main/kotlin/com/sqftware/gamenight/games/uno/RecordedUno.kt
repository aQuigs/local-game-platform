package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole hand of Uno with every special card but the wild +4, for a newcomer to watch. */
internal val recordedUno = Recording(seats = 3, seed = 8784, still = 19, "Everyone has 7 cards. The first to get rid of all of theirs wins.", listOf(
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"discard"},"word":"Play"}""", "The first card is a blue 2. Bea matches its color with a blue 5."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"discard"},"word":"Play"}""", "Cy matches the color too, with another blue 2."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"discard"},"word":"Play"}""", "So does Ann, with a blue 0."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[5],"to":{"name":"discard"},"word":"Play"}""", "The same number also goes. Bea plays a green 0, so now the color to match is green."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[0],"to":{"name":"discard"},"word":"Play"}""", "Cy plays a green 2."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"discard"},"word":"Play"}""", "Ann holds three green cards. She starts with the 6."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"discard"},"word":"Play"}""", "Bea plays a green 4."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"discard"},"word":"Play"}""", "Cy has a green 4 as well."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"discard"},"word":"Play"}""", "Ann plays her green 9."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"discard"},"word":"Play"}""", "Bea has the same card, and is down to three."),
    moved(2, """{"type":"say","word":"Draw","at":[{"name":"deck"}]}""", "If you can't play a card, you draw one, as Cy does here."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[4],"to":{"name":"discard"},"word":"Play"}""", "The card is green, so Cy may play it right away."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"discard"},"word":"Play"}""", "Ann's skip makes Bea miss a turn."),
    moved(2, """{"type":"say","word":"Draw","at":[{"name":"deck"}]}""", "Cy draws again. This card doesn't match, so Cy's turn is over."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[2],"to":{"name":"discard"},"word":"Play"}""", "Ann has no green cards left, but a wild goes on anything."),
    moved(0, """{"type":"say","word":"Red","color":"RED"}""", "She names the color to match next. She holds a red card, so she says red."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"discard"},"word":"Play"}""", "Bea has a red card too, the 8."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[3],"to":{"name":"discard"},"word":"Play"}""", "Cy plays a red 3."),
    moved(0, """{"type":"say","word":"Uno!"}""", "Ann has to say Uno as she goes down to one card, or she may have to draw 2."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"discard"},"word":"Play"}""", "Her reverse turns the order around: Cy goes next, and then Bea."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[2],"to":{"name":"discard"},"word":"Play"}""", "Before the reverse, this +2 would have hit Ann. Now Bea draws two cards and misses a turn."),
    moved(1, """{"type":"say","word":"Draw (2 to go)","at":[{"name":"deck"}]}""", ""),
    moved(1, """{"type":"say","word":"Draw (1 to go)","at":[{"name":"deck"}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"discard"},"word":"Play"}""", "A +2 goes on a +2 of any color. Ann is out of cards, and wins!"),
))
