package com.sqftware.gamenight.games.familyfeud

import com.sqftware.gamenight.games.familyfeud.FamilyFeud.STRIKES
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
import com.sqftware.gamenight.table.named

/** The first row of the answers. */
private const val TOP = 15

private val FeudState.isFast: Boolean get() = phase >= Phase.PAIRING && ahead != null

/** The same to every seat but for what it is asked, whether it types and who it talks to, so whatever is nobody's to know yet is in none of it. */
internal fun FeudState.view(seat: Seat): TableView = TableView(
    // The frame is behind the answers, and the strikes are over them
    listOfNotNull(
        Panel(PanelMake.LETTER_TILE, question()).at(bare(0, 0, 71, 11), FamilyFeud.asked),
        Panel(PanelMake.CLOCK).at(bare(73, 0, 11, 11), PileId("clock"), "Clock").takeIf { FamilyFeud.timer(this) != null },
        Panel(PanelMake.FRAME).at(bare(0, 12, 84, 38), PileId("frame")),
    ) + (if (isFast) fastMoney() else board() + lamps()) + bank() + families() + listOfNotNull(beside()?.at(bare(0, 80, 84, 12), PileId("beside"))) + struck(),
    notice,
    lines.flatMap { (family, line) -> line.map { Fact("${family.sign} ${family.word}", seats = setOf(it)) } } + if (isFast) Fact("Fast Money") else Fact("Round", "${number + 1} of ${rounds.size}"),
    board = PrintedBoard.STUDIO,
    ask = when (phase) {
        Phase.MEETING -> "Ready to start?"
        Phase.CHOOSING -> "Play the board, or pass it?"
        Phase.SETTLED -> "Was one of their misses right?"
        Phase.ASKED -> "Is that close enough to ${FamilyFeud.ENOUGH}?"
        // The keys cover the notice
        else -> if (!isTyping(seat)) "" else if (isAgain) "Already said. Try another" else if (phase == Phase.RUSHING) "Survey ${fast.left.first() + 1} of ${finals.size}" else if (phase == Phase.STEALING) "Agree on one answer" else "What's your answer?"
    },
    hasKeyboard = isTyping(seat),
    signs = FamilyFeud.answer.signs,
    confides = if (isHuddling(seat)) lines.getValue(familyOf(seat)).toSet() - seat else emptySet(),
)

/** Whether the family of [seat] may soon steal, or may now. */
private fun FeudState.isHuddling(seat: Seat) = round.strikes >= STRIKES - 1 && phase < Phase.OPENING && familyOf(seat) != round.playing

private fun FeudState.question(): String = when (phase) {
    Phase.MEETING -> FamilyFeud.name
    Phase.RUSHING -> finals[fast.left.first()].ask
    Phase.TALLYING if fast.opened > 0 -> finals[(fast.opened - 1) % finals.size].ask
    else -> if (isFast) "Fast Money" else survey.ask
}

/** Down one column, and then the other. */
private fun FeudState.board(): List<PileView> = if (phase == Phase.MEETING) emptyList() else survey.answers.flatMapIndexed { at, answer ->
    slot("$at", at + 1, answer.name.takeIf { at in round.open }, answer.points, column = at / 4, row = TOP + at % 4 * 8, high = 8)
}

/** What each player said, in a column of their own. Nothing of the first one's is told before all of them open. */
private fun FeudState.fastMoney(): List<PileView> = (0 until finals.size * 2).flatMap { place ->
    val (player, number) = place / finals.size to place % finals.size
    val said = if (place < fast.opened) fast.said[place]?.text ?: "–" else null

    slot("fast$place", number + 1, said, pointsOf(place), player, TOP + 1 + number * 6, high = 6)
}

/** One in the left [column] or the right, with its number, or once it is open with what was [said] and its points. */
private fun slot(id: String, number: Int, said: String?, points: Int, column: Int, row: Int, high: Int): List<PileView> {
    val left = 3 + column * 39
    val wide = if (said == null) 39 else 31

    return listOfNotNull(
        (if (said == null) Panel(PanelMake.SLOT, "$number") else Panel(PanelMake.OPEN_SLOT, lead = said)).at(bare(left, row, wide, high), PileId("slot$id"), "Answer $number"),
        Panel(PanelMake.COUNT, "$points").at(bare(left + wide, row, 8, high), PileId("points$id"), "Points").takeIf { said != null },
    )
}

/** A lamp for each strike, on the side of the family that plays. */
private fun FeudState.lamps(): List<PileView> = Family.entries.flatMap { family ->
    List(STRIKES) { at ->
        Panel(PanelMake.STRIKE).at(bare(family.ordinal * 57 + at * 9, 52, 9, 10), PileId("${family.word}$at"), isFaded = family != round.playing || at >= round.strikes)
    }
}

private fun FeudState.bank(): PileView {
    val (lead, sum) = if (isFast) "Of ${FamilyFeud.ENOUGH}" to total else listOf("Bank", "Double", "Triple")[FamilyFeud.times[number] - 1] to round.bank

    return Panel(PanelMake.CAPTION, "$sum", lead).at(bare(28, 51, 28, 12), PileId("bank"))
}

private fun FeudState.families(): List<PileView> = Family.entries.map { family ->
    Panel(PanelMake.CAPTION, "${scores.getValue(family)}", lead = "${family.sign} ${family.word}").at(bare(family.ordinal * 43, 64, 41, 15), PileId(family.word))
}

/** What was said, or who said it, or what the family without the points missed. */
private fun FeudState.beside(): Panel? = when (phase) {
    Phase.HEARD, Phase.JUDGED -> round.said.last().let { (by, said) -> "${by.word} says" to said.text.ifEmpty { "nothing" } }
    Phase.SETTLED if round.missed.isNotEmpty() -> "${round.winner?.other?.word} missed" to round.missed.joinToString { it.text }
    Phase.TALLYING -> "Said by" to fast.players[maxOf(fast.opened - 1, 0) / finals.size].named
    else -> null
}?.let { (lead, words) -> Panel(PanelMake.PLAIN, words, lead) }

/** As tall as the board, while everyone sees that the last answer is not on it. */
private fun FeudState.struck(): List<PileView> {
    val (by, said) = round.said.lastOrNull()?.takeIf { phase == Phase.JUDGED } ?: return emptyList()
    val many = if (said.at != null) 0 else if (by == round.playing) round.strikes else 1

    return List(many) { at -> Panel(PanelMake.STRIKE).at(bare(42 - many * 13 + at * 26, TOP + 2, 26, 28), PileId("strike$at"), "Strike") }
}
