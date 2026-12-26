package com.sqftware.gamenight.games.balderdash

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.WordCard
import com.sqftware.gamenight.table.WordLine
import com.sqftware.gamenight.table.stock
import kotlinx.serialization.Serializable

/** What a card asks, in the order that it lists them and the die numbers them, each in the [color] of its heading there. */
enum class Category(val title: String, val question: String, val color: Dye) {
    WORDS("Weird Words", "What is this definition?", Dye.YELLOW),
    PEOPLE("Peculiar People", "Who is this person?", Dye.GREEN),
    INITIALS("Incredible Initials", "What does this stand for?", Dye.BLUE),
    MOVIES("Marvelous Movies", "What is this movie about?", Dye.PURPLE),
    LAWS("Laughable Laws", "What is this law?", Dye.ORANGE),
    ;

    val word get() = title.substringAfter(' ')
}

/** What the Dasher reads out, and the real [answer] on the back of the card, written as a player could have typed it. */
@Serializable
data class Clue(val asks: String, val answer: String)

/** A clue of each [Category], in their order. */
@Serializable
data class ClueCard(val clues: List<Clue>) {
    operator fun get(category: Category) = clues[category.ordinal]

    /** What tells it from the others, from one version of the app to the next. */
    val line get() = clues.first().asks

    /** Its side that has the clues, with the one that is read, if it is chosen yet. */
    fun front(read: Category?) = WordCard(Category.entries.map { WordLine(it.title, it.color, get(it).asks) }, read?.ordinal ?: -1)
}

internal object Cards {
    /** Written for this game: a card is five lines of `clue | answer`, with a blank one after it. */
    val all: List<ClueCard> by lazy {
        stock("balderdash/cards.txt").filter { it.isNotBlank() }.chunked(Category.entries.size) { lines ->
            ClueCard(lines.map { line -> line.split(" | ").let { (asks, answer) -> Clue(asks, answer) } })
        }
    }
}
