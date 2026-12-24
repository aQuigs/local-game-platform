package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val pairs = if (rules[MagicalAthlete.double] == 2) "With 2 players" else "With 2 or 3 players"
    val drafted = "Twice as many racers as there are players are laid out. Each player in turn takes one, and then each takes another in reverse order. The same is done once more, so that everyone has 4. $pairs, more are laid out, and everyone has 8."
    val track = when (rules[MagicalAthlete.tracks]) {
        MILD -> "Every race is on the Mild Mile."
        WILD -> "Every race is on the Wild Wilds."
        else -> "The first and third races are on the Mild Mile, and the second and fourth on the Wild Wilds."
    }

    return listOfNotNull(
        Lesson("Each player has a team of racers, each with a power of its own, and runs them in four races. Whoever has the most points after the fourth race wins, and those who tie share the win. To see who goes first, everyone rolls: it is whoever has the highest number that nobody else rolled."),
        if (rules[MagicalAthlete.drafts]) Lesson(drafted, "Draft") else Lesson("Everyone is dealt 4 racers. $pairs, everyone is dealt 8."),
        Lesson("Before each race, everyone picks one of their racers in secret, and all are shown at once. A racer runs in only one race. $pairs, everyone runs 2 racers at once, and moves both on their turn, in the order they like. $track Whoever did worst in a race goes first in the next.", "Picking a racer"),
        Lesson(
            "Roll the die, and your racer moves that many spaces. This is its main move. Any number of racers can share a space.",
            "Your turn",
            lined(Racer.MAGICIAN to 3, Racer.GENIUS to 5).let { race ->
                Illustration(listOf(race.scene(3..5, "Roll a 2", race.die(2)), race.moved(2).scene(3..5, "Move 2 spaces")), "Magician rolls a 2 and moves 2 spaces, to where Genius is.", inOrder = true)
            },
        ),
        Lesson(
            "Each racer's power is on its card: touch and hold a card to read it. Banana's trips any racer that passes it. The game does what a power always does, and asks you where you have a choice. " +
                "When several powers go off at once, whoever's turn it is comes first, and the others follow clockwise.",
            "Powers",
            lined(Racer.MAGICIAN to 3, Racer.BANANA to 4).let { race ->
                Illustration(listOf(race.scene(3..5, "Roll a 2", race.die(2)), race.moved(2).scene(3..5, "Banana's power", card(Racer.BANANA))), "Magician rolls a 2 and passes Banana, so it trips.", inOrder = true)
            },
        ),
        Lesson(
            "A racer that trips lies on its side. When it would next make a main move, it stands up instead.",
            "Tripping",
            lined(Racer.MAGICIAN to 6, isTripped = true).let { race -> Illustration(listOf(race.scene(5..7, "Tripped"), race.moved(2).scene(5..7, "Next turn")), "Magician lies on its side, and stands up on its next turn.", inOrder = true) },
        ),
        Lesson(
            "Some spaces do something to whoever stops there. An arrow moves you as many spaces as it says, and some point back. This happens before any power goes off.",
            "Wild Wilds",
            Illustration(listOf(1 to "Star: 1 point", 5 to "Rock: you trip", 7 to "Arrow: move on").map { (space, caption) -> lined(Racer.MAGICIAN to space - 1, track = Track.WILD_WILDS).scene(space - 1..space, caption) }, "A star gives 1 point, a rock trips you, and an arrow moves you on."),
        ).takeIf { rules[MagicalAthlete.tracks] != MILD },
        Lesson(
            "The first racer to cross the finish line wins gold and the second wins silver, and the race ends there. If only one racer is left, it takes the next place at once. Later races pay more.",
            "Prizes",
            Illustration(
                PRIZES.mapIndexed { race, prizes -> Scene(TableView(podium(prizes), board = trackOf(rules, race).board).part(PODIUM_ACROSS, PODIUM_DOWN), "Race ${race + 1}") },
                PRIZES.withIndex().joinToString(" ") { (race, won) -> "Race ${race + 1} pays ${won.first.points} and ${won.second.points}." },
            ),
        ),
    )
}

private val PODIUM_ACROSS = 0..28
private val PODIUM_DOWN = 17..34

/** These racers at their spaces, on the turn of the first of them. */
private fun lined(vararg at: Pair<Racer, Int>, track: Track = Track.MILD_MILE, isTripped: Boolean = false): Race {
    val runners = at.mapIndexed { id, (racer, space) -> Runner(id, Seat(id), racer, space = space, isTripped = isTripped, hasRun = true) }

    return Race(track, runners, bronze = runners.map { 0 }, seed = 0, turn = Turn(0, Stage.ROLLED))
}

/** What a roll of [face] comes to by the end of the turn. */
private fun Race.moved(face: Int): Race = generateSequence(after(Option(Pick.Roll(turn.up)) { using(Use(face)) })) { it.onward() }.takeWhile { it.turn.stage != Stage.CHOOSING }.last().copy(cause = null)

private fun Race.die(face: Int) = PileView(MagicalAthlete.die, "Die", PileLayout.ROW, listOf(dieOf(mover.seat, face)), kind = PieceKind.DIE)

private fun card(racer: Racer) = PileView(PileId("card"), racer.title, PileLayout.ROW, listOf(racer.card))

/** These [spaces] of the first row of the track, with whoever is there, and [beside] them. */
private fun Race.scene(spaces: IntRange, caption: String, beside: PileView? = null): Scene {
    val columns = (footOf(spaces.first).first - AROUND).toInt()..(footOf(spaces.last).first + AROUND).toInt()
    val part = TableView(tokens().values.toList(), deck = Deck.RACERS, board = track.board).part(columns, 0..UNDER)

    return Scene(part.copy(piles = part.piles + listOfNotNull(beside)), caption)
}

/** How far a racer's picture is from its feet on either side, and the line under the first row of the track. */
private const val AROUND = 9
private const val UNDER = 18
