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
import com.sqftware.gamenight.table.PilePlace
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
import com.sqftware.gamenight.table.standing
import kotlin.time.DurationUnit

/** What [seat] sees, or whoever watches without one. Of the others, it is told nothing of what they answered, dared or did until everyone is, and then the same as everyone. */
internal fun ShadowTheaterState.view(seat: Seat?): TableView = TableView(
    when (phase) {
        Phase.SHOWING -> if (shown == 0) onStage(seat) + sign(act.title) + sign(act.ask, row = 102, rows = 16) + spoken(act.moment) else performance(seat)
        Phase.ACTING, Phase.FATE -> performance(seat)
        Phase.TRIAL -> onStage(seat) + spoken(Moment.SCISSORS, row = 90)
        Phase.CUT -> onStage(seat) + sign(fates()) + spoken(if (onStage.any(::isCut)) Moment.CUT else Moment.SPARED)
        Phase.DARING -> race(seat) + sign("How far will you run?") + dares(seat) + spoken(Moment.DOOR, row = 125, rows = 11)
        Phase.RUNNING, Phase.HELD, Phase.RAN -> race(seat) + asking(seat)
        Phase.OVER -> race(seat) + sign(ending()) + spoken(Moment.EXIT, row = 104, rows = 22)
        Phase.JUDGED -> onStage(seat) + asking(seat)
        Phase.READING, Phase.ANSWERING, Phase.LOCKED -> line(seats, seat) + asking(seat)
    } + listOfNotNull(Panel(PanelMake.CLOCK).at(bare(3, 3, 14, 14), PileId("clock"), "Clock").takeIf { ShadowTheater.timer(this) != null && ShadowTheater.showsTimer(this) }),
    notice(seat),
    if (isFinale) seats.map { Fact("Board", "${boards[it.index]}", setOf(it)) } + Fact("Stage door", "board $DOOR") else listOf(Fact("Question", "${asked + 1} of ${questions.size}")),
    board = when {
        isFinale -> PrintedBoard.THEATER_DOOR
        // Lit again for whoever has stepped into the light, and without a piece that would sound: anyone in the room would hear when
        isOut && seat !in done -> PrintedBoard.THEATER_DARK
        phase in Phase.SHOWING..Phase.CUT -> PrintedBoard.THEATER_RED
        else -> PrintedBoard.THEATER
    },
    ask = when (phase) {
        Phase.ANSWERING, Phase.RUNNING -> "Pick an answer"
        Phase.ACTING -> act.ask
        Phase.DARING -> "Pick how far to run"
        else -> ""
    },
)

/** Whether the lamp is out, as it is between the two sets of a [QuickChange] so that nothing is seen to turn. */
private val ShadowTheaterState.isOut get() = when (act) {
    is OnCue -> phase == Phase.ACTING
    is QuickChange -> phase == Phase.SHOWING && shown == act.shown.lastIndex
    else -> false
}

/** What the Stage Manager has pinned up. */
private fun sign(words: String, row: Int = 80, rows: Int = 20, make: PanelMake = PanelMake.TORN_PAPER) = Panel(make, words).at(bare(2, row, 116, rows), PileId("sign$row"))

private fun ShadowTheaterState.spoken(moment: Moment, row: Int = 119, rows: Int = 16) = Panel(PanelMake.PLAIN, remark(moment)).at(bare(6, row, 108, rows), PileId("remark"))

/** What came of the act, for everyone to read. */
private fun ShadowTheaterState.fates(): String {
    val (dead, cut) = onStage.filter(::isCut).partition(::isGhost)

    return listOfNotNull(
        cut.takeIf { it.isNotEmpty() }?.let { "${it.named} ${if (it.size == 1) "loses" else "lose"} a string" },
        dead.takeIf { it.isNotEmpty() }?.let { "${it.named} ${if (it.size == 1) "is a ghost" else "are ghosts"}" },
    ).joinToString(". ").ifEmpty { "Every string holds" }
}

private fun ShadowTheaterState.ending(): String = seats.filter { boards[it.index] == DOOR }.let { if (it.isEmpty()) "Nobody got out" else "${it.named} got out!" }

