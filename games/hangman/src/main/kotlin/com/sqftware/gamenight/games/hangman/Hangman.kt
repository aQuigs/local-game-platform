package com.sqftware.gamenight.games.hangman

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Gallows
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Written
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.gained
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.words.WordList
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

@Serializable
data class HangmanState(
    val rules: Rules,
    val scores: Scores,
    /** Who thinks up the next word, or has thought up the one that is guessed at. */
    val setter: Seat,
    /** Whose turn it is to guess, or whose guess is being drawn, or null while a word is thought up, and once it is out. */
    val guesser: Seat? = null,
    /** Whether they are to guess the rest of it, and not a letter. */
    val isSolving: Boolean = false,
    /** How many words are done with. */
    val done: Int = 0,
    /** The one that is guessed at, or that everyone now reads. */
    val word: String = "",
    /** What its setter would have for a word, though it is not in the word list. */
    val unlisted: String? = null,
    /** Where in it its setter has written the letter in. */
    val written: Set<Int> = emptySet(),
    /** The letters that are not in it, and what it was wrongly guessed to be, each drawn as more of the man. */
    val missed: List<String> = emptyList(),
    /** What was guessed last, while its setter has yet to draw what comes of it. */
    val guess: String? = null,
    val said: Notice? = null,
    /** Whether everyone has had time to read the last word of all. */
    val isOver: Boolean = false,
)

/** Hangman: one player thinks up a word, and the others guess it a letter at a time, before the man hangs. */
object Hangman : Game<HangmanState> {
    private const val MAN = 6
    private val LENGTHS = 2..24

    /** Words, but not of the list, which is for games of longer ones. */
    private val SHORTEST = setOf("A", "I")

    val missesOption = RuleOption.Pick("hangman.misses", "Misses that hang the man", choices = listOf(MAN, Gallows.STROKES), default = MAN, words = mapOf(Gallows.STROKES to "${Gallows.STROKES}, with the gallows"))
    val wordsOption = RuleOption.Pick("hangman.words", "Words each player thinks up", choices = listOf(1, 2, 3), default = 2)

    val numbersOption = RuleOption.Switch("hangman.numbers", "Numbers in words", default = false)
    val batOption = RuleOption.Switch("hangman.bat", "The Batman symbol in words", default = false)

    override val name = "Hangman"
    override val overview = "Someone thinks of a word, and the rest guess it letter by letter. Every wrong letter adds a piece to the hanging man."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = HangmanState.serializer()
    override val wire = 59
    override val players = 2..MOST_SEATED
    override val usualMost = 8
    override val options = listOf(missesOption, wordsOption, numbersOption, batOption)
    override val category = GameCategory.WORDS
    override val inPlay get() = recorded
    override val hasHands = false

    /** Whoever thinks up a word types it where nobody else looks. */
    override val isPassedAround = true

    override fun howToPlay(rules: Rules) = listOfNotNull(
        Lesson(
            "One player secretly thinks up a word or a phrase. The others guess it, a letter at a time, before the man hangs. " +
                "Everyone thinks up ${if (rules[wordsOption] == 1) "one" else "${rules[wordsOption]}"}, and whoever has the most points at the end wins.",
        ),
        Lesson("A word can have numbers in it, which are called and written in one digit at a time.").takeIf { rules[numbersOption] },
        Lesson("A word can have the Batman symbol in it, which is called and written in as a letter is.").takeIf { rules[batOption] },
        Lesson(
            "Guessers take turns calling a letter. If the letter is in the word, whoever thought the word up taps the paper to write it in, once for each place it goes. " +
                "If it isn't, they tap to draw another part of the ${if (rules[missesOption] == MAN) "man" else "gallows, then of the man"}. ${rules[missesOption]} misses and he hangs.",
            title = "Calling a letter",
            shows = Illustration(
                listOf(sheet(rules, "1. A new word"), sheet(rules, "2. E is in it", "E"), sheet(rules, "3. S is not", "E", "S"), sheet(rules, "4. He hangs", "E", "SAITNLOUDC".take(rules[missesOption]))),
                "A new word is only a dash for each letter. Once E is called, every E in the word is written in. S is not in the word, so it is crossed out, and the drawing gets another part. After ${rules[missesOption]} misses the whole man is drawn, and he hangs.",
            ),
        ),
        Lesson("Think you know the word? On your turn, you can guess all of it instead. A wrong guess is one miss.", title = "Guessing the word"),
        Lesson("Whoever gets the word scores a point. If the man hangs, whoever thought the word up scores the point."),
    )

