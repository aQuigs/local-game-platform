package com.sqftware.gamenight.games.whosit

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** A [card] that has been used to ask a [question], which one for [Question.ANY] has not got on it. */
@Serializable
data class Asked(val card: Question, val question: Question = card)

/** How far the turn of a seat has come. */
@Serializable
sealed interface Phase {
    /** Whom it has said that some of the others are, in turn after it. */
    val named: List<Role> get() = emptyList()

    /** It asks, or guesses. If it has asked already, [yes] is who said that. */
    @Serializable
    data class Asking(val yes: Seat? = null) : Phase

    /** It may ask [whom] anything. */
    @Serializable
    data class Choosing(val whom: Seat) : Phase

    @Serializable
    data class Answering(val whom: Seat, val asked: Asked) : Phase

    /** It may guess before its turn is over, since [no] is who said that. */
    @Serializable
    data class Refused(val no: Seat) : Phase

    /** Until it has named the last, it can go back to what it did [before]. */
    @Serializable
    data class Guessing(val before: Phase, override val named: List<Role> = emptyList()) : Phase

    /** The Answer Box goes around once everyone is named: so many of the others have [answered], and once all have, it goes back to be opened. */
    @Serializable
    data class Passing(override val named: List<Role>, val answered: Int = 0) : Phase

    /** It has looked in the box. */
    @Serializable
    data class Guessed(override val named: List<Role>) : Phase
}

@Serializable
data class WhositState(
    /** Who each seat is. */
    val characters: List<Role>,
    val hands: List<List<Question>>,
    val deck: List<Question>,
    val turn: Seat,
    /** For the next time the discards are shuffled. */
    val seed: Long,
    val phase: Phase = Phase.Asking(),
    /** What each seat has said yes to. */
    val yeses: List<Set<Question>> = characters.map { emptySet() },
    val discards: List<Asked> = emptyList(),
) {
    val seats get() = seats(characters.size)
    val others get() = (seats - turn).inTurnAfter(turn)
    val hand get() = hands[turn.index]

    /** Who has the Answer Box to put their chip in. */
    val holder get() = (phase as? Phase.Passing)?.let { others.getOrNull(it.answered) }

    /** Whose move it is. */
    val actor get() = (phase as? Phase.Answering)?.whom ?: holder ?: turn

    val guesses: Map<Seat, Role> get() = others.zip(phase.named).toMap()

    /** How many of those are right. */
    val right get() = others.count(::isGuessed)
    val winner get() = turn.takeIf { phase is Phase.Guessed && right == others.size }

    fun characterOf(seat: Seat) = characters[seat.index]

    /** Whether [seat] is who it has been named as. */
    fun isGuessed(seat: Seat) = guesses[seat] == characterOf(seat)

    fun yesesOf(seat: Seat) = yeses[seat.index]

    fun holding(hand: List<Question>) = copy(hands = hands.with(turn, hand))
}

/** Whosit?: each seat is somebody, and finds out who all the others are by what they say yes to. Some of them lie. */
object Whosit : Game<WhositState> {
    override val name = "Whosit?"
    override val overview = "Each of you is secretly one of the people on the board. Ask yes-or-no questions to work out who everyone is, but a few of the characters lie."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = WhositState.serializer()
    override val players = 3..6
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(90)
    override val hasHands = true
    override val deals = true
    override val wire = 280

    internal val yes = Move.Say("Yes")
    internal val no = Move.Say("No")
    internal val guess = Move.Say("Guess")
    internal val back = Move.Say("Don't guess")
    internal val open = Move.Say("Open the box", at = listOf(AnswerBox.box))

    internal val deck = PileId("deck")
    internal val discards = PileId("discards")

    /** Where the question that is asked lies. */
    internal val asked = PileId("asked")

    /** The spaces of the board, clockwise from its far left corner, by column and row. */
    private val spaces = (0..5).map { it to 0 } + (1..4).map { 5 to it } + (5 downTo 0).map { it to 5 } + (4 downTo 1).map { 0 to it }

    fun hand(seat: Seat) = PileId("hand", seat)

    fun character(seat: Seat) = PileId("character", seat)

    fun face(role: Role) = PileId(role.name)

    /** One of the questions to choose from. */
    fun choice(question: Question) = PileId(question.name)

    override fun howToPlay(rules: Rules) = howToPlay

    override fun start(players: Int, rules: Rules, seed: Long): WhositState {
        val random = Random(seed)
        val cards = Question.entries.flatMap { question -> List(question.cards) { question } }.shuffled(random)
        val dealt = fullHand(players) * players

        return WhositState(
            Role.entries.shuffled(random).take(players),
            cards.take(dealt).chunked(fullHand(players)),
            cards.drop(dealt),
            turn = seats(players).random(random),
            seed,
        )
    }

