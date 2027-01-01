package com.sqftware.gamenight.games.snap

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.decksOption
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.RaceTimes
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.clocking
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dealtOut
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.fastest
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.sortedByKey
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.timed
import kotlin.random.Random
import kotlin.time.Duration
import kotlinx.serialization.Serializable

@Serializable
data class SnapState(
    val table: Table,
    val contenders: Contenders,
    val turn: Seat,
    /** Feeds each shuffle of a new deck and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** Whether a match has been called since the last card was turned. */
    val called: Boolean = false,
    val notice: Notice? = null,
    /** What the last match was called at, which the calls beaten to it are still timed from. */
    val snappedAt: List<Card?> = emptyList(),
    /** How long each seat took over it. */
    val times: RaceTimes = emptyMap(),
) {
    /** As it was before snaps were timed, for the games paused then to go on after the update. */
    override fun toString() = "SnapState(table=$table, contenders=$contenders, turn=$turn, seed=$seed, called=$called, notice=$notice)"
}

/**
 * Snap: seats turn cards in turn, each onto a pile of its own. When the tops of two piles match, the first seat to say so
 * takes both. The last seat with cards wins.
 */
object Snap : CardGame<SnapState> {
    val decks = decksOption("snap.decks") { it * 4 }
    val jokers = RuleOption.Switch("snap.jokers", "Jokers", default = false)
    val poolOption = RuleOption.Switch("snap.pool", "A wrong snap makes a pool to win", default = false)

    override val name = "Snap"
    override val overview = "Everyone flips cards, and as soon as two match, shout Snap! The first to shout takes the piles."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = SnapState.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 8
    override val options = listOf(decks, jokers, poolOption)
    override val inPlay get() = recorded
    override val glimpse get() = glimpsed
    override val hasHands = false
    override val takesTurns = false
    override val isReplayed = false

    val call = Move.Say("Snap!")

    override fun howToPlay(rules: Rules) = lessons(rules)

    fun deck(seat: Seat) = PileId("deck", seat)

    fun faceUp(seat: Seat) = PileId("faceUp", seat)

    /** Where wrong snaps are paid to, if not to the other seats. */
    val pool = PileId("pool")

    override fun start(players: Int, rules: Rules, seed: Long): SnapState {
        val random = Random(seed)

        return deal(pack(rules[decks], rules[jokers]).shuffled(random).dealtOut(players), rules = rules, seed = random.nextLong())
    }

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(decks: List<List<Card>>, faceUp: List<List<Card>> = decks.map { emptyList() }, rules: Rules = Rules.DEFAULT, seed: Long = 0): SnapState {
        val contenders = Contenders(decks.size)
        val piles = buildMap {
            for (seat in contenders.seats) {
                put(deck(seat), Pile(decks[seat.index], Faces.DOWN, "Deck"))
                put(faceUp(seat), Pile(faceUp[seat.index], Faces.UP, "Played", place = PilePlace.InMiddle))
            }
            if (rules[poolOption]) {
                put(pool, Pile(emptyList(), Faces.UP, "Pool"))
            }
        }

        return SnapState(Table(piles), contenders, contenders.seats.first(), seed)
    }

    override fun table(state: SnapState) = state.table

    override fun notice(state: SnapState, seat: Seat) = outcome(state)?.lastWord() ?: state.saidInTime

    override fun outcome(state: SnapState): Outcome? = state.contenders.outcome

    override val stats: Stats<SnapState> = Stats(
        count("Snaps won") { seat -> this.seat == seat && isSnap },
        count("Wrong snaps") { seat -> moveOf(seat) == call && !isSnap && !before.called },
        fastest("Fastest snap") { it.times },
        most("Most won at once") { seat -> if (this.seat == seat && isSnap) before.matching.sumOf { before.table[it].size } else null },
        rounds = Rounds("snap", label = "Cards held", points = { state -> state.contenders.seats.associate { setOf(it) to state.held(it).size } }) { isSnap },
    )

    private val Change<SnapState>.isSnap get() = move == call && before.matching.isNotEmpty()

    /** The call is always offered, so that a seat's moves stay the same, and its call good, whatever the others do. */
    override fun choices(state: SnapState, seat: Seat): List<Choice<SnapState>> {
        val flip = Move.Flip(deck(seat), faceUp(seat)).then { if (state.table[deck(seat)].isEmpty()) state.reshuffled(seat) else state.flipped(seat) }
        val snap = call.then(prompt = state.calledAt) { state.called(seat) }

        return if (seat in state.contenders.stillIn) listOfNotNull(flip.takeIf { seat == state.turn }, snap) else emptyList()
    }

    override fun waitingOn(state: SnapState, able: Set<Seat>) = able intersect setOf(state.turn)

    override fun facts(state: SnapState, seat: Seat): List<Fact> = state.times.facts("Snap", state.contenders.stillIn)

    override fun clocked(state: SnapState, seat: Seat, took: Duration) = if (state.called) state.copy(times = state.times.clocking(seat, took)) else state

