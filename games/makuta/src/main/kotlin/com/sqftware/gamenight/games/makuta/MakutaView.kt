package com.sqftware.gamenight.games.makuta

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.closeTo
import kotlin.math.roundToInt

private val templePile = PileId("temple")

/** How many cells across the square that a section's picture fills, which leaves its tabs room at any turn. */
private const val SECTION = 72

/** How many cells across the temple, which stands in the middle of the lair, a space, and the Toa landing. */
private const val TEMPLE = 30
private const val SPACE = 8
private const val LANDING = 20

/** The whole island, which every seat sees alike but for the tokens of each, face up only to their own Toa, and the part looked at closely while somebody moves. */
internal fun MakutaState.seenBy(viewer: Seat): TableView {
    val frame = Frame(island.laid.keys + listOfNotNull(laying?.first))
    val board = sections(frame) + listOfNotNull(templeOf(frame)) + spaces(frame, viewer) + start(frame)

    return TableView(board + dice() + carried(viewer), notice(), facts(viewer), ask = ask(viewer), closely = closely(board))
}

/** The cells of the island, counted from the upper left corner of the squares of its sections. */
private class Frame(hexes: Collection<Hex>) {
    private val middles = hexes.map(Island::middle)
    private val left = middles.minOf { it.first } - SECTION / 2.0
    private val top = middles.minOf { it.second } - SECTION / 2.0

    /** So many cells across and [tall] down around [middle], [down] cells below it. */
    fun cell(middle: Pair<Double, Double>, across: Int, tall: Int = across, down: Int = 0, shade: Shade = Shade.SPACE) =
        PilePlace.Cell((middle.first - left - across / 2.0).roundToInt(), (middle.second + down - top - tall / 2.0).roundToInt(), shade, across, tall)
}

private val MakutaState.laying get() = (phase as? Phase.Laying)?.let { island.beyond(here) to Laid(it.section, it.turn) }

/** Each section laid, and the one being turned about to be laid. */
private fun MakutaState.sections(frame: Frame) = (island.laid.toList() + listOfNotNull(laying)).map { (hex, laid) ->
    val section = laid.section
    val token = Token(TokenSheet.MAKUTASECTIONS.picture(section.ordinal), section.title, turn = 60 * laid.turn)
    val place = frame.cell(Island.middle(hex), SECTION, shade = Shade.BARE)

    PileView(Makuta.pile(section), section.title, PileLayout.STACK, listOf(token), place, kind = PieceKind.SECTION)
}

private fun MakutaState.templeOf(frame: Frame) = lair?.let { hex ->
    PileView(templePile, Temple.name, PileLayout.STACK, listOf(Temple.copy(turn = 60 * temple)), frame.cell(Island.middle(hex), TEMPLE), kind = PieceKind.TOKEN)
}

/** Only what holds something, or can be gone to, so that every seat sees the same: whoever watches would keep what only some have as all of them last saw it. */
private fun MakutaState.spaces(frame: Frame, viewer: Seat): List<PileView> {
    val reach = when (phase) {
        is Phase.Moving -> phase.targets.keys
        Phase.Placing -> free()
        else -> emptyList()
    }
    val shown = (on.keys + chosen.map { at[it.index] } + reach).distinct() - landing

    return shown.map { spot ->
        val pieces = pawnsOn(spot).map { toaOf(it).pawn } + on[spot].orEmpty().map { seen(it, spot, viewer) }
        val isWon = spot == here && (phase as? Phase.Fought)?.isWon == true

        PileView(Makuta.pile(spot), island.ground(spot).word, PileLayout.SPREAD, pieces, frame.cell(island.middle(spot), SPACE), kind = PieceKind.TOKEN, glow = if (isWon) pieces.indices.associateWith { Glow.WON } else emptyMap())
    }
}

/** A lock face up once it is turned over, a Rahi while it is challenged, and whatever a Toa is to take to its own player, who picks it up. */
private fun MakutaState.seen(disc: Disc, spot: Spot, viewer: Seat): Token {
    val isHere = spot == here
    val isTaken = isHere && viewer == turn && phase is Phase.Taking
    val isChallenged = isHere && (phase is Phase.Fighting || phase is Phase.Fought) && disc is Rahi && disc == on[spot]?.last()

    return if (isTaken || isChallenged || disc is Lock && spot in opened) disc.face else disc.back
}

/** The Toa landing: the Toa on it above, and what was put on it face down below. */
private fun MakutaState.start(frame: Frame): List<PileView> {
    val middle = island.middle(landing)

    return listOf(
        PileView(Makuta.landed, Ground.LANDING.word, PileLayout.SPREAD, pawnsOn(landing).map { toaOf(it).pawn }, frame.cell(middle, LANDING, tall = 12, down = -3), kind = PieceKind.TOKEN),
        PileView(Makuta.returned, "Start", PileLayout.SPREAD, returned.map { it.back }, frame.cell(middle, 16, tall = 6, down = 6), kind = PieceKind.TOKEN),
    )
}

private fun MakutaState.dice() = PileView(Makuta.die, "Die", PileLayout.ROW, listOf(die.showing(face)), kind = PieceKind.DIE, rolls = listOf(rolls))