    private fun fullHand(players: Int) = if (players < 5) 7 else 5

    override fun choices(state: WhositState, seat: Seat): List<Choice<WhositState>> = with(state) {
        if (seat != actor) return emptyList()

        when (phase) {
            is Phase.Answering -> characterOf(seat).answersTo(phase.asked.question).map { isYes -> (if (isYes) yes else no).then { answered(phase, isYes) } }
            is Phase.Asking -> asks() + guessing() + listOfNotNull(ending().takeIf { hand.isEmpty() })
            is Phase.Choosing -> Questions.map { question -> Move.Take(choice(question), asked).then { copy(phase = Phase.Answering(phase.whom, Asked(Question.ANY, question))) } }
            is Phase.Refused -> listOf(guessing(), ending())
            is Phase.Guessing -> names(phase) + back.then { copy(phase = phase.before) }
            is Phase.Passing -> listOf(if (holder == null) open.then { copy(phase = Phase.Guessed(phase.named)) } else answering(phase))
            is Phase.Guessed -> listOf(ending())
        }
    }

    /** The Answer Box goes around once everyone has been named, and a card is drawn for one that was asked. */
    override fun onward(state: WhositState): WhositState? = with(state) {
        when (phase) {
            is Phase.Guessing -> if (phase.named.size < others.size) null else copy(phase = Phase.Passing(phase.named))
            is Phase.Asking, is Phase.Refused -> drawn()
            else -> null
        }
    }

    override fun outcome(state: WhositState): Outcome? = wonBy(setOfNotNull(state.winner), state.seats.size)

    override val stats: Stats<WhositState> = Stats(
        count("Questions asked") { seat -> before.phase is Phase.Answering && before.turn == seat },
        count("Told yes") { seat -> before.phase is Phase.Answering && before.turn == seat && move == yes },
        count("Lies told") { seat -> this.seat == seat && (before.phase as? Phase.Answering)?.run { asked.question.isTrueOf(before.characterOf(whom)) != (move == yes) } == true },
        count("Wrong guesses") { seat -> guessed(seat)?.let { it < after.others.size } },
        most("Most right at once") { seat -> guessed(seat) },
        rounds = Rounds("turn") { after.turn != before.turn || outcome(after) != null },
    )

    /** How many of the others [seat] guesses right with this, if it does. */
    private fun Change<WhositState>.guessed(seat: Seat): Int? = if (after.turn == seat && starts { it.phase is Phase.Guessed }) after.right else null

    // What a character is guessed to be is for the host to show
    override fun showsAtOnce(move: Move, view: TableView) = !(move is Move.Play && move.to.seat?.let(::character) == move.to)

    override fun view(state: WhositState, seat: Seat): TableView = with(state) {
        val isChoosing = phase is Phase.Choosing && seat == turn
        val around = if (isChoosing) Questions.map { pile(choice(it), "", PieceKind.PHRASE, listOf(it.phrase)) } else Role.entries.map { pile(face(it), it.word, PieceKind.HEADSHOT, listOf(it.space)) }
        val middle = answerBox(seat) ?: listOf(
            pile(Whosit.deck, "Questions", PieceKind.PHRASE, deck.map { null }, PilePlace.Cell(1, 1, Shade.MARQUEE, columns = 2)),
            pile(Whosit.discards, "Discards", PieceKind.PHRASE, discards.map { it.question.phrase }, PilePlace.Cell(1, 4, Shade.MARQUEE, columns = 2)),
            pile(Whosit.asked, name, PieceKind.PHRASE, asked(), PilePlace.Cell(1, 2, Shade.MARQUEE, columns = 2, rows = 2), PileLayout.COLUMN),
        )
        val held = hands[seat.index].map { it.phrase }
        val hand = PileView(hand(seat), "Hand", PileLayout.SPREAD, held, gaps = (held.size until fullHand(seats.size)).toSet(), kind = PieceKind.PHRASE)

        TableView(around.zip(spaces) { pile, (column, row) -> pile.copy(place = PilePlace.Cell(column, row, Shade.PRINTED)) } + middle + seats.map { card(it, seat) } + hand, notice(seat), seats.flatMap { facts(it) } + found(seat), ask = if (seat == holder) "Put your chip in YES or NO" else "")
    }

    /** What [viewer] sees of the character card of [seat], with whoever it has been guessed to be. Its own lies in the middle of the board, to be looked at. */
    private fun WhositState.card(seat: Seat, viewer: Seat): PileView {
        val isSeen = seat == viewer || winner != null
        val pieces = listOf(characterOf(seat).card.takeIf { isSeen }) + listOfNotNull(guesses[seat]?.card)

        return if (seat == viewer) {
            pile(character(seat), "You", PieceKind.HEADSHOT, pieces, PilePlace.Cell(3, 1, Shade.MARQUEE, columns = 2, rows = 4), PileLayout.COLUMN)
        } else {
            pile(character(seat), "", PieceKind.HEADSHOT, pieces, layout = if (isSeen || pieces.size > 1) PileLayout.ROW else PileLayout.STACK)
        }
    }

