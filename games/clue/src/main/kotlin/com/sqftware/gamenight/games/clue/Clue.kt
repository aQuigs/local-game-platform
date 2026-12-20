package com.sqftware.gamenight.games.clue

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sheet
import com.sqftware.gamenight.table.SheetLine
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dealtOut
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random

/** How far the turn of a seat has come. */
sealed interface Phase {
    data object Starting : Phase

    /** It may go from where it stood to any of [targets], and from one square of hallway to another until it ends its turn. */
    data class Moving(val from: PileId, val targets: Set<PileId>) : Phase

    /** It has [picked] some of what it is to suggest, or to accuse of where there is a phase [before], which it can go back to. */
    data class Naming(val picked: List<ClueCard>, val before: Phase? = null) : Phase

    data object Suggested : Phase

    /** [seat] has none of what was suggested. */
    data class Passed(val seat: Seat) : Phase

    data class Showing(val seat: Seat) : Phase

    /** Whoever was the first to have any has shown one, if anyone did. */
    data object Answered : Phase

    /** It looks at what really happened, having [accused]. */
    data class Looking(val accused: List<ClueCard>) : Phase
}

/** A [card] that [by] let [to] see. */
data class Shown(val card: ClueCard, val by: Seat, val to: Seat)

/** The [cards] that were last suggested, which of them was [shown], if any, and whether that [isNews]. */
data class Suggestion(val cards: List<ClueCard> = emptyList(), val shown: Shown? = null, val isNews: Boolean = false)

data class ClueState(
    /** A suspect, a weapon and a room, as are all that is suggested. */
    val solution: List<ClueCard>,
    val hands: List<List<ClueCard>>,
    /** The room or the square that each token is on. */
    val where: Map<ClueCard, PileId>,
    /** Whoever is the first suspect. */
    val first: Seat,
    /** Feeds each roll and moves on with every use. */
    val seed: Long,
    val dice: List<Int>,
    val rolls: Int = 0,
    val turn: Seat = first,
    val phase: Phase = Phase.Starting,
    val out: Set<Seat> = emptySet(),
    /** Those whom others have suggested into another room since their last turn. */
    val summoned: Set<Seat> = emptySet(),
    val suggestion: Suggestion = Suggestion(),
    val shown: Set<Shown> = emptySet(),
    /** Everyone, if nobody is left to solve it. */
    val winners: Set<Seat> = emptySet(),
) {
    val seats get() = seats(hands.size)
    val suspect get() = suspectOf(turn)

    /** Where the seat whose turn it is stands, and the room that is. */
    val spot get() = where.getValue(suspect)
    val room get() = Room.entries.firstOrNull { it.pile == spot }

    /** The card that lies on the table. */
    val onShow get() = suggestion.shown?.takeIf { phase == Phase.Answered }

    val isOver get() = winners.isNotEmpty()

    fun suspectOf(seat: Seat) = Suspect.entries[(seat.index - first.index).mod(hands.size)]

    fun handOf(seat: Seat) = hands[seat.index]

    fun tokensOn(pile: PileId) = Tokens.filter { where[it] == pile }
}

/** Clue: who did it, where and with what? Each seat finds out by which cards the others have, and so can rule out. */
object Clue : Game<ClueState> {
    val diceOption = RuleOption.Pick("clue.dice", "Dice", choices = listOf(1, 2), default = 2, words = mapOf(1 to "One", 2 to "Two"))

    override val name = "Clue"
    override val players = 3..6
    override val options = listOf(diceOption)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(60, deal = 1)
    override val hasHands = true
    override val deals = true

    internal val passage = Move.Say("Secret passage")
    internal val suggest = Move.Say("Suggest")
    internal val accuse = Move.Say("Accuse")
    internal val back = Move.Say("Don't accuse")
    internal val putBack = Move.Say("Put them back")

    val dice = PileId("dice")

    /** Where a card is shown. */
    val shown = PileId("shown")
    internal val solution = PileId("solution")

    /** Where those to suggest or accuse of lie once picked. */
    internal val picked = PileId("picked")

    /** The middle of the board. */
    private val trayCell = PilePlace.Cell(9, 8, Shade.BARE, columns = 5, rows = 2)
    private val cardCell = PilePlace.Cell(9, 10, Shade.BARE, columns = 5, rows = 5)
    private val solutionCell = PilePlace.Cell(6, 10, Shade.BARE, columns = 11, rows = 5)

    fun hand(seat: Seat) = PileId("hand", seat)

    /** One of the cards to pick from. */
    fun choice(card: ClueCard) = PileId("pick ${card.name}")

