package com.sqftware.gamenight.games.battleship

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first shots of a game of Battleship, up to the first ship sunk, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 14, still = 22, "Each player hides five ships. Whoever sinks all of the other's first wins.", listOf(
    moved(0, """{"type":"say","word":"Shuffle"}""", "Ann puts her ships on her tray. They're two to five holes long."),
    moved(0, """{"type":"say","word":"Ready"}""", "She's ready. Bea puts hers down too, where Ann can't see them."),
    moved(1, """{"type":"say","word":"Shuffle"}""", ""),
    moved(1, """{"type":"say","word":"Ready"}""", ""),
    moved(0, """{"type":"play","from":{"name":"pegs","seat":0},"positions":[0],"to":{"name":"F6","seat":0}}""", "Ann goes first. She puts a peg in a hole near the middle, F6."),
    moved(0, """{"type":"say","word":"Fire at F6"}""", "She fires, and Bea has to say what it hit. A red peg is a hit."),
    moved(1, """{"type":"play","from":{"name":"pegs","seat":1},"positions":[0],"to":{"name":"C7","seat":1}}""", "Bea can't see Ann's ships either, so she has to guess too."),
    moved(1, """{"type":"say","word":"Fire at C7"}""", "She fires at C7 and misses. A white peg marks that."),
    moved(0, """{"type":"play","from":{"name":"pegs","seat":0},"positions":[0],"to":{"name":"E6","seat":0}}""", "Ships lie straight, so more of it is right beside F6. Ann tries the hole above."),
    moved(0, """{"type":"say","word":"Fire at E6"}""", "A miss. At least she knows that it isn't there."),
    moved(1, """{"type":"play","from":{"name":"pegs","seat":1},"positions":[0],"to":{"name":"G3","seat":1}}""", "Bea tries somewhere else."),
    moved(1, """{"type":"say","word":"Fire at G3"}""", "G3 is another miss."),
    moved(0, """{"type":"play","from":{"name":"pegs","seat":0},"positions":[0],"to":{"name":"F7","seat":0}}""", "Now Ann tries the hole to the right."),
    moved(0, """{"type":"say","word":"Fire at F7"}""", "Another hit. So the ship seems to lie across."),
    moved(1, """{"type":"play","from":{"name":"pegs","seat":1},"positions":[0],"to":{"name":"D9","seat":1}}""", "Bea guesses again."),
    moved(1, """{"type":"say","word":"Fire at D9"}""", "D9 is a hit. That's Ann's battleship, but Bea isn't told which ship it is."),
    moved(0, """{"type":"play","from":{"name":"pegs","seat":0},"positions":[0],"to":{"name":"F8","seat":0}}""", "Ann goes on along the row."),
    moved(0, """{"type":"say","word":"Fire at F8"}""", "That's three hits, and the ship still isn't sunk. It must be a longer one."),
    moved(1, """{"type":"play","from":{"name":"pegs","seat":1},"positions":[0],"to":{"name":"E9","seat":1}}""", "Bea goes on from her hit too."),
    moved(1, """{"type":"say","word":"Fire at E9"}""", "She hits the battleship again. Two of its four holes are left."),
    moved(0, """{"type":"play","from":{"name":"pegs","seat":0},"positions":[0],"to":{"name":"F9","seat":0}}""", "Ann fires at the next hole."),
    moved(0, """{"type":"say","word":"Fire at F9"}""", "That was its last hole. Once a ship is sunk, Bea has to say which: her battleship!"),
))
