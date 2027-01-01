package com.sqftware.gamenight.games.doodlebluff

import com.sqftware.gamenight.table.Answer
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sketch
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.alike
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.imDone
import com.sqftware.gamenight.table.isAnswer
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.notDone
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** Everyone reads their title and draws it at once, and then each drawing in turn has titles made up for it, one of them picked by each, and all of them read. */
enum class Stage { TITLE, DRAW, WRITE, PICK, READ, SCORED, OVER }

@Serializable
data class DoodleState(
    val rules: Rules,
    val seed: Long,
    val scores: Scores,
    /** One for each drawing of the game, by its number. */
    val prompts: List<Prompt>,
    /** The number of the drawing that is looked at, or else of the first of those that are drawn. */
    val at: Int = 0,
    val stage: Stage = Stage.TITLE,
    /** Who has put their pen down. */
    val finished: Set<Seat> = emptySet(),
    val written: Map<Seat, String> = emptyMap(),
    /** Who made up the real title, and has to think again. */
    val tooClose: Set<Seat> = emptySet(),
    /** All there are to pick from. */
    val titles: List<Answer> = emptyList(),
    /** Which of the [titles] each has picked. */
    val picks: Map<Seat, Int> = emptyMap(),
    /** Which of the [titles] each likes. */
    val likes: Map<Seat, Set<Int>> = emptyMap(),
    /** How many likes the titles that each made up have had, of whoever has any, as of the last drawing that was read. */
    val liked: Map<Seat, Int> = emptyMap(),
    /** How many of those to read have been. */
    val read: Int = 0,
)

/** Doodle Bluff: everyone draws an odd title, and then bluffs the others with made-up titles for each drawing. */
object DoodleBluff : Stocked<DoodleState> {
    // Unlike any time to draw, or the timer of a drawing that all finish early would run on
    private val TO_WRITE = 100.seconds
    private val TO_PICK = 60.seconds

    /** How many titles there should be to pick from, for which the app adds up to three of its own, and always one. */
    private const val ENOUGH = 6

    internal const val FOUND = 2

    /** As a box of eight markers has. */
    val pens = listOf(Dye.BLACK, Dye.RED, Dye.ORANGE, Dye.YELLOW, Dye.GREEN, Dye.BLUE, Dye.PURPLE, Dye.BROWN)

    val drawingsOption = RuleOption.Pick("doodlebluff.drawings", "Drawings each", choices = listOf(1, 2, 3), default = 2)
    val timeOption = RuleOption.Pick("doodlebluff.time", "Time to draw", choices = listOf(60, 90, 120), default = 90, words = mapOf(60 to "1 min", 90 to "1½ min", 120 to "2 min"))
    val adultOption = RuleOption.Switch("doodlebluff.adult", "Adult titles", default = false)

    override val name = "Doodle Bluff"
    override val overview = "Everyone gets a strange title to draw. Then you all make up titles for each other's drawings and try to guess which one was real."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = DoodleState.serializer()
    override val wire = 306
    override val players = 3..12
    override val usualMost = 8
    override val options = listOf(drawingsOption, timeOption, adultOption)
    override val category = GameCategory.WORDS
    override val inPlay get() = recorded
    override val hasHands = true
    override val takesTurns = false
    override val isReplayed = false

    override fun howToPlay(rules: Rules) = lessons(rules)

    val titles = PileId("titles")

    fun pad(artist: Seat) = PileId("pad", artist)

    val start = Move.Say("Start drawing")
    val write = Move.Write("Use it", least = 1, most = 80, spaced = true)
    val next = Move.Say("Next")

    /** Lays the title at [index] on the drawing by [artist]. */
    fun pick(index: Int, artist: Seat) = Move.Play(titles, listOf(index), pad(artist), word = "Pick it")

