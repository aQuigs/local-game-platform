package com.sqftware.gamenight.games.kemps

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.pairs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

enum class Stage {
    /** Partners agree on a signal, until everyone is ready. */
    TALKING,
    PLAYING,

    /** Someone has called, and nobody has seen yet whether they are right. */
    CALLED,

    /** The hand is over, and what was called is there to see. */
    SHOWN,
    OVER,
}

/** That [by] says their partner has four of a kind, or where it [isStop], that an opponent does. */
@Serializable
data class Call(val by: Seat, val isStop: Boolean)

@Serializable
data class KempsState(
    val table: Table,
    /** Letters each side has been given. */
    val letters: Scores,
    /** How many of them lose the game. */
    val word: String,
    /** Feeds each hand's shuffle and moves on with every use, so a replay deals the same cards. */
    val seed: Long,
    val stage: Stage = Stage.TALKING,
    val ready: Set<Seat> = emptySet(),
    /** Who took the card from each empty place, and has yet to put one back. */
    val gaps: Map<PileId, Seat> = emptyMap(),
    /** Who wants none of the cards in the middle, since the last of them came. New ones come once that is everyone. */
    val passed: Set<Seat> = emptySet(),
    val call: Call? = null,
    /** The sides that this hand gave a letter. */
    val given: Set<Set<Seat>> = emptySet(),
) {
    val everyone: List<Seat> get() = seats(letters.keys.sumOf { it.size })

    fun side(seat: Seat): Set<Seat> = letters.keys.first { seat in it }

    /** Whose cards the [call] is about. */
    val doubted: List<Seat> get() = call?.run { if (isStop) everyone - side(by) else (side(by) - by).toList() }.orEmpty()

    /** Of those, who has what was called, and in which rank. */
    val caught: Map<Seat, Rank> get() = doubted.mapNotNull { seat -> Kemps.fourIn(table[Kemps.hand(seat)])?.let { seat to it } }.toMap()
}

/**
 * Kemps: partners agree on a secret signal, then everyone at once trades cards with the middle for four of a kind. A seat that has it signals, and its
 * partner says so before an opponent sees through it. No move makes a signal: it is in how its player handles their cards, for everyone to see.
 */
object Kemps : CardGame<KempsState> {
    val wordOption = RuleOption.Pick("kemps.letters", "Letters that lose the game", choices = listOf(3, 5), default = 5)

    override val name = "Kemps"
    override val overview = "You and your partner agree on a secret signal. Swap cards until one of you has four of a kind, then signal it without the other team catching on."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = KempsState.serializer()
    override val players = 4..8
    override val options = listOf(wordOption)
    override val inPlay get() = recorded
    override val wire = 246
    override val hasHands = true
    override val takesTurns = false
    override val isReplayed = false
    override val movesStandAlone = true

    internal const val HAND = 4
    private const val WORD = "KEMPS"

    val ready = Move.Say("Ready")
    val pass = Move.Say("Pass")
    val kemps = Move.Say("Kemps!")
    val stop = Move.Say("Stop Kemps!")

    val deck = PileId("deck")
    val discards = PileId("discards")

    /** The four in the middle, each on its own, so that no reach for one is stale because another went first. */
    val middle = List(HAND) { PileId("middle${it + 1}") }

    fun hand(seat: Seat) = PileId("hand", seat)

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun teams(players: Int, rules: Rules) = teamsAcross(players / 2, each = 2)

    override fun teams(state: KempsState) = state.letters.keys.toList()

    override fun start(players: Int, rules: Rules, seed: Long) = laidOut(List(players) { emptyList() }, deck = standardDeck(), rules = rules, seed = seed).gathered()

