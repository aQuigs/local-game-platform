package com.sqftware.gamenight.games.dicejiujitsu

import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules) = listOf(
    Lesson("Win all the dice. Everyone starts with the same ${rules[DiceJiuJitsu.diceOption]} odd dice in a hat."),
    Lesson(
        "In each bout, everyone picks a die in secret and then throws it. The higher number wins, and the winner takes the dice, which go to their graveyard. When your hat is empty, your graveyard goes into it.",
        title = "A bout",
        shows = shown(
            bout(Sort.TWENTY to "14", Sort.EIGHT to "6", "14 beats 6."),
            bout(Sort.LARGE_RED to "4", Sort.SMALL_YELLOW to "4", "If both dice have spots, the larger one wins a tie."),
            bout(Sort.TWELVE to "5", Sort.EIGHT to "5", "Any other tie is war."),
        ),
    ),
    Lesson(
        "With more than two players, whoever has the chip goes first: their die meets the next one clockwise, and the die that wins meets the next, all the way around. " +
            "The last die standing takes every die thrown in the bout, and the chip passes to the next player. When you have no dice left, you're out. The last player with dice wins.",
        title = "More players",
        shows = shown(chain(listOf(Sort.TWELVE to "9", Sort.EIGHT to "6", Sort.TWENTY to "17"), "9 beats 6, and then 17 beats 9.")),
    ),
    Lesson(
        (if (rules[DiceJiuJitsu.everyoneOption]) {
            "In a war, everyone throws another die, even if they had already lost the bout. Only these dice count, and the last one standing takes them all. If you've run out of dice to throw, you're out of the bout."
        } else {
            "In a war, the two of you each throw another die, and the higher one wins. If you've run out of dice to throw, you lose. " +
                "With more players, the winner goes on with the die that ${if (rules[DiceJiuJitsu.goesOnOption] == DiceJiuJitsu.WINNING) "won" else "tied"}."
        }) +
            (if (rules[DiceJiuJitsu.surrenderOption]) " Instead of throwing another die, you can surrender in secret, which puts you out of the bout. If that leaves nobody in it, everyone takes their own dice back." else "") +
            if (rules[DiceJiuJitsu.executionOption]) " Instead of taking the other players' dice from a bout with a war, its winner can execute them. Then they leave the game." else "",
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
            "With more players, you pick which player who lost the bout is the loser. When a jack has the graveyard thrown, a letter or a color counts as the lowest die.",
        title = "The card die",
        shows = shown(
            card("J", "Jack: the loser's graveyard is thrown, and you take the lowest die."),
            card("Q", "Queen: you both throw a die from the loser's hat, for a square-off."),
            card("K", "King: you pick the loser's next die, and then your own."),
        ),
    ),
    Lesson(
        "An ace beats any other card and, but not in a war, lets you swap hats or graveyards with the loser. If both dice are cards, the winner gets what both of them do. " +
            "With two aces, you each call what the dice in the other's hat will show, one die at a time, and keep those you get right.",
    ),
    Lesson(
        "After a queen wins, the loser's graveyard goes into their hat. You both pick a die from that hat, and whoever wins that throw gets both dice. Nobody else plays in it. If you both pick the only die of its kind, nobody gets it. " +
            "Whoever throws a letter throws another die too, and with a vowel so does the other player. " +
            "If the hat has only card dice, one is thrown. If it shows a queen, there is a square-off from the other player's hat instead. If not, nobody gets anything. " +
            if (rules[DiceJiuJitsu.cardsOption]) "Card dice only count as their number here." else "Card dice can't be picked here.",
        title = "A queen's square-off",
    ),
)

private fun shown(vararg scenes: Scene) = scenes.toList().captioned()

private fun bout(one: Pair<Sort, String>, other: Pair<Sort, String>, says: String) = chain(listOf(one, other), says)

/** These dice, as they show, thrown in turn from the first, each against the one that stands, with each that loses dimmed. */
private fun chain(shown: List<Pair<Sort, String>>, says: String): Scene {
    val dice = shown.mapIndexed { index, (sort, face) -> Thrown(sort, face, Seat(index)) }
    val faded = mutableSetOf<Int>()
    var stands = 0
    for (next in 1 until dice.size) {
        val winner = (verdict(dice[stands], dice[next], inSquareOff = false) as? Verdict.Won)?.die ?: continue
        if (winner == dice[next]) {
            faded += stands
            stands = next
        } else {
            faded += next
        }
    }

    val bout = PileView(PileId("bout"), "", PileLayout.ROW, dice.map { it.sort.showing(it.face) }, kind = PieceKind.DIE, faded = faded)
    val chip = PileView(PileId("chip"), "", PileLayout.STACK, listOf(DiceJiuJitsu.chip), kind = PieceKind.TOKEN).takeIf { dice.size > 2 }

    return Scene(TableView(listOfNotNull(chip, bout)), says)
}

private fun card(face: String, says: String) = Scene(laid(listOf(Sort.CARDS.showing(face)), kind = PieceKind.DIE), says)

private fun number(card: String) = Thrown(Sort.CARDS, card, Seat(0)).number
