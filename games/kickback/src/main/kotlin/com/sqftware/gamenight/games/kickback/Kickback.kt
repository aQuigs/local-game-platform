package com.sqftware.gamenight.games.kickback

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.choose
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
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.countRemembering
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.tryAny
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class KickbackState(
    val table: Table,
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
    val progress: List<Progress>,
    /** The seats whose goals are in order, which nobody else sees until everyone's are. */
    val ready: Set<Seat>,
    /** Whose turn it is, or will be once everyone is ready. */
    val turn: Seat,
    /** How many cards that seat has yet to draw before it can play any. */
    val draws: Int,
    /** Whether it has begun to discard, or to draw back up, and so plays no more sets. */
    val isEnding: Boolean = false,
    /** How many cards each seat draws on its next turn on top of the usual, as for playing late in the first round. */
    val extra: List<Int> = progress.map { 0 },
    /** Those whom the last set knocked back, until the next turn is under way. */
    val hit: Set<Seat> = emptySet(),
    val notice: Notice? = null,
)

/**
 * Kickback: finish the same five goals as everyone else, in an order of one's own. A set of cards counts as every goal that is in it: it
 * finishes the one its seat is on, and costs others who are on any of them the last goal that they finished.
 */
object Kickback : CardGame<KickbackState> {
    /** One pack is enough for so many players. */
    private const val MOST_WITH_ONE_PACK = 3

    val decksOption = RuleOption.Pick("kickback.decks", "Decks", choices = listOf(1, 2, 3), default = 1, most = mapOf(1 to MOST_WITH_ONE_PACK))
    val shortOption = RuleOption.Switch("kickback.short", "Straights and flushes of 4 cards", default = false)
    val lockOption = RuleOption.Switch("kickback.lockBefore", "You can't lose two goals in a row", default = false)
    val doubleOption = RuleOption.Switch("kickback.double", "One set can finish two goals", default = false)

    override val name = "Kickback"
    override val overview = "Race to finish five sets of cards, such as a flush or a full house, in an order you choose. Play a set that others are working on, and you knock them back a goal."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = KickbackState.serializer()
    override val isNiche = true
    override val wire = 283
    override val players = 2..8
    override val options = listOf(decksOption, shortOption, lockOption, doubleOption, showMoves)
    override val inPlay get() = recorded
    override val glimpse get() = glimpsed
    override val hasHands = true

    private const val DRAWN = 2

    /** How many more those after the first draw in the first round: one more than whoever is before them, up to so many. */
    private const val MOST_FOR_LATE = 2

    /** For each set that knocks anyone back. */
    private const val BONUS = 2
    private const val PLAY = "Play set"
    private const val DISCARD = "Discard"

    override fun howToPlay(rules: Rules) = lessons(rules)

    val deck = PileId("deck")
    val discard = PileId("discard")
    val ready = Move.Say("Ready")

    fun hand(seat: Seat) = PileId("hand", seat)

    fun goals(seat: Seat) = PileId("goals", seat)

    internal val Rules.long get() = if (this[shortOption]) SHORT else LONG

    /** How many cards a hand has between turns. */
    internal fun handOf(players: Int) = if (players > MOST_WITH_ONE_PACK) 8 else 9

    override fun start(players: Int, rules: Rules, seed: Long): KickbackState {
        val random = Random(seed)
        val everyone = seats(players)
        val cards = pack(rules[decksOption]).shuffled(random)
        val fresh = deal(everyone.map { emptyList() }, deck = cards, rules = rules, seed = random.nextLong())
        val first = everyone.random(random)
        val dealt = fresh.table.dealt(deck, everyone.map(::hand), handOf(players)).moveTop(deck, 1, discard)

        return fresh.copy(table = everyone.fold(dealt) { table, seat -> table.inOrder(seat) }, ready = emptySet(), turn = first, extra = everyone.map { minOf((it.index - first.index).mod(players), MOST_FOR_LATE) })
    }

    /** A turn of the first seat, from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(
        hands: List<List<Card>>,
        progress: List<Progress> = hands.map { Progress() },
        deck: List<Card> = emptyList(),
        discard: List<Card> = emptyList(),
        rules: Rules = Rules.DEFAULT,
        seed: Long = 0,
    ): KickbackState {
        val everyone = seats(hands.size)
        val piles = buildMap {
            put(Kickback.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(Kickback.discard, Pile(discard, Faces.UP, "Discard", PileLayout.HEAP))
            for (seat in everyone) put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
        }

        return KickbackState(Table(piles), rules, seed, progress, ready = everyone.toSet(), turn = everyone.first(), draws = DRAWN)
    }

    override fun table(state: KickbackState) = state.table

    override fun notice(state: KickbackState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: KickbackState, seat: Seat): List<Fact> = with(state) {
        everyone.flatMap { each ->
            val own = setOf(each)

            if (isOrdering) {
                listOf(Fact("Ready", seats = own)).filter { each in ready }
            } else {
                listOfNotNull(Fact("Goals", "${progress[each.index].finished}", own), extra[each.index].takeIf { it > 0 && !isOver }?.let { Fact("+$it ${if (it == 1) "card" else "cards"} next turn", seats = own) })
            }
        }
    }

    override fun view(state: KickbackState, seat: Seat): TableView = with(state) {
        super.view(state, seat).run { copy(piles = piles + everyone.map { goalsOf(it, isSeen = it == seat) }, ask = ask(seat), holdsTaps = !isDrawingOn) }
    }

    /** While they are being put in order, none is current, and only their own seat sees them. */
    private fun KickbackState.goalsOf(seat: Seat, isSeen: Boolean): PileView {
        val goals = progress[seat.index].laid(goals(seat), rules.long, wasHit = seat in hit).copy(place = PilePlace.InMiddle)

        return if (isOrdering) goals.copy(pieces = goals.pieces.map { goal -> goal.takeIf { isSeen } }, faded = emptySet()) else goals
    }

