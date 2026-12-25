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
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.named

/** What [seat] sees. Of the others, it is told nothing of what they answered, dared or did until everyone is, and then the same as everyone. */
internal fun ShadowTheaterState.view(seat: Seat): TableView = TableView(
    listOfNotNull(
        Panel(PanelMake.TORN_PAPER, sign(seat)).at(bare(2, 80, 116, 20), PileId("sign")),
        Panel(PanelMake.CLOCK).at(bare(103, 3, 14, 14), PileId("clock"), "Clock").takeIf { ShadowTheater.timer(this) != null && ShadowTheater.showsTimer(this) },
    ) + when (phase) {
        in ACTS -> stage(seat)
        Phase.DARING -> puppets() + dares(seat)
        else -> puppets() + answers(seat)
    },
    notice(seat),
    seats.map { if (isFinale) Fact("Board", "${boards[it.index]}", setOf(it)) else if (isGhost(it)) Fact("Ghost", seats = setOf(it)) else Fact("Strings", "${strings[it.index]}", setOf(it)) } +
        if (isFinale) Fact("Stage door", "board $DOOR") else Fact("Question", "${asked + 1} of ${questions.size}"),
    board = if (phase in ACTS) PrintedBoard.THEATER_RED else PrintedBoard.THEATER,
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
        question != null && (phase == Phase.JUDGED || phase == Phase.RAN) && at == question.right -> PanelMake.LIT_PAPER
        replies[seat] == at -> PanelMake.PICKED_PAPER
        else -> PanelMake.TORN_PAPER
    }

    Panel(make, question?.answers?.get(at)?.takeIf { phase != Phase.READING }.orEmpty()).at(bare(2 + at % 2 * 59, 102 + at / 2 * 17, 57, 16), answer(at), "Answer ${at + 1}")
}

private fun ShadowTheaterState.dares(seat: Seat): List<PileView> = Dare.entries.mapIndexed { at, dare ->
    Panel(if (dares[seat] == dare) PanelMake.PICKED_PAPER else PanelMake.TORN_PAPER, "${dare.boards}", dare.word).at(bare(2 + at * 39, 104, 38, 26), dare(dare), dare.word)
}

private fun ShadowTheaterState.stage(seat: Seat): List<PileView> {
    val isShown = shown > 0 || phase != Phase.SHOWING

    return when (val act = act) {
        is LooseEnds -> List(LooseEnds.ROPES) { at -> Panel(PanelMake.TORN_PAPER, "${at + 1}").at(bare(2 + at * 29, 104, 28, 26), rope(at), "Rope ${at + 1}") }
        is LearnYourLines -> List(LearnYourLines.PROPS) { at ->
            Panel(if (phase == Phase.SHOWING && shown > 0 && act.order[shown - 1] == at) PanelMake.PICKED_PAPER else PanelMake.TORN_PAPER, "${at + 1}").at(bare(9 + at % 3 * 34, 16 + at / 3 * 31, 33, 30), prop(at), "Prop ${at + 1}")
        }
        is OnCue -> listOf(Panel(if (phase == Phase.ACTING && seat !in passed) PanelMake.DARK_SCREEN else PanelMake.YELLOW_SCREEN).at(bare(20, 14, 80, 56), PileId("lamp"), "The lamp"))
        // Dark in between, so that nothing is seen to turn
        is QuickChange -> if (!isShown || phase == Phase.SHOWING && shown == act.shown.lastIndex) listOf(Panel(PanelMake.DARK_SCREEN).at(bare(2, 14, 116, 62), PileId("dark"), "The lights are out")) else
            (if (phase == Phase.SHOWING) act.props else act.after).mapIndexed { at, prop ->
                Panel(if (phase == Phase.FATE && at == act.changed) PanelMake.LIT_PAPER else PanelMake.TORN_PAPER, "$prop").at(bare(9 + at % 3 * 34, 14 + at / 3 * 21, 33, 20), prop(at), "Prop ${at + 1}")
            }
    }
}

/** Everyone's puppet in one line, every other one a step farther back, for all of their faces to show. */
private fun ShadowTheaterState.puppets(): List<PileView> {
    val step = minOf(22, 100 / seats.size)

    return seats.map { seat ->
        val left = 60 - WIDE / 2 + ((seat.index * 2 - (seats.size - 1)) * step / 2)
        val state = if (strings[seat.index] == 0) "a ghost" else "on ${strings[seat.index]} ${if (strings[seat.index] == 1) "string" else "strings"}"
        val puppet = Token(TokenSheet.PUPPETS.picture((2 - strings[seat.index]) * PUPPETS.size + seat.index), "${PUPPETS[seat.index]}, $state")

        PileView(PileId("puppet", seat), "", PileLayout.STACK, listOf(puppet), bare(left.coerceIn(0, 120 - WIDE), if (seat.index % 2 == 0) 38 else 33, WIDE, 37), kind = PieceKind.MODEL)
    }
}

/** How many cells wide one is, with its arms out. */
private const val WIDE = 23

private val PUPPETS = listOf("Heron", "Kettle", "Umbrella", "Moth", "Snail", "Bell", "Boot", "Cactus", "Fish", "Key")