    private fun sheet(rules: Rules, caption: String, found: String = "", missed: String = ""): Scene {
        val word = "FREEZER"
        val state = HangmanState(rules, seats(2).associate { setOf(it) to 0 }, setter = Seat(0), guesser = Seat(1), word = word, written = word.indices.filter { "${word[it]}" == found }.toSet(), missed = missed.map { "$it" })

        return Scene(TableView(view(state, Seat(1)).piles), caption)
    }

    val paper = PileId("paper")

    val setWord = Move.Write("Use it", LENGTHS.first, LENGTHS.last, spaced = true)

    /** It may be used after all, or mended first. */
    fun useAnyway(unlisted: String) = setWord.copy(word = "Use it anyway", text = unlisted)

    fun call(letter: Char) = Move.Say("$letter")

    val solve = Move.Say("Guess the word")
    val thinkAgain = Move.Say("Guess a letter")

    fun write(letter: Char) = Move.Say("Write ${Move.Write.readable("$letter")}", at = listOf(paper))
    val writeRest = Move.Say("Write it in", at = listOf(paper))
    val drawMan = Move.Say("Draw the next part", at = listOf(paper))

    /** The rest of it, as it is [shown] so far. */
    fun guessWord(shown: String) = shown.count { it == '_' }.let { Move.Write("Guess it", it, it, blanks = shown) }

    override fun start(players: Int, rules: Rules, seed: Long) = HangmanState(rules, seats(players).associate { setOf(it) to 0 }, setter = Seat(seed.mod(players)))

    override fun choices(state: HangmanState, seat: Seat): List<Choice<HangmanState>> = when {
        seat != state.turn -> emptyList()
        state.guess != null -> listOf(state.drawing(state.guess))
        state.guesser == null -> listOf((state.unlisted?.let(::useAnyway) ?: setWord).copy(signs = state.rules.signs).then { state.thinkingUp(it.text) })
        state.isSolving -> listOf(thinkAgain.then { state.copy(isSolving = false) }, guessWord(state.shown).copy(signs = state.rules.signs).then { state.guessing(it.line) })
        else -> Move.Write.keys(state.rules.signs).filter { it !in state.shown && "$it" !in state.missed }.map(::call).map { call -> call.then { state.guessing(it.word) } } + solve.then { state.copy(isSolving = true) }
    }

    override fun view(state: HangmanState, seat: Seat): TableView {
        val drawing = Gallows(Gallows.STROKES - state.allowed + state.missed.size)
        val lines = listOf(Written(state.shown)).filter { it.text.isNotEmpty() } + state.missed.map { Written(it, isCrossed = true) }

        return TableView(
            listOf(PileView(paper, "Paper", PileLayout.ROW, listOf(drawing) + lines, kind = PieceKind.PAPER)),
            when {
                state.isOver -> state.scores.outcome().lastWord()
                state.unlisted != null && seat == state.setter -> Notice("${Move.Write.readable(state.unlisted)} isn't in the word list")
                state.said == null && seat == state.setter -> Notice("${seat.named}, think of a word or phrase")
                else -> state.said ?: Notice("is thinking of a word", state.setter)
            },
            listOf(Fact("Word ${state.done + 1} of ${state.all},", "by ${state.setter.named}")) + state.scores.facts("Points"),
            ask = when {
                seat != state.turn -> ""
                state.guess != null -> "Draw it"
                state.guesser == null -> "Your word"
                else -> "Your guess"
            },
            hasKeyboard = true,
            signs = state.rules.signs,
        )
    }

    override fun onward(state: HangmanState): HangmanState? = when {
        state.turn != null || state.isOver -> null
        state.isLast -> state.copy(isOver = true)
        else -> HangmanState(state.rules, state.scores, setter = state.seats.inTurnAfter(state.setter).first(), done = state.done + 1)
    }

    override fun pause(state: HangmanState) = if (state.isLast) 1.seconds else 4.seconds

    override fun outcome(state: HangmanState): Outcome? = if (state.isOver) state.scores.outcome() else null

