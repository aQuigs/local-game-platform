package com.sqftware.gamenight.table

/** Says that a player has seen enough of another's cards. */
val backToYours = Move.Say("Back to your cards")

/**
 * What lets [seat] look at another's cards in place of its own, in a game where each of the [players] has a table to themselves, and go [back] from
 * those of [watched], if it looks at any now. A [look] is the state that comes of it, with null for a look at its own. Only by [backToYours] does
 * a screen know that whoever looks around in their own turn is not to be told of it again.
 */
fun <S> looks(players: Int, seat: Seat, watched: Seat?, back: Move = backToYours, look: (at: Seat?) -> S): List<Choice<S>> =
    (seats(players) - setOfNotNull(seat, watched)).map { other -> Move.Point(other).then { look(other) } } + listOfNotNull(back.then { look(null) }.takeIf { watched != null })

/** What it is told meanwhile. */
fun lookingAt(watched: Seat) = Notice("These are ${watched.named}'s cards")

/** What someone without a seat is shown of such a game, where every seat alike is shown [alike]: nobody's table, but what is [said] to everyone. */
fun watchedApart(alike: TableView, said: Notice?) = TableView(emptyList(), said ?: Notice("Everyone is looking at their own screen"), alike.facts, ticks = alike.ticks)