    override fun howToPlay(rules: Rules) = paragraphs(
        "There has been a murder in the mansion. Be the first to work out who did it, in which room and with which weapon. A card for each is hidden, and the rest are dealt out.",
        "On your turn, roll ${if (rules[diceOption] == 1) "the die" else "the dice"} and tap where to go. In the hallway you move exactly as far as you rolled, but you can go into a room with steps to spare. You can't pass another player, or go back into the room you came from. From a corner room you can take the secret passage to the opposite corner instead.",
        "When you get to a room, suggest a suspect and a weapon. They are brought into that room. Then, starting on your left, the first player with any of the three cards has to show you one, and only you see which. Whatever you've seen can't be hidden.",
        "If a suggestion brings you into a room, you can make one there on your next turn instead of rolling.",
        "Keep track in your notebook. It fills in the cards you've seen, which are faded when you suggest or accuse, and you can add marks of your own.",
        "When you think you know, accuse on your turn. If you're right, you win! If you're wrong, you're out, but you still have to show cards. If everyone is wrong, nobody wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): ClueState {
        val random = Random(seed)
        val solution = listOf(Suspect.entries, Weapon.entries, Room.entries).map { it.random(random) }

        return ClueState(
            solution,
            (Deck - solution.toSet()).shuffled(random).dealtOut(players).map { hand -> hand.sortedBy(Deck::indexOf) },
            Mansion.starts + Weapon.entries.zip(Room.entries.shuffled(random)) { weapon, room -> weapon to room.pile },
            first = seats(players).random(random),
            seed = random.nextLong(),
            dice = List(rules[diceOption]) { Die.faces.first },
        )
    }

    override fun choices(state: ClueState, seat: Seat): List<Choice<ClueState>> = with(state) {
        if (seat != if (phase is Phase.Showing) phase.seat else turn) return emptyList()

        when (phase) {
            Phase.Starting -> listOfNotNull(
                Move.Roll(Clue.dice).then { rolled() },
                room?.passage?.let { to -> passage.then { walked(to.pile).goingOn(Phase.Moving(spot, emptySet())) } },
                room?.takeIf { turn in summoned }?.let { here -> suggest.then { goingOn(Phase.Naming(listOf(here))) } },
                accusing(),
            )
            is Phase.Moving -> walks(phase) + listOfNotNull(ending().takeIf { spot != phase.from || phase.targets.isEmpty() }, accusing())
            is Phase.Naming -> names(phase) + naming(phase)
            is Phase.Showing -> shows(phase.seat)
            Phase.Answered -> listOf(ending(), accusing())
            is Phase.Looking -> listOf(putBack.then { mistaken() })
            Phase.Suggested, is Phase.Passed -> emptyList()
        }
    }

    /** The roll that starts its next turn, unless it could take a secret passage then instead, or suggest where it was brought. */
    override fun premoves(state: ClueState, seat: Seat): List<Premove> = with(state) {
        val room = Room.entries.firstOrNull { it.pile == where.getValue(suspectOf(seat)) }
        val waits = seat != turn && seat !in out && phase != Phase.Showing(seat)

        if (waits && room?.passage == null && seat !in summoned) listOf(Premove(Move.Roll(Clue.dice))) else emptyList()
    }

    /** Whoever comes into a room is to suggest something, what is suggested is brought there, and each seat is asked in turn until one has a card to show. */
    override fun onward(state: ClueState): ClueState? = with(state) {
        when (phase) {
            is Phase.Moving -> room?.takeIf { spot != phase.from }?.let { copy(phase = Phase.Naming(listOf(it))) }
            Phase.Suggested -> gathered().askedAfter(turn)
            is Phase.Passed -> askedAfter(phase.seat)
            else -> null
        }
    }

    override fun waitingOn(state: ClueState, able: Set<Seat>) = if (onward(state) == null) able else setOf(state.turn)

    override fun outcome(state: ClueState): Outcome? = wonBy(state.winners, state.hands.size)

    override val stats: Stats<ClueState> = Stats(
        count("Suggestions") { seat -> starts { it.phase == Phase.Suggested } && before.turn == seat },
        count("Nobody had any") { seat -> before.phase is Phase.Passed && after.phase == Phase.Answered && before.turn == seat },
        atTheEnd("Cards seen") { seat -> shown.count { it.to == seat } },
        count("Cards shown") { seat -> this.seat == seat && before.phase is Phase.Showing },
        count("Secret passages") { seat -> moveOf(seat) == passage },
        count("Dragged to a room") { seat -> before.suspectOf(seat).let { before.turn != seat && before.where[it] != after.where[it] } },
        rounds = Rounds("turn") { starts { it.phase == Phase.Starting } || outcome(after) != null },
    )

    // A card shown leaves its place in the hand empty until it comes back
    override fun showsAtOnce(move: Move, view: TableView) = (move as? Move.Play)?.to != shown

