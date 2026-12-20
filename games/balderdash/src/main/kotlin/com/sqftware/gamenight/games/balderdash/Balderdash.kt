package com.sqftware.gamenight.games.balderdash

import com.sqftware.gamenight.table.Answer
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.alike
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.isAnswer
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The Dasher rolls for what the card asks, everyone else makes up an answer, the Dasher sets aside any that are right and reads the rest with the real one, each votes in turn, and the movers go on by what they earned. */
enum class Stage { ROLL, ROLLED, CHOOSE, WRITE, JUDGE, VOTE, REVEAL, MOVE, OVER }

data class BalderdashState(
    val rules: Rules,
    val seed: Long,
    /** Those that the game draws from in turn, from the first, and then again once all have been. */
    val cards: List<ClueCard>,
    /** The space each mover is on: 0 at the start. */
    val spaces: List<Int>,
    val dasher: Seat,
    val stage: Stage = Stage.ROLL,
    /** How many cards have been drawn, one each time the die is rolled. */
    val drawn: Int = 0,
    val category: Category? = null,
    val written: Map<Seat, String> = emptyMap(),
    /** Who wrote what the Dasher took for the real answer. */
    val close: Set<Seat> = emptySet(),
    val answers: List<Answer> = emptyList(),
    /** Which of the [answers] each has voted for, in the order that they did. */
    val votes: Map<Seat, Int> = emptyMap(),
    /** What each seat earned this round, and how many spaces of it each has still to go. */
    val earned: List<Int> = emptyList(),
    val owed: List<Int> = emptyList(),
) {
    val players get() = spaces.size
    val card get() = cards[(drawn - 1).mod(cards.size)]
    val clue get() = card[checkNotNull(category)]
    val face get() = Die.faces.random(chance)

    /** In the order they are read in, of the same chance as the die but after it, so that the one tells nothing of the other. */
    fun mixed(answers: List<Answer>) = chance.run {
        Die.faces.random(this)
        answers.shuffled(this)
    }

    private val chance get() = Random(seed + drawn)
}

/** Balderdash: everyone makes up an answer to an odd question, and earns by fooling the others and by finding the real one. */
object Balderdash : Stocked<BalderdashState> {
    /** Enough for nearly every game, which goes through them again in the same order if it needs more. */
    private const val DEALT = 40

    /** As many as a game nearly always gets to, which a device then sees again only after all the others. */
    internal const val PLAYED = 12

    private const val FOUND = 2
    private const val STUMPED = 3
    private const val CLOSE = 3

    /** As a number may well be part of an answer. */
    private const val DIGITS = "1234567890"

    override val name = "Balderdash"
    override val wire = 118
    override val players = 3..6
    override val options = emptyList<Nothing>()
    override val category = GameCategory.WORDS
    override val inPlay get() = recorded
    override val hasHands = true
    override val takesTurns = false

    override fun howToPlay(rules: Rules) = paragraphs(
        "Each round, one player is the Dasher. The Dasher rolls the die to choose one of the five questions on a card: Weird Words, Peculiar People, Incredible Initials, Marvelous Movies or Laughable Laws. On a 6, the Dasher chooses.",
        "Everyone else makes up an answer that the others will take for the real one, as silly or as serious as you like. Answers that are much the same are read out once, for all who wrote them.",
        "The Dasher sees the real answer, and sets aside any answer that is much the same. Whoever wrote it gets $CLOSE points and sits out the vote. If two or more did, they each get $CLOSE and the round starts again with a new card.",
        "The answers are mixed with the real one, and each player votes in turn for the one they think is real. You may vote for your own, but it earns you nothing.",
        "You get $FOUND points if you find the real answer, and a point for each player who votes for yours. If nobody finds it, the Dasher gets $STUMPED.",
        "Your mover goes a space for each point, starting from the Dasher's left. The first to reach Finish wins.",
    )

    val die = PileId("die")
    val drawnCard = PileId("drawn")
    val papers = PileId("papers")
    val aside = PileId("side")

    fun paper(seat: Seat) = PileId("paper", seat)

    val roll = Move.Roll(die)
    val write = Move.Write("Use it", least = 1, most = Move.Write.LONGEST, spaced = true, signs = DIGITS)
    val read = Move.Say("Read them")
    val next = Move.Say("Next")

