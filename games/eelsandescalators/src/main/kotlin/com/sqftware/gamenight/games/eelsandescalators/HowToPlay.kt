package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.games.eelsandescalators.EelsAndEscalators.clock
import com.sqftware.gamenight.games.eelsandescalators.EelsAndEscalators.exact
import com.sqftware.gamenight.games.eelsandescalators.EelsAndEscalators.long
import com.sqftware.gamenight.games.eelsandescalators.EelsAndEscalators.show
import com.sqftware.gamenight.games.eelsandescalators.EelsAndEscalators.threes
import com.sqftware.gamenight.games.eelsandescalators.EelsAndEscalators.youLose
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.NO_CLOCK
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val hasCards = !rules[show]

    return listOfNotNull(
        Lesson("Be the first to get to FINISH. " + if (rules[exact]) "You need the exact number. If you roll more than that, you go back that many spaces instead." else "You don't need the exact number."),
        Lesson(
            "First, players take turns laying ${if (rules[youLose]) "three" else "four"} Eels and three Escalators on the board, wherever they like. Both ends go on a square, with an Eel's tail closer to START than its mouth." +
                if (rules[long]) " One more Eel is longer than the others, and slides farther." else "",
            title = "Laying out the board",
        ),
        Lesson("Nothing happens if you only pass one, or stop at its other end. You ride one at a time: if it takes you to another, you stay there. Landing on someone's square does nothing either.", title = "Eels and Escalators", shows = rides),
        Lesson(
            "It lies with its tail on a square and its mouth beside it. If you stop at its tail, you're out" +
                if (hasCards) ", but not for good: on each of your turns, roll. If both dice show a picture, you come back at START with another character. No Eel's mouth may be closer to START." else ". The last player left wins too.",
            title = "The “You Lose” Eel", shows = losing,
        ).takeIf { rules[youLose] },
        Lesson("Roll both dice on your turn, then pick where to go.", title = "Your turn", shows = rolls(hasCards)),
        Lesson("Ride three Escalators in a row without sliding down an Eel between them, one on each of three turns or all in one, and you win at once.", title = "Es-Ca-La-Tors").takeIf { rules[threes] },
        Lesson(
            "If you stop on one of these, draw a card from its deck. After every round, everyone also draws a Bikini Bottom card. Most cards are secret and stay in your hand, up to ${EelsState.HAND} of them. Some are played as soon as they're drawn.",
            title = "Drawing cards", shows = draws,
        ).takeIf { hasCards },
        Lesson("Play a card whenever you like, even while others take their turns, but only one on your own turn. Put a card that is for someone on their character.", title = "Playing cards").takeIf { hasCards },
        Lesson(
            "When a card would hurt you, you can block it with a “HIYA!” card, or send it on to someone else if you're Patrick. " + when (val seconds = rules[clock]) {
                NO_CLOCK -> "The game waits until you do, or say OK."
                else -> "You have $seconds seconds to do that or say OK."
            },
            title = "Blocking",
        ).takeIf { hasCards },
        Lesson("Everyone gets a character, whose power works once in the game. It turns gray once it's used. Here are some of them.", title = "Characters", shows = characters).takeIf { hasCards },
        Lesson("Hold any card for a closer look. With more than $BOX players, the cards of two boxes are shuffled together.").takeIf { hasCards },
    )
}

private val me = Seat(0)

/** The board with only [these] on it and my pawn on [space], where I have just rolled. */
private fun example(vararg these: Laid, space: Int): EelsState =
    EelsAndEscalators.start(2, Rules.DEFAULT.with(show, true), seed = 1).run { copy(laid = these.toList(), toLay = emptyList(), turn = Turn(me, Phase.ROLLED)) }.with(me) { copy(space = space) }

/** The part of its two lowest rows that is from [left] on. */
private fun EelsState.lower(left: Int): TableView = seen(me).run { copy(piles = piles.filter { it.pieces.isNotEmpty() }) }.part(left..left + 129, 135..218)

/** Me going on to where I stop, and what comes of it by itself. */
private fun EelsState.stopping(on: Int, left: Int, says: String): Scene {
    val stopped = does(Answer(me, Act.Goes(me, on)))

    return Scene(stopped.lower(left), says, next = generateSequence(stopped, EelsAndEscalators::onward).last().lower(left))
}

private val rides: Illustration get() = listOf(
    example(Laid(Ride.FIRST_ESCALATOR, 3, 14), space = 2).stopping(on = 3, left = 54, "Stop at the foot of an Escalator, and you ride up it."),
    example(Laid(Ride.FIRST_EEL, 16, 6), space = 14).stopping(on = 16, left = 65, "Stop at an Eel's mouth, and you slide down to its tail."),
).captioned()

private val losing: Illustration get() = listOf(Scene(example(Laid(Ride.YOU_LOSE, 4), space = 4).lower(left = 84), "Stop here, and you're out.")).captioned()

private fun rolls(hasCards: Boolean): Illustration = listOf(
    Throw(Face.TWO, Face.THREE) to if (hasCards) "Two numbers: go that many spaces, ahead or back." else "Two numbers: go that many spaces ahead.",
    Throw(Face.EEL, Face.TWO) to if (hasCards) "A number and a picture: go by the number, or one space toward the nearest Eel or Escalator, whichever it shows." else "A number and a picture: go ahead by the number, or one space toward the nearest Eel or Escalator, whichever it shows.",
    Throw.TWO_ESCALATORS to "Two Escalators: go to the nearest one and ride up it.",
    Throw.TWO_EELS to "Two Eels: go to the nearest one and slide down it.",
    Throw(Face.EEL, Face.ESCALATOR) to if (hasCards) "One of each: draw a Bikini Bottom card, and then go one space ahead or back, or stay." else "One of each: you don't move.",
).map { (thrown, does) -> Scene(laid(thrown.pieces, kind = PieceKind.DIE), does) }.captioned()

private val draws: Illustration get() = listOf(13 to Pack.EELS, 12 to Pack.ESCALATORS, 16 to Pack.BIKINI_BOTTOM).map { (space, pack) ->
    val (x, y) = middle(space).let { it.x.toInt() / TENTHS to it.y.toInt() / TENTHS }
    val square = example(space = START).seen(me).part(x - 14..x + 13, y - 14..y + 13)

    Scene(square, "${pack.called} card", next = laid(listOf(null), kind = PieceKind.SLIP, deck = pack.deck))
}.captioned("What is printed on a square tells which card it is for.")

private val characters: Illustration get() = listOf(Sailor.SPONGEBOB, Sailor.PATRICK, Sailor.SANDY, Sailor.GARY).map { Scene(laid(listOf(it.card), deck = Deck.BIKINI_BOTTOMITES), "${it.title}: ${it.power}") }.captioned()