/** What each Toa carries on the spaces of its card, face up to its own player, to the one about to take from it with Kanohi Akaku, and to all where it was shown in a challenge. */
private fun MakutaState.carried(viewer: Seat) = chosen.map { seat ->
    val isSeen = seat == viewer || phase == Phase.Stealing && viewer == turn && at[seat.index] == here
    val shown = (phase as? Phase.Fought)?.takeIf { seat == turn }?.shown.orEmpty().toMutableList()
    val tokens = heldBy(seat).map { held -> if (isSeen || shown.remove(held)) held.face else held.back }

    PileView(Makuta.tokens(seat), "Tokens", PileLayout.ROW, tokens, kind = PieceKind.TOKEN, spaces = card.map { it.back }, on = toaOf(seat).card)
}

/** The part of the island around whoever moves, and what they may go to, while they do. */
private fun MakutaState.closely(board: List<PileView>): PilePlace.Cell? {
    val near = when {
        winner != null -> return null
        phase is Phase.Moving -> phase.targets.keys.map(Makuta::pile) + Makuta.pile(here)
        phase is Phase.Laying -> listOf(Makuta.pile(phase.section), Makuta.pile(here))
        phase == Phase.Turning || phase is Phase.Challenging -> listOf(templePile)
        phase == Phase.Choosing || phase == Phase.Placing -> return null
        else -> listOf(Makuta.pile(here))
    }.toSet()
    val cells = board.map { it.place as PilePlace.Cell }

    return board.filter { it.id in near }.map { it.place as PilePlace.Cell }.takeIf { it.isNotEmpty() }?.let { closeTo(it, cells, least = SECTION * 3 / 2) }
}

private fun MakutaState.notice(): Notice? = if (winner != null) Notice("defeats Makuta!", winner) else when (phase) {
    Phase.Choosing -> Notice("is choosing a Toa", turn)
    is Phase.Moving -> when {
        phase.roll == null -> Notice("flies with Kanohi Miru", turn)
        phase.targets.isEmpty() -> Notice("rolls ${phase.roll} and can't move", turn)
        else -> Notice("rolls ${phase.roll}", turn)
    }
    is Phase.Fighting -> Notice("challenges a ${rahi.beast.title}", turn)
    is Phase.Fought -> {
        val foe = if (phase.back == null) "Makuta" else "the ${rahi.beast.title}"
        Notice(if (phase.isWon) "beats $foe" else if (phase.total == phase.against && phase.back != null) "ties with $foe" else "loses to $foe", turn)
    }
    Phase.Turning -> Notice("challenges Makuta!", turn)
    is Phase.Challenging -> Notice("Makuta's power is ${phase.power}")
    is Phase.Laying -> Notice("lays the next board", turn)
    else -> null
}

private fun MakutaState.facts(viewer: Seat): List<Fact> {
    // While a Toa puts back what it took, the others go by the die it held before, which would else tell them that a Kakama or Kaukau went to the start
    fun dieWord(seat: Seat) = (if (seat != viewer && seat == turn && phase is Phase.Forfeiting) die else dieOf(seat)).takeIf { it != Dice.WHITE }?.word
    val others = (chosen - viewer).flatMap { seat -> listOfNotNull(toaOf(seat).title, dieWord(seat)).map { Fact(it, seats = setOf(seat)) } }
    val own = toa[viewer.index]?.let { listOfNotNull(Fact("You are", it.title), dieWord(viewer)?.let { die -> Fact("You roll", "the ${die.lowercase()}") }) }.orEmpty()
    val challenge = (phase as? Phase.Fought)?.let { fought ->
        val added = fought.shown.joinToString("") { " + ${it.title} ${it.bonus(toaOf(turn))}" }
        val sum = if (added.isEmpty()) "${fought.roll}" else "${fought.roll}$added = ${fought.total}"
        Fact("Challenge", if (fought.isTop && fought.back != null) "${fought.roll}, the highest" else "$sum against ${fought.against}")
    }
    val atGate = phase == Phase.AtGate || phase == Phase.Turning || phase is Phase.Challenging
    val lock = here.takeIf { atGate && it in opened }?.let { Fact("Lock", (on.getValue(it).single() as Lock).spokes.joinToString()) }

    return own + others + listOfNotNull(challenge, lock)
}

private fun MakutaState.ask(viewer: Seat): String {
    if (viewer != mover || winner != null) return ""
    val whose = toa[turn.index]?.title

    return when (phase) {
        Phase.Choosing -> "Choose your Toa"
        Phase.Starting -> if (Mask.MIRU in heldBy(turn)) "Roll, or fly with Kanohi Miru" else ""
        is Phase.Moving -> if (phase.targets.isEmpty()) "" else "Move your Toa"
        is Phase.Taking -> "Take what is there"
        is Phase.Forfeiting -> "That's too many: put one on the start"
        Phase.Gleaning -> "Take a token from the start, or end your turn"
        Phase.Stealing -> "Take one of their tokens"
        is Phase.Laying -> if (phase.turns.size > 1) "Turn the board as you like, then lay it" else "Lay the board"
        is Phase.Fighting -> "Roll to challenge the Rahi"
        is Phase.Losing -> "Put one of $whose's tokens under the Rahi"
        Phase.AtGate -> if (here !in opened) "Turn the lock over, or end your turn" else if (opens(turn, here)) "Challenge Makuta, or end your turn" else "Your keys don't open this lock"
        Phase.Turning -> "Roll the white die to turn the temple"
        is Phase.Challenging -> "Roll to challenge Makuta"
        Phase.Defeated -> "Take one of $whose's tokens to the start"
        Phase.Placing -> "Put $whose on any empty space"
        is Phase.Fought -> ""
    }
}
