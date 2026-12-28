package com.sqftware.gamenight.games.guesswho

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Frame
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Person
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Portrait
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.toggled
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class GuessWhoState(
    val forgives: Boolean,
    /** Whoever stands on both trays, in that order. */
    val people: List<Person>,
    /** Who each seat is, for the other to find out. */
    val secrets: List<Person>,
    val turn: Seat,
    /** The order in which the faces of either tray seem to go down to whoever is across from it, which tells how many have and not who. */
    val falls: List<Int>,
    /** The seats that have turned up their own cards. Until both have, nobody is asked anything. */
    val ready: Set<Seat> = emptySet(),
    /** Who still stands on each seat's tray. */
    val up: List<Set<Person>> = secrets.map { people.toSet() },
    /** Whether the seat whose turn it is has said that it will guess. */
    val isGuessing: Boolean = false,
    /** What the last guess came to, until the next move. */
    val said: Notice? = null,
    val winner: Seat? = null,
) {
    val isUnderWay: Boolean get() = ready.size == secrets.size

    fun secretOf(seat: Seat) = secrets[seat.index]

    fun upFor(seat: Seat) = up[seat.index]

    /** With only [standing] on the tray of the seat whose turn it is. */
    fun with(standing: Set<Person>) = copy(up = up.mapIndexed { seat, theirs -> if (seat == turn.index) standing else theirs })

    fun passed() = copy(turn = turn.other, isGuessing = false)

    // A saved game is checked against its state's text, and some were saved before there were other people, whom [up] tells apart too
    override fun toString() = "GuessWhoState(forgives=$forgives, secrets=$secrets, turn=$turn, falls=$falls, ready=$ready, up=$up, isGuessing=$isGuessing, said=$said, winner=$winner)"
}

/** Guess Who: each seat finds out who the other is by asking, which is done out loud, and flips down whoever it cannot be. */
object GuessWho : Game<GuessWhoState> {
    val forgivesOption = RuleOption.Switch("guessWho.forgives", "A wrong guess only ends your turn", default = false)
    val customOption = RuleOption.Switch("guessWho.custom", "Custom characters", default = false)

    override val name = "Guess Who"
    override val overview = "Does your person wear glasses? Ask yes-or-no questions, flip down the faces that don't fit, and name the mystery person first."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = GuessWhoState.serializer()
    override val wire = 253
    override val players = 2..2
    override val options = listOf(customOption, forgivesOption)
    override val category = GameCategory.BOARD
    override val inPlay get() = recorded
    override val hasHands = true

    internal val guess = Move.Say("Guess")
    internal val back = Move.Say("Don't guess")

    /** Whom the game is sold with. */
    internal val classic = Person.entries.filter { it <= Person.TOM }
    internal val custom = Person.entries - classic

    /** How many stand in a row of a tray, which in the last has room for its own seat's card. */
    private const val ACROSS = 5

    fun face(person: Person, seat: Seat) = PileId(person.name, seat)

    fun mystery(seat: Seat) = PileId("mystery", seat)

