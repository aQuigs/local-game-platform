package com.sqftware.gamenight.games.balderdash

import com.sqftware.gamenight.games.balderdash.Balderdash.CLOSE
import com.sqftware.gamenight.games.balderdash.Balderdash.FOUND
import com.sqftware.gamenight.games.balderdash.Balderdash.STUMPED
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.replayed

internal val howToPlay = listOf(
    Lesson("Make up answers to odd questions that fool the others, and find the real answers yourself. The first mover to reach Finish wins."),
    Lesson(
        "Each round, one player is the Dasher. The Dasher rolls the die to choose one of the five questions on a card: Weird Words, Peculiar People, Incredible Initials, Marvelous Movies or Laughable Laws. On a 6, the Dasher chooses.",
        title = "The question",
        shows = question,
    ),
    Lesson(
        "Everyone but the Dasher makes up an answer that the others will take for the real one, as silly or as serious as you like. Answers that are much the same are read out once, for all who wrote them.",
        title = "Your answer",
    ),
    Lesson(
        "The Dasher sees the real answer, and sets aside any answer that is much the same as it. Whoever wrote that answer gets $CLOSE points and sits out the vote. If two or more players did, they each get $CLOSE and the round starts again with a new card.",
        title = "Too close to the real answer",
    ),
    Lesson(
        "The answers are mixed with the real one, and each player votes in turn for the one they think is real. You get $FOUND points if you find the real answer, and a point for each player who votes for yours. " +
            "You may vote for your own answer, but it earns you nothing. If nobody finds the real answer, the Dasher gets $STUMPED points. Then your mover goes a space for each point, starting from the Dasher's left.",
        title = "The vote",
        shows = votes,
    ),
)

private val round get() = checkNotNull(Balderdash.replayed(recorded)).map { it.first.match.state }

private val question: Illustration get() = round.first { it.stage == Stage.WRITE }.run {
    val card = checkNotNull(Balderdash.view(this, Seat(0)).pile(Balderdash.drawnCard))
    val title = checkNotNull(category).title

    Illustration(
        listOf(Scene(TableView(laid(listOf(Die(face)), kind = PieceKind.DIE).piles + card, deck = Deck.CLUES), "A $face asks for $title, line $face of the card.")),
        "A card has five questions, one under another. The die shows a $face, which asks for line $face of the card, $title: “${clue.asks}.”",
    )
}

private val votes: Illustration get() = round.last().run {
    Illustration(
        listOf(Scene(TableView(listOfNotNull(Balderdash.view(this, Seat(0)).pile(Balderdash.papers))), "What's ${clue.asks}?")),
        "Four answers say what “${clue.asks}” means. Two players voted for one that another player made up, who gets a point for each of them. One player voted for the real answer, and gets $FOUND points.",
    )
}