    override fun view(state: ClueState, seat: Seat): TableView = with(state) {
        val naming = (phase as? Phase.Naming)?.takeIf { seat == turn }
        val away = onShow?.takeIf { it.by == seat }?.card
        val gaps = setOfNotNull(away?.let { handOf(seat).indexOf(it) })
        val hand = PileView(hand(seat), "Hand", PileLayout.SPREAD, (handOf(seat) - setOfNotNull(away)).map { it.card }, gaps = gaps, kind = PieceKind.PICTURE_CARD)

        TableView(
            (if (naming == null) board(seat) else toPickFrom(naming, known(seat).keys)) + hand,
            notice(seat),
            facts(seat),
            board = PrintedBoard.MANSION,
            notebook = notebook(seat),
        )
    }

    private fun ClueState.board(viewer: Seat): List<PileView> {
        val inReach = (phase as? Phase.Moving)?.takeIf { viewer == turn }?.targets.orEmpty()
        val rooms = Room.entries.map { room -> pile(room.pile, room.word, PieceKind.TOKEN, tokensOn(room.pile).map { it.token }, room.cell) }
        val hallway = (where.values + inReach).distinct().mapNotNull { Mansion.squares[it] }.map { square -> square.holding(tokensOn(square.pile).map { it.token }, PieceKind.TOKEN, Mansion.cell(square)) }
        val tray = pile(Clue.dice, "Dice", PieceKind.DIE, dice.map(::Die), trayCell).copy(rolls = dice.map { rolls })

        return rooms + hallway + tray + cards(viewer)
    }

    /** The card that is shown, or what really happened where somebody may look. */
    private fun ClueState.cards(viewer: Seat): PileView {
        if (phase is Phase.Looking || isOver) {
            return pile(Clue.solution, "", PieceKind.PICTURE_CARD, solution.map { card -> card.card.takeIf { viewer == turn || isOver } }, solutionCell)
        }

        return pile(Clue.shown, "", PieceKind.PICTURE_CARD, listOfNotNull(onShow).map { seen -> seen.card.card.takeIf { viewer == seen.to || viewer == seen.by } }, cardCell)
    }

    /** Those [known] are faded, since they can't be what happened, but may still be suggested to mislead the others. */
    private fun toPickFrom(naming: Phase.Naming, known: Set<ClueCard>): List<PileView> {
        val across = if (naming.before == null) Suspect.entries.size else 7
        val cards = naming.choosable.mapIndexed { index, card ->
            pile(choice(card), "", PieceKind.PICTURE_CARD, listOf(card.card).filter { card !in naming.picked }, PilePlace.Cell(index % across, index / across, Shade.CHOICE), PileLayout.STACK)
                .copy(faded = if (card in known) setOf(0) else emptySet())
        }

        return cards + pile(picked, "", PieceKind.PICTURE_CARD, naming.picked.map { it.card }, PilePlace.Cell(0, cards.size / across, Shade.CHOICE, columns = across))
    }

    private fun pile(id: PileId, label: String, kind: PieceKind, pieces: List<Piece?>, place: PilePlace, layout: PileLayout = PileLayout.SPREAD) = PileView(id, label, layout, pieces, place, kind = kind)

    /** What [viewer] sees said of the others, and of itself and of what was last suggested where everyone's is. */
    private fun ClueState.facts(viewer: Seat): List<Fact> {
        val others = (seats - viewer).flatMap { seat ->
            val cards = "${handOf(seat).size} cards"
            listOf(suspectOf(seat).word.substringAfter(' '), if (seat in out) "out, $cards" else cards).map { Fact(it, seats = setOf(seat)) }
        }
        val named = (phase as? Phase.Looking)?.accused ?: suggestion.cards

        return others + Fact("You are", suspectOf(viewer).word) + listOf(Fact(named.joinToString { it.word })).filter { named.isNotEmpty() }
    }

    private fun ClueState.notice(viewer: Seat): Notice? = when {
        isOver -> winners.singleOrNull()?.let { Notice("solved it!", it) } ?: Notice("Nobody solved it")
        phase is Phase.Naming && viewer == turn -> Notice(if (phase.before == null) "Who did it, and with what?" else "Who did it, with what, and where?")
        phase is Phase.Naming -> Notice(if (phase.before == null) "is suggesting…" else "is accusing…", turn)
        phase is Phase.Moving -> if (phase.targets.isNotEmpty()) Notice("rolls ${dice.sum()}", turn) else Notice(if (spot == phase.from) "can't move" else "takes the secret passage", turn)
        phase is Phase.Suggested -> Notice("suggests ${suggestion.cards.joinToString { it.word }}", turn)
        phase is Phase.Passed -> Notice("has none", phase.seat)
        phase is Phase.Showing -> if (viewer == phase.seat) Notice("needs to see a card", turn) else Notice("has a card to show", phase.seat)
        phase is Phase.Looking -> Notice("is wrong", turn)
        // Until the next turn is under way, for anyone who looked away
        !suggestion.isNews -> null
        suggestion.shown == null -> Notice("Nobody had any")
        else -> Notice(if (onShow?.to == viewer) "shows you a card" else "showed a card", suggestion.shown.by)
    }

