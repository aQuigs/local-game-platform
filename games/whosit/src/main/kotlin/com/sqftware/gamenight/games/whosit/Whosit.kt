package com.sqftware.gamenight.games.whosit

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Person
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** A [card] that has been used to ask a [question], which one for [Question.ANY] has not got on it. */
data class Asked(val card: Question, val question: Question = card)

/** How far the turn of a seat has come. */
sealed interface Phase {
    /** It asks, or guesses. If it has asked already, [yes] is who said that. */
    data class Asking(val yes: Seat? = null) : Phase

    /** It may ask [whom] anything. */
    data class Choosing(val whom: Seat) : Phase

    data class Answering(val whom: Seat, val asked: Asked) : Phase

    /** It may guess before its turn is over, since [no] is who said that. */
    data class Refused(val no: Seat) : Phase

    /** It has [named] some of the others, in turn after it. Until the last, it can go back to what it did [before]. */
    data class Guessing(val before: Phase, val named: List<Person> = emptyList()) : Phase

    /** It has looked in the box. */
    data class Guessed(val named: List<Person>) : Phase
}

data class WhositState(
    /** Who each seat is. */
    val characters: List<Person>,
    val hands: List<List<Question>>,
    val deck: List<Question>,
    val turn: Seat,
    /** For the next time the discards are shuffled. */
    val seed: Long,
    val phase: Phase = Phase.Asking(),
    /** What each seat has said yes to. */
    val yeses: List<Set<Question>> = characters.map { emptySet() },
    val discards: List<Asked> = emptyList(),
    val winner: Seat? = null,
) {
    val seats get() = seats(characters.size)
    val others get() = (seats - turn).inTurnAfter(turn)
    val hand get() = hands[turn.index]

    /** Whom the seat whose turn it is has said that each of the others is, as far as it has. */
    val guesses: Map<Seat, Person> get() = others.zip((phase as? Phase.Guessing)?.named ?: (phase as? Phase.Guessed)?.named ?: emptyList()).toMap()

    fun characterOf(seat: Seat) = characters[seat.index]

    fun yesesOf(seat: Seat) = yeses[seat.index]

    fun holding(hand: List<Question>) = copy(hands = hands.with(turn, hand))

    fun passed() = copy(turn = others.first(), phase = Phase.Asking())
}

private fun <T> List<T>.with(seat: Seat, theirs: T) = mapIndexed { index, each -> if (index == seat.index) theirs else each }

/** Whosit?: each seat is somebody, and finds out who all the others are by what they say yes to. Some of them lie. */
object Whosit : Game<WhositState> {
    override val name = "Whosit?"
    override val players = 3..6
    override val options = emptyList<RuleOption<*>>()
    override val medium = PieceKind.CHECKER
    override val hasHands = true

    internal val yes = Move.Say("Yes")
    internal val no = Move.Say("No")
    internal val guess = Move.Say("Guess")
    internal val back = Move.Say("Don't guess")
    internal val endTurn = Move.Say("End turn")

    internal val deck = PileId("deck")
    internal val discards = PileId("discards")

    /** Where the question that is asked lies, and then the box. */
    internal val asked = PileId("asked")

    /** The spaces of the board, clockwise from its far left corner, by column and row. */
    private val spaces = (0..7).map { it to 0 } + (1..2).map { 7 to it } + (7 downTo 0).map { it to 3 } + (2 downTo 1).map { 0 to it }

    fun hand(seat: Seat) = PileId("hand", seat)

    fun character(seat: Seat) = PileId("character", seat)

    fun face(person: Person) = PileId(person.name)

    /** One of the questions to choose from. */
    fun choice(question: Question) = PileId(question.name)

    override fun howToPlay(rules: Rules) = listOf(
        "You are each secretly one of the 20 characters on the board. Be the first to work out who everybody else is.",
        "On your turn, pick a question and tap the player to ask. They look at their own character, and answer yes or no. If it's yes, you can ask again. If it's no, your turn is over. What each player has said yes to is written by their name.",
        "Most characters tell the truth, but the ones in the corners don't. The Gangster and the Spy always lie, the Censor always says no, and the Director says whatever they like.",
        "When you think you know, guess who each of the other players is. They all secretly say whether you're right, and only you see how many said yes. If they all did, you win! If not, your turn is over.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): WhositState {
        val random = Random(seed)
        val cards = Question.entries.flatMap { question -> List(question.cards) { question } }.shuffled(random)
        val dealt = fullHand(players) * players

        return WhositState(
            Characters.keys.shuffled(random).take(players),
            cards.take(dealt).chunked(fullHand(players)),
            cards.drop(dealt),
            turn = seats(players).random(random),
            seed,
        )
    }

    private fun fullHand(players: Int) = if (players < 5) 7 else 5

    override fun choices(state: WhositState, seat: Seat): List<Choice<WhositState>> = with(state) {
        if (seat != if (phase is Phase.Answering) phase.whom else turn) return emptyList()

        when (phase) {
            is Phase.Answering -> characterOf(seat).answersTo(phase.asked.question).map { isYes -> (if (isYes) yes else no).then { answered(phase, isYes) } }
            is Phase.Asking -> asks() + guessing() + listOfNotNull(ending().takeIf { phase.yes != null || hand.isEmpty() })
            is Phase.Choosing -> Questions.map { question -> Move.Take(choice(question), asked).then { copy(phase = Phase.Answering(phase.whom, Asked(Question.ANY, question))) } }
            is Phase.Refused -> listOf(guessing(), ending())
            is Phase.Guessing -> names(phase) + back.then { copy(phase = phase.before) }
            is Phase.Guessed -> listOf(ending())
        }
    }

