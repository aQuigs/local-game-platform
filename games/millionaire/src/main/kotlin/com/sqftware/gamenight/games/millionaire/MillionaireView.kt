package com.sqftware.gamenight.games.millionaire

import com.sqftware.gamenight.games.millionaire.Millionaire.answer
import com.sqftware.gamenight.games.millionaire.Millionaire.pile
import com.sqftware.gamenight.games.millionaire.Millionaire.safe
import com.sqftware.gamenight.games.millionaire.Millionaire.sumOf
import com.sqftware.gamenight.games.millionaire.Millionaire.sums
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.time.DurationUnit

/** Where on the set it is shown what the others do, and how many rows that has. */
private const val TOP = 24
private const val HIGH = 30

/** The same to every seat, so whatever is nobody's to know yet is in none of it. */
internal fun MillionaireState.view(): TableView = TableView(
    listOf(
        Panel(PanelMake.PLAIN, if (isForHotSeat) "Fastest Finger" else hot.named).at(bare(0, 0, 34, 10), Millionaire.seat),
        Panel(PanelMake.WINNINGS, if (isForHotSeat) "" else (won[hot.index] ?: sumOf(rights + if (phase == Phase.JUDGED) 1 else 0)).dollars).at(bare(0, 12, 46, 11), PileId("money"), "Won so far"),
        Panel(PanelMake.QUESTION, if (isForHotSeat) orders.first().ask else question.ask).at(bare(0, 55, 84, 17), PileId("question")),
    ) + lifelines() + ladder() + answers() + screen() +
        listOfNotNull(Panel(PanelMake.CLOCK).at(bare(35, 0, 11, 11), PileId("clock"), "Clock").takeIf { Millionaire.timer(this) != null }),
    notice,
    won.mapIndexed { seat, sum -> Fact(sum?.short ?: "–", seats = setOf(Seat(seat))) } + if (isForHotSeat) Fact("Fastest Finger") else Fact("Question", "${minOf(rights + 1, sums.size)} of ${sums.size}"),
    board = PrintedBoard.STUDIO,
    ask = when (phase) {
        Phase.RACING -> "Tap them in order"
        Phase.DIALING -> "Pick a friend"
        else -> "Pick an answer"
    },
)

/** So that eight of them fit beside each other. */
private val Int.short: String get() = if (this >= 1_000_000) "$${this / 1_000_000}M" else if (this >= 1_000) "$${this / 1_000}K" else dollars

private fun MillionaireState.lifelines(): List<PileView> = Lifeline.entries.flatMap { lifeline ->
    val left = 48 + lifeline.ordinal * 12
    val oval = when (lifeline) {
        Lifeline.HALVES -> Panel(PanelMake.HELP, lifeline.word)
        Lifeline.AUDIENCE -> Panel(PanelMake.AUDIENCE)
        Lifeline.PHONE -> Panel(PanelMake.PHONE)
    }

    listOfNotNull(oval.at(bare(left, 0, 12, 10), pile(lifeline), lifeline.word), Panel(PanelMake.CROSS).at(bare(left + 1, 1, 10, 8), PileId("used${lifeline.ordinal}"), "Used").takeIf { !isForHotSeat && lifeline in used })
}

private fun MillionaireState.ladder(): List<PileView> = sums.mapIndexed { at, sum ->
    val make = if (at == minOf(rights, sums.lastIndex) && !isForHotSeat) PanelMake.LIT_RUNG else if (at + 1 in safe || at == sums.lastIndex) PanelMake.SAFE_RUNG else PanelMake.RUNG

    Panel(make, sum.dollars, lead = "${at + 1}").at(bare(48, 10 + (sums.lastIndex - at) * 3, 36, 3), PileId("rung$at"))
}

private fun MillionaireState.answers(): List<PileView> {
    val panels = when (phase) {
        Phase.LINING_UP, Phase.READING -> LETTERS.map { Panel(PanelMake.ANSWER) }
        Phase.RACING -> orders.first().answers.mapIndexed { at, words -> lettered(PanelMake.ANSWER, at, words) }
        Phase.RANKED -> orders.first().run { right.map(LETTERS::indexOf).map { lettered(PanelMake.RIGHT_ANSWER, it, answers[it]) } }
        else -> question.answers.mapIndexed { at, words ->
            when {
                phase >= Phase.JUDGED && at == question.right -> lettered(PanelMake.RIGHT_ANSWER, at, words)
                at == final -> lettered(PanelMake.FINAL_ANSWER, at, words)
                at in answers -> lettered(PanelMake.ANSWER, at, words)
                else -> Panel(PanelMake.ANSWER)
            }
        }
    }

    return panels.mapIndexed { at, panel -> panel.at(bare(at % 2 * 42, 72 + at / 2 * 10, 42, 10), answer(at), "Answer ${LETTERS[at]}") }
}

private fun lettered(make: PanelMake, at: Int, words: String) = Panel(make, words, lead = "${LETTERS[at]}:")

/** What the others do for the hot seat, or to get there. */
private fun MillionaireState.screen(): List<PileView> = when {
    phase == Phase.RACING -> told("${attempts.size} of ${yet.size}", "Locked in")
    phase == Phase.RANKED -> ranking()
    isForHotSeat -> emptyList()
    else -> when (help) {
        null -> emptyList()
        is Help.Votes -> if (phase == Phase.ASKING || phase == Phase.VOTING) told("${help.votes.size} of ${won.size - 1}", "Votes in") else chart(help.votes.values)
        is Help.Call -> when {
            help.answer != null -> told(question.answers[help.answer], "${help.friend.named} says ${LETTERS[help.answer]}")
            phase == Phase.ASKING -> told(help.friend.named, "Calling")
            phase == Phase.ON_PHONE -> told(help.friend.named, "On the phone")
            else -> told("No answer", help.friend.named)
        }
    }
}

private fun told(words: String, lead: String) = listOf(Panel(PanelMake.PLAIN, words, lead).at(bare(0, TOP, 46, HIGH), PileId("screen")))

/** Who had the order right, the fastest of them first. */
private fun MillionaireState.ranking(): List<PileView> {
    val high = minOf(HIGH / maxOf(ranked.size, 1), 6)

    return ranked.mapIndexed { place, (seat, attempt) ->
        val took = attempt.took?.let { "%.2f".format(Locale.US, it.toDouble(DurationUnit.SECONDS)) }.orEmpty()

        Panel(if (place == 0) PanelMake.LIT_RUNG else PanelMake.RUNG, took, lead = seat.named).at(bare(0, TOP + place * high, 46, high), PileId("rank$place"))
    }
}

/** A bar for each answer, by the share of the [votes] that it has, between that and its letter. */
private fun chart(votes: Collection<Int>): List<PileView> = LETTERS.flatMapIndexed { at, letter ->
    val share = if (votes.isEmpty()) 0f else votes.count { it == at } / votes.size.toFloat()
    val high = (share * (HIGH - 10)).roundToInt()
    val left = 1 + at * 11

    listOfNotNull(
        Panel(PanelMake.PLAIN, "${(share * 100).roundToInt()}%").at(bare(left, TOP + HIGH - 10 - high, 11, 5), PileId("share$at")),
        Panel(PanelMake.BAR).at(bare(left + 2, TOP + HIGH - 5 - high, 7, high), PileId("bar$at")).takeIf { high > 0 },
        Panel(PanelMake.PLAIN, "$letter").at(bare(left, TOP + HIGH - 5, 11, 5), PileId("letter$at")),
    )
}