    /** The cards that [viewer] has or has been shown, by whose they are. */
    private fun ClueState.known(viewer: Seat): Map<ClueCard, Seat> = handOf(viewer).associateWith { viewer } + shown.filter { it.to == viewer }.associate { it.card to it.by }

    private fun ClueState.notebook(viewer: Seat): Sheet {
        val known = known(viewer)

        return Sheet(
            listOf("Suspects" to Suspect.entries, "Weapons" to Weapon.entries, "Rooms" to Room.entries).flatMap { (heading, cards) ->
                listOf(SheetLine(heading, emptyList(), sum = true)) + cards.map { card -> SheetLine(card.word, seats.map { if (known[card] == it) "✓" else "" }) }
            },
        )
    }

    private val Phase.Naming.choosable: List<ClueCard> get() = if (before == null) Tokens else Deck

    private fun ClueState.rolled(): ClueState {
        val random = Random(seed)
        val faces = dice.map { Die.faces.random(random) }
        val taken = Suspect.entries.map(where::getValue).toSet() - spot

        return copy(seed = random.nextLong(), dice = faces, rolls = rolls + 1).goingOn(Phase.Moving(spot, Mansion.reach(spot, faces.sum(), taken)))
    }

    private fun ClueState.goingOn(next: Phase) = copy(phase = next, suggestion = suggestion.copy(isNews = false))

    private fun ClueState.walks(phase: Phase.Moving) = (phase.targets - spot).map { target ->
        Move.Play(spot, listOf(tokensOn(spot).indexOf(suspect)), target).then { walked(target) }
    }

    private fun ClueState.walked(to: PileId) = copy(where = where + (suspect to to))

    private fun ClueState.accusing() = accuse.then { goingOn(Phase.Naming(emptyList(), before = phase)) }

    private fun ClueState.ending() = endTurn.then { turnOver() }

    private fun ClueState.names(phase: Phase.Naming) = (phase.choosable - phase.picked.toSet()).map { card ->
        Move.Take(choice(card), picked).then { copy(phase = phase.copy(picked = (phase.picked.filterNot { it.javaClass == card.javaClass } + card).sortedBy(Deck::indexOf))) }
    }

    private fun ClueState.naming(phase: Phase.Naming): List<Choice<ClueState>> {
        val isWhole = phase.picked.size == solution.size

        return listOfNotNull(
            phase.before?.let { before -> back.then { copy(phase = before) } },
            (if (phase.before == null) suggest.then { suggested(phase.picked) } else accuse.then { accused(phase.picked) }).takeIf { isWhole },
        )
    }

    private fun ClueState.suggested(cards: List<ClueCard>) = copy(suggestion = Suggestion(cards, isNews = true), phase = Phase.Suggested)

    private fun ClueState.gathered(): ClueState {
        val moved = suggestion.cards.filter { it !is Room && where[it] != spot }
        val others = seats.filter { suspectOf(it) in moved }

        return copy(where = where + moved.associateWith { spot }, summoned = summoned + others)
    }

    private fun ClueState.askedAfter(seat: Seat): ClueState {
        val asked = seats.inTurnAfter(seat).first()

        return copy(phase = if (asked == turn) Phase.Answered else if (matches(asked).isEmpty()) Phase.Passed(asked) else Phase.Showing(asked))
    }

    private fun ClueState.matches(seat: Seat) = handOf(seat).filter { it in suggestion.cards }

    private fun ClueState.shows(seat: Seat) = matches(seat).map { card ->
        val seen = Shown(card, seat, turn)

        Move.Play(hand(seat), listOf(handOf(seat).indexOf(card)), Clue.shown).then { copy(shown = shown + seen, suggestion = suggestion.copy(shown = seen), phase = Phase.Answered) }
    }

    private fun ClueState.accused(cards: List<ClueCard>) = copy(winners = if (cards == solution) setOf(turn) else emptySet(), phase = Phase.Looking(cards))

    /** Whoever is out is not to block a door. */
    private fun ClueState.mistaken(): ClueState {
        val now = walked(Mansion.doors[spot]?.pile ?: spot).copy(out = out + turn)

        return if (now.out.size == hands.size) now.copy(winners = now.out) else now.turnOver()
    }

    private fun ClueState.turnOver() = copy(turn = (seats - out).inTurnAfter(turn).first(), summoned = summoned - turn, phase = Phase.Starting)
}