    private fun KickbackState.ask(seat: Seat): String = when {
        isOrdering -> if (seat in ready) "" else "Order your goals"
        seat != turn -> ""
        draws > 0 -> "Draw $draws ${if (spare > 0) "more" else "cards"}"
        isEnding -> if (spare > 0) "Discard $spare more" else "Draw ${-spare} more"
        spare > 0 -> "Play a set, or discard $spare"
        spare < 0 -> "Play another set, or draw ${-spare}"
        else -> "Play another set, or end your turn"
    }

    override fun choices(state: KickbackState, seat: Seat): List<Choice<KickbackState>> = with(state) {
        when {
            isOrdering -> if (seat in ready) emptyList() else swaps(seat) + Kickback.ready.then { readied(seat) }
            seat != turn -> emptyList()
            draws > 0 -> listOf(deck, discard).filter { table[it].isNotEmpty() }.map { from -> Move.Flip(from, hand(seat)).then { drawing(from) } }
            else -> sets() + ending()
        }
    }

    override fun tries(state: KickbackState, seat: Seat): List<Try> = with(state) {
        val held = table[hand(seat)]
        if (isOrdering || draws > 0 || isEnding || held.isEmpty()) return emptyList()

        listOf(tryAny(hand(seat), held.size, discard, most = held.size, word = PLAY, always = true) { positions -> refusal(positions.map(held::get)) }) +
            ending().map { Try(it.move, always = it.move is Move.Flip) }
    }

    override fun onward(state: KickbackState): KickbackState? = with(state) {
        if (table[deck].isNotEmpty() || table[discard].size < 2) return null
        val (stocked, next) = table.restocked(deck, discard, seed)

        copy(table = stocked, seed = next, notice = Notice("The discards are shuffled into a new deck"))
    }

    override fun outcome(state: KickbackState): Outcome? = with(state) {
        if (!isOver) null else placedByHighest(progress.size) { progress[it.index].finished }
    }

    override val stats: Stats<KickbackState> = Stats(
        sum("Players knocked back") { seat -> if (this.seat == seat) before.everyone.count { gained(it) < 0 } else 0 },
        count("Times knocked back") { seat -> gained(seat) < 0 },
        countRemembering("Turns with two or more goals finished") { seat, earlier -> earlier.takeLastWhile { it.before.turn == seat }.sumOf { it.gained(seat) }.let { it < 2 && it + gained(seat) >= 2 } },
    )

    private fun Change<KickbackState>.gained(seat: Seat) = added { it.progress[seat.index].finished }

    private val KickbackState.everyone get() = seats(progress.size)

    /** All but the seat in turn. */
    private val KickbackState.others get() = everyone - turn

    private fun KickbackState.goalOf(seat: Seat) = progress[seat.index].current

    private val KickbackState.isOrdering get() = ready.size < progress.size

    private val KickbackState.isOver get() = progress.any { it.isDone }

    /** How many cards the seat in turn has more than a hand has between turns, or less than nothing if it has fewer. */
    private val KickbackState.spare get() = table[hand(turn)].size - handOf(progress.size)

    /** Whether the seat in turn has drawn a card and is to draw another, so that a second tap is meant. */
    private val KickbackState.isDrawingOn get() = draws > 0 && spare > 0 || isEnding && spare < 0

    /** Those that [goals] of another seat would knock back. */
    private fun KickbackState.hitBy(goals: Set<Goal>): Set<Seat> = others.filterTo(mutableSetOf()) { progress[it.index].run { !isSafe && current in goals } }

    /** Low to high, so that what is played lies in order. */
    private fun Table.inOrder(seat: Seat) = sorted(hand(seat)) { it.rank.ordinal }

    private fun KickbackState.swaps(seat: Seat): List<Choice<KickbackState>> = Goal.entries.indices.toList().choose(2).map { (one, other) ->
        Move.Swap(goals(seat), one, goals(seat), other).then { copy(progress = progress.with(seat, progress[seat.index].swapped(one, other))) }
    }

    private fun KickbackState.readied(seat: Seat) = copy(ready = ready + seat).run { if (isOrdering) this else copy(notice = Notice("starts", turn)) }

