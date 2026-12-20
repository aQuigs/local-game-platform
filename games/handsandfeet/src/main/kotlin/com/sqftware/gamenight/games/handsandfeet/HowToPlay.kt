package com.sqftware.gamenight.games.handsandfeet

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.EXACT
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.GRABBED
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.NEEDED
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.OUT
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.TAKEN
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet.minimums
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView

internal fun lessons(rules: Rules): List<Lesson> {
    val hasPartners = rules[HandsAndFeet.partnersOption]

    return listOf(
        Lesson("Score the most points over ${minimums.size} rounds, by laying your cards in books of one rank."),
        Lesson(
            if (hasPartners) "With 4 or 6 players, partners sit across from each other and share their books. With 2, 3 or 5, everyone plays alone." else "Everyone plays alone, and is a team of one.",
        ),
        Lesson(
            "Each round you get two stacks of 11 cards: your hand, which you play first, and then your foot. To get them, everyone grabs about $GRABBED cards off the draw pile. If you grab exactly $GRABBED, your team scores $EXACT.",
            title = "Your hand and foot",
        ),
        Lesson("If you empty your hand with a play, you pick up your foot and play on. If you empty it with a discard, you pick up your foot for your next turn. In your foot, keep a card to discard."),
        Lesson(
            "Build books of 3 to 7 cards of one rank. Jokers and twos are wild, and all other cards are naturals. A book needs at least two naturals, and its wilds can't outnumber them. Threes never go in books. " +
                "At 7 cards a book closes. It is clean if it has no wilds, and dirty if it has any. After that it takes more naturals, but no more wilds.",
            title = "Books",
            shows = books,
        ),
        Lesson(
            "On your turn, draw two cards, play if you like, and discard one. " +
                "Your team's first play each round has to lay down at least ${minimums.dropLast(1).joinToString()}, and ${minimums.last()} points in rounds 1 to ${minimums.size}, all in one turn. If you fall short, start over.",
            title = "Your turn",
        ),
        Lesson(
            "If you hold two naturals that match the top discard, you can pick up the top $TAKEN discards in place of drawing. Your pair and the top discard go in one book, and the other cards go in your hand. " +
                "A three on top blocks that, and a wild discard sends the whole pile under the draw pile.",
            title = "Picking up discards",
            shows = pickup,
        ),
        Lesson(
            "To go out, your team needs $NEEDED clean and $NEEDED dirty books. " + (if (hasPartners) "If you have a partner, ask \"Can I go out?\" and wait for a yes. " else "") + "Then discard your last card, which ends the round.",
            title = "Going out",
        ),
        Lesson(
            "Clean books score $CLEAN, dirty ones $DIRTY, unfinished ones what their cards are worth, and going out $OUT. Cards left in your hand and foot count against you, and a red three costs ${cards("3H").single().points}.",
            title = "Scoring",
        ),
    )
}

private val books get() = Illustration(
    listOf(book("8C 8D 8H 8S 8D 8C 8H"), book("KC KD KH KS KD 2S *H"), book("QC QD 2H 2C *S")),
    "Seven 8s are a clean book, worth $CLEAN points. Five kings with a two and a joker are a dirty book, worth $DIRTY. Two queens with two twos and a joker are no book, as they have more wild cards than naturals.",
)

private fun book(text: String): Scene {
    val book = Book(cards(text))
    val isAllowed = book.fault(atTurnStart = emptyList()) == null
    val says = when {
        !isAllowed -> "More wild cards than queens"
        book.isClean -> "Clean, with no wild cards: ${book.points} points"
        else -> "Dirty, with wild cards: ${book.points} points"
    }

    return Scene(fan(text), says, isAllowed = isAllowed)
}

private val pickup get() = Illustration(
    listOf(Scene(fan("9S 9C", "KH 4S JC 6D 9H"), "Match the top", next = fan("9S 9C 9H"))),
    "You hold the 9 of spades and the 9 of clubs, and the 9 of hearts is on top of the discards. The three 9s make a book.",
)

private fun fan(vararg piles: String) = TableView(piles.mapIndexed { index, text -> PileView(PileId("pile$index"), "Pile", PileLayout.FAN, cards(text)) })
