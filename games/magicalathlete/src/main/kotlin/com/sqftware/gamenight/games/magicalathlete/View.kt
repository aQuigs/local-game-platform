package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.games.magicalathlete.MagicalAthlete.called
import com.sqftware.gamenight.games.magicalathlete.MagicalAthlete.caller
import com.sqftware.gamenight.games.magicalathlete.MagicalAthlete.die
import com.sqftware.gamenight.games.magicalathlete.MagicalAthlete.hand
import com.sqftware.gamenight.games.magicalathlete.MagicalAthlete.held
import com.sqftware.gamenight.games.magicalathlete.MagicalAthlete.offered
import com.sqftware.gamenight.games.magicalathlete.MagicalAthlete.predictions
import com.sqftware.gamenight.games.magicalathlete.MagicalAthlete.racing
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Foot
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Pawns
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.laid

/** How many cells across and down the picture of a racer is, which stands in the middle of its foot, and how tall most are in it. */
private const val TALL = 16
private const val USUAL = 10.7

/** Everyone sees the same but for the racers in others' hands and what is being picked. */
internal fun MagicalAthleteState.seenBy(viewer: Seat): TableView {
    // The racers that lie in place of the track, for a seat to pick from
    val cards = race?.offered.orEmpty().ifEmpty { line }
    val atSeats = seats.flatMap { seat ->
        when (phase) {
            is Phase.Drafting -> listOf(handOf(seat, viewer))
            // Each has as many left as the next, and while it rolls, its die lies in place of who will race
            else -> listOfNotNull(handOf(seat, viewer).takeIf { seat == viewer }, racingOf(seat, viewer).takeIf { phase !is Phase.RollingOff })
        }
    }
    val prizes = if (phase is Phase.Raced) emptyList() else podium(PRIZES[races])
    val racers = race?.tokens()?.values.orEmpty().sortedWith(compareBy({ it.glow.isEmpty() }, { (it.place as PilePlace.Cell).row }))
    val inMiddle = if (cards.isEmpty()) dice() + prizes + racers else laidOut(cards) + dice().filter { it.id.seat != null }

    return TableView(atSeats + inMiddle, notice(), facts(), deck = Deck.RACERS, board = track.board.takeIf { cards.isEmpty() }, ask = ask(viewer))
}

/** The cards that a power has its player pick from, if one does now. */
private val Race.offered get() = asked?.let { asked -> answers(asked).mapNotNull { (it.pick as? Pick.Card)?.racer } }.orEmpty()

private const val ACROSS = 4

private fun laidOut(cards: List<Racer?>) = cards.mapIndexed { at, racer -> PileView(offered(at), "", PileLayout.STACK, listOfNotNull(racer?.card)) }.laid(across = if (cards.size < ACROSS) cards.size else ACROSS)

private fun MagicalAthleteState.handOf(seat: Seat, viewer: Seat) = PileView(if (races == 0 && (phase is Phase.Drafting || phase is Phase.RollingOff)) held(seat) else hand(seat), "Racers", PileLayout.SPREAD, teams[seat.index].map { it.card.takeIf { seat == viewer } })

private fun MagicalAthleteState.racingOf(seat: Seat, viewer: Seat): PileView {
    val picked = (phase as? Phase.Picking)?.picked?.get(seat.index)?.map { it.card.takeIf { seat == viewer } }
    val runners = race?.runners?.filter { it.seat == seat }.orEmpty()

    return PileView(racing(seat), "Racing", PileLayout.ROW, picked ?: runners.map { it.racer.card }, faded = runners.indices.filter { runners[it].out != null }.toSet(), glow = runners.indices.filter { runners[it].id == race?.cause && race?.isOver == false }.associateWith { Glow.WON })
}

/** What a race pays its first two, where they will stand. */
internal fun podium(prizes: Pair<Chip, Chip>) = listOf(
    PileView(PileId("gold"), "1st place", PileLayout.STACK, listOf(prizes.first.token), bare(4, 20, 7, 7), kind = PieceKind.TOKEN),
    PileView(PileId("silver"), "2nd place", PileLayout.STACK, listOf(prizes.second.token), bare(5, 27, 6, 6), kind = PieceKind.TOKEN),
)