    /** A hand under way from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun laidOut(hands: List<List<Card>>, middle: List<Card> = emptyList(), deck: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): KempsState {
        val everyone = seats(hands.size)
        val piles = everyone.associate { hand(it) to Pile(hands[it.index], Faces.OWNER, "Hand", PileLayout.SPREAD) } +
            (Kemps.deck to Pile(deck, Faces.DOWN, "Deck")) +
            Kemps.middle.mapIndexed { at, id -> id to Pile(listOfNotNull(middle.getOrNull(at)), Faces.UP, "Middle", place = PilePlace.InMiddle) } +
            (discards to Pile(emptyList(), Faces.DOWN, "Discards"))

        return KempsState(Table(piles), pairs(everyone.size).associateWith { 0 }, WORD.take(rules[wordOption]), seed, Stage.PLAYING)
    }

    override fun table(state: KempsState) = state.table

    /** Partners talk alone until the deal. Everyone sees how each hand is handled until it is shown, the empty ones before the deal too, for nobody's place to change with it. */
    override fun view(state: KempsState, seat: Seat): TableView {
        val seen = super.view(state, seat)

        val owed = state.gaps.values.count { it == seat }
        val piles = seen.piles.map { pile ->
            pile.copy(isHandled = pile.layout == PileLayout.SPREAD, playsAtTouch = pile.id == hand(seat) && owed > 0, gaps = if (pile.id in state.gaps) setOf(0) else emptySet())
        }

        // Never what the hand has come to, which anyone near the phone could read
        return when (state.stage) {
            Stage.TALKING -> seen.copy(piles = piles, ask = "Agree on a secret signal", confides = state.side(seat) - seat)
            Stage.PLAYING -> seen.copy(piles = piles, ask = if (owed == 0) "Collect four of a kind" else "Put ${if (owed == 1) "a card" else "$owed cards"} back")
            else -> seen.copy(piles = piles)
        }
    }