    fun like(index: Int) = Move.Like(titles, index)

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>) =
        DoodleState(rules, seed, seats(players).associate { setOf(it) to 0 }, Titles.deal(players * rules[drawingsOption], rules[adultOption], Random(seed), had))

    override fun drew(dealt: DoodleState) = dealt.prompts.map { it.line }

    override fun choices(state: DoodleState, seat: Seat): List<Choice<DoodleState>> = when (state.stage) {
        Stage.TITLE -> listOf(start.together { state.copy(stage = Stage.DRAW) })
        Stage.DRAW -> listOf(if (seat in state.finished) notDone.then { state.copy(finished = state.finished - seat) } else imDone.then { state.copy(finished = state.finished + seat) })
        Stage.WRITE -> if (seat !in state.guessers - state.written.keys) emptyList() else listOf(write.then { state.writing(seat, it.text.lowercase()) })
        Stage.PICK -> state.titles.indices.filter { seat !in state.titles[it].writers }.let { others ->
            (if (seat in state.undecided) others.map { index -> pick(index, state.artist).then { state.picking(seat, index) } } else emptyList()) +
                others.map { index -> like(index).then { state.copy(likes = state.likes + (seat to it.after(state.likes[seat].orEmpty()))) } }
        }
        Stage.SCORED -> if (state.isLast) emptyList() else listOf(next.together { state.next() })
        Stage.READ, Stage.OVER -> emptyList()
    }

    override fun isStudied(state: DoodleState) = true

    override fun timer(state: DoodleState) = when (state.stage) {
        Stage.DRAW -> state.rules[timeOption].seconds
        Stage.WRITE -> TO_WRITE
        Stage.PICK -> TO_PICK
        else -> null
    }

    override fun timeUp(state: DoodleState) = when (state.stage) {
        Stage.DRAW -> state.copy(stage = Stage.WRITE)
        Stage.WRITE -> state.mixed()
        else -> state.copy(stage = Stage.READ)
    }

    override fun waitingOn(state: DoodleState, able: Set<Seat>) = when (state.stage) {
        Stage.DRAW -> able - state.finished
        Stage.PICK -> able intersect state.undecided
        else -> able
    }

    override fun onward(state: DoodleState): DoodleState? = when {
        state.isEveryoneDone -> state.copy(stage = Stage.WRITE)
        state.stage == Stage.READ -> state.readingOn()
        state.stage == Stage.SCORED && state.isLast -> state.copy(stage = Stage.OVER)
        else -> null
    }

    override fun pause(state: DoodleState) = if (state.isEveryoneDone) 3.seconds else if (state.read == 0) 2.seconds else 5.seconds

    // For the last to be done to take it back too
    override fun canBeStopped(state: DoodleState) = state.isEveryoneDone

    // Who made up a title that is picked, only the host knows
    override fun showsAtOnce(move: Move, view: TableView) = move is Move.Like

    override fun view(state: DoodleState, seat: Seat): TableView = state.seen(seat)

    override fun watched(state: DoodleState, alike: TableView): TableView = state.seen(seat = null)

    /** As [seat] sees it, or whoever watches without one: nothing of a drawing until it is done, which could tell what its title is. */
    private fun DoodleState.seen(seat: Seat?): TableView {
        val isDrawing = stage <= Stage.DRAW
        val number = if (isDrawing) seat?.let { at + it.index } else at
        val onPad = number?.let { PileView(pad(artistOf(it)), "Drawing", PileLayout.STACK, listOf(Sketch(it, pens = pens)), kind = PieceKind.PAD) }
        val strips = if (isDrawing && number != null) {
            PileView(PileId("title", seat), "Your title", PileLayout.STACK, listOf(Phrase(prompts[number].title, "Your title", Paper.YELLOW)), kind = PieceKind.STRIP)
        } else {
            PileView(
                DoodleBluff.titles, "Titles", PileLayout.ROW, titles.indices.map { strip(it, seat) }, kind = PieceKind.STRIP,
                // How many like each only once all have picked, or the likes could sway them
                liked = seat?.takeIf { stage == Stage.PICK }?.let { likes[it].orEmpty() },
                likes = if (stage > Stage.PICK) titles.indices.associateWith { likesOf(it) }.filterValues { it > 0 } else emptyMap(),
            )
        }

        return TableView(
            listOfNotNull(onPad, strips).filter { it.pieces.isNotEmpty() },
            notice(seat),
            listOf(Fact(if (isDrawing) "Round ${at / players + 1} of ${rules[drawingsOption]}" else "Drawing ${at + 1} of ${prompts.size}")) + scores.facts("Points"),
            ask = when (stage) {
                Stage.TITLE -> "Read your title"
                Stage.DRAW -> "Draw it!"
                Stage.WRITE -> "Make up a title"
                Stage.PICK -> "Which one is real?"
                else -> ""
            },
            hasKeyboard = stage == Stage.WRITE && seat in guessers - written.keys,
            draws = number.takeIf { stage == Stage.DRAW && seat !in finished },
        )
    }

    override fun outcome(state: DoodleState) = if (state.stage == Stage.OVER) state.scores.outcome() else null

    override val stats: Stats<DoodleState> = Stats(
        count("Real titles found") { seat -> isScored && seat in after.finders },
        sum("Players fooled") { seat -> if (isScored) after.picks.values.count { seat in after.titles[it].writers } else 0 },
        sum("Likes for your titles") { seat -> if (isScored) after.likesFor(seat) else 0 },
        sum("Players who knew your drawing") { seat -> if (isScored && seat == after.artist) after.finders.size else 0 },
        rounds = Rounds("drawing", points = DoodleState::scores) { isScored },
    )

    private val Change<DoodleState>.isScored get() = starts { it.stage == Stage.SCORED }

    private val DoodleState.players get() = scores.size

    private val DoodleState.isEveryoneDone get() = stage == Stage.DRAW && finished.size == players

    private fun DoodleState.artistOf(number: Int) = Seat(number % players)

    private val DoodleState.artist get() = artistOf(at)

    private val DoodleState.guessers get() = seats(players) - artist

    /** Who has yet to pick a title. */
    private val DoodleState.undecided get() = guessers - picks.keys

    private val DoodleState.isLast get() = at == prompts.lastIndex

    private fun DoodleState.pickers(index: Int) = picks.filterValues { it == index }.keys

    private fun DoodleState.likesOf(index: Int) = likes.values.count { index in it }

    /** How many the titles of this drawing that [seat] made up have. */
    private fun DoodleState.likesFor(seat: Seat) = titles.indices.filter { seat in titles[it].writers }.sumOf { likesOf(it) }

    private val DoodleState.finders get() = picks.filterValues { titles[it].isReal }.keys

    /** The titles that are read, by their places: those that fooled anyone, from the fewest up, and then the real one. */
    private val DoodleState.toRead get() = titles.indices.filter { titles[it].isReal || pickers(it).isNotEmpty() }.sortedWith(compareBy({ titles[it].isReal }, { pickers(it).size }))

    private fun DoodleState.writing(seat: Seat, title: String): DoodleState {
        if (isAnswer(title, listOf(prompts[at].title))) return copy(tooClose = tooClose + seat)

        return copy(written = written + (seat to title), tooClose = tooClose - seat).run { if (written.size < guessers.size) this else mixed() }
    }

    /** With all the titles to pick from, where players who thought of the same one share it. */
    private fun DoodleState.mixed(): DoodleState {
        val (_, real, others) = prompts[at]
        val made = written.entries.map { it.toPair() }.alike()
        val added = others.filterNot { other -> isAnswer(other, made.map { it.words }) }.take(maxOf(ENOUGH - 1 - made.size, 1)).map(::Answer)

        return copy(stage = Stage.PICK, titles = (made + added + Answer(real, isReal = true)).shuffled(Random(seed + at)))
    }

    private fun DoodleState.picking(seat: Seat, index: Int) = copy(picks = picks + (seat to index)).run { if (picks.size < guessers.size) this else copy(stage = Stage.READ) }

    private fun DoodleState.readingOn(): DoodleState {
        val index = toRead[read]
        val (_, writers, isReal) = titles[index]
        val by = pickers(index)
        val credited = if (isReal) setOf(artist) else writers
        val scored = scores.adding { side -> (if (side.single() in credited) by.size else 0) + if (isReal && side.single() in by) FOUND else 0 }

        return copy(scores = scored, read = read + 1).run { if (isReal) copy(stage = Stage.SCORED, liked = seats(players).associateWith { (liked[it] ?: 0) + likesFor(it) }.filterValues { it > 0 }) else this }
    }

    /** At the next drawing, or once everyone's has been looked at, with another to draw. */
    private fun DoodleState.next() = DoodleState(rules, seed, scores, prompts, at + 1, if ((at + 1) % players == 0) Stage.TITLE else Stage.WRITE, liked = liked)

    /** Those whose titles have had the most likes, if any have. */
    private val DoodleState.favorites get() = liked.filterValues { it == liked.values.max() }.keys

    private fun DoodleState.notice(seat: Seat?): Notice? = when (stage) {
        Stage.TITLE -> Notice("Everyone draws at once, for ${rules[timeOption]} seconds")
        Stage.DRAW -> if (isEveryoneDone) Notice("Everyone's done") else Notice("Everyone is drawing").takeIf { seat == null }
        Stage.WRITE -> when (seat) {
            artist -> Notice("Everyone is making up titles for your drawing")
            in tooClose -> Notice("That's too close to the real title! Make up another")
            else -> Notice("drew this", artist)
        }
        Stage.PICK -> Notice(if (seat == artist) "Can they find your title?" else "Find the real title")
        Stage.READ -> if (read == 0) Notice("Let's see who fooled whom") else toRead[read - 1].let { Notice("${pickers(it).named} fell for ${if (titles[it].writers.isEmpty()) "one that the app added" else "a title by ${titles[it].writers.named}"}", sound = Sound.BUST) }
        Stage.SCORED -> if (finders.isEmpty()) Notice("Nobody found the real title!", sound = Sound.BUST) else Notice("${finders.named} found the real title!", sound = Sound.CHEER)
        Stage.OVER -> scores.outcome().lastWord().run { if (favorites.isEmpty()) this else copy(text = "$text. ${favorites.named} had the best-liked titles") }
    }

    /** The title at [index] as [seat] sees it, with whose it is once it has been read, or all of them have. */
    private fun DoodleState.strip(index: Int, seat: Seat?): Phrase {
        val (words, writers, isReal) = titles[index]
        val by = pickers(index)
        val isRead = stage >= Stage.SCORED || index in toRead.take(read)
        val whose = if (isReal) "The real title" else if (writers.isEmpty()) "Added by the app" else "By ${writers.named}"

        return when {
            isRead -> Phrase(words, if (by.isEmpty()) whose else "$whose, picked by ${by.named}", if (isReal) Paper.GREEN else if (by.isEmpty()) Paper.WHITE else Paper.RED)
            seat in writers -> Phrase(words, "Yours", Paper.WHITE)
            picks[seat] == index -> Phrase(words, "Your pick", Paper.YELLOW)
            else -> Phrase(words, paper = Paper.WHITE)
        }
    }
}