/** As the numbers on every die of the game are painted, from 1. */
private val INKS = listOf(Dye.RED, Dye.BLUE, Dye.YELLOW, Dye.PURPLE, Dye.GREEN, Dye.PINK)
private val COLORS = listOf(Dye.PURPLE, Dye.ORANGE, Dye.BLUE, Dye.YELLOW, Dye.PINK, Dye.WHITE)

internal fun dieOf(seat: Seat, face: Int?) = OddDie(DieShape.ROUNDED, COLORS[seat.index], face?.toString().orEmpty(), face?.let { INKS[it - 1] })

private fun MagicalAthleteState.dice(): List<PileView> {
    fun lying(id: PileId, seat: Seat, face: Int?, rolls: Int, place: PilePlace = PilePlace.InMiddle, label: String = "Die") =
        PileView(id, label, PileLayout.ROW, listOf(dieOf(seat, face)), place, kind = PieceKind.DIE, rolls = listOf(rolls))

    // One lies by the track from the first pick to the end of a race, for that to stay where it is
    return when (phase) {
        is Phase.RollingOff -> phase.rolling.sortedBy { it.index }.map { lying(die(it), it, phase.faces[it], if (it in phase.faces) 1 else 0) }
        is Phase.Racing -> phase.race.run {
            duel?.run { listOf(caller to by, called to against).map { (pile, who) -> lying(pile, runners[who].seat, rolled[who], if (who in rolled) 1 else 0, label = "${runners[who]}") } } ?: listOf(lying(MagicalAthlete.die, mover.seat, turn.face, rolls).copy(tally = turn.tally)) + guessed()
        }
        is Phase.Drafting -> emptyList()
        is Phase.Picking -> listOf(lying(MagicalAthlete.die, phase.first, null, 0))
        is Phase.Raced -> phase.race.run { listOf(lying(MagicalAthlete.die, mover.seat, turn.face, rolls)) }
    }
}

/** The numbers that its player may say it will roll, if its power has them say one. */
private fun Race.guessed() = if (optionsOf(mover.seat).none { it.pick is Pick.Face }) emptyList() else {
    listOf(PileView(predictions, "Prediction", PileLayout.ROW, Die.faces.map { dieOf(mover.seat, it) }, kind = PieceKind.DIE, faded = turn.guess?.let { guess -> Die.faces.filter { it != guess }.map { it - 1 }.toSet() }.orEmpty()))
}

internal fun movesOf(race: Race, pick: Pick): List<Move> = when (pick) {
    is Pick.Says -> listOf(Move.Say(pick.word))
    is Pick.At -> race.runners[pick.runner].let { runner ->
        listOf(Move.PointAt(racing(runner.seat), race.runners.filter { it.seat == runner.seat }.indexOf(runner), pick.word), Move.PointAt(race.tokens().getValue(runner.id).id, 0, pick.word))
    }
    is Pick.To -> listOf(Move.Say(if (pick.space == START) "Start" else "Space ${pick.space}", at = race.racing.filter { it.space == pick.space }.map { race.tokens().getValue(it.id).id }))
    is Pick.Card -> listOf(Move.PointAt(offered(race.offered.indexOf(pick.racer)), 0, "Pick"))
    is Pick.Face -> listOf(Move.PointAt(predictions, pick.face - 1))
    is Pick.Roll -> listOf(Move.Roll(if (race.duel == null) MagicalAthlete.die else if (pick.runner == race.duel.by) caller else called))
}

/** Where one racer alone on a [space] is drawn. */
internal fun standing(space: Int): PilePlace.Cell = standing(footOf(space))

internal fun between(spaces: List<Int>) = spaces.drop(1).dropLast(1).map(::standing)

private fun standing(foot: Foot) = STANDS.place(foot)

/** How any that share a space stand on it. */
private val STANDS = Pawns(PrintedBoard.MILDMILE, TokenSheet.MAGICALATHLETES, TALL, listOf(-2 to 0, 2 to 0, 0 to -1, -3 to 1, 3 to 1, 0 to 1))

