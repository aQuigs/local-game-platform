package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.counted
import com.sqftware.gamenight.table.Token as TokenPiece

/**
 * Where everything lies in the middle of the table, in cells as much taller than wide as a card is: the box, beside it what is drawn from and what is in force, and under those
 * the actions of whoever looks. An event takes the place of the box and the actions while it is under way, and the box goes under what is beside it.
 */
private object Ground {
    private const val ACROSS = 120
    private const val BESIDE = 81
    private const val BUTTON = 13

    val event = bare(0, 0, 78, 82)

    fun box(isAside: Boolean) = if (isAside) bare(BESIDE, 61, 39, 21) else bare(0, 0, 78, 41)
    fun project(isAside: Boolean) = if (isAside) space(BESIDE + 6, 74, 14, 6) else space(13, 26, 25, 12)

    val deck = bare(BESIDE, 0, 15, 16)
    val hourglass = space(BESIDE + 16, 0, 23, 16)

    fun sack(token: Token) = space(BESIDE + 20 * token.ordinal, 17, 19, 10)
    fun bag(token: Token) = space(BESIDE + 6 + 20 * token.ordinal, 21, 7, 5)

    /** Those that whoever looks has a finger on come first, and none of them moves from under it. */
    fun mined(at: Int) = bare(BESIDE + BUTTON * at, 28, BUTTON, 13)
    fun button(at: Int) = space(BESIDE + BUTTON * at, 31, BUTTON, 10)
    fun inForce(buttons: Int) = minOf(BESIDE + BUTTON * buttons, ACROSS - BUTTON).let { bare(it, 28, ACROSS - it, 13) }

    fun action(action: Action) = bare(0, 42 + 8 * action.ordinal, ACROSS, 8)

    private fun space(column: Int, row: Int, columns: Int, rows: Int) = bare(column, row, columns, rows).copy(shade = Shade.SPACE)
}

private val firstCoin = TokenPiece(TokenSheet.DOOMEDTOKENS.picture(2), "1st Player Coin")
private val box = TokenPiece(TokenSheet.DOOMEDBOX.picture(0), "The Project")

private val Token.piece get() = TokenPiece(TokenSheet.DOOMEDTOKENS.picture(ordinal), word)
private val Token.sack get() = TokenPiece(TokenSheet.DOOMEDTOKENS.picture(3 + ordinal), "Bag")

/** How many minutes are left in each picture of the hourglass, which come after those of the tokens. */
private val SANDS = listOf(0.0, 0.25, 0.5, 0.75, 1.0, 1.5) + (2..15).map { it.toDouble() }

private fun button(isPressed: Boolean) = TokenPiece(TokenSheet.DOOMEDTOKENS.picture(if (isPressed) 26 else 25), if (isPressed) "Button with your finger on it" else "Button")

private fun hourglass(left: Int) = TokenPiece(TokenSheet.DOOMEDTOKENS.picture(5 + SANDS.indexOfFirst { it * 60 >= left }), "Hourglass")

/** What is on the action cards, as someone of this civilization has it. */
internal fun Action.row(civilization: Civilization): TokenPiece = TokenPiece(TokenSheet.DOOMEDACTIONS.picture(ordinal + if (civilization.bonus == this) Action.entries.size else 0), does)

internal val Civilization.card get() = TokenPiece(TokenSheet.CIVILIZATIONS.picture(ordinal), word)

internal val Event.face: Phrase
    get() = if (isClandestine) Phrase(text, "Clandestine – Read Silently\n$title", Paper.BLACK) else Phrase(text, "Public – Read Aloud\n$title", Paper.CREAM)

internal fun DoomedState.seenBy(seat: Seat): TableView =
    TableView(middle(seat) + everyone.flatMap { at(it, seat) } + players.filterNot(::isReal).flatMap(::playingAlong), notice, facts(seat), deck = Deck.DOOM, ask = ask(seat))

