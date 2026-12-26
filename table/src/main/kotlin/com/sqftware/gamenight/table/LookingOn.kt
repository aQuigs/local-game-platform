package com.sqftware.gamenight.table

/** Says that a player has seen enough of another's cards. */
val backToYours = Move.Say("Back to your cards")

/**
 * What lets [seat] look at another's cards in place of its own, in a game where each of the [players] has a table to themselves, and go back from
 * those of [watched], if it looks at any now. A [look] is the state that comes of it, with null for a look at its own.
 */
fun <S> looks(players: Int, seat: Seat, watched: Seat?, look: (at: Seat?) -> S): List<Choice<S>> =
    (seats(players) - setOfNotNull(seat, watched)).map { other -> Move.Point(other).then { look(other) } } + listOfNotNull(backToYours.then { look(null) }.takeIf { watched != null })

/** What it is told meanwhile. */
fun lookingAt(watched: Seat) = Notice("These are ${watched.named}'s cards")