/** Where the feet of [runner] are: in a place of its own at the Start and past the finish. */
private fun Race.feet(runner: Runner): Foot {
    val (across, down) = when {
        runner.place == 1 -> 5.0 to 26.0
        runner.place != null -> 10.0 to 31.0
        runner.space == START -> footOf(START).let { (across, down) -> across + (runner.id - (runners.size - 1) / 2.0) * 3 to down }
        else -> footOf(runner.space)
    }

    // One on its side turns about the middle of its picture, and lies as low as it stood
    return if (runner.isTripped && runner.isRacing) across + (TALL - USUAL) / 2 to down + (TALL - USUAL) else across to down
}

/** The racers on the track, each a pile that is another in each place, for it to be seen to go there. */
internal fun Race.tokens(): Map<Int, PileView> {
    val there = runners.filter { it.out == null }
    val piles = STANDS.piles(there.map { it.racer.token(it.isTripped && it.isRacing) }, there.map(::feet), via = { walked[there[it].id]?.let(::between).orEmpty() }) {
        if (there[it].place != null) "the finish" else if (there[it].space == START) "Start" else "space ${there[it].space}"
    }

    return there.zip(piles) { runner, pile -> runner.id to if (runner.id == cause && !isOver) pile.copy(glow = mapOf(0 to Glow.WON)) else pile }.toMap()
}

private fun MagicalAthleteState.notice(): Notice? = when (phase) {
    is Phase.RollingOff -> with(MagicalAthlete) { if (phase.faces.keys != phase.rolling) null else phase.winner?.let { Notice("goes first", it) } ?: Notice("A tie: roll again") }
    is Phase.Drafting -> Notice("is drafting", phase.order.first())
    is Phase.Picking -> Notice("goes first in race ${races + 1}", phase.first)
    is Phase.Racing -> phase.race.said
    is Phase.Raced -> phase.race.run { places.map { runners[it] }.distinct() }.let { Notice("${it.first()} wins race $races" + it.drop(1).joinToString("") { second -> ", ahead of $second" }) }
}

private fun MagicalAthleteState.facts(): List<Fact> {
    val runners = race?.runners.orEmpty().flatMap { runner ->
        val held = checkNotNull(race).heldBy(runner)

        listOfNotNull(
            Fact("$runner", "as $held", setOf(runner.seat)).takeIf { held != runner.racer },
            runner.predicted?.let { Fact("Predicts", "${race?.runners?.get(it)}", setOf(runner.seat)) },
        )
    }

    return listOf(Fact("Race", "${number + 1} of ${PRIZES.size}"), Fact(track.title)) + scores.facts("Points") + runners
}

private fun MagicalAthleteState.ask(viewer: Seat): String = when (phase) {
    is Phase.RollingOff -> if (viewer in phase.rolling && viewer !in phase.faces) "Roll for who goes first" else ""
    is Phase.Drafting -> if (viewer == phase.order.first()) "Draft a racer" else ""
    is Phase.Picking -> if (phase.picked[viewer.index].size < each) "Pick ${if (each == 1) "your racer" else "two racers"} for race ${races + 1}" else ""
    is Phase.Racing -> phase.race.ask(viewer)
    is Phase.Raced -> ""
}

private fun Race.ask(viewer: Seat): String {
    val options = optionsOf(viewer)
    val asked = asked

    return when {
        options.isEmpty() -> ""
        duel != null -> "Roll for the duel"
        picking != null -> "Whose power does $picking have?"
        asked != null -> asked.power.power.question(this, runners[asked.by], asked)
        turn.stage == Stage.CHOOSING -> "Which racer goes first?"
        turn.stage == Stage.ROLLED -> "$mover rolled a ${turn.face}"
        mover.isTripped -> "$mover stands up this turn"
        turn.guess == null && options.any { it.pick is Pick.Face } -> "What will you roll?"
        options.any { it.pick is Pick.At } -> "Swap spaces with a racer?"
        else -> ""
    }
}
