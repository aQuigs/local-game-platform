package com.sqftware.gamenight.games.tens

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.decksFor
import com.sqftware.gamenight.cards.pack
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
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.theLessTheBetter
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.tryAny
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class TensState(
    val table: Table,
    val rules: Rules,
    val scores: Scores,
    val dealer: Seat,
    val turn: Seat,
    /** Feeds the next shuffle. */
    val seed: Long,
    val round: Int = 1,
    /** The round in which each seat that is out went out. */
    val outIn: Map<Seat, Int> = emptyMap(),
    /** How many seats in a row have passed. */
    val passes: Int = 0,
    val isRoundOver: Boolean = false,
    val notice: Notice? = null,
) {
    @Transient
    val stillIn: List<Seat> = seats(scores.size) - outIn.keys

    /** Those dealt into this round, which may since have put them out. */
    @Transient
    val playing: List<Seat> = seats(scores.size).filter { (outIn[it] ?: round) == round }

    /** Whether the cards of the last round are back in the deck, to be dealt again. */
    val isGathered: Boolean get() = !isRoundOver && playing.all { table[Tens.hand(it)].isEmpty() }
}

/**
 * Tens: be rid of every card, by playing some that add up to the top card of a stack, the highest of which is then on top. What is left in a
 * hand counts against its seat, and the last seat with few enough points wins.
 */
object Tens : CardGame<TensState> {
    val limitOption = RuleOption.Pick("tens.limit", "Points that put you out", choices = listOf(50, 100, 200), default = 100)

    override val name = "Tens"
    override val overview = "Play cards that add up to exactly the top card of a stack, then leave the highest one on top for the next player. Whatever is still in your hand when someone goes out counts against you."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = TensState.serializer()
    override val wire = 60
    // More packs would have more stacks than a phone has room for
    override val players = 2..16
    override val usualMost = 8
    override val options = listOf(limitOption, showMoves)
    override val inPlay get() = recorded
    override val hasHands = true

    /** Each pack is enough for so many players. */
    private const val EACH_PACK = 4
    private const val HAND = 10

    override fun howToPlay(rules: Rules) = lessons(rules)

    val deck = PileId("deck")

    val draw = Move.Say("Draw", at = listOf(deck))
    val pass = Move.Say("Pass")

    fun hand(seat: Seat) = PileId("hand", seat)

    /** A stack for each 10 there is. */
    internal val TensState.stacks get() = table.ids.filter { it != deck && it.seat == null }

    /** What it adds up to and counts against its seat. */
    internal val Card.worth get() = rank.aceLow

    internal fun packFor(players: Int): List<Card> = pack(decksFor(players, EACH_PACK)).filter { it.worth <= Rank.TEN.aceLow }

    override fun start(players: Int, rules: Rules, seed: Long): TensState {
        val random = Random(seed)
        val (tens, rest) = packFor(players).partition { it.rank == Rank.TEN }

        return deal(List(players) { emptyList() }, tens.map(::listOf), rest, rules, random.nextLong()).copy(dealer = seats(players).random(random)).dealt()
    }

    /** A round under way from cards as given, bottom card first, for [start] and for tests that need to know every card. The last seat has dealt. */
    internal fun deal(hands: List<List<Card>>, stacks: List<List<Card>>, deck: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): TensState {
        val everyone = seats(hands.size)
        val piles = buildMap {
            stacks.forEachIndexed { index, cards -> put(PileId("pile$index"), Pile(cards, Faces.UP, label = "", place = PilePlace.InMiddle)) }
            put(Tens.deck, Pile(deck, Faces.DOWN, "Deck"))
            for (seat in everyone) put(hand(seat), Pile(hands[seat.index].sortedBy { it.worth }, Faces.OWNER, "Hand", PileLayout.SPREAD))
        }

        return TensState(Table(piles), rules, everyone.associate { setOf(it) to 0 }, dealer = everyone.last(), turn = everyone.first(), seed)
    }

    override fun table(state: TensState) = state.table

    override fun hasLowAces(state: TensState) = true

