package com.sqftware.gamenight.games.quiddler

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawsFrom
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.words.WordList
import kotlinx.serialization.Serializable

@Serializable
data class QuiddlerState(
    val table: TableOf<ScannedCard>,
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
    val scores: Scores,
    /** Null once the hand is over. */
    val turn: Seat?,
    /** Which of the hands it is, from 1. */
    val hand: Int = 1,
    val hasDrawn: Boolean = false,
    /** Who went out first. Everyone else then has one more turn. */
    val out: Seat? = null,
    /** What the seat in turn just tried to lay, though it is no word. */
    val refused: String? = null,
    val notice: Notice? = null,
) {
    /** Whether the cards of the last hand are back in the deck, to be dealt again. */
    val isGathered: Boolean get() = turn != null && table[Quiddler.hand(turn)].isEmpty()
}

/** What a hand gives [BONUS][Quiddler.BONUS] points more for, to the one seat that has the most of it. */
internal enum class Bonus(val title: String) {
    LONGEST("Longest word"),
    MOST("Most words"),
}

/** Quiddler: draw and discard until a whole hand but the last discard spells words, in eight hands of three cards to ten. */
object Quiddler : DeckGame<QuiddlerState, ScannedCard> {
    private const val BOTH = 2

    val bonusOption = RuleOption.Pick(
        "quiddler.bonus",
        "Bonuses",
        choices = Bonus.entries.map { it.ordinal } + BOTH,
        default = BOTH,
        words = Bonus.entries.associate { it.ordinal to it.title } + (BOTH to "Both"),
        least = mapOf(BOTH to 3),
    )

    override val name = "Quiddler"
    override val overview = "Spell words with your whole hand of letter cards, which gets one card bigger every round. Hard letters score more."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = QuiddlerState.serializer()
    override val wire = 257
    override val category = GameCategory.WORDS
    override val players = 2..MOST_SEATED
    override val usualMost = 8
    override val options = listOf(bonusOption)

    override val inPlay get() = recorded
    override val hasHands = true
    override val playedWith = Deck.ILLUMINATED

    internal const val HANDS = 8
    internal const val BONUS = 10

    private const val FEWEST_CARDS = 3
    private const val MOST_WORDS = (FEWEST_CARDS + HANDS - 1) / 2

    override fun howToPlay(rules: Rules) = lessons(rules)

    val deck = PileId("deck")
    val discards = PileId("discard")

    fun hand(seat: Seat) = PileId("hand", seat)

    /** Where [seat] lays each of its words. */
    fun places(seat: Seat) = List(MOST_WORDS) { PileId("word${it + 1}", seat) }

    override fun start(players: Int, rules: Rules, seed: Long) = laidOut(List(players) { emptyList() }, deck = packFor(players), rules = rules, seed = seed).dealt()

    /** A hand under way from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun laidOut(hands: List<List<ScannedCard>>, deck: List<ScannedCard> = emptyList(), discards: List<ScannedCard> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): QuiddlerState {
        val everyone = seats(hands.size)
        val piles = everyone.flatMap { seat ->
            places(seat).map { it to PileOf(emptyList<ScannedCard>(), Faces.OWNER, "Word", PileLayout.ROW) } + (hand(seat) to PileOf(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
        }

        return QuiddlerState(
            TableOf(mapOf(Quiddler.deck to PileOf(deck, Faces.DOWN, "Deck"), Quiddler.discards to PileOf(discards, Faces.TOP, "Discards")) + piles),
            rules,
            seed,
            everyone.associate { setOf(it) to 0 },
            turn = everyone.first(),
        )
    }

    override fun table(state: QuiddlerState) = state.table

    /** What was tried in vain is for its own player alone to know, as it tells of their cards. */
    override fun notice(state: QuiddlerState, seat: Seat): Notice? = with(state) {
        outcome(this)?.lastWord() ?: refused?.takeIf { seat == turn }?.let { Notice("“$it” isn't in the word list") } ?: notice
    }

