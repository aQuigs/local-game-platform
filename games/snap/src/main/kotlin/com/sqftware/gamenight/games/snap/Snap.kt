package com.sqftware.gamenight.games.snap

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dealtOut
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.then
import kotlin.random.Random

data class SnapState(
    val table: Table,
    val contenders: Contenders,
    val turn: Seat,
    /** Feeds each shuffle of a new deck and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** Whether a match has been called since the last card was turned. */
    val called: Boolean = false,
    val notice: Notice? = null,
)

/**
 * Snap: seats turn cards in turn, each onto a pile of its own. When the tops of two piles match, the first seat to say so
 * takes both. The last seat with cards wins.
 */
object Snap : CardGame<SnapState> {
    val decks = RuleOption.Pick("snap.decks", "Decks", choices = listOf(1, 2), default = 1)
    val jokers = RuleOption.Switch("snap.jokers", "Jokers", default = false)
    val poolOption = RuleOption.Switch("snap.pool", "A wrong snap makes a pool to win", default = false)

    override val name = "Snap"
    override val players = 2..4
    override val options = listOf(decks, jokers, poolOption)
    override val inPlay = MidGame(30, deal = 1)
    override val hasHands = false
    override val takesTurns = false

    val call = Move.Say("Snap!")

    override fun howToPlay(rules: Rules) = paragraphs(
        "Win all the cards. ${if (rules[decks] == 1) "The whole pack is" else "Two packs are"} dealt out face down, and nobody looks at their cards.",
        "Take turns turning over your top card onto a pile of your own. When your deck runs out, shuffle that pile and it's your new deck.",
        "When the top cards of two piles have the same rank, press Snap! The first to do it wins both piles." +
            if (rules[jokers]) " The jokers are in too, and match each other." else "",
        if (rules[poolOption]) {
            "Snap when nothing matches and your face-up pile goes to a pool in the middle, or your next card if you have none face up. The pool can be matched and won like any other pile."
        } else {
            "Snap when nothing matches and you give every other player a card."
        },
        "Run out of cards and you're out. The last player with cards wins. " +
            "If nothing can match anymore, the player with the most cards wins.",
    )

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

    override fun notice(state: SnapState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun outcome(state: SnapState): Outcome? = state.contenders.outcome

    override val stats: Stats<SnapState> = Stats(
        count("Snaps won") { seat -> this.seat == seat && isSnap },
        count("Wrong snaps") { seat -> moveOf(seat) == call && !isSnap && !before.called },
        most("Most won at once") { seat -> if (this.seat == seat && isSnap) before.matching.sumOf { before.table[it].size } else null },
        rounds = Rounds("snap", label = "Cards held", points = { state -> state.contenders.seats.associate { setOf(it) to state.held(it).size } }) { isSnap },
    )

    private val Change<SnapState>.isSnap get() = move == call && before.matching.isNotEmpty()

    /** The call is always offered, so that a seat's moves stay the same, and its call good, whatever the others do. */
    override fun choices(state: SnapState, seat: Seat): List<Choice<SnapState>> {
        val flip = Move.Flip(deck(seat), faceUp(seat)).then { state.flipped(seat) }
        val snap = call.then(prompt = state.calledAt) { state.called(seat) }

        return if (seat in state.contenders.stillIn) listOfNotNull(flip.takeIf { seat == state.turn }, snap) else emptyList()
    }

    override fun waitingOn(state: SnapState, able: Set<Seat>) = able intersect setOf(state.turn)

    override fun isContested(state: SnapState) = state.matching.isNotEmpty()

    private val SnapState.isPooled get() = pool in table.ids

    private val SnapState.turned: List<PileId> get() = contenders.seats.map { faceUp(it) } + listOf(pool).filter { isPooled }

    /** The piles whose top cards match another's. */
    private val SnapState.matching: List<PileId>
        get() = turned.filter { table[it].isNotEmpty() }.groupBy { table[it].last().rank }.values.filter { it.size > 1 }.flatten()

    /** The cards that match, however many others are turned beside them, and where none do, all there are. */
    private val SnapState.calledAt get() = matching.ifEmpty { turned }.map { table[it].lastOrNull() }

    private fun SnapState.called(seat: Seat): SnapState = when {
        matching.isNotEmpty() -> snapped(seat)
        // Beaten to a match that has just been taken away, which is no mistake
        called -> this
        isPooled -> pooled(seat)
        else -> snappedWrong(seat)
    }

    private fun SnapState.flipped(seat: Seat): SnapState {
        val ready = restocked(seat)
        val flipped = ready.copy(table = ready.table.moveTop(deck(seat), 1, faceUp(seat)), turn = contenders.stillIn.inTurnAfter(seat).first(), called = false, notice = null)

        return if (table[deck(seat)].isEmpty() && !flipped.canEverMatch) flipped.endedByCount() else flipped
    }

    private fun SnapState.held(seat: Seat) = table[deck(seat)] + table[faceUp(seat)]

    private val SnapState.canEverMatch: Boolean get() {
        val pooled = if (isPooled) table[pool].takeLast(1) else emptyList()
        val ranks = contenders.stillIn.flatMap { seat -> held(seat).map { it.rank }.distinct() } + pooled.map { it.rank }

        return ranks.distinct().size < ranks.size
    }

    /** Puts out the seats with the fewest cards first, and those with the most only if they are level. */
    private fun SnapState.endedByCount(): SnapState {
        val fewestFirst = contenders.stillIn.groupBy { held(it).size }.toSortedMap().values.map { it.toSet() }
        val losers = if (fewestFirst.last().size == 1) fewestFirst.dropLast(1) else fewestFirst

        return copy(contenders = losers.fold(contenders, Contenders::without))
    }

    private fun SnapState.snapped(seat: Seat): SnapState {
        val taken = matching.fold(table) { table, matched -> table.moveAllUnder(matched, deck(seat)) }

        return copy(table = taken, called = true, notice = Notice("snaps first and takes the cards", seat)).droppingSeatsWithoutCards()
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

        val random = Random(seed)

        return copy(table = table.shuffle(faceUp(seat), random).moveAll(faceUp(seat), deck(seat)), seed = random.nextLong())
    }

    private fun SnapState.droppingSeatsWithoutCards(): SnapState {
        val left = contenders.without(contenders.stillIn.filterTo(mutableSetOf()) { held(it).isEmpty() })

        return copy(contenders = left, turn = if (turn in left.stillIn) turn else left.stillIn.inTurnAfter(turn).first())
    }
}
