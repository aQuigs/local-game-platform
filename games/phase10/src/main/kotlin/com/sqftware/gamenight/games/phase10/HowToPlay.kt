package com.sqftware.gamenight.games.phase10

import com.sqftware.gamenight.cards.shuffledTogether
import com.sqftware.gamenight.games.phase10.Phase10.decks
import com.sqftware.gamenight.games.phase10.Phase10.phases
import com.sqftware.gamenight.games.phase10.Phase10.phasesOption
import com.sqftware.gamenight.games.phase10.Phase10.points
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

private val wild = ColorCard(CardSign.WILD)
private val skip = ColorCard(CardSign.SKIP)

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Be the first to make all ${rules[phasesOption]} phases, in order. You can make one each hand. If you don't, you try for it again in the next.${shuffledTogether(rules[decks])}"),
    Lesson(
        "A set is cards of one number. A run is cards in a row, in any colors. A wild is any card you like, but your phase needs at least one card that isn't wild, and so does a run. " +
            "At the end of a run, a wild goes on the high end if it can, and then you can put it on the low end instead.",
        title = "Making a phase",
        shows = parts(rules),
    ),
    Lesson("Start your turn by drawing from the deck or taking the top discard. End it by discarding a card.", title = "Your turn"),
    Lesson(
        "Once you hold your whole phase, lay it: pick the cards for each set or run, and lay them in its place. " +
            "From then on you can also hit, which is to add cards to any phase on the table, yours or not.",
    ),
    Lesson(
        "To discard a skip, pick it and tap another player's cards. They miss their next turn, and can't be skipped again until they've had one. Nobody can take a skip from the discards.",
        title = "Skips",
    ),
    Lesson(
        "The hand ends when someone has no cards left. The others get points for each card they still hold, and points are bad. " +
            ranges.joinToString(", and ", "Numbers ", ".") { "from ${it.first().number} to ${it.last().number} count ${it.first().points}" },
        title = "Points",
        shows = worths,
    ),
    Lesson(
        "If two players make the last phase in the same hand, the one with fewer points wins. If they're tied, they play that phase again, and the first to go out wins.",
    ),
)

/** Each kind that a phase can ask for, laid as the game lays it. */
private fun parts(rules: Rules): Illustration {
    fun number(number: Int, color: Int) = ColorCard(CardSign.NUMBER, number, CardColor.entries[color])

    fun making(part: Part, held: List<ColorCard>) = checkNotNull(part.kind.fit(emptyList(), held, held.indices.toList())).run { under + over }.map(held::get)

    val (set, run) = Phase.all.first { phase -> phase.parts.map { it.kind } == listOf(Kind.SET, Kind.RUN) }.parts
    val straight = List(run.size) { number(it + 3, color = it) }
    val filled = making(run, straight - straight[1] + wild)
    val color = rules.phases.flatMap { it.parts }.firstOrNull { it.kind == Kind.COLOR }

    val made = listOfNotNull(
        making(set, List(set.size) { number(8, color = it) }) to "A $set",
        making(run, straight) to "A $run",
        filled to "A $run, with a wild as the ${filled[filled.indexOf(wild) - 1].number + 1}",
        color?.let { part -> making(part, listOf(1, 2, 5, 6, 8, 9, 12).map { number(it, color = 3) }) to "$part" },
    )

    return Illustration(made.map { (cards, name) -> Scene(row(cards), name) }, made.joinToString(" ") { (cards, name) -> "$name: ${cards.joinToString()}." })
}

/** The numbers that count the same, together. */
private val ranges = (1..HIGHEST).map { ColorCard(CardSign.NUMBER, it, CardColor.GREEN) }.groupBy { it.points }.values

private val worths: Illustration get() {
    val cards = ranges.map { it.last() } + skip + wild

    return Illustration(cards.map { Scene(row(listOf(it)), "${it.points} points") }, cards.joinToString(postfix = ".") { "${it.points} points for a $it" })
}

private fun row(cards: List<ColorCard>) = laid(cards, PileLayout.FAN, deck = Deck.BANDED)
