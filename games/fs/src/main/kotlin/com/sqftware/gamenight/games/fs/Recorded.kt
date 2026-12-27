package com.sqftware.gamenight.games.fs

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of FS, with each kind of lie called and a set laid down, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 2361, still = 20, "It's Go Fish, but you may lie. Collect sets: all four cards of a rank.", listOf(
    moved(0, """{"type":"say","word":"aces"}""", "Ann holds three aces, so she wants the fourth."),
    moved(0, """{"type":"take","from":{"name":"hand","seat":1},"to":{"name":"hand","seat":0}}""", "She asks Bea for it."),
    moved(1, """{"type":"say","word":"Go fish"}""", "Bea says that she has none."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "So Ann has to go fishing. She draws a 3 from the deck."),
    moved(0, """{"type":"say","word":"I drew an ace"}""", "An ace would let her go again. So she lies, and says that she drew one."),
    moved(2, """{"type":"say","word":"FS on the draw"}""", "Cy doesn't believe it and calls FS, which means that it's a lie. Ann is caught."),
    moved(2, """{"type":"say","word":"Draw 2 cards","at":[{"name":"deck"}]}""", "Cy was right, and draws two cards for it. Ann's turn is over."),
    moved(1, """{"type":"say","word":"10s"}""", "Bea is next."),
    moved(1, """{"type":"take","from":{"name":"hand","seat":0},"to":{"name":"hand","seat":1}}""", "She asks Ann for 10s. Ann has two of them."),
    moved(0, """{"type":"say","word":"Go fish"}""", "Ann wants to keep them, so she lies and says that she has none."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea believes her, and goes fishing."),
    moved(1, """{"type":"say","word":"I didn't"}""", "Bea says that she didn't draw a 10, so her turn is over."),
    moved(2, """{"type":"say","word":"aces"}""", "Cy is next, and remembers that Ann asked for aces."),
    moved(2, """{"type":"take","from":{"name":"hand","seat":0},"to":{"name":"hand","seat":2}}""", "So Cy asks Ann for them. That's allowed even without an ace of your own."),
    moved(0, """{"type":"say","word":"FS on the ask"}""", "But Ann can call FS on that too. She has three aces, so she doubts that Cy has any."),
    moved(0, """{"type":"say","word":"Draw 2 cards","at":[{"name":"deck"}]}""", "She's right. Ann draws two cards, and Cy's turn is over."),
    moved(0, """{"type":"say","word":"10s"}""", "It's Ann's turn. Bea asked for 10s, so she probably has some."),
    moved(0, """{"type":"take","from":{"name":"hand","seat":1},"to":{"name":"hand","seat":0}}""", "Ann asks her for them."),
    moved(1, """{"type":"say","word":"Go fish"}""", "Bea says that she has none."),
    moved(0, """{"type":"say","word":"FS on the answer"}""", "Ann calls FS, and Bea is caught. She has two 10s."),
    moved(1, """{"type":"say","word":"Give two 10s"}""", "Bea has to give them to Ann."),
    moved(0, """{"type":"say","word":"Draw 2 cards","at":[{"name":"deck"}]}""", "Ann also draws a card for each of the two, and goes again."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0,4,10,11],"to":{"name":"laid","seat":0},"word":"Lay down"}""", "Now Ann has all four 10s, and lays down the set. It's worth 4 points."),
))
