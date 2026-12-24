package com.sqftware.gamenight.games.quiddler

import com.sqftware.gamenight.games.quiddler.Quiddler.BONUS
import com.sqftware.gamenight.games.quiddler.Quiddler.HANDS
import com.sqftware.gamenight.games.quiddler.Quiddler.bonusOption
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

private val you = Seat(0)

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Spell words with the cards in your hand. Whoever has the most points after $HANDS hands wins."),
    Lesson(
        "Draw the top card of the deck or of the discards, then discard one. The first hand is of three cards each, and every hand after that has one more. " +
            "Drag the cards in your hand to put them in any order, but keep your words to yourself until you can go out.",
        title = "Your turn",
    ),
    Lesson("Tap the cards in the order that spells the word, then Lay. A word takes two cards or more, and a card of two letters can't be split.", title = "Words", shows = word("QU I E T")),
    Lesson(
        "Once you've drawn, lay all your cards but one in words, then discard that one. Nobody sees your words until you do, and you can tap one to take it back. " +
            "Everyone else then has one more turn, to lay what words they can and discard a card.",
        title = "Going out",
        shows = goingOut(rules),
    ),
    Lesson(
        "The points on your cards in words count for you, and those on the cards you have left count against you. You can't score less than nothing. ${bonus(rules)}",
        title = "Scoring",
        shows = scores(rules),
    ),
)

private fun bonus(rules: Rules): String = when (Bonus.entries.getOrNull(rules[bonusOption])) {
    null -> "Then the longest word, by its letters, gets $BONUS points more, and so do the most words."
    Bonus.LONGEST -> "Then the longest word, by its letters, gets $BONUS points more."
    Bonus.MOST -> "Then the most words get $BONUS points more."
} + " If players tie for it, nobody gets any."

private fun word(letters: String): Illustration = cards(letters).let { word ->
    listOf(Scene(laid(word, deck = Quiddler.playedWith), "${word.spelled} is ${word.size} cards, and ${word.spelled.length} letters long.")).captioned()
}

private fun goingOut(rules: Rules) = listOf(Scene(holding("D O G H E J", rules).making(lay(you, 0, 1, 2)).making(lay(you, 0, 1, word = 1)).seen(), "DOG and HE are words, and the J is left to discard.")).captioned()

private fun scores(rules: Rules): Illustration = listOf("C A T" to "Y", "E A T" to "X").map { (word, left) ->
    val done = holding("$word Q $left", rules).copy(out = you).making(lay(you, 0, 1, 2)).making(discard(you, 0))
    val (counts, against) = cards(word).points to cards(left).points

    Scene(done.seen(), "$counts less $against ${if (counts < against) "is less than nothing, so" else "is"} ${with(Quiddler) { done.points(you) }}.")
}.captioned()

/** You alone, once you have drawn. */
private fun holding(letters: String, rules: Rules) = Quiddler.laidOut(listOf(cards(letters)), rules = rules).copy(hasDrawn = true)

private fun QuiddlerState.making(move: Move) = Quiddler.choices(this, you).single { it.move.covers(move) }.effect(move)

/** Your words, and then the cards you have left. */
private fun QuiddlerState.seen() = TableView(
    Quiddler.view(this, you).piles.filter { it.holder == you && it.pieces.isNotEmpty() }.map { it.copy(layout = PileLayout.ROW, glow = emptyMap()) },
    deck = Quiddler.playedWith,
)
