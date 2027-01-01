package com.sqftware.gamenight.games.millionaire

import com.sqftware.gamenight.games.millionaire.Millionaire.answer
import com.sqftware.gamenight.games.millionaire.Millionaire.pile
import com.sqftware.gamenight.games.millionaire.Millionaire.safe
import com.sqftware.gamenight.games.millionaire.Millionaire.sums
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.twoDigits
import kotlin.math.roundToInt
import kotlin.time.Duration

/** Where on the set it is shown what the others do, and how many rows that has. */
private const val TOP = 24
private const val HIGH = 30

/** How many of those a line takes where there may be a chart under it, and at most. */
private const val LOW = 4
private const val TALL = 6

/** How many lines fit under each other. */
private const val LINES = 10

/** Until a question is over it tells [seat], or whoever watches without one, no more of the others than who has replied, but for what its own lifelines show. */
internal fun MillionaireState.view(seat: Seat?): TableView = TableView(
    listOf(
        Panel(PanelMake.PLAIN, if (isRace) "Fastest Finger" else if (seat in stillIn) "In the hot seat" else "In the audience").at(bare(0, 0, 34, 10), Millionaire.seat),
        Panel(PanelMake.WINNINGS, money(seat ?: leaders.first()).dollars).at(bare(0, 12, 46, 11), PileId("money"), "Won so far"),
        Panel(PanelMake.QUESTION, if (isRace) orders.first().ask else question.ask).at(bare(0, 55, 84, 17), PileId("question")),
    ) + lifelines(seat) + ladder() + answerPanels(seat) + screen(seat) +
        listOfNotNull(Panel(PanelMake.CLOCK).at(bare(35, 0, 11, 11), PileId("clock"), "Clock").takeIf { Millionaire.timer(this) != null }),
    when {
        phase == Phase.JUDGED && !isOver -> if (seat == null) Notice(right) else verdict(seat)
        seat == null -> notice
        phase == Phase.ANSWERING && seat !in stillIn && seat !in replies -> Notice("What does the audience say?")
        phase == Phase.ANSWERING && seat in replies && replies[seat] == null -> Notice("You're walking away with ${money(seat).dollars}.")
        else -> notice
    },
    // Nobody is out once it is over, where this is what each is said to have come to
    seats.map { each -> money(each).short.let { if (isOver || leftWith(each) == null) Fact(it, seats = setOf(each)) else Fact("Out", it, setOf(each)) } } + if (isRace) Fact("Fastest Finger") else Fact("Question", "${asked + 1} of ${sums.size}"),
    board = PrintedBoard.STUDIO,
    ask = when {
        seat == null -> ""
        isRace -> "Tap them in order"
        seat in leaving -> "Leave with ${money(seat).dollars}?"
        isDialing(seat) -> "Pick a friend"
        else -> friend(seat)?.takeIf { it !in replies }?.let { "Answer, or wait for ${it.named}" } ?: when {
            !hasHelp(seat, Lifeline.AUDIENCE) -> "Pick an answer"
            replies.size < won.size - 1 -> "Answer, or wait for the others"
            else -> if (replies.values.all { it == null }) "The others don't know" else "Pick an answer"
        }
    },
)

private val MillionaireState.isRace: Boolean get() = phase >= Phase.LINING_UP

/** So that eight of them fit beside each other. */
private val Int.short: String get() = if (this >= 1_000_000) "$${this / 1_000_000}M" else if (this >= 1_000) "$${this / 1_000}K" else dollars

private val MillionaireState.right: String get() = "It's ${LETTERS[question.right]}."

/** What has become of [seat], once the question has been judged. */
private fun MillionaireState.verdict(seat: Seat): Notice {
    val sum = money(seat)

    return when {
        won[seat.index] != null -> Notice(if (replies[seat] == question.right) "$right You had it!" else right)
        seat in stillIn -> Notice(if (asked == sums.lastIndex) "You're a millionaire!" else "That's right, for ${sum.dollars}!", sound = Sound.CHEER)
        replies[seat] == null -> Notice("$right You walk away with ${sum.dollars}.", sound = if (sum == 0) Sound.BUST else Sound.CHEER)
        else -> Notice("$right You're out with ${sum.dollars}.", sound = Sound.BUST)
    }
}

private fun MillionaireState.lifelines(seat: Seat?): List<PileView> = Lifeline.entries.flatMap { lifeline ->
    val left = 48 + lifeline.ordinal * 12
    val oval = when (lifeline) {
        Lifeline.HALVES -> Panel(PanelMake.HELP, lifeline.word)
        Lifeline.AUDIENCE -> Panel(PanelMake.AUDIENCE)
        Lifeline.PHONE -> Panel(PanelMake.PHONE)
    }

    listOfNotNull(oval.at(bare(left, 0, 12, 10), pile(lifeline), lifeline.word), Panel(PanelMake.CROSS).at(bare(left + 1, 1, 10, 8), PileId("used${lifeline.ordinal}"), "Used").takeIf { seat to lifeline in used })
}