    fun choose(category: Category) = Move.Say(category.word)

    fun setAside(index: Int) = Move.Play(papers, listOf(index), aside, word = "Too close")

    fun putBack(index: Int) = Move.Play(aside, listOf(index), papers, word = "Put back")

    fun vote(index: Int) = Move.Play(papers, listOf(index), drawnCard, word = "Vote")

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): BalderdashState {
        val random = Random(seed)

        return BalderdashState(rules, random.nextLong(), Cards.all.drawn(DEALT, random, had) { it.line }, List(players) { 0 }, seats(players).random(random))
    }

    override fun drew(dealt: BalderdashState) = dealt.cards.take(PLAYED).map { it.line }

    override fun choices(state: BalderdashState, seat: Seat): List<Choice<BalderdashState>> = with(state) {
        when (stage) {
            Stage.ROLL -> if (seat != dasher) emptyList() else listOf(roll.then { copy(stage = Stage.ROLLED, drawn = drawn + 1) })
            Stage.CHOOSE -> if (seat != dasher) emptyList() else Category.entries.map { category -> choose(category).then { copy(stage = Stage.WRITE, category = category) } }
            Stage.WRITE -> if (seat !in unwritten) emptyList() else listOf(write.then { writing(seat, it.text.lowercase()) })
            Stage.JUDGE -> if (seat != dasher) emptyList() else unread.indices.map { index -> setAside(index).then { copy(close = close + unread[index]) } } +
                setBy.indices.filter { !knew(setBy[it]) }.map { index -> putBack(index).then { copy(close = close - setBy[index]) } } + read.then { reading() }
            Stage.VOTE -> if (seat != voter) emptyList() else answers.indices.map { index -> vote(index).then { voting(seat, index) } }
            Stage.REVEAL -> listOf(next.together { owing() })
            Stage.ROLLED, Stage.MOVE, Stage.OVER -> emptyList()
        }
    }

    override fun onward(state: BalderdashState): BalderdashState? = with(state) {
        when (stage) {
            Stage.ROLLED -> rolled?.let { copy(stage = Stage.WRITE, category = it) } ?: copy(stage = Stage.CHOOSE)
            Stage.MOVE -> mover?.let { stepped(it) } ?: nextRound()
            else -> null
        }
    }

    override fun pause(state: BalderdashState) = when (state.stage) {
        Stage.ROLLED -> 2.seconds
        Stage.MOVE if state.owed == state.earned -> 1.seconds
        else -> 300.milliseconds
    }

    // An answer goes to the Dasher, and a vote to the card, unseen; only the host knows what each shows then
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: BalderdashState, seat: Seat): TableView = with(state) {
        val isOnBoard = stage in setOf(Stage.ROLL, Stage.ROLLED, Stage.MOVE, Stage.OVER)
        val isWriting = stage == Stage.WRITE && seat in unwritten

        TableView(
            if (isOnBoard) boardPiles() else cardPiles(seat),
            notice(seat),
            PAWNS.facts(seats(players)) + Fact("Dasher", seats = setOf(dasher)) + seats(players).map { Fact("Points", "${spaces[it.index]}", setOf(it)) },
            ask = when {
                isWriting -> checkNotNull(category).question
                stage == Stage.VOTE && seat == voter -> "Which one is real?"
                else -> ""
            },
            hasKeyboard = isWriting,
            signs = DIGITS,
            deck = Deck.CLUES,
            board = if (isOnBoard) PrintedBoard.BALDERDASH else null,
        )
    }

    override fun outcome(state: BalderdashState) = if (state.stage == Stage.OVER) placedByHighest(state.players) { state.spaces[it.index] } else null

    override val stats: Stats<BalderdashState> = Stats(
        count("Real answers found") { seat -> isVoted && after.votes[seat]?.let { after.answers[it].isReal } == true },
        sum("Players fooled") { seat -> if (isVoted) after.votes.count { (voter, at) -> voter != seat && seat in after.answers[at].writers } else 0 },
        count("Real answers known") { seat -> isRead && seat in after.close },
        rounds = Rounds("round", label = "Spaces along after each round", points = { state -> seats(state.players).associate { setOf(it) to state.spaces[it.index] } }) { before.stage == Stage.MOVE && after.stage != Stage.MOVE },
    )

    private val Change<BalderdashState>.isVoted get() = before.stage == Stage.VOTE && after.stage == Stage.REVEAL

    private val Change<BalderdashState>.isRead get() = before.stage == Stage.JUDGE && after.stage != Stage.JUDGE

    private val BalderdashState.writers get() = seats(players) - dasher

    /** What the die asks for, or on a 6 nothing, as the Dasher chooses. */
    private val BalderdashState.rolled get() = Category.entries.getOrNull(face - 1)

    /** Whether two or more knew the real answer, which voids the round. */
    private val BalderdashState.isVoid get() = close.size > 1

    private val BalderdashState.unwritten get() = writers - written.keys

    private val BalderdashState.voters get() = seats(players).inTurnAfter(dasher) - dasher - close

    private val BalderdashState.voter get() = voters.firstOrNull { it !in votes }

    /** Those whose answers the Dasher has yet to set aside, and those set aside, by seat. */
    private val BalderdashState.unread get() = written.keys.sortedBy { it.index } - close

    private val BalderdashState.setBy get() = close.sortedBy { it.index }

    private val BalderdashState.finders get() = votes.filterValues { answers[it].isReal }.keys

    private fun BalderdashState.pickers(index: Int) = votes.filterValues { it == index }.keys

    /** With each mover in turn from the Dasher's left that has spaces to go. */
    private val BalderdashState.mover get() = seats(players).inTurnAfter(dasher).firstOrNull { owed[it.index] > 0 }

    private fun BalderdashState.writing(seat: Seat, answer: String): BalderdashState {
        val all = copy(written = written + (seat to answer))

        return if (all.written.size < writers.size) all else all.copy(stage = Stage.JUDGE, close = all.written.keys.filter { all.knew(it) }.toSet())
    }

    /** Whether what [seat] wrote is the real answer but for small words, which the app sets aside itself and the Dasher cannot put back. */
    private fun BalderdashState.knew(seat: Seat) = isAnswer(written.getValue(seat), listOf(clue.answer))

    /** On to the vote, or where several knew the real answer, to show everyone that it was, and then on to a new card. */
    private fun BalderdashState.reading(): BalderdashState {
        if (isVoid) return copy(stage = Stage.REVEAL, answers = listOf(Answer(clue.answer, isReal = true)))

        return copy(stage = Stage.VOTE, answers = mixed(unread.map { it to written.getValue(it) }.alike() + Answer(clue.answer, isReal = true)))
    }

    private fun BalderdashState.voting(seat: Seat, index: Int) = copy(votes = votes + (seat to index)).run { if (voter == null) copy(stage = Stage.REVEAL) else this }

    private fun BalderdashState.owing(): BalderdashState {
        val points = seats(players).map { seat ->
            when {
                seat in close -> CLOSE
                isVoid -> 0
                else -> votes.count { (voter, at) -> voter != seat && seat in answers[at].writers } +
                    (if (seat in finders) FOUND else 0) + (if (seat == dasher && finders.isEmpty()) STUMPED else 0)
            }
        }

        return copy(stage = Stage.MOVE, earned = points, owed = points)
    }

    private fun BalderdashState.stepped(seat: Seat): BalderdashState {
        val there = copy(spaces = spaces.with(seat, spaces[seat.index] + 1), owed = owed.with(seat, owed[seat.index] - 1))

        return if (there.spaces[seat.index] == FINISH) there.copy(stage = Stage.OVER) else there
    }

    private fun BalderdashState.nextRound() = BalderdashState(rules, seed, cards, spaces, if (isVoid) dasher else dasher.after(players), drawn = drawn)

    private fun BalderdashState.boardPiles(): List<PileView> =
        PAWNS.piles(spaces.map(::footOf)) { if (spaces[it.index] == 0) "start" else "space ${spaces[it.index]}" } +
            PileView(die, "Die", PileLayout.SPREAD, listOf(Die(if (drawn == 0) 1 else face)), DIE_PLACE, kind = PieceKind.DIE, rolls = listOf(drawn))

    private fun BalderdashState.cardPiles(seat: Seat): List<PileView> {
        val isJudging = stage == Stage.JUDGE && seat == dasher
        val own = when {
            stage != Stage.WRITE && stage != Stage.JUDGE -> null
            seat == dasher -> Phrase(clue.answer, "The real answer", Paper.GREEN)
            // As each writes the question at the top of their answer sheet
            else -> Phrase(written[seat] ?: clue.asks, if (seat in written) "Your answer" else checkNotNull(category).title, Paper.WHITE)
        }
        val shared = when {
            isJudging -> unread.map { Phrase(written.getValue(it), "By ${it.named}", Paper.WHITE) }
            stage >= Stage.VOTE -> answers.indices.map { strip(it, seat) }
            else -> emptyList()
        }
        val asideSheets = if (isJudging || stage == Stage.REVEAL) setBy.map { Phrase(written.getValue(it), "By ${it.named}, too close", Paper.GREEN) } else emptyList()

        return listOfNotNull(
            PileView(drawnCard, "Card", PileLayout.STACK, listOf(card.front(category)), kind = PieceKind.WORD_CARD),
            own?.let { PileView(paper(seat), "Your answer sheet", PileLayout.STACK, listOf(it), kind = PieceKind.STRIP) },
            // Each where the Dasher can move answers to, even while it is empty
            PileView(papers, "Answers", PileLayout.ROW, shared, kind = PieceKind.STRIP).takeIf { isJudging || shared.isNotEmpty() },
            PileView(aside, "Set aside", PileLayout.ROW, asideSheets, kind = PieceKind.STRIP).takeIf { isJudging || asideSheets.isNotEmpty() },
        )
    }

    /** The answer at [index] as [seat] sees it, with whose it is once the votes are in. */
    private fun BalderdashState.strip(index: Int, seat: Seat): Phrase {
        val (words, writers, isReal) = answers[index]
        val by = pickers(index)
        val votes = if (by.isEmpty()) null else "voted for by ${by.named}"
        val fooled = (by - writers).isNotEmpty()

        return when {
            stage == Stage.REVEAL -> Phrase(words, listOfNotNull(if (isReal) "The real answer" else "By ${writers.named}", votes).joinToString(", "), if (isReal) Paper.GREEN else if (fooled) Paper.RED else Paper.WHITE)
            seat in writers -> Phrase(words, listOfNotNull("Yours", votes).joinToString(", "), Paper.WHITE)
            else -> Phrase(words, votes?.replaceFirstChar { it.uppercase() } ?: "", if (seat in by) Paper.YELLOW else Paper.WHITE)
        }
    }

    private fun BalderdashState.notice(seat: Seat): Notice? = when (stage) {
        Stage.ROLL -> Notice("rolls for the question", dasher)
        Stage.ROLLED -> rolled?.let { Notice("rolled ${it.title}", dasher) } ?: Notice("rolled a 6, and chooses the question", dasher)
        Stage.CHOOSE -> if (seat == dasher) Notice("You rolled a 6: choose the question") else Notice("is choosing the question", dasher)
        Stage.WRITE -> when (seat) {
            dasher -> Notice("Everyone is making up an answer")
            in written.keys -> Notice("Waiting for the others to write")
            else -> Notice("Make up an answer to fool the others")
        }
        Stage.JUDGE -> if (seat == dasher) Notice("Set aside any answer that is much the same as the real one") else Notice("is reading the answers", dasher)
        Stage.VOTE -> if (seat == voter) Notice("Vote for the real answer") else Notice("is voting", checkNotNull(voter))
        Stage.REVEAL -> when {
            isVoid -> Notice("${setBy.named} knew the real answer! A new card")
            finders.isEmpty() -> Notice("Nobody found the real answer! ${dasher.named} gets $STUMPED", sound = Sound.BUST)
            else -> Notice("${finders.named} found the real answer!", sound = Sound.CHEER)
        }
        Stage.MOVE -> mover?.let { Notice("goes ${earned[it.index]} ${if (earned[it.index] == 1) "space" else "spaces"}", it) }
        Stage.OVER -> placedByHighest(players) { spaces[it.index] }.lastWord()
    }
}