    override fun facts(state: QuiddlerState, seat: Seat): List<Fact> = with(state) {
        listOf(Fact("Hand", "$hand of $HANDS")) + everyone.flatMap { each ->
            val score = Fact("Score", "${scores.getValue(setOf(each))}" + if (turn != null && isDone(each)) " (+${points(each)})" else "")
            val made = if (turn == null) listOf(Fact("This hand", "${earned(each)}")) + bonuses(each).map { Fact(it.title, "+$BONUS") } else emptyList()

            (listOf(score) + made).map { it.copy(seats = setOf(each)) }
        }
    }

    /** Once the hand is over, what counts against each is faded. */
    override fun view(state: QuiddlerState, seat: Seat): TableView = with(state) {
        val seen = super.view(state, seat)
        val next = nextPlace(seat).takeIf { !isDone(seat) }
        val longest = everyone.firstOrNull { turn == null && Bonus.LONGEST in bonuses(it) }?.let { by -> words(by).maxBy { table[it].spelled.length } }

        val piles = seen.piles.filter { it.pieces.isNotEmpty() || it.id == next || it.id.seat == null }.map { pile ->
            val isHand = pile.id == pile.id.seat?.let(::hand)

            when {
                pile.id == longest -> pile.copy(glow = pile.pieces.indices.associateWith { Glow.WON })
                isHand && turn == null -> pile.copy(faded = pile.pieces.indices.toSet())
                else -> pile
            }
        }

        seen.copy(piles = piles, ask = if (seat == turn && hasDrawn) ask(seat) else "")
    }

    private fun QuiddlerState.ask(seat: Seat) = when {
        out != null -> "Last turn: lay words"
        words(seat).isEmpty() -> "Spell words or discard"
        table[hand(seat)].size == 1 -> "Discard to go out"
        else -> "Lay all but one card"
    }

    override fun choices(state: QuiddlerState, seat: Seat): List<Choice<QuiddlerState>> = with(state) {
        when {
            turn == null -> listOf(nextHand.together { gathered() })
            isGathered || seat != turn -> emptyList()
            !hasDrawn -> listOf(deck, discards).map { from -> Move.Flip(from, hand(seat)).then { drawing(seat, from) } }
            else -> takingBack(seat) + spelling(seat) + discarding(seat)
        }
    }

    override fun onward(state: QuiddlerState): QuiddlerState? = with(state) {
        if (isGathered) return dealt()
        if (turn == null || table[deck].isNotEmpty()) return null

        val (stocked, next) = table.restocked(deck, discards, seed)
        copy(table = stocked, seed = next, notice = Notice("The discards are shuffled into a new deck"))
    }

    override fun outcome(state: QuiddlerState): Outcome? = if (state.turn == null && state.hand == HANDS) state.scores.outcome() else null

    override val stats: Stats<QuiddlerState> = Stats(
        count("Times out first") { seat -> isHandOver && after.out == seat },
        sum("Words") { seat -> if (isHandOver) after.words(seat).size else 0 },
        most("Longest word") { seat -> if (isHandOver) after.spelled(seat).maxOfOrNull { it.length } else null },
        sum("Bonuses") { seat -> if (isHandOver) after.bonuses(seat).size else 0 },
        mostScored("Best hand", QuiddlerState::scores),
        drawsFrom(discards, "Discards taken"),
        rounds = Rounds("hand", points = QuiddlerState::scores) { isHandOver },
    )

    private val Change<QuiddlerState>.isHandOver get() = starts { it.turn == null }

    private val QuiddlerState.everyone get() = seats(scores.size)

    /** Whether [seat] has had its last turn of the hand. */
    private fun QuiddlerState.isDone(seat: Seat) = out != null && (seat == out || seat !in everyone.inTurnAfter(out).dropWhile { it != turn })

    /** Where the words lie that [seat] has laid. */
    private fun QuiddlerState.words(seat: Seat): List<PileId> = places(seat).filter { table[it].isNotEmpty() }

    private fun QuiddlerState.nextPlace(seat: Seat): PileId? = places(seat).firstOrNull { table[it].isEmpty() }

    internal fun QuiddlerState.spelled(seat: Seat): List<String> = words(seat).map { table[it].spelled }

    /** What the cards of [seat] come to, those in words less the others, but no less than nothing. */
    internal fun QuiddlerState.points(seat: Seat): Int = maxOf(0, words(seat).sumOf { table[it].points } - table[hand(seat)].points)