private fun pile(id: PileId, piece: TokenPiece, place: PilePlace, kind: PieceKind = PieceKind.KEY) = PileView(id, piece.name, PileLayout.STACK, listOf(piece), place, kind = kind)

private fun cards(id: PileId, cards: List<Laid>, place: PilePlace, layout: PileLayout) = PileView(id, "", layout, cards.map { card -> card.event.face.takeUnless { card.isDown } }, place)

internal fun DoomedState.middle(seat: Seat): List<PileView> {
    val event = underway?.event
    val isAside = event != null
    val buttons = laid.filter { it.hasButton && it.before == seat }

    return listOf(
        pile(WereDoomed.box, box, Ground.box(isAside)),
        lying(WereDoomed.project, Token.RESOURCE, project, Ground.project(isAside)),
        PileView(WereDoomed.deck, "Events", PileLayout.STACK, deck.map { null }, Ground.deck),
        pile(WereDoomed.hourglass, hourglass(left), Ground.hourglass, PieceKind.TOKEN),
        cards(WereDoomed.inForce, lying(null), Ground.inForce(buttons.size), PileLayout.SPREAD),
    ) + Token.entries.flatMap { listOf(pile(WereDoomed.sack(it), it.sack, Ground.sack(it), PieceKind.TOKEN), lying(WereDoomed.bag(it), it, minOf(bag(it), 1), Ground.bag(it)).copy(counters = emptyMap())) } +
        buttons.flatMapIndexed { at, card -> listOf(cards(WereDoomed.mined(card.event, seat), listOf(card), Ground.mined(at), PileLayout.STACK), pile(WereDoomed.button(card.event), button(card.held), Ground.button(at), PieceKind.TOKEN)) } +
        if (event != null) listOf(PileView(UNDERWAY, "", PileLayout.STACK, listOf(event.face), Ground.event)) else rows(seat)
}

/** So [many] tokens in one stack. */
private fun lying(id: PileId, token: Token, many: Int, place: PilePlace = PilePlace.AtSeat) =
    PileView(id, "", PileLayout.STACK, List(many) { token.piece }, place, kind = PieceKind.TOKEN, playsAtTouch = true).counted()

/** What [seat] can do, or whoever it chooses for, on their turn, with what they can't do now grayed out. */
private fun DoomedState.rows(seat: Seat): List<PileView> {
    val acting = (stage as? Stage.Act)?.turn?.takeIf { isReal(it) && chooser(it) == seat }
    val able = acting?.let(::actions)

    return Action.entries.map { action -> pile(WereDoomed.action(action), action.row(civilizations[(acting ?: seat).index]), Ground.action(action)).copy(faded = if (able != null && action !in able) setOf(0) else emptySet()) }
}

/** What lies before [seat], as [viewer] sees it. */
private fun DoomedState.at(seat: Seat, viewer: Seat): List<PileView> {
    // An ally is bound beyond death
    val before = cards(WereDoomed.before(seat), lying(seat), PilePlace.AtSeat, PileLayout.ROW)
    if (!isIn(seat)) return listOf(before).filter { it.pieces.isNotEmpty() }
    val hand = hands[seat.index]

    return listOf(PileView(WereDoomed.civilization(seat), "", PileLayout.ROW, if (seat == coin && stage != Stage.Flip) listOf(firstCoin) else emptyList(), kind = PieceKind.TOKEN, on = civilizations[seat.index].card)) +
        tokens(seat) +
        PileView(WereDoomed.held(seat), "", if (seat == viewer) PileLayout.SPREAD else PileLayout.ROW, hand.map { null }, secret = if (seat == viewer) hand.map { it.face } else emptyList()) +
        before +
        laid.filter { it.hasButton && it.before == seat && seat != viewer }.map { cards(WereDoomed.mined(it.event, seat), listOf(it), PilePlace.AtSeat, PileLayout.ROW) }
}