    /** Every set that finishes the goal of the seat in turn, or knocks someone back. */
    private fun KickbackState.sets(): List<Choice<KickbackState>> {
        if (isEnding) return emptyList()
        val worthwhile = Goal.entries.flatMap { it.among(table[hand(turn)], rules.long) }.distinct().filter { set ->
            val made = madeOf(set)
            goalOf(turn) in made || hitBy(made).isNotEmpty()
        }

        return worthwhile.map { set -> Move.Play(hand(turn), set, discard, word = PLAY).then { playing(set) } }
    }

    private fun KickbackState.madeOf(set: List<Int>) = Goal.of(set.map(table[hand(turn)]::get), rules.long)

    /** What brings the hand of the seat in turn back to as many cards as it has between turns, or says that it is done. The first card goes alone, as several together may still be a set. */
    private fun KickbackState.ending(): List<Choice<KickbackState>> = when {
        spare > 0 && isEnding -> listOf(Move.Play(hand(turn), table[hand(turn)].indices.toList(), discard, most = spare, word = DISCARD).then { discarding(it.positions) })
        spare > 0 -> table[hand(turn)].indices.map { at -> Move.Play(hand(turn), listOf(at), discard, word = DISCARD).then { discarding(listOf(at)) } }
        spare < 0 -> listOf(Move.Flip(deck, hand(turn)).then { refilling() })
        else -> listOf(endTurn.then { ended() })
    }

    private fun KickbackState.refusal(cards: List<Card>): String {
        val made = Goal.of(cards, rules.long)
        val odd = Goal.of(cards, cards.size).firstOrNull { it == Goal.STRAIGHT || it == Goal.FLUSH }
        val goal = made.firstOrNull { each -> others.any { goalOf(it) == each } }
        val on = others.filter { goalOf(it) == goal }

        return when {
            goal != null -> "${on.named} ${if (on.size == 1) "is" else "are"} on ${goal.says}, but ${whySafe(on)}"
            made.isNotEmpty() -> "Nobody is on ${made.joinToString(" or ") { it.says }}"
            odd != null -> "${odd.title} takes ${rules.long} cards"
            else -> "That's not a set for any of the goals"
        }
    }

    /** Why nothing knocks any of [seats] back. */
    private fun KickbackState.whySafe(seats: List<Seat>): String {
        val isOne = seats.size == 1

        return when (seats.count { progress[it.index].finished == 0 }) {
            0 -> if (isOne) "their last goal is locked" else "their last goals are locked"
            seats.size -> if (isOne) "has no goal to lose" else "have no goals to lose"
            else -> "none of them can lose a goal"
        }
    }

    private fun KickbackState.drawn(from: PileId): KickbackState {
        val card = table[from].last().takeIf { from == discard }

        return copy(table = table.moveTop(from, 1, hand(turn)).inOrder(turn), notice = Notice(card?.let { "takes the $it" } ?: "draws a card", turn))
    }

    private fun KickbackState.drawing(from: PileId) = drawn(from).copy(draws = draws - 1, hit = emptySet())

    private fun KickbackState.refilling() = drawn(deck).copy(isEnding = true).endedIfEven()

    private fun KickbackState.discarding(cards: List<Int>): KickbackState {
        val said = cards.singleOrNull()?.let { "the ${table[hand(turn)][it]}" } ?: "${cards.size} cards"

        return copy(table = table.move(hand(turn), cards, discard), isEnding = true, notice = Notice("discards $said", turn)).endedIfEven()
    }

    private fun KickbackState.endedIfEven() = if (spare == 0) ended() else this

    private fun KickbackState.ended(): KickbackState {
        val next = everyone.inTurnAfter(turn).first()

        return copy(turn = next, draws = DRAWN + extra[next.index], extra = extra.with(next, 0), isEnding = false)
    }

    /** Whoever finishes their last goal has won, before that could knock anyone back. A full house never finishes two, as games would soon be over. */
    private fun KickbackState.playing(set: List<Int>): KickbackState {
        val made = madeOf(set)
        val own = progress[turn.index]
        val finishes = own.finishedBy(made).take(if (rules[doubleOption] && Goal.FULL_HOUSE !in made) 2 else 1)
        val after = finishes.fold(own) { progress, _ -> progress.finishing(rules[lockOption]) }
        val hit = if (after.isDone) emptySet() else hitBy(made)
        val told = finishes.ifEmpty { listOfNotNull(hit.firstOrNull()?.let { progress[it.index].current }) }.joinToString(" and ") { it.says }

        return copy(
            table = table.move(hand(turn), set, discard),
            progress = progress.with(turn, after).mapIndexed { index, each -> if (Seat(index) in hit) each.knockedBack() else each },
            extra = if (hit.isEmpty()) extra else extra.with(turn, extra[turn.index] + BONUS),
            hit = hit,
            notice = when {
                hit.isEmpty() -> Notice("finishes $told", turn, Sound.CHEER)
                finishes.isNotEmpty() -> Notice("finishes $told and knocks back ${hit.named}!", turn, Sound.BUST)
                else -> Notice("knocks back ${hit.named} with $told!", turn, Sound.BUST)
            },
        )
    }
}
