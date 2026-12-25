package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.Token as TokenPiece

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson(
        "The world ends in 15 minutes. You all build one rocket, the Project, but at the end only the players with the most Influence get a seat on it. They win, and everyone else is doomed. " +
            "Whoever turns the hourglass first goes first. Its sand is the only clock you get.",
        shows = listOf(
            Scene(project(DoomedState.FIRST_SEAT), "${DoomedState.FIRST_SEAT} Resources make one seat."),
            Scene(project(DoomedState.FIRST_SEAT + DoomedState.EACH_SEAT), "Each ${DoomedState.EACH_SEAT} more make another."),
        ).captioned(),
    ),
    Lesson(
        "Each round starts with one action from every player in turn. Touch the action, and then the player it is done to, if it needs one. A nuke takes a few seconds to land. Whoever is eliminated loses everything and is out of the game.",
        title = "1. Take an action",
        shows = listOf(Scene(actions(), "The colored action is the one your civilization does better than the others.")).captioned(),
    ),
    Lesson("Civilizations are dealt at random.", title = "Civilizations", shows = Civilization.entries.map { Scene(card(it), it.does) }.captioned()),
    Lesson(
        "Then everyone at once may give Resources to the Project, as often as they like, but nobody gets any back. It ends once nobody has given for a few seconds. " +
            "Whoever gave the most gets the 1st Player Coin, 1 Influence and the next event. If several did, everyone points at who should.",
        title = "2. Contribute to the Project",
    ),
    Lesson(
        "What an event says goes over the rules. You may bargain, beg and threaten as much as you like. After it, the next round starts with whoever has the coin.",
        title = "3. Draw an event",
        shows = listOf(
            Scene(laid(listOf(Event.UNITED_FRONT.face), deck = Deck.DOOM), "Read a light one aloud, then do what it says."),
            Scene(laid(listOf(Event.BALANCE_OF_POWER.face), deck = Deck.DOOM), "Read a dark one in silence, by peeking at it, and play it when it says you may."),
        ).captioned(),
    ),
    Lesson("Votes are cast by pointing at a player, all at once. If someone takes too long to decide anything, count to ten: if they haven't by then, they are eliminated.", title = "Votes and slowpokes"),
    Lesson(
        "Once the sand has run out, only the event under way is finished. The seats go to whoever has the most Influence, then the most Resources, and then to whoever wins a vote. With seats for everyone, everyone wins.",
        title = "The rocket leaves",
    ),
    Lesson(
        "Some events are played in the room, out loud and with your hands, and the app asks how it went. Some forbid a word or a gesture for the rest of the game: when you catch someone, touch that event and then the player. " +
            "The house rule for this leaves those events out, for when you are not all in one room.",
        title = "In the room",
    ).takeIf { rules[WereDoomed.inRoom] },
)

private val Civilization.does get() = when (this) {
    Civilization.AUTOCRACY -> "An Autocracy nukes for 5 Resources, not 8."
    Civilization.DEMOCRACY -> "A Democracy invades without paying Influence."
    Civilization.CORPORATOCRACY -> "A Corporatocracy propagandizes without paying Resources."
    Civilization.THEOCRACY -> "A Theocracy indoctrinates 2 Influence, not 1."
    Civilization.TECHNOCRACY -> "A Technocracy produces 3 Resources, not 2. It needs 5 players."
}

private fun key(name: String, piece: TokenPiece, across: Int, down: Int, row: Int = 0) =
    PileView(PileId(name), "", PileLayout.STACK, listOf(piece), bare(0, row * down, across, down), kind = PieceKind.KEY)

private fun card(civilization: Civilization) = TableView(listOf(key("card", civilization.card, across = 12, down = 7)))

private fun actions() = TableView(Action.entries.map { key(it.does, it.row(Civilization.TECHNOCRACY), across = 108, down = 10, row = it.ordinal) })

/** The box with so many Resources in it, and nothing where a card could be, since only a card makes the cells of a board as tall as they are on the table. */
private fun project(many: Int): TableView {
    val table = TableView(WereDoomed.start(4, Rules.DEFAULT, seed = 1).copy(project = many).middle(Seat(0))).part(0..77, 0..40)

    return table.copy(piles = table.piles + PileView(PileId("card"), "", PileLayout.STACK, emptyList(), bare(0, 0, 1, 1)))
}