private fun ShadowTheaterState.notice(seat: Seat?): Notice? = when (phase) {
    Phase.JUDGED -> Notice(if (living.all(::isRight)) "Everyone was right. How dull. Everyone on stage!" else "On stage: ${onStage.toList().named}")
    Phase.SHOWING -> Notice(if (seat == null) "On the line: ${onStage.toList().named}" else if (seat in onStage) "Your string is on the line" else if (canHasten(seat)) "Pass this and you're a board nearer to the stage door" else "You're safe, but play along", sound = Sound.NIGHTFALL).takeIf { shown == 0 }
    Phase.ACTING -> Notice("You're in the light. Don't tell.").takeIf { act == OnCue && seat in done }
    Phase.FATE -> Notice("That puts you a board nearer to the stage door").takeIf { seat != null && isHastened(seat) }
    Phase.CUT -> when {
        seat != null && isCut(seat) -> Notice(if (isGhost(seat)) "Snip. You're a ghost." else "Snip. You have a string left.", sound = Sound.BUST)
        seat in onStage -> Notice("You keep your strings", sound = Sound.CHEER)
        else -> Notice("Snip.", sound = Sound.TWANG).takeIf { onStage.any(::isCut) }
    }
    Phase.RAN -> if (seat == null) null else if (isRight(seat)) Notice("Right! You run ${dares.getValue(seat).boards} boards.", sound = Sound.CHEER) else Notice("Wrong. You stay where you are.")
    else -> null
}

/** What [seat] is asked, over the answers there are once it has had time to read that. */
private fun ShadowTheaterState.asking(seat: Seat?): List<PileView> {
    // In the finale, each has one by how far it dared to run
    if (seat == null && isFinale) return listOf(sign(if (phase == Phase.RUNNING) "Everyone is answering, each for how far they dared to run" else "Everyone has answered"))

    val question = if (seat == null) questions[asked] else question(seat)
    val right = question.right.takeIf { phase == Phase.JUDGED || phase == Phase.RAN }

    return listOf(sign(question.ask)) + question.answers.mapIndexed { at, words ->
        Panel(paper(at, right, replies[seat]), if (phase == Phase.READING) "" else words).at(bare(2 + at % 2 * 59, 102 + at / 2 * 17, 57, 16), answer(at), "Answer ${at + 1}")
    }
}

/** What the thing at that place is on: the [right] one, once everyone may know, or the one that a seat [took]. */
private fun paper(at: Int, right: Int?, took: Int?) = when (at) {
    right -> PanelMake.LIT_PAPER
    took -> PanelMake.PICKED_PAPER
    else -> PanelMake.TORN_PAPER
}

private fun ShadowTheaterState.dares(seat: Seat?): List<PileView> = Dare.entries.mapIndexed { at, dare ->
    Panel(paper(at, right = null, dares[seat]?.ordinal), "+${dare.boards}", dare.word).at(bare(2 + at * 39, 103, 38, 20), dare(dare), dare.word)
}

/** The act as [seat] plays it, all over the board but for the lamp that lights it, and in the end how that went. */
private fun ShadowTheaterState.performance(seat: Seat?): List<PileView> =
    set(seat) + if (phase == Phase.FATE && seat != null) sign(verdict(seat), 119, 17, if (hasPassed(seat)) PanelMake.LIT_PAPER else PanelMake.TORN_PAPER) else sign(act.ask, 119, 17)

private fun ShadowTheaterState.verdict(seat: Seat): String {
    val did = done[seat] ?: return "Too slow"

    return (if (did.hasPassed) act.passed else act.failed) + did.took?.let { ": ${it.toString(DurationUnit.SECONDS, 1).dropLast(1)} seconds" }.orEmpty()
}

private fun ShadowTheaterState.set(seat: Seat?): List<PileView> = when (val act = act) {
    is LooseEnds -> List(LooseEnds.ROPES) { at ->
        Panel(paper(at, act.slipping.takeIf { phase == Phase.FATE }, done[seat]?.pick), "${at + 1}").at(bare(2 + at * 29, 98, 28, 19), rope(at), "Rope ${at + 1}")
    } + model(PileId("tangle"), Token(TokenSheet.ROPETANGLES.picture(act.tangle), "Tangled ropes"), bare(2, 21, 116, 78))
    is LearnYourLines -> List(LearnYourLines.PROPS) { at ->
        shelved(at, at, paper(at, right = if (phase == Phase.SHOWING) act.order[shown - 1] else null, took = null), bare(3 + at % 3 * 38, 22 + at / 3 * 48, 37, 47))
    }.flatten()
    is OnCue -> if (phase == Phase.FATE && seat != null) listOf(puppet(seat, bare(43, 14, 34, 56))) else emptyList()
    is QuickChange -> if (isOut) emptyList() else (if (phase == Phase.SHOWING) act.props else act.after).flatMapIndexed { at, prop ->
        shelved(at, prop, paper(at, act.changed.takeIf { phase == Phase.FATE }, done[seat]?.pick), bare(3 + at % 3 * 38, 22 + at / 3 * 32, 37, 31))
    }
}

