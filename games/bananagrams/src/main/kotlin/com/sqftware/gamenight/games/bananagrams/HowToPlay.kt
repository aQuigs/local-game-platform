package com.sqftware.gamenight.games.bananagrams

import com.sqftware.gamenight.games.bananagrams.Bananagrams.dealt
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.LetterTile
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules) = listOf(
    Lesson("Use up all your letters in a crossword of your own before anyone else does. Everyone plays at once, so be quick!"),
    Lesson("You each start with ${dealt(4)} tiles, or ${dealt(5)} with five or six players, or ${dealt(7)} with more. The rest are the bunch. When everyone's ready, anyone calls Split! and all your tiles turn over."),
    Lesson(
        "Drag tiles onto the table to make words that read across or down and all join up. Move them around as often as you like.",
        title = "Making words",
        shows = Illustration(
            listOf(crossword("All joined", "APPLE", ".E...", ".A...", ".R..."), crossword("A loose word", "APPLE", ".....", "PEAR."), crossword("LR is no word", "APPLE", "PEAR.")),
            "APPLE across, with PEAR going down through its P, is right. PEAR can't lie apart from APPLE, since all your words have to join up. PEAR can't lie right under APPLE either, since that makes LR and other pairs of letters that are not words.",
        ),
    ),
    if (rules[Bananagrams.peelOption]) {
        Lesson(
            "When your last tile is down, call Peel! Everyone then takes another tile from the bunch, and so do you. Once there aren't enough left to go around, whoever uses up their tiles first calls Bananas! and wins. " +
                "If you play alone, the first ${dealt(1)} tiles are all you need to use.",
            title = "Peel!",
        )
    } else {
        Lesson("When your last tile is down, call Bananas! and you win.")
    },
    Lesson(
        "Stuck with a letter? Drag it to the bunch to dump it, and you get ${Bananagrams.DUMPED_FOR} others for it.",
        title = "Dumping a tile",
        shows = Illustration(
            listOf(Scene(laid(listOf(LetterTile('Q', points = 0)), kind = PieceKind.IVORY_TILE), next = laid("SEAT".take(Bananagrams.DUMPED_FOR).map { LetterTile(it, points = 0) }, kind = PieceKind.IVORY_TILE))),
            "Someone dumps a Q, and gets ${Bananagrams.DUMPED_FOR} other tiles for it.",
        ),
    ),
    Lesson(
        if (rules[Bananagrams.rottenOption]) {
            "Everyone looks at the winner's words. If one isn't in the dictionary, such as a name, that player is a rotten banana and out of the game. Their tiles go back in the bunch, and the others play on."
        } else {
            "Your words are checked whenever you call. If one isn't in the dictionary, such as a name, it's marked in red for you to change."
        },
        title = "Wrong words",
    ),
)

/** What a player has made, a row to a line, with a dot for a free square. */
private fun crossword(caption: String, vararg rows: String): Scene {
    val laid = rows.flatMapIndexed { down, row -> row.mapIndexedNotNull { across, letter -> if (letter == '.') null else Square(across + 1, -1 - down) to LetterTile(letter, points = 0) } }.toMap()
    val grid = Grid().with(laid)
    val state = BananagramsState(Rules.DEFAULT, listOf(Hand(emptyList(), grid)), bunch = emptyList(), isSplit = true)

    return Scene(Bananagrams.view(state, Seat(0)).part(1..5, 1..4), caption, isAllowed = grid.isJoined && grid.wrong.isEmpty())
}
