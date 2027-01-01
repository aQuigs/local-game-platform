package com.sqftware.gamenight.games.mole

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats

internal val WIDE = PrintedBoard.STUDIO.columns
private val TALL = PrintedBoard.STUDIO.rows

/** The rows from which on there are the journal, what to do, and what to do it with. */
private const val JOURNAL = 11
private const val ASK = 26
internal const val TOP = 38

/** How large the clock is, and how tall a name at the foot of a screen. */
private const val CLOCK = 11
private const val NAME = 14

/** A panel for each of [many], so many [across] and at most so [tall], in what there is of the set from [top] down. */
internal fun laid(many: Int, across: Int, top: Int = TOP, tall: Int = TALL, panel: (index: Int, place: PilePlace.Cell) -> PileView): List<PileView> {
    val down = (many + across - 1) / across
    val (wide, high) = WIDE / across to minOf(tall, (TALL - top) / down)
    val left = WIDE % across / 2

    return List(many) { panel(it, bare(left + it % across * wide, top + it / across * high, wide, high)) }
}

/** What [seat] sees, or whoever watches without one: what it holds of each seat's own is then left out. */
internal fun MoleState.view(seat: Seat?) = TableView(
    when (phase) {
        Phase.ABOUT -> money() + if (seat == null) listOf(told("Everyone is answering questions about themselves", ASK)) else journal(seat) + about.getValue(seat).size.let { at ->
            traits.getOrNull(at)?.let { asking(at, TheMole.TRAITS, Question(it.ofYou, it.answers, emptyMap(), "About you"), top = ASK) } ?: listOf(told("Ask the others what they said, while you wait. You can lie about yourself!", ASK))
        }
        Phase.BRIEFING -> money() + journal(seat) + Panel(PanelMake.GREEN_SCREEN, challenges.last().title).at(bare(0, ASK, WIDE, CLOCK), PileId("title")) + told(challenges.last().brief)
        Phase.CHALLENGE, Phase.TALK -> money() + journal(seat) + challenges.last().run { listOfNotNull(doing(ask), clock().takeIf { !isOver && timer != null && showsTimer }) + piles(seat) }
        Phase.QUIZ -> quizzes.last().run { seat?.let(::answersOf)?.let { screen(PanelMake.DARK_SCREEN) + thumbprint(PanelMake.PRINT, row = 20) + asking(it.size, questions.size, questions[it.size], top = 0) } } ?: (screen(PanelMake.DARK_SCREEN, if (seat == null) "Everyone is answering about the Mole" else "Wait for the others") + thumbprint(PanelMake.PRINT) + clock(row = 0))
        Phase.PRINTS -> prints[shown / 2].let { seat ->
            if (shown % 2 == 0) screen(PanelMake.DARK_SCREEN, seat.named) + thumbprint(PanelMake.PRINT) else screen(if (seat in leaving) PanelMake.RED_SCREEN else PanelMake.GREEN_SCREEN, seat.named) + thumbprint(PanelMake.DARK_PRINT)
        }
        Phase.UNMASKING -> screen(PanelMake.DARK_SCREEN, "Is the Mole ${left.joinToString(" or ") { it.named }}?") + thumbprint(PanelMake.PRINT)
        Phase.CONFESSING -> screen(PanelMake.RED_SCREEN, mole.named) + if (shown == 0) listOf(thumbprint(PanelMake.DARK_PRINT)) else confessed(quizzes.last().questions[shown - 1]) + thumbprint(PanelMake.DARK_PRINT, row = TOP)
        Phase.MONEY, Phase.DONE -> screen(PanelMake.RED_SCREEN, mole.named) + thumbprint(PanelMake.DARK_PRINT, row = ASK) + money(bonus) +
            Panel(PanelMake.PLAIN, "Most of you named the Mole in ${quizzes.count { it.isFound(mole) }} of ${quizzes.size} quizzes, so the pot gets ${bonus.dollars} more").at(bare(2, JOURNAL, WIDE - 4, ASK - JOURNAL), PileId("bonus"))
    },
    if (phase == Phase.CHALLENGE) challenges.last().notice ?: notice else notice,
    facts(),
    board = PrintedBoard.STUDIO,
    ask = when (phase) {
        Phase.ABOUT -> "Answer about yourself"
        Phase.BRIEFING -> "Read what to do"
        Phase.CHALLENGE -> challenges.last().title
        Phase.TALK -> "Talk it over"
        Phase.QUIZ -> "Answer about the Mole"
        else -> ""
    },
    hasKeyboard = keys(seat).isNotEmpty(),
    signs = keys(seat),
)