    override fun notice(state: KempsState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when (state.stage) {
        Stage.CALLED -> state.call?.run { Notice(if (isStop) "calls “Stop Kemps!”" else "calls “Kemps!” for ${state.doubted.named}", by, Sound.KNOCK) }
        Stage.SHOWN -> state.verdict
        else -> null
    }

    override fun facts(state: KempsState, seat: Seat): List<Fact> = with(state) {
        letters.filterValues { it > 0 }.map { (side, count) -> Fact(word.take(count), seats = side) } +
            ready.map { Fact("Ready", seats = setOf(it)) } +
            passed.map { Fact("Passes", seats = setOf(it)) }
    }

    override fun choices(state: KempsState, seat: Seat): List<Choice<KempsState>> = with(state) {
        when (stage) {
            Stage.TALKING -> if (seat in ready) emptyList() else listOf(Kemps.ready.then { copy(ready = ready + seat) })
            // Pass comes first, for the calls to stay where they are whether or not it is there
            Stage.PLAYING -> passes(seat) + calls(seat) + trades(seat)
            Stage.SHOWN -> if (isLost) emptyList() else listOf(nextHand.together { gathered() })
            Stage.CALLED, Stage.OVER -> emptyList()
        }
    }

    /** Everyone is always able to call, but new cards come only once everyone has passed, with nothing left to put back. */
    override fun standIn(state: KempsState, seat: Seat): Move? =
        if (state.stage != Stage.PLAYING) null else (state.passes(seat) + state.trades(seat)).firstOrNull { it.move !is Move.Flip }?.move

    override fun isStudied(state: KempsState) = true

    override fun isContested(state: KempsState) = state.stage == Stage.PLAYING

    override fun onward(state: KempsState): KempsState? = with(state) {
        when (stage) {
            Stage.TALKING -> if (ready.size == everyone.size) dealt() else null
            Stage.PLAYING -> if (isBare) copy(table = table.turnedUp()) else if (passed.size == everyone.size && gaps.isEmpty()) swept() else null
            Stage.CALLED -> judged()
            Stage.SHOWN -> if (isLost) copy(stage = Stage.OVER) else null
            Stage.OVER -> null
        }
    }

    override fun pause(state: KempsState) = when {
        state.stage == Stage.CALLED -> 1500.milliseconds
        state.stage == Stage.SHOWN -> 4.seconds
        state.isBare -> 500.milliseconds
        else -> 1.seconds
    }

    /** Someone may still take a card, or call, before those that everyone passed on are gone. */
    override fun canBeStopped(state: KempsState) = state.stage == Stage.PLAYING

    override fun outcome(state: KempsState): Outcome? = if (state.stage == Stage.OVER) state.letters.outcome(lowestWins = true) else null

    override val stats: Stats<KempsState> = Stats(
        count("Partner's signals caught") { seat -> isJudged && after.call == Call(seat, isStop = false) && after.side(seat) !in after.given },
        count("Opponents stopped") { seat -> isJudged && after.call == Call(seat, isStop = true) && after.side(seat) !in after.given },
        count("Wrong calls") { seat -> isJudged && after.call?.by == seat && after.side(seat) in after.given },
        count("Cards taken") { seat -> moveOf(seat) is Move.Flip },
        rounds = Rounds("hand", label = "Letters", points = KempsState::letters) { isJudged },
    )

    private val Change<KempsState>.isJudged get() = starts { it.stage == Stage.SHOWN }

    internal fun fourIn(held: List<Card>): Rank? = held.groupBy { it.rank }.entries.firstOrNull { it.value.size == HAND }?.key

    private val KempsState.isLost get() = letters.values.any { it == word.length }

    private val KempsState.verdict: Notice get() {
        val found = caught.entries.firstOrNull()?.let { (seat, rank) -> "${seat.named} has ${rank.counted(HAND)}!" }
        val told = found ?: if (call == null) "Nobody wants the last cards." else if (call.isStop) "Nobody there has four of a kind." else "${doubted.named} doesn't have four of a kind."

        val letters = when (given.size) {
            0 -> "No letters."
            1 -> "A letter for ${given.single().named}."
            else -> "A letter for every team but ${(this.letters.keys - given).flatten().named}."
        }

        return Notice("$told $letters")
    }

    private fun KempsState.calls(seat: Seat) = listOf(stop to true, kemps to false).map { (say, isStop) -> say.then(prompt = seed) { copy(stage = Stage.CALLED, call = Call(seat, isStop)) } }

    /** There whatever others do, or the calls beside it would be too new to touch each time someone takes a card. */
    private fun KempsState.passes(seat: Seat): List<Choice<KempsState>> =
        if (seat in passed || seat in gaps.values || isBare) emptyList() else listOf(pass.then(prompt = middle.map { table[it] }) { copy(passed = passed + seat) })

    /** A seat takes as many cards from the middle as it likes, and puts any of its hand where they were, by that seat alone. */
    private fun KempsState.trades(seat: Seat): List<Choice<KempsState>> {
        val hand = hand(seat)
        val takes = middle.filter { table[it].isNotEmpty() }.map { from ->
            Move.Flip(from, hand).then(prompt = table[from]) { copy(table = table.moveAll(from, hand), gaps = gaps + (from to seat), passed = emptySet()) }
        }
        val puts = gaps.filterValues { it == seat }.keys.flatMap { gap ->
            table[hand].mapIndexed { at, card -> Move.Play(hand, listOf(at), gap).then(prompt = gap to card) { copy(table = table.move(hand, listOf(at), gap), gaps = gaps - gap, passed = emptySet()) } }
        }

        return takes + puts
    }

    private fun KempsState.dealt() = copy(table = table.dealt(deck, everyone.map(::hand), HAND), stage = Stage.PLAYING, ready = emptySet())

    /** Whether nothing is in the middle, as just before new cards come: for no reach for an old one to take one that its player has yet to see. */
    private val KempsState.isBare get() = middle.all { table[it].isEmpty() } && gaps.isEmpty()

    /** All four at once, so that nobody sees one before the others. */
    private fun Table.turnedUp() = middle.fold(this) { table, id -> table.moveTop(deck, 1, id) }

    private fun KempsState.swept(): KempsState {
        val swept = middle.fold(table) { table, id -> table.moveAll(id, discards) }

        return copy(table = swept, passed = emptySet(), stage = if (swept[deck].isEmpty()) Stage.SHOWN else stage)
    }

    private fun KempsState.judged(): KempsState {
        val caller = checkNotNull(call)
        val own = side(caller.by)
        val given = if (caught.isEmpty()) setOf(own) else if (caller.isStop) caught.keys.map(::side).toSet() else letters.keys - setOf(own)
        // Side by side, for all to see
        val shown = doubted.fold(table) { table, seat -> table.turned(hand(seat), Faces.UP, PileLayout.ROW) }

        return copy(table = shown, letters = letters.adding { if (it in given) 1 else 0 }, given = given, stage = Stage.SHOWN)
    }

    private fun KempsState.gathered(): KempsState {
        val held = everyone.fold(table) { table, seat -> table.turned(hand(seat), Faces.OWNER, PileLayout.SPREAD) }
        val (shuffled, next) = held.gathered(deck).shuffled(deck, seed)

        return KempsState(shuffled, letters, word, next)
    }
}
