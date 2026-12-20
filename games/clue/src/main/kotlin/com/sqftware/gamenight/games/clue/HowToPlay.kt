package com.sqftware.gamenight.games.clue

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PictureCard
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules) = listOf(
    Lesson("There has been a murder in the mansion. Be the first to work out who did it, in which room and with which weapon. A card for each is hidden, and the rest are dealt out."),
    Lesson(
        "On your turn, roll ${if (rules[Clue.diceOption] == 1) "the die" else "the dice"} and tap where to go. In the hallway you move exactly as far as you rolled, but you can go into a room with steps to spare. " +
            "You can't pass another player, or go back into the room you came from. From a corner room you can take the secret passage to the opposite corner instead.",
        title = "Moving",
        shows = walk,
    ),
    Lesson(
        "When you get to a room, suggest a suspect and a weapon. Their pieces are brought into that room. Then, starting on your left, the first player with any of the three cards has to show you one, and only you see which. " +
            "A card that you've seen can't be one of the hidden ones. If someone else's suggestion brings you into a room, you can make one there on your next turn instead of rolling.",
        title = "Suggesting",
        shows = suggestion,
    ),
    Lesson("Keep track in your notebook. It fills in the cards you've seen, which are faded when you suggest or accuse, and you can add marks of your own."),
    Lesson(
        "When you think you know what happened, accuse on your turn. If you're right, you win! If you're wrong, you're out, but you still have to show cards. If everyone is wrong, nobody wins.",
        title = "Accusing",
    ),
)

private val solution = listOf<ClueCard>(Suspect.PLUM, Weapon.WRENCH, Room.STUDY)
private val hands: List<List<ClueCard>> = listOf(listOf(Suspect.GREEN, Weapon.PIPE), listOf(Suspect.WHITE, Room.HALL, Room.KITCHEN), listOf(Suspect.PEACOCK, Weapon.ROPE, Room.LIBRARY))

/** Miss Scarlet's turn, with her [at] a room or a square of hallway, and every other suspect where they start. */
private fun scarlet(at: Square) = ClueState(solution, hands, Mansion.starts + (Suspect.SCARLET to at.pile), first = Seat(0), seed = 0, dice = listOf(2, 4))

private val walk: Illustration get() {
    val start = scarlet(Square(16, 21))
    val steps = start.dice.sum()
    val reached = Mansion.reach(start.spot, steps, taken = start.where.values.toSet() - start.spot)
    val view = Clue.view(start.copy(phase = Phase.Moving(start.spot, reached)), start.turn)

    return Illustration(
        listOf(Scene(view.part(14..23, 0..9), "With a $steps, Miss Scarlet can go to any green dot. She can go into the Lounge by its door, at the bottom left.", goes = reached)),
        "Miss Scarlet stands in the hallway beside the Lounge. With a $steps she can go to any square exactly $steps steps away, or go around to the door of the Lounge and in, which takes fewer.",
    )
}

private val suggestion: Illustration get() {
    val suggested = listOf<ClueCard>(Suspect.MUSTARD, Weapon.ROPE, Room.LOUNGE)
    val asked = scarlet(Square(16, 22)).copy(phase = Phase.Suggested, suggestion = Suggestion(suggested))
    val showing = generateSequence(asked, Clue::onward).last()
    val shower = (showing.phase as Phase.Showing).seat
    val shown = checkNotNull(Clue.choices(showing, shower).first().run { effect(move) }.onShow).card

    fun held(seat: Seat) = hands[seat.index].map { card -> card.card.takeIf { seat == shower && card == shown } }

    return Illustration(
        listOf(
            cards(suggested.map { it.card }, "You suggest Colonel Mustard, with the rope, in the Lounge."),
            cards(held(Seat(1)), "The player on your left has none of those cards."),
            cards(held(shower), "The next player has the rope, and lets only you see it."),
        ),
        "You suggest Colonel Mustard with the rope in the Lounge. The player on your left has none of those three cards. The next player has the rope, and shows it to you alone.",
    )
}

private fun cards(cards: List<PictureCard?>, caption: String) = Scene(laid(cards, PileLayout.ROW, PieceKind.PICTURE_CARD), caption)