/** What [seat] has, or only that it won't say. */
private fun DoomedState.tokens(seat: Seat) = Token.entries.map { token ->
    lying(tokensOf(seat, token), token, seen(seat, token)).run { if (isHidden(seat, token)) copy(counters = emptyMap(), tags = mapOf(0 to Tag("?"))) else this }
}

/** Whether [at] is the Influence of whoever has [Event.COVER_UP]. */
internal fun TableView.isCoveredUp(at: PileId): Boolean = at.seat?.let { at == WereDoomed.tokens(it, Token.INFLUENCE) && Event.COVER_UP.face in pile(WereDoomed.before(it))?.pieces.orEmpty() } == true

private fun DoomedState.playingAlong(other: Seat) = listOf(PileView(cardOf(other), "", PileLayout.ROW, listOf(eventOf(other)?.face))) + tokens(other)

private fun DoomedState.facts(viewer: Seat): List<Fact> {
    val falling = asks.lastOrNull() as? Ask.Falling
    val seats = Fact("Seats on the rocket", "$built" + if (built == DoomedState.MOST_SEATS || left == 0) "" else " (${built + 1} at ${DoomedState.FIRST_SEAT + built * DoomedState.EACH_SEAT})")

    val hidden = Token.entries.filter { isIn(viewer) && isHidden(viewer, it) }.map { Fact(it.counted(this[viewer][it]), seats = setOf(viewer), isSecret = true) }

    return listOf(seats) + hidden + everyone.mapNotNull { seat ->
        val said = when {
            fates[seat.index] == Fate.OUT -> "Eliminated"
            fates[seat.index] == Fate.AWAY -> "Escaped"
            seat in seated -> "Has a seat"
            seat == falling?.at -> "Nuke lands in ${falling.wait}"
            countdown != null && seat in countdown.on -> "${if (asks.lastOrNull()?.isAnyones == true) "Decide" else "Out"} in ${countdown.left}"
            untouched(seat) != null -> "Card lost in ${untouched(seat)?.grace}"
            stage is Stage.Contribute && given[seat.index] > 0 -> "Gave ${given[seat.index]}"
            else -> null
        }

        said?.let { Fact(it, seats = setOf(seat)) }
    }
}

private val DoomedState.seated: List<Seat> get() = when (stage) {
    is Stage.Board -> stage.seated
    is Stage.Over -> stage.seated
    else -> emptyList()
}

/** The card whose button [seat] has yet to put a finger on. */
private fun DoomedState.untouched(seat: Seat): Laid? = laid.firstOrNull { it.isUntouched && it.before == seat && left > 0 }

private fun DoomedState.ask(seat: Seat): String = if (untouched(seat) != null) "Put a finger on the button, and keep it there" else when (val ask = asks.lastOrNull()) {
    is Ask.Read -> if (seat == ask.case.by) "Read it aloud" else ""
    is Ask.Pick -> if (seat in ask.of && ask.outcome == null) ask.asks else if (ask.outcome != null && seat in swayers) "Change the outcome for 1 Resource?" else ""
    is Ask.Tokens -> ask.owed[seat]?.let { owed ->
        when (ask.way) {
            Way.DISCARD -> "Discard ${tokens(owed)}"
            Way.TAKE -> "Take ${tokens(owed)}"
            Way.LOOT -> "Grab all you can!"
            Way.GIVE -> "Give away ${tokens(owed)}"
        }
    }.orEmpty()
    is Ask.Falling -> ""
    null -> when (stage) {
        Stage.Flip -> "Whoever turns the hourglass first starts"
        is Stage.Act -> if (chooser(stage.turn) != seat) "" else if (stage.turn == seat) "Take an action" else "Take an action for ${nameOf(stage.turn)}"
        is Stage.Contribute -> "Contribute to the Project?"
        Stage.Draw -> if (seat == coin) "Draw an event" else ""
        is Stage.Trade -> "Trade civilizations with whom?"
        else -> ""
    }
}

private fun tokens(many: Int) = "$many more token${if (many == 1) "" else "s"}"