    override fun notice(state: TensState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    /** Never more than two of a seat, which is all there is room for with eight. */
    override fun facts(state: TensState, seat: Seat): List<Fact> = buildList {
        add(Fact("Round", "${state.round}"))
        if (!state.isRoundOver) add(Fact("Dealer", seats = setOf(state.dealer)))
        for ((side, score) in state.scores) {
            val owner = side.single()

            // First, since what puts one ahead of another is how long it lasted
            state.outIn[owner]?.let { add(Fact("Out in round", "$it", side)) }
            add(Fact("Score", if (state.isRoundOver && owner in state.playing) "$score (+${state.held(owner)})" else "$score", side))
        }
    }

    override fun view(state: TensState, seat: Seat): TableView =
        super.view(state, seat).run { copy(piles = piles.filter { it.id.seat == null || it.id.seat in state.playing }) }

    override fun choices(state: TensState, seat: Seat): List<Choice<TensState>> = with(state) {
        when {
            isRoundOver -> listOf(nextRound.together { gathered() }).filter { seat in playing }
            isGathered || seat != turn -> emptyList()
            else -> plays() + otherwise()
        }
    }

    override fun tries(state: TensState, seat: Seat): List<Try> = with(state) {
        if (isRoundOver || isGathered) return emptyList()
        val held = table[hand(seat)]

        stacks.map { stack ->
            val sum = top(stack)

            tryAny(hand(seat), held.size, stack, most = sum, always = true) { positions -> "That adds up to ${positions.sumOf { held[it].worth }}, not $sum" }
        }
    }

    override fun onward(state: TensState): TensState? = if (state.isGathered) state.dealt() else null

    override fun outcome(state: TensState): Outcome? = with(state) {
        if (stillIn.size > 1) null else placedByHighest(scores.size, Tiebreaker("lower score") { -scores.getValue(setOf(it)) }) { outIn[it] ?: Int.MAX_VALUE }
    }

    override fun meritOf(score: String) = if ("Score" in score) theLessTheBetter(score) else null

    override val stats: Stats<TensState> = Stats(
        count("Rounds won") { seat -> isRoundDone && moveOf(seat) is Move.Play },
        most("Most cards at once") { seat -> (moveOf(seat) as? Move.Play)?.positions?.size },
        count("Cards drawn") { seat -> moveOf(seat) == draw },
        mostScored("Worst round", TensState::scores),
        rounds = Rounds("round", points = TensState::scores) { isRoundDone },
    )

    private val Change<TensState>.isRoundDone get() = starts { it.isRoundOver }

    private fun TensState.top(stack: PileId) = table[stack].last().worth

    private fun TensState.held(seat: Seat) = table[hand(seat)].sumOf { it.worth }

    private fun TensState.after(seat: Seat) = stillIn.inTurnAfter(seat).first()

    /** All go back to the deck but the 10 at the bottom of each stack. Were they dealt at once, a card that had been seen could look as if it went to someone. */
    private fun TensState.gathered(): TensState {
        val swept = stacks.fold(table) { table, stack -> table.move(stack, table[stack].indices.drop(1), deck) }
        val squared = playing.fold(swept) { table, seat -> table.moveAll(hand(seat), deck).turned(hand(seat), Faces.OWNER, PileLayout.SPREAD) }

        return copy(table = squared, round = round + 1, dealer = after(dealer), isRoundOver = false, notice = Notice("deals", after(dealer)))
    }

    private fun TensState.dealt(): TensState {
        val order = stillIn.inTurnAfter(dealer)
        val (shuffled, next) = table.shuffled(deck, seed)
        // One fewer where that many would not leave everyone a card to draw, and two where even that would use up several packs
        val each = when {
            (HAND + 1) * order.size <= shuffled[deck].size -> HAND
            order.size == EACH_PACK || (HAND - 1) * order.size < shuffled[deck].size -> HAND - 1
            else -> HAND - 2
        }
        val hands = order.map(::hand)
        val held = hands.fold(shuffled.dealt(deck, hands, each)) { table, hand -> table.sorted(hand) { it.worth } }

        return copy(table = held, turn = order.first(), seed = next, passes = 0, notice = Notice("starts", order.first()))
    }

    private fun TensState.plays(): List<Choice<TensState>> = stacks.flatMap { stack ->
        table[hand(turn)].addingUpTo(top(stack)).map { positions -> Move.Play(hand(turn), positions, stack).then { played(positions, stack) } }
    }

    /** The positions of every choice of these that adds up to [sum], which are found from the lowest up, as they lie. */
    internal fun List<Card>.addingUpTo(sum: Int, from: Int = 0): List<List<Int>> = (from until size).takeWhile { this[it].worth <= sum }.flatMap { at ->
        val rest = sum - this[at].worth

        if (rest == 0) listOf(listOf(at)) else addingUpTo(rest, at + 1).map { listOf(at) + it }
    }

    /** What the seat in turn may do rather than play. */
    private fun TensState.otherwise(): Choice<TensState> = if (table[deck].isNotEmpty()) draw.then { drawn() } else pass.then { passed() }

    /** Hands lie from low to high, so the highest ends on top. */
    private fun TensState.played(positions: List<Int>, stack: PileId): TensState {
        val cards = positions.map { "${table[hand(turn)][it]}" }
        val laid = copy(table = table.move(hand(turn), positions, stack), passes = 0, notice = Notice("plays ${cards.listed()}", turn))

        return if (laid.table[hand(turn)].isEmpty()) laid.copy(notice = Notice("is out of cards!", turn, Sound.CHEER)).scored() else laid.ended()
    }

    private fun TensState.drawn() = copy(table = table.moveTop(deck, 1, hand(turn)).sorted(hand(turn)) { it.worth }, notice = Notice("draws a card", turn)).ended()

    private fun TensState.passed(): TensState {
        val passed = copy(passes = passes + 1, notice = Notice("passes", turn))

        return if (passed.passes == playing.size) passed.copy(notice = Notice("Everyone passed, so the round is over")).scored() else passed.ended()
    }

    private fun TensState.ended() = copy(turn = after(turn))

    private fun TensState.scored(): TensState {
        val scored = scores.adding { side -> held(side.single()) }
        val out = stillIn.filter { scored.getValue(setOf(it)) >= rules[limitOption] }

        return copy(table = playing.fold(table) { table, seat -> table.turned(hand(seat), Faces.UP, PileLayout.ROW) }, scores = scored, outIn = outIn + out.associateWith { round }, isRoundOver = true)
    }
}