/** A [prop] in front of a paper of that [make], which is touched for it, as large as its [place] lets it be. */
private fun shelved(at: Int, prop: Int, make: PanelMake, place: PilePlace.Cell): List<PileView> {
    val size = minOf(place.columns, place.rows) - 4

    return listOf(
        Panel(make).at(place, prop(at), PROPS[prop]),
        model(PileId("model$at"), Token(TokenSheet.STAGEPROPS.picture(prop), PROPS[prop]), bare(place.column + (place.columns - size) / 2, place.row + (place.rows - size) / 2, size, size)),
    )
}

private fun model(id: PileId, token: Token, place: PilePlace.Cell) = PileView(id, "", PileLayout.STACK, listOf(token), place, kind = PieceKind.MODEL)

private fun ShadowTheaterState.puppet(seat: Seat, place: PilePlace.Cell): PileView {
    val left = strings[seat.index]
    // In a crowd several have the same one, told apart by their names
    val picture = seat.index % PUPPETS.size
    val state = if (left == 0) "a ghost" else "on $left ${if (left == 1) "string" else "strings"}"

    return model(PileId("puppet", seat), Token(TokenSheet.PUPPETS.picture((2 - left) * PUPPETS.size + picture), "${PUPPETS[picture]}, $state"), place)
}

/** The name of [whose] puppet that is, on tape as a stage is marked with, in gold for the one that sees it. */
private fun tape(whose: Seat, seat: Seat?, place: PilePlace.Cell) = Panel(if (whose == seat) PanelMake.GOLD_TAPE else PanelMake.BLUE_TAPE, whose.named).at(place, PileId("tape", whose))

private fun ShadowTheaterState.onStage(seat: Seat?) = line(seats.filter { it in onStage }, seat)

/** Puppets in one line over their names. Of more than [ABREAST], every other one is a step farther back with its name over it, for all of their faces to show. */
private fun ShadowTheaterState.line(those: List<Seat>, seat: Seat?): List<PileView> {
    if (those.size > PUPPETS.size) return crowd(those, seat)

    val step = minOf(WIDE, 102 / those.size.coerceAtLeast(1))
    val isStaggered = those.size > ABREAST
    val taped = if (isStaggered) step * 2 - 1 else step - 1

    return those.flatMapIndexed { at, whose ->
        val middle = 60 + (at * 2 - (those.size - 1)) * step / 2
        val isBehind = isStaggered && at % 2 == 1
        fun across(wide: Int, row: Int, rows: Int) = bare((middle - wide / 2).coerceIn(0, 120 - wide), row, wide, rows)

        listOf(puppet(whose, across(WIDE, if (isBehind) 28 else 36, HIGH)), tape(whose, seat, across(taped, if (isBehind) 22 else 73, 6)))
    }
}

/** Puppets in rows, for more than one line has room for, each over its name. */
private fun ShadowTheaterState.crowd(those: List<Seat>, seat: Seat?): List<PileView> = those.flatMapIndexed { at, whose ->
    val place = bare(2, 22, 116, 57).standing(at, those.size)
    val high = place.rows - 4

    listOf(puppet(whose, place.copy(rows = high)), tape(whose, seat, place.copy(row = place.row + high, rows = 4)))
}

/** Everyone's puppet as many boards along as it has run, a step nearer than the one before it, and [seat]'s own the nearest and the only one named, since its name would hide whoever is behind it. */
private fun ShadowTheaterState.race(seat: Seat?): List<PileView> {
    val deep = minOf(5 * seats.size, 20)

    return seats.sortedBy { it == seat }.flatMapIndexed { at, whose ->
        // Two are as near as each other among more than there are steps, so side by side
        val aside = if (seats.size > deep) at % 2 else 0
        val middle = 11 + boards[whose.index] * 48 / 5 - aside
        val foot = 76 - (seats.lastIndex - at) * deep / seats.size

        listOfNotNull(puppet(whose, bare(middle - 9, foot - 29, 18, 29)), tape(whose, seat, bare(maxOf(middle - 10, 1), 74, 20, 6)).takeIf { whose == seat })
    }
}

/** How many cells one takes, with its arms out and its bar over it. */
private const val WIDE = 23
private const val HIGH = 37

/** How many have room for their names side by side. */
private const val ABREAST = 5

/** In the order of their pictures. */
private val PUPPETS = listOf("Heron", "Kettle", "Umbrella", "Moth", "Snail", "Bell", "Boot", "Cactus", "Fish", "Key")
private val PROPS = listOf("Candle", "Skull", "Crown", "Lantern", "Hourglass", "Dagger", "Top hat", "Goblet", "Poison", "Book", "Crystal ball", "Mask", "Drum", "Rose", "Mirror", "Watch")