    fun tray(seat: Seat) = PileId("tray", seat)

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): GuessWhoState {
        val random = Random(seed)
        val people = if (rules[customOption]) custom.shuffled(random).take(classic.size).sorted() else classic

        return GuessWhoState(rules[forgivesOption], people, people.shuffled(random).take(players), seats(players).random(random), people.indices.shuffled(random))
    }

    override fun choices(state: GuessWhoState, seat: Seat): List<Choice<GuessWhoState>> = state.copy(said = null).run {
        when {
            winner != null -> emptyList()
            seat !in ready -> listOf(Move.Flip(mystery(seat), mystery(seat), "See who you are").then { copy(ready = ready + seat) })
            seat != turn || !isUnderWay -> emptyList()
            isGuessing -> guesses() + back.then { copy(isGuessing = false) }
            else -> flips() + listOfNotNull(guess.then { copy(isGuessing = true) }.takeIf { upFor(seat).isNotEmpty() }, endTurn.then { passed() })
        }
    }

    override fun outcome(state: GuessWhoState): Outcome? = wonBy(setOfNotNull(state.winner))

    override val stats: Stats<GuessWhoState> = Stats(
        atTheEnd("Faces left") { seat -> upFor(seat).size },
        count("Stood back up") { seat -> after.upFor(seat).size > before.upFor(seat).size },
        count("Flipped the answer") { seat -> before.secretOf(seat.other) in before.upFor(seat) - after.upFor(seat) },
        count("Wrong guesses") { seat -> moveOf(seat) is Move.Play && after.winner != seat },
        rounds = Rounds("turn") { after.turn != before.turn || outcome(after) != null },
    )

    // Whether a guess is right, only the host knows
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: GuessWhoState, seat: Seat): TableView {
        val sought = state.secretOf(seat.other).takeIf { state.winner != null }

        fun cell(index: Int) = PilePlace.Cell(index % ACROSS, index / ACROSS, seat.frame.tray)

        fun pile(id: PileId, label: String, portrait: Portrait?, place: PilePlace, glow: Glow? = null) =
            PileView(id, label, PileLayout.STACK, listOf(portrait), place, kind = PieceKind.PORTRAIT, glow = listOfNotNull(glow).associateBy { 0 })

        // Whoever it was stands up at the end, even if flipped down by mistake
        val faces = state.people.mapIndexed { index, person ->
            pile(face(person, seat), person.word, Portrait(person, seat.frame, person in state.upFor(seat) || person == sought), cell(index), Glow.WON.takeIf { person == sought })
        }
        val mine = pile(mystery(seat), "Your person", Portrait(state.secretOf(seat)).takeIf { seat in state.ready }, cell(faces.size))
        val theirs = pile(mystery(seat.other), "", portrait = null, PilePlace.AtSeat)
        // Not once it is over, when they would pass for its score
        val facts = if (state.winner == null) seats(2).map { Fact("Faces up", "${state.upFor(it).size}", setOf(it)) } else emptyList()

        return TableView(faces + mine + theirs + state.behind(seat.other), state.said ?: state.prompt(seat), facts)
    }

    private val Seat.frame get() = if (index == 0) Frame.RED else Frame.BLUE

    /** The tray of [seat] from across the table. */
    private fun GuessWhoState.behind(seat: Seat): PileView {
        val down = falls.take(people.size - upFor(seat).size)

        return PileView(tray(seat), "${down.size} flipped down", PileLayout.ROW, falls.indices.map { Portrait(person = null, seat.frame, it !in down) }, kind = PieceKind.TRAY)
    }

    private fun GuessWhoState.flips() = people.map { person ->
        Move.Flip(face(person, turn), face(person, turn)).then { with(upFor(turn).toggled(person)) }
    }

    private fun GuessWhoState.guesses() = upFor(turn).map { person ->
        Move.Play(face(person, turn), listOf(0), mystery(turn.other), word = "Guess ${person.word}").then { guessed(person) }
    }

    private fun GuessWhoState.guessed(person: Person): GuessWhoState {
        val secret = secretOf(turn.other)

        return when {
            person == secret -> copy(winner = turn, said = Notice("guesses ${person.word}, and is right!", turn))
            forgives -> with(upFor(turn) - person).passed().copy(said = Notice("guesses ${person.word}, and is wrong", turn))
            else -> copy(winner = turn.other, said = Notice("guesses ${person.word}, but it's ${secret.word}!", turn))
        }
    }

    private fun GuessWhoState.prompt(seat: Seat) = when {
        !isUnderWay -> if (seat in ready) Notice("is looking at their card", seat.other) else Notice("Turn over your card")
        seat != turn -> Notice(if (isGuessing) "is about to guess" else "asks you a question", turn)
        isGuessing -> Notice("Who is it?")
        else -> Notice("Ask a yes-or-no question out loud")
    }
}