    override fun isStudied(state: SnapState) = true

    /** Once a match has been called, the calls that were beaten to it are still to be timed. */
    override fun isContested(state: SnapState) = state.called || state.matching.isNotEmpty()

    /** The winner's time is said until the next card is turned, on one line, for the cards not to shrink meanwhile. */
    private val SnapState.saidInTime: Notice? get() = notice?.run { times[seat]?.takeIf { called }?.let { copy(text = "snaps first").timed(it) } } ?: notice

    private val SnapState.isPooled get() = pool in table.ids

    private val SnapState.turned: List<PileId> get() = contenders.seats.map { faceUp(it) } + listOf(pool).filter { isPooled }

    /** The piles whose top cards match another's. */
    private val SnapState.matching: List<PileId>
        get() = turned.filter { table[it].isNotEmpty() }.groupBy { table[it].last().rank }.values.filter { it.size > 1 }.flatten()

    /** The cards that match, or did until they were called, however many others are turned beside them, and where none do, all there are. */
    private val SnapState.calledAt get() = if (called) snappedAt else matching.ifEmpty { turned }.map { table[it].lastOrNull() }

    private fun SnapState.called(seat: Seat): SnapState = when {
        matching.isNotEmpty() -> snapped(seat)
        // Beaten to a match that has just been taken away, which is no mistake
        called -> this
        isPooled -> pooled(seat)
        else -> snappedWrong(seat)
    }

    private fun SnapState.flipped(seat: Seat) =
        copy(table = table.moveTop(deck(seat), 1, faceUp(seat)), turn = contenders.stillIn.inTurnAfter(seat).first(), called = false, notice = null)

    /** [seat] is still in turn, since a card turned in the same move would start a race while the pile is yet on its way. */
    private fun SnapState.reshuffled(seat: Seat): SnapState = restocked(seat).run { if (canEverMatch) this else endedByCount() }

    private fun SnapState.held(seat: Seat) = table[deck(seat)] + table[faceUp(seat)]

    private val SnapState.canEverMatch: Boolean get() {
        val pooled = if (isPooled) table[pool].takeLast(1) else emptyList()
        val ranks = contenders.stillIn.flatMap { seat -> held(seat).map { it.rank }.distinct() } + pooled.map { it.rank }

        return ranks.distinct().size < ranks.size
    }

    /** Puts out the seats with the fewest cards first, and those with the most only if they are level. */
    private fun SnapState.endedByCount(): SnapState {
        val fewestFirst = contenders.stillIn.groupBy { held(it).size }.sortedByKey().values.map { it.toSet() }
        val losers = if (fewestFirst.last().size == 1) fewestFirst.dropLast(1) else fewestFirst

        return copy(contenders = losers.fold(contenders, Contenders::without))
    }

    private fun SnapState.snapped(seat: Seat): SnapState {
        val taken = matching.fold(table) { table, matched -> table.moveAllUnder(matched, deck(seat)) }

        return copy(table = taken, called = true, notice = Notice("snaps first and takes the cards", seat), snappedAt = calledAt, times = emptyMap()).droppingSeatsWithoutCards()
    }

    /** Puts [seat]'s face-up pile on the pool, or its next card if it has none. */
    private fun SnapState.pooled(seat: Seat): SnapState {
        val paid = if (table[faceUp(seat)].isNotEmpty()) table.moveAll(faceUp(seat), pool) else table.moveTop(deck(seat), 1, pool)

        return copy(table = paid, notice = Notice("snaps wrong and pays the pool", seat)).droppingSeatsWithoutCards()
    }

    /** Pays the others a card each in turn, as far as [seat]'s cards go. */
    private fun SnapState.snappedWrong(seat: Seat): SnapState {
        val paid = (contenders.stillIn - seat).inTurnAfter(seat).fold(this) { state, other -> state.restocked(seat).paying(seat, other) }

        return paid.copy(notice = Notice("snaps wrong and pays a card to everyone", seat)).droppingSeatsWithoutCards()
    }

    private fun SnapState.paying(seat: Seat, other: Seat): SnapState {
        val top = table[deck(seat)].lastIndex

        return if (top < 0) this else copy(table = table.moveUnder(deck(seat), listOf(top), deck(other)))
    }

    /** Makes a seat's face-up pile its deck once that has run out. It is shuffled, or two decks could go round and never match. */
    private fun SnapState.restocked(seat: Seat): SnapState {
        if (table[deck(seat)].isNotEmpty()) {
            return this
        }

        val (shuffled, next) = table.shuffled(faceUp(seat), seed)

        return copy(table = shuffled.moveAll(faceUp(seat), deck(seat)), seed = next)
    }

    private fun SnapState.droppingSeatsWithoutCards(): SnapState {
        val left = contenders.without(contenders.stillIn.filterTo(mutableSetOf()) { held(it).isEmpty() })

        return copy(contenders = left, turn = if (turn in left.stillIn) turn else left.stillIn.inTurnAfter(turn).first())
    }
}