private fun MillionaireState.ladder(): List<PileView> = sums.mapIndexed { at, sum ->
    val make = if (at == asked && !isRace) PanelMake.LIT_RUNG else if (at + 1 in safe || at == sums.lastIndex) PanelMake.SAFE_RUNG else PanelMake.RUNG

    Panel(make, sum.dollars, lead = "${at + 1}").at(bare(48, 10 + (sums.lastIndex - at) * 3, 36, 3), PileId("rung$at"))
}

private fun MillionaireState.answerPanels(seat: Seat?): List<PileView> {
    val panels = when (phase) {
        Phase.LINING_UP, Phase.READING -> LETTERS.map { Panel(PanelMake.ANSWER) }
        Phase.RACING -> orders.first().answers.mapIndexed { at, words -> lettered(PanelMake.ANSWER, at, words) }
        Phase.RANKED -> orders.first().run { right.map(LETTERS::indexOf).map { lettered(PanelMake.RIGHT_ANSWER, it, answers[it]) } }
        else -> question.answers.mapIndexed { at, words ->
            when {
                phase == Phase.JUDGED && at == question.right -> lettered(PanelMake.RIGHT_ANSWER, at, words)
                at == replies[seat] -> lettered(PanelMake.FINAL_ANSWER, at, words)
                at in answers(seat) -> lettered(PanelMake.ANSWER, at, words)
                else -> Panel(PanelMake.ANSWER)
            }
        }
    }

    return panels.mapIndexed { at, panel -> panel.at(bare(at % 2 * 42, 72 + at / 2 * 10, 42, 10), answer(at), "Answer ${LETTERS[at]}") }
}

private fun lettered(make: PanelMake, at: Int, words: String) = Panel(make, words, lead = "${LETTERS[at]}:")

/** How many have replied, with what [seat] is shown for its lifelines, and once a question or a race is over, how each did. */
private fun MillionaireState.screen(seat: Seat?): List<PileView> = when (phase) {
    Phase.READING -> emptyList()
    Phase.ANSWERING, Phase.LOCKED -> {
        // Even beside a chart, or a reply would be heard on every phone but that of whoever asked the audience
        val lines = listOf("Locked in" to stillIn, "Audience" to seats - stillIn).filter { (_, those) -> those.isNotEmpty() }.map { (who, those) -> line(who, "${those.count { it in replies }} of ${those.size}") } + listOfNotNull(called(seat))

        lines.stacked(LOW) + if (hasHelp(seat, Lifeline.AUDIENCE)) chart((replies - seat).values.filterNotNull(), TOP + lines.size * LOW) else emptyList()
    }
    Phase.JUDGED -> seats.map { each -> line(each.named, replies[each]?.let { "${LETTERS[it]}" } ?: if (won[each.index] == null) "Walks away" else "–", isLit = replies[each] == question.right) }.stacked()
    Phase.LINING_UP -> leaders.map { line(it.named, money(it).dollars) }.stacked()
    Phase.RACING -> listOf(line("Locked in", "${attempts.size} of ${leaders.size}")).stacked()
    Phase.RANKED -> ranked.mapIndexed { place, (each, attempt) -> line(each.named, attempt.took?.inSeconds.orEmpty(), isLit = place == 0) }.stacked()
}

/** The friend that [seat] has called for this question, and what they say. One who walks away says that they don't know, since nobody should wait for them. */
private fun MillionaireState.called(seat: Seat?): Panel? = friend(seat)?.let { friend ->
    val answer = replies[friend]

    line(friend.named, if (answer != null) "Says ${LETTERS[answer]}" else if (friend in replies) "Doesn't know" else "Thinking", isLit = answer != null)
}

private fun line(lead: String, words: String, isLit: Boolean = false) = Panel(if (isLit) PanelMake.LIT_RUNG else PanelMake.RUNG, words, lead)

/** One under another, in as many columns as leave each room to be read. */
private fun List<Panel>.stacked(most: Int = TALL): List<PileView> {
    if (isEmpty()) return emptyList()

    val columns = (size - 1) / LINES + 1
    val down = (size - 1) / columns + 1
    val (wide, high) = 46 / columns to minOf(HIGH / down, most)

    return mapIndexed { at, line -> line.at(bare(at / down * wide, TOP + at % down * high, wide, high), PileId("line$at")) }
}

/** From [top] down, a bar for each answer by the share of the [votes] that it has, between that and its letter. */
private fun chart(votes: Collection<Int>, top: Int): List<PileView> = LETTERS.flatMapIndexed { at, letter ->
    val share = if (votes.isEmpty()) 0f else votes.count { it == at } / votes.size.toFloat()
    val foot = TOP + HIGH - 5
    val high = (share * (foot - 5 - top)).roundToInt()
    val left = 1 + at * 11

    listOfNotNull(
        Panel(PanelMake.PLAIN, "${(share * 100).roundToInt()}%").at(bare(left, foot - 5 - high, 11, 5), PileId("share$at")),
        Panel(PanelMake.BAR).at(bare(left + 2, foot - high, 7, high), PileId("bar$at")).takeIf { high > 0 },
        Panel(PanelMake.PLAIN, "$letter").at(bare(left, foot, 11, 5), PileId("letter$at")),
    )
}

/** To a hundredth. */
private val Duration.inSeconds: String get() = ((inWholeMilliseconds + 5) / 10).toInt().let { "${it / 100}.${(it % 100).twoDigits}" }