    override val stats: Stats<HangmanState> = Stats(
        count("Good guesses") { seat -> guessed(seat)?.let { after.isRight(it) } },
        count("Misses") { seat -> guessed(seat)?.let { after.isRight(it) } == false },
        count("Words solved") { seat -> scored(seat) && before.setter != seat },
        count("Men hanged") { seat -> scored(seat) && before.setter == seat },
        most("Longest word set") { seat -> if (this.seat == seat && starts { it.word.isNotEmpty() }) after.word.count { it != ' ' } else null },
        rounds = Rounds("word", points = HangmanState::scores) { after.scores != before.scores },
    )

    /** What [seat] guesses with this, if it does. */
    private fun Change<HangmanState>.guessed(seat: Seat): String? = after.guess?.takeIf { this.seat == seat && before.guess == null }

    private fun HangmanState.isRight(guess: String) = guess == word || word.any { "$it" == guess }

    private fun Change<HangmanState>.scored(seat: Seat) = gained(seat, HangmanState::scores) > 0

    private val HangmanState.seats get() = seats(scores.size)

    private val HangmanState.all get() = scores.size * rules[wordsOption]

    private val HangmanState.isLast get() = done + 1 == all

    private val HangmanState.turn get() = if (guess != null || word.isEmpty()) setter else guesser

    private val HangmanState.allowed get() = rules[missesOption]

    /** What can be in a word besides letters. */
    private val Rules.signs get() = (if (this[numbersOption]) "1234567890" else "") + if (this[batOption]) "${Move.Write.BAT}" else ""

    /** No list has a word with signs in it. */
    private val String.isListed get() = split(' ').all { word -> word in WordList || word in SHORTEST || word.any { it !in Move.Write.LETTERS } }

    /** The word as it is on the paper, which once it has been guessed at is all of it. */
    private val HangmanState.shown get() = if (guesser == null) word else word.mapIndexed { at, letter -> if (letter == ' ' || at in written) letter else '_' }.joinToString("")

    private fun HangmanState.thinkingUp(word: String) = if (word == unlisted || word.isListed) setting(word) else copy(unlisted = word)

    private fun HangmanState.setting(word: String) = copy(
        guesser = (seats - setter).inTurnAfter(setter).first(),
        word = word,
        unlisted = null,
        said = Notice("has a word", setter),
    )

    private fun HangmanState.guessing(guess: String) = copy(guess = guess, isSolving = false, said = Notice(guess.told, guesser))

    /** This guess, as everyone is told of it. */
    private val String.told get() = "${if (length > 1) "guesses" else "calls"} ${Move.Write.readable(this)}"

    /** The next of what comes of a [guess]: a letter where it goes, all that is left of the word, or more of the man if it goes nowhere. */
    private fun HangmanState.drawing(guess: String): Choice<HangmanState> {
        val spots = word.indices.filter { it !in written && word[it] != ' ' && (guess == word || guess == "${word[it]}") }
        val spot = spots.firstOrNull() ?: return drawMan.then { copy(missed = missed + guess).drawn(guess) }
        if (guess == word) return writeRest.then { copy(written = written + spots).drawn(guess) }

        return write(word[spot]).then { copy(written = written + spot).run { if (spots.size > 1) this else drawn(guess) } }
    }

    /** Once all that comes of a [guess] is on the paper. */
    private fun HangmanState.drawn(guess: String): HangmanState {
        val turn = checkNotNull(guesser)
        val count = word.count { "$it" == guess }
        val said = when {
            guess.length > 1 -> "That's not it"
            count == 0 -> "There isn't one"
            count == 1 -> "There's one"
            else -> "There are $count"
        }

        return when {
            '_' !in shown -> over(turn, Notice("gets it!", turn, Sound.CHEER))
            missed.size == allowed -> over(setter, Notice("The man hangs. A point for ${setter.named}", sound = Sound.BUST))
            else -> copy(guesser = (seats - setter).inTurnAfter(turn).first(), guess = null, said = Notice("${guess.told}. $said", turn))
        }
    }

    private fun HangmanState.over(winner: Seat, said: Notice) = copy(scores = scores.adding { if (winner in it) 1 else 0 }, guesser = null, guess = null, said = said)
}
