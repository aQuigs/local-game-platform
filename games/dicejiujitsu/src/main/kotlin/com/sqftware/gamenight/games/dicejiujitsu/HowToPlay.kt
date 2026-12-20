package com.sqftware.gamenight.games.dicejiujitsu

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
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules) = listOf(
    Lesson("Win all the dice. You each start with the same ${rules[DiceJiuJitsu.diceOption]} odd dice in a hat."),
    Lesson(
        "In each bout, you both pick a die in secret and then throw them. The higher number wins both dice, which go to the winner's graveyard. When your hat is empty, your graveyard goes into it.",
        title = "A bout",
        shows = shown(
            bout(Sort.TWENTY to "14", Sort.EIGHT to "6", "14 beats 6."),
            bout(Sort.LARGE_RED to "4", Sort.SMALL_YELLOW to "4", "If both dice have spots, the larger one wins a tie."),
            bout(Sort.TWELVE to "5", Sort.EIGHT to "5", "Any other tie is war."),
        ),
    ),
    Lesson(
        "In a war, you each throw another die, and the winner takes all the dice that were thrown. If a player has run out of dice to throw, the other wins." +
            if (rules[DiceJiuJitsu.executionOption]) " Instead of taking the other player's dice from a war, the winner can execute them. Then they leave the game." else "",
        title = "War",
    ),
    Lesson(
        "One die shows colors. A color counts as 0, but it beats the highest face of another die. If it's the color of the other die, it's war. An orange die counts as red, and a purple one as blue.",
        title = "The color die",
        shows = shown(
            bout(Sort.EIGHT to "3", Sort.COLORS to "green", "Green counts as 0, so 3 beats it."),
            bout(Sort.COLORS to "yellow", Sort.TWELVE to "12", "12 is this die's highest face, so yellow beats it."),
            bout(Sort.COLORS to "blue", Sort.EIGHT to "5", "Blue thrown against a blue die is war."),
        ),
    ),
    Lesson(
        "One die shows letters. A consonant beats dice with spots and the doubling cube, and loses to the rest. With a vowel, you throw another die against the same one, and the winner takes them all. A vowel beats a consonant.",
        title = "The letter die",
        shows = shown(
            bout(Sort.LETTERS to "S", Sort.LARGE_RED to "6", "A consonant beats any die with spots."),
            bout(Sort.LETTERS to "T", Sort.DOUBLING to "64", "It beats the doubling cube too."),
            bout(Sort.TWENTY to "2", Sort.LETTERS to "S", "It loses to every other die."),
            bout(Sort.LETTERS to "A", Sort.TWENTY to "17", "With a vowel, you throw another die."),
            bout(Sort.LETTERS to "E", Sort.LETTERS to "T", "A vowel beats a consonant."),
        ),
    ),
    Lesson(
        "On a card die, an ace is ${number("A")}, a jack ${number("J")}, a queen ${number("Q")} and a king ${number("K")}. If a jack, queen or king wins, but not in a war, it also does what is shown here. " +
            "When a jack has the graveyard thrown, a letter or a color counts as the lowest die.",
        title = "The card die",
        shows = shown(
            card("J", "Jack: the loser's graveyard is thrown, and you take the lowest die."),
            card("Q", "Queen: you both throw a die from the loser's hat, for a square-off."),
            card("K", "King: you pick the loser's next die, and then your own."),
        ),
    ),
    Lesson(
        "An ace beats any other card, and lets you swap hats or graveyards with the other player. If both dice are cards, the winner gets what both of them do. " +
            "With two aces, you each call what the dice in the other's hat will show, one die at a time, and keep those you get right.",
    ),
    Lesson(
        "After a queen wins, the loser's graveyard goes into their hat. You both pick a die from that hat, and whoever wins that throw gets both dice. If you both pick the only die of its kind, nobody gets it. " +
            "Whoever throws a letter throws another die too, and with a vowel so does the other player. " +
            "If the hat has only card dice, one is thrown. If it shows a queen, there is a square-off from the other player's hat instead. If not, nobody gets anything. " +
            if (rules[DiceJiuJitsu.cardsOption]) "Card dice only count as their number here." else "Card dice can't be picked here.",
        title = "A queen's square-off",
    ),
)

private fun shown(vararg scenes: Scene) = Illustration(scenes.toList(), scenes.joinToString(" ") { it.caption })

/** These dice, as they show, thrown against each other, with the one that loses dimmed. */
private fun bout(one: Pair<Sort, String>, other: Pair<Sort, String>, says: String): Scene {
    val dice = listOf(one, other).mapIndexed { index, (sort, face) -> Thrown(sort, face, Seat(index)) }
    val winner = (verdict(dice[0], dice[1], inSquareOff = false) as? Verdict.Won)?.die
    val faded = if (winner == null) emptySet() else setOf(1 - dice.indexOf(winner))

    return Scene(TableView(listOf(PileView(PileId("bout"), "", PileLayout.ROW, dice.map { it.sort.showing(it.face) }, kind = PieceKind.DIE, faded = faded))), says)
}

private fun card(face: String, says: String) = Scene(laid(listOf(Sort.CARDS.showing(face)), kind = PieceKind.DIE), says)

private fun number(card: String) = Thrown(Sort.CARDS, card, Seat(0)).number
