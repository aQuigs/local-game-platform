package com.sqftware.gamenight.games.scattergories

import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Form
import com.sqftware.gamenight.table.FormLine
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named

/** What the die looks like, and what the category and the answers are written on, whether they count or not or are in doubt. */
private val DIE = Dye.WHITE
private val ASKED = Paper.RED
private val COUNTS = Paper.GREEN
private val OUT = Paper.WHITE
private val DOUBTED = Paper.YELLOW

private const val NOTHING = "—"

internal fun ScattergoriesState.view(seat: Seat): TableView = when (stage) {
    Stage.ROLL, Stage.ROLLED -> TableView(listOf(rolled()), told(), facts())
    Stage.WRITE -> TableView(listOf(sheet(seat)), told(), facts(), ask = "Write answers that start with $letter", holdsTaps = false, hasKeyboard = seat in writers)
    Stage.READ, Stage.VOTE -> TableView(listOf(answers()), told(), facts(), ask = if (stage == Stage.VOTE && seat !in votes) "Does it count?" else "", silence = if (stage == Stage.READ) Scattergories.goOn(at).word else "")
    Stage.MARKED, Stage.OVER -> TableView(listOf(sheet(seat)), told(), facts())
}

/** The letter of the round before until it is rolled again. */
private fun ScattergoriesState.rolled(): PileView {
    val face = if (stage == Stage.ROLL) letters.getOrNull(round - 1) else letter
    val place = PilePlace.Cell(0, 0, Shade.BARE)

    return PileView(Scattergories.die, "Letter die", PileLayout.SPREAD, listOf(OddDie(DieShape.TWENTY, DIE, face?.toString().orEmpty())), place, kind = PieceKind.DIE, rolls = listOf(if (stage == Stage.ROLL) round else round + 1))
}

/** Whether each seat now sees a sheet of its own. */
internal val ScattergoriesState.hasSheets: Boolean get() = stage == Stage.WRITE || stage >= Stage.MARKED

/** The list, for whoever has no answers to it. */
internal fun ScattergoriesState.blank(): PileView = form(PileId("list$round"), "Categories", list.map { FormLine(it.asks, "") })

/** Whose it is sees on it, once it is marked, what each line scored. */
internal fun ScattergoriesState.sheet(seat: Seat): PileView {
    val isMarked = stage >= Stage.MARKED
    val lines = list.mapIndexed { line, category ->
        val entry = Entry(seat, line)
        val isGraded = isMarked && text(entry).isNotEmpty()

        FormLine(category.asks, sheets[seat.index][line], mark = if (isGraded) "${worth(entry)}" else "", isCrossed = isGraded && faultOf(entry) != null)
    }

    return form(Scattergories.sheet(this, seat), "Your answers", lines)
}

private fun ScattergoriesState.form(id: PileId, label: String, lines: List<FormLine>) = PileView(id, label, PileLayout.STACK, listOf(Form(lines, "$letter", title())), kind = PieceKind.FORM)

private fun ScattergoriesState.title() = rules[Scattergories.rounds].let { rounds -> if (playoff.isNotEmpty()) "Playoff" else if (rounds == 1) "" else "Round ${round + 1} of $rounds" }

/** The category that is read out, over what everyone has for it, each with their name and what it scores. */
internal fun ScattergoriesState.answers(): PileView {
    val asked = Phrase(list[at].asks, "${at + 1} of ${list.size}, starting with $letter", ASKED)

    return PileView(Scattergories.answers(at), "Answers", PileLayout.ROW, listOf(asked) + entries(at).map(::strip), kind = PieceKind.STRIP)
}

private fun ScattergoriesState.strip(entry: Entry): Phrase {
    val fault = faultOf(entry)
    val worth = worth(entry)
    val (told, paper) = when {
        entry == doubted -> "does it count?" to DOUBTED
        fault == Fault.SAME -> "same as ${others(entry).named}" to OUT
        fault != null -> fault.said to OUT
        else -> (if (worth == 1) "1 point" else "$worth points") to COUNTS
    }

    return Phrase(text(entry).ifEmpty { NOTHING }, "${entry.seat.named}: $told", paper)
}

/** What each has, with what this round adds so far kept apart, as what is still to be voted on may change it. In place of it is that they are done, or have voted, so that each has a single line. */
private fun ScattergoriesState.facts(): List<Fact> = scores.map { (side, score) ->
    val lines = when (stage) {
        Stage.READ, Stage.VOTE -> at + 1
        Stage.MARKED -> list.size
        else -> 0
    }

    when (side.single()) {
        in done -> Fact("Done", seats = side)
        in votes -> Fact("Voted", seats = side)
        else -> Fact("Points", if (lines == 0 || side.single() !in writers) "$score" else "$score (+${points(side.single(), lines)})", side)
    }
}

private fun ScattergoriesState.told(): Notice? = when (stage) {
    Stage.ROLL -> told ?: Notice("rolls for a letter", roller)
    Stage.ROLLED -> Notice("rolled $letter", roller)
    Stage.WRITE -> null
    Stage.READ -> told ?: if (at == 0) null else Notice("Tap an answer to doubt it")
    Stage.VOTE -> checkNotNull(doubted).let { Notice("“${text(it)}” is in doubt", sound = Sound.KNOCK) }
    Stage.MARKED -> writers.groupBy { points(it) }.maxBy { it.key }.let { (most, by) -> Notice("${by.named} ${if (by.size == 1) "has" else "have"} the most this round: $most") }
    Stage.OVER -> placed().lastWord()
}
