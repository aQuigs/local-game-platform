package com.sqftware.gamenight.games.shadowtheater

import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.answer
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.dare
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.prop
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.rope
import com.sqftware.gamenight.games.shadowtheater.ShadowTheaterState.Companion.DOOR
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
import com.sqftware.gamenight.table.named

/** What [seat] sees. Of the others, it is told nothing of what they answered, dared or did until everyone is, and then the same as everyone. */
internal fun ShadowTheaterState.view(seat: Seat): TableView = TableView(
    listOfNotNull(
        Panel(PanelMake.QUESTION, sign(seat)).at(bare(0, 13, 84, 17), PileId("sign")),
        Panel(PanelMake.CLOCK).at(bare(36, 0, 12, 12), PileId("clock"), "Clock").takeIf { ShadowTheater.timer(this) != null && ShadowTheater.showsTimer(this) },
    ) + if (phase == Phase.DARING) dares(seat) else if (phase in ACTS) stage(seat) else answers(seat),
    notice(seat),
    seats.map { if (isFinale) Fact("Board", "${boards[it.index]}", setOf(it)) else if (isGhost(it)) Fact("Ghost", seats = setOf(it)) else Fact("Strings", "${strings[it.index]}", setOf(it)) } +
        if (isFinale) Fact("Stage door", "board $DOOR") else Fact("Question", "${asked + 1} of ${questions.size}"),
    board = PrintedBoard.STUDIO,
    ask = when (phase) {
        Phase.ANSWERING, Phase.RUNNING -> "Pick an answer"
        Phase.ACTING -> act.ask
        Phase.DARING -> "How far do you dare to run?"
        else -> ""
    },
)

private val ACTS = Phase.SHOWING..Phase.FATE

/** What stands over the stage. */
private fun ShadowTheaterState.sign(seat: Seat): String = when (phase) {
    in ACTS -> act.title
    Phase.DARING -> "The stage door"
    else -> question(seat)?.ask.orEmpty()
}

private fun ShadowTheaterState.notice(seat: Seat): Notice? = when (phase) {
    Phase.JUDGED -> onStage.toList().let { those ->
        if (living.all(::isRight)) Notice("Everyone was right. How dull. Everyone on stage!") else Notice("On stage: ${those.named}")
    }
    Phase.SHOWING -> Notice(act.ask)
    Phase.FATE -> when {
        seat !in onStage -> Notice(if (isHastened(seat)) "You're a board nearer to the stage door." else if (passed[seat] == true) "Well played, for nothing." else "Good thing you weren't on stage.")
        isCut(seat) -> Notice(if (strings[seat.index] == 1) "Snip. You're a ghost." else "Snip. There goes a string.", sound = Sound.BUST)
        else -> Notice("You get to keep your strings.", sound = Sound.CHEER)
    }
    Phase.RAN -> if (isRight(seat)) Notice("Right! You run ${dares.getValue(seat).boards} boards.", sound = Sound.CHEER) else Notice("Wrong. You stay where you are.")
    else -> null
}

private fun ShadowTheaterState.answers(seat: Seat): List<PileView> = List(4) { at ->
    val question = question(seat)
    val make = when {
        question != null && (phase == Phase.JUDGED || phase == Phase.RAN) && at == question.right -> PanelMake.RIGHT_ANSWER
        replies[seat] == at -> PanelMake.FINAL_ANSWER
        else -> PanelMake.ANSWER
    }

    Panel(make, question?.answers?.get(at)?.takeIf { phase != Phase.READING }.orEmpty()).at(bare(0, 34 + at * 14, 84, 12), answer(at), "Answer ${at + 1}")
}

private fun ShadowTheaterState.dares(seat: Seat): List<PileView> = Dare.entries.mapIndexed { at, dare ->
    Panel(if (dares[seat] == dare) PanelMake.FINAL_ANSWER else PanelMake.ANSWER, "${dare.boards} boards", dare.word).at(bare(0, 34 + at * 16, 84, 13), dare(dare), dare.word)
}

private fun ShadowTheaterState.stage(seat: Seat): List<PileView> {
    val isShown = shown > 0 || phase != Phase.SHOWING

    return when (val act = act) {
        is LooseEnds -> List(LooseEnds.ROPES) { at -> Panel(PanelMake.ANSWER, "${at + 1}").at(bare(at * 21, 74, 21, 14), rope(at), "Rope ${at + 1}") }
        is LearnYourLines -> List(LearnYourLines.PROPS) { at ->
            Panel(if (phase == Phase.SHOWING && shown > 0 && act.order[shown - 1] == at) PanelMake.FINAL_ANSWER else PanelMake.ANSWER, "${at + 1}").at(bare(at % 3 * 28, 36 + at / 3 * 26, 28, 24), prop(at), "Prop ${at + 1}")
        }
        is OnCue -> listOf(Panel(if (phase == Phase.ACTING && seat !in passed) PanelMake.DARK_SCREEN else PanelMake.YELLOW_SCREEN).at(bare(12, 36, 60, 50), PileId("lamp"), "The lamp"))
        // Dark in between, so that nothing is seen to turn
        is QuickChange -> if (!isShown || phase == Phase.SHOWING && shown == act.shown.lastIndex) listOf(Panel(PanelMake.DARK_SCREEN).at(bare(0, 34, 84, 56), PileId("dark"), "The lights are out")) else
            (if (phase == Phase.SHOWING) act.props else act.after).mapIndexed { at, prop ->
                Panel(if (phase == Phase.FATE && at == act.changed) PanelMake.RIGHT_ANSWER else PanelMake.ANSWER, "$prop").at(bare(at % 3 * 28, 34 + at / 3 * 19, 28, 18), prop(at), "Prop ${at + 1}")
            }
    }
}