    private fun WhositState.asked(): List<Phrase> = when (phase) {
        is Phase.Choosing -> listOf(Question.ANY.phrase)
        is Phase.Answering -> listOf(phase.asked.question.phrase)
        else -> emptyList()
    }

    /** The Answer Box once a guess has been made, which only the one who made it looks into, unless they won. */
    private fun WhositState.answerBox(viewer: Seat): List<PileView>? = when (phase) {
        is Phase.Passing -> AnswerBox.closed(isHere = viewer == holder, answered = isGuessed(viewer).takeIf { viewer in others.take(phase.answered) })
        is Phase.Guessed -> if (viewer == turn || winner != null) AnswerBox.opened(yes = right, no = others.size - right) else AnswerBox.closed(isHere = false, answered = null)
        else -> null
    }

    /** What [viewer] alone has seen in the box. */
    private fun WhositState.found(viewer: Seat): List<Fact> = listOf(Fact("$right yes, ${others.size - right} no", isSecret = true)).filter { phase is Phase.Guessed && winner == null && viewer == turn }

    /** One even before there are any, which keeps room for them. */
    private fun WhositState.facts(seat: Seat): List<Fact> = yesesOf(seat).map { it.told }.ifEmpty { listOf("no yeses") }.map { Fact(it, seats = setOf(seat)) }

    private fun WhositState.notice(viewer: Seat): Notice? = when (phase) {
        is Phase.Asking -> phase.yes?.let { Notice("says yes", it) } ?: Notice("Ask anyone a question").takeIf { viewer == turn }
        is Phase.Choosing -> if (viewer == turn) Notice("Ask which question?") else Notice("is asked", phase.whom)
        is Phase.Answering -> if (viewer == phase.whom) Notice("asks you", turn) else Notice("is asked", phase.whom)
        is Phase.Refused -> Notice("says no", phase.no)
        is Phase.Guessing -> others.getOrNull(phase.named.size)?.let { Notice("is…", it) } ?: Notice("has guessed", turn)
        is Phase.Passing -> if (viewer == holder) Notice("says you are the ${guesses.getValue(viewer).word}", turn) else Notice("has the Answer Box", actor)
        is Phase.Guessed -> if (winner == null) Notice("is wrong", turn) else Notice("knows who everyone is!", turn)
    }

    private fun WhositState.asks() = hand.flatMapIndexed { position, card ->
        others.map { whom ->
            Move.Play(hand(turn), listOf(position), character(whom)).then {
                holding(hand.filterIndexed { index, _ -> index != position }).copy(phase = if (card == Question.ANY) Phase.Choosing(whom) else Phase.Answering(whom, Asked(card)))
            }
        }
    }

    private fun WhositState.guessing() = guess.then { copy(phase = Phase.Guessing(phase)) }

    private fun WhositState.ending() = endTurn.then { copy(turn = others.first(), phase = Phase.Asking()) }

    private fun WhositState.names(phase: Phase.Guessing) = (Role.entries - characterOf(turn) - phase.named.toSet()).map { role ->
        Move.Play(face(role), listOf(0), character(others[phase.named.size]), word = "The ${role.word}").then { copy(phase = phase.copy(named = phase.named + role)) }
    }

    /** Whoever has the box says honestly whether they were guessed, even one who lies. */
    private fun WhositState.answering(phase: Phase.Passing) =
        Move.Play(AnswerBox.chip, listOf(0), AnswerBox.slot(isYes = isGuessed(actor))).then { copy(phase = phase.copy(answered = phase.answered + 1)) }

    private fun WhositState.answered(phase: Phase.Answering, isYes: Boolean): WhositState = when {
        isYes -> copy(yeses = yeses.with(phase.whom, yesesOf(phase.whom) + phase.asked.question), phase = Phase.Asking(phase.whom))
        else -> copy(discards = discards + phase.asked, phase = Phase.Refused(phase.whom))
    }

    private fun WhositState.drawn(): WhositState? = when {
        hand.size == fullHand(seats.size) || deck.isEmpty() && discards.isEmpty() -> null
        deck.isEmpty() -> copy(deck = discards.map { it.card }.shuffled(Random(seed)), discards = emptyList(), seed = seed + 1)
        else -> holding(hand + deck.last()).copy(deck = deck.dropLast(1))
    }
}

internal fun pile(id: PileId, label: String, kind: PieceKind, pieces: List<Piece?>, place: PilePlace = PilePlace.AtSeat, layout: PileLayout = PileLayout.STACK) = PileView(id, label, layout, pieces, place, kind = kind)