private fun MoleState.keys(seat: Seat?) = if (phase == Phase.CHALLENGE && seat != null) challenges.last().keys(seat) else ""

private fun MoleState.money(more: Int = 0) = listOf(
    Panel(PanelMake.SUM, (pot + more).dollars, lead = "Pot").at(bare(0, 0, WIDE / 2, JOURNAL - 1), PileId("pot")),
    Panel(PanelMake.SUM, kept.dollars, lead = "Mole").at(bare(WIDE / 2, 0, WIDE / 2, JOURNAL - 1), PileId("kept")),
)

/**
 * Everyone has one, with as much reason to look in it, and it closes by itself as each challenge comes up. It says who they are only while there is nothing
 * else for them to know, since they have to keep it open for that, with everyone around them, and then in words as long as anyone's.
 */
private fun MoleState.journal(seat: Seat?): List<PileView> {
    if (seat == null) return emptyList()

    val challenge = challenges.lastOrNull()?.takeIf { phase != Phase.BRIEFING }
    val (lead, words) = challenge?.secret(seat)?.let { challenge.title to it }
        ?: if (seat == mole) "You're the Mole!" to "Don't get caught" else "You're not the Mole" to "Find out who is"

    return listOf(
        Panel(PanelMake.JOURNAL, "Peek at your journal").at(bare(0, JOURNAL, WIDE, ASK - JOURNAL - 1), PileId("journal${challenges.size}", seat), "Journal")
            .copy(secret = listOf(Panel(PanelMake.PAGE, words, lead))),
    )
}

private fun told(words: String, row: Int = TOP) = Panel(PanelMake.DARK_SCREEN, words).at(bare(0, row, WIDE, TALL - row), PileId("told"))

/** Beside the clock. */
private fun doing(words: String) = Panel(PanelMake.PLAIN, words).at(bare(0, ASK, WIDE - CLOCK - 1, CLOCK), PileId("ask"))

private fun clock(row: Int = ASK) = Panel(PanelMake.CLOCK).at(bare(WIDE - CLOCK, row, CLOCK, CLOCK), PileId("clock"), "Clock")

/** A [question] of so [many], with a panel to tap for each of its answers. */
private fun asking(at: Int, many: Int, question: Question, top: Int): List<PileView> {
    val bar = Panel(PanelMake.GREEN_SCREEN, question.words, lead = "${at + 1} of $many. ${question.about}").at(bare(0, top, WIDE - CLOCK - 1, 18), PileId("question"), "Question")

    return listOf(bar, clock(top + 3)) + laid(question.answers.size, across = if (question.answers.size > 4) 2 else 1, top = top + 20, tall = 14) { index, place ->
        Panel(PanelMake.DARK_SCREEN, question.answers[index]).at(place, TheMole.answer(at, index), "Answer")
    }
}

/** What was right of the Mole. */
private fun MoleState.confessed(question: Question) = listOf(
    Panel(PanelMake.GREEN_SCREEN, question.words, lead = question.about).at(bare(0, 0, WIDE, 18), PileId("question"), "Question"),
    Panel(PanelMake.DARK_SCREEN, question.answers[question.of.getValue(mole)]).at(bare(0, 20, WIDE, 14), PileId("answer"), "Answer"),
)

/** Over all of the set, with [words] at its foot. */
private fun screen(make: PanelMake, words: String? = null) = listOfNotNull(
    Panel(make).at(bare(0, 0, WIDE, TALL), PileId("screen")),
    words?.let { Panel(PanelMake.PLAIN, it).at(bare(2, TALL - NAME, WIDE - 4, NAME - 2), PileId("name")) },
)

/** As large as there is room for from that [row] down to the foot of the screen. */
private fun thumbprint(make: PanelMake, row: Int = 2) = (TALL - NAME - row).let { tall -> Panel(make).at(bare((WIDE - tall * 4 / 5) / 2, row, tall * 4 / 5, tall), PileId("print"), "Thumbprint") }

private fun MoleState.facts(): List<Fact> =
    seats(players).map { Fact(if (it in out) "Home" else if (it == safe) "Safe" else "In", seats = setOf(it)) } + Fact("Challenge", "${challenges.size.coerceAtLeast(1)} of ${kinds.size}")