    /** Those that [seat] alone comes first in. A tie gets nobody any. */
    internal fun QuiddlerState.bonuses(seat: Seat): List<Bonus> = Bonus.entries.filter { bonus ->
        fun has(each: Seat) = spelled(each).run { if (bonus == Bonus.MOST) size else maxOfOrNull { it.length } ?: 0 }

        rules[bonusOption] in listOf(BOTH, bonus.ordinal) && everyone.all { it == seat || has(it) < has(seat) }
    }

    /** What [seat] has scored in a hand that is over. */
    private fun QuiddlerState.earned(seat: Seat) = points(seat) + bonuses(seat).size * BONUS

    /** Ready for the next hand, which another seat starts, with every card in the deck so that nobody's go straight into another's hand. */
    private fun QuiddlerState.gathered() = laidOut(everyone.map { emptyList() }, deck = packFor(everyone.size), rules = rules, seed = seed).copy(
        scores = scores,
        turn = everyone[hand % everyone.size],
        hand = hand + 1,
        notice = Notice("deals", everyone[(hand - 1) % everyone.size]),
    )

    private fun QuiddlerState.dealt(): QuiddlerState {
        val (shuffled, next) = table.shuffled(deck, seed)

        return copy(
            table = shuffled.dealt(deck, everyone.map(::hand), FEWEST_CARDS + hand - 1).moveTop(deck, 1, discards),
            seed = next,
            notice = Notice("starts", turn),
        )
    }

    private fun QuiddlerState.drawing(seat: Seat, from: PileId): QuiddlerState {
        val card = table[from].last().takeIf { from == discards }

        return copy(table = table.moveTop(from, 1, hand(seat)), hasDrawn = true, notice = Notice(card?.let { "takes the $it" } ?: "draws a card", seat))
    }

    /** Of all the cards but the one there has to be to discard. */
    private fun QuiddlerState.spelling(seat: Seat): List<Choice<QuiddlerState>> {
        val held = table[hand(seat)]
        val place = nextPlace(seat)
        if (place == null || held.size < 3) return emptyList()

        return listOf(Move.Play(hand(seat), held.indices.toList(), place, most = held.lastIndex, word = "Lay", isSpelled = true).then { play ->
            val word = play.positions.map(held::get).spelled

            if (word in WordList) copy(table = table.move(play.from, play.positions, place), refused = null) else copy(refused = word)
        })
    }

    private fun QuiddlerState.takingBack(seat: Seat): List<Choice<QuiddlerState>> = words(seat).map { word -> Move.Take(word, hand(seat)).then { copy(table = table.moveAll(word, hand(seat)), refused = null) } }

    /** Whoever lays words does so to go out, with all but this one card, unless someone has gone out before. */
    private fun QuiddlerState.discarding(seat: Seat): List<Choice<QuiddlerState>> {
        val held = table[hand(seat)]
        if (out == null && words(seat).isNotEmpty() && held.size > 1) return emptyList()

        return held.indices.map { at -> Move.Play(hand(seat), listOf(at), discards, word = "Discard").then { discarded(seat, at) } }
    }

    private fun QuiddlerState.discarded(seat: Seat, position: Int): QuiddlerState {
        val left = words(seat).fold(table.move(hand(seat), listOf(position), discards)) { table, word -> table.turned(word, Faces.UP) }
        val isFirstOut = out == null && left[hand(seat)].isEmpty()
        val out = if (isFirstOut) seat else out
        val next = everyone.inTurnAfter(seat).first().takeIf { it != out }
        val laid = spelled(seat)

        val told = when {
            isFirstOut -> Notice("goes out with ${laid.listed()}! One more turn for everyone else", seat, Sound.CHEER)
            out == null -> Notice("discards the ${table[hand(seat)][position]}", seat)
            else -> Notice(if (laid.isEmpty()) "has no words" else "lays ${laid.listed()}", seat)
        }
        val after = copy(table = left, out = out, turn = next, hasDrawn = false, refused = null, notice = told)

        return if (next == null) after.scored() else after
    }

    private fun QuiddlerState.scored() = copy(
        table = everyone.fold(table) { table, seat -> table.turned(hand(seat), Faces.UP, PileLayout.ROW) },
        scores = scores.adding { earned(it.single()) },
    )
}