    /** The box is passed around once everyone has been named, and a card is drawn for one that was asked. */
    override fun onward(state: WhositState): WhositState? = with(state) {
        when (phase) {
            is Phase.Guessing -> if (phase.named.size < others.size) null else copy(phase = Phase.Guessed(phase.named), winner = turn.takeIf { guesses.all { (seat, person) -> characterOf(seat) == person } })
            is Phase.Asking, is Phase.Refused -> drawn()
            else -> null
        }
    }

    override fun outcome(state: WhositState): Outcome? = state.winner?.let { Outcome(listOf(setOf(it), state.others.toSet())) }

    override fun view(state: WhositState, seat: Seat): TableView = with(state) {
        val isChoosing = phase is Phase.Choosing && seat == turn
        val around = if (isChoosing) Questions.map { pile(choice(it), "", PieceKind.PHRASE, listOf(it.phrase)) } else Characters.keys.map { pile(face(it), it.word, PieceKind.PORTRAIT, listOf(it.portrait)) }
        val middle = listOf(
            pile(Whosit.deck, "Questions", PieceKind.PHRASE, deck.map { null }, PilePlace.Cell(1, 1, Shade.MARQUEE, columns = 2)),
            pile(Whosit.discards, "Discards", PieceKind.PHRASE, discards.map { it.question.phrase }, PilePlace.Cell(1, 2, Shade.MARQUEE, columns = 2)),
            pile(Whosit.asked, name, PieceKind.PHRASE, asked(seat), PilePlace.Cell(3, 1, Shade.MARQUEE, columns = 2, rows = 2), PileLayout.COLUMN),
        )
        val held = hands[seat.index].map { it.phrase }
        val hand = PileView(hand(seat), "Hand", PileLayout.SPREAD, held, gaps = (held.size until fullHand(seats.size)).toSet(), kind = PieceKind.PHRASE)

        TableView(around.zip(spaces) { pile, (column, row) -> pile.copy(place = PilePlace.Cell(column, row, Shade.PRINTED)) } + middle + seats.map { card(it, seat) } + hand, notice(seat), seats.flatMap { facts(it) })
    }

    private fun pile(id: PileId, label: String, kind: PieceKind, pieces: List<Piece?>, place: PilePlace = PilePlace.AtSeat, layout: PileLayout = PileLayout.STACK) = PileView(id, label, layout, pieces, place, kind = kind)

    /** What [viewer] sees of the character card of [seat], with whoever it has been guessed to be. Its own lies in the middle of the board, to be looked at. */
    private fun WhositState.card(seat: Seat, viewer: Seat): PileView {
        val isSeen = seat == viewer || winner != null
        val pieces = listOf(characterOf(seat).portrait.takeIf { isSeen }) + listOfNotNull(guesses[seat]?.portrait)

        return when {
            seat == viewer -> pile(character(seat), "You", PieceKind.PORTRAIT, pieces, PilePlace.Cell(5, 1, Shade.MARQUEE, columns = 2, rows = 2), PileLayout.COLUMN)
            else -> pile(character(seat), "", PieceKind.PORTRAIT, pieces, layout = if (isSeen || pieces.size > 1) PileLayout.ROW else PileLayout.STACK)
        }
    }

    private fun WhositState.asked(viewer: Seat): List<Phrase?> = when (phase) {
        is Phase.Choosing -> listOf(Question.ANY.phrase)
        is Phase.Answering -> listOf(phase.asked.question.phrase)
        is Phase.Guessed -> {
            val (right, wrong) = others.partition { characterOf(it) == guesses[it] }

            listOf(Phrase("${right.size} yes"), Phrase("${wrong.size} no")).map { half -> half.takeIf { viewer == turn } }
        }
        else -> emptyList()
    }

    /** One even before there are any, which keeps room for them. */
    private fun WhositState.facts(seat: Seat): List<Fact> = yesesOf(seat).map { it.told }.ifEmpty { listOf("no yeses") }.map { Fact(it, seats = setOf(seat)) }

    private fun WhositState.notice(viewer: Seat): Notice? = when (phase) {
        is Phase.Asking -> phase.yes?.let { Notice("says yes", it) } ?: Notice("Ask anyone a question").takeIf { viewer == turn }
        is Phase.Choosing -> if (viewer == turn) Notice("Ask which question?") else Notice("is asked", phase.whom)
        is Phase.Answering -> if (viewer == phase.whom) Notice("asks you", turn) else Notice("is asked", phase.whom)
        is Phase.Refused -> Notice("says no", phase.no)
        is Phase.Guessing -> others.getOrNull(phase.named.size)?.let { Notice("is…", it) } ?: Notice("has guessed", turn)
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

    private fun WhositState.ending() = endTurn.then { passed() }

    private fun WhositState.names(phase: Phase.Guessing) = (Characters.keys - characterOf(turn) - phase.named.toSet()).map { person ->
        Move.Play(face(person), listOf(0), character(others[phase.named.size]), word = "The ${person.word}").then { copy(phase = phase.copy(named = phase.named + person)) }
    }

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
