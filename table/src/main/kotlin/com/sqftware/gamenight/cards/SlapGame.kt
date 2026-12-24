package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.fewest
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.then
import kotlin.time.Duration
import kotlin.time.DurationUnit

/** The cards of a [SlapGame], and what its seats do with them. */
data class SlapTable(
    val table: Table,
    val contenders: Contenders,
    /** Who turns the next card, or null while the pile waits to be slapped or taken. A seat has cards whenever it is its turn. */
    val turn: Seat?,
    /** Who turned the card on top of the pile. */
    val turner: Seat? = null,
    val notice: Notice? = null,
    /** How many cards a wrong slap costs. */
    val penalty: Int = 1,
    /** How many cards have been turned, which tells each from any other, even from itself when it comes up again. */
    val turned: Int = 0,
    /** How long each seat took over the last right slap, those beaten to it among them. Null when the pile was last taken some other way. */
    val times: Map<Seat, Duration>? = null,
) {
    val pile: List<Card> get() = table[SlapGame.pile]

    /** The seats with no cards, which may still slap. */
    val cardless: Set<Seat> get() = contenders.stillIn.filterNotTo(mutableSetOf(), ::hasCards)

    fun hasCards(seat: Seat) = table[SlapGame.deck(seat)].isNotEmpty()

    /** Turns a card of [seat]'s onto the pile. The next seat with cards is then in turn, which is [seat] again if no other has any. */
    fun flipped(seat: Seat): SlapTable = copy(table = table.moveTop(SlapGame.deck(seat), 1, SlapGame.pile), turner = seat, notice = null, turned = turned + 1).passedFrom(seat)

    /** [seat] puts the pile under its deck and is in turn. */
    fun taken(seat: Seat, said: String, bySlap: Boolean) =
        copy(table = table.moveAllUnder(SlapGame.pile, SlapGame.deck(seat)), turn = seat, notice = Notice(said, seat), times = if (bySlap) emptyMap() else null)

    /** [seat]'s slap [took] so long, which counts if it took the pile or was the seat's first since another did. */
    fun clocked(seat: Seat, took: Duration): SlapTable {
        if (times == null || pile.isNotEmpty() || seat in times) {
            return this
        }

        val won = notice?.takeIf { times.isEmpty() }

        return copy(times = times + (seat to took), notice = won?.copy(text = "${won.text} in ${took.inSeconds()}") ?: notice)
    }

    /**
     * [seat] slapped what it should not have, and its top cards go under those of [to]. One with no card to lose is out, or
     * it could slap at everything.
     */
    fun slappedWrong(seat: Seat, to: PileId = SlapGame.pile): SlapTable {
        if (!hasCards(seat)) {
            return dropping(setOf(seat)).copy(notice = Notice("slaps wrong with no cards and is out", seat))
        }

        val deck = SlapGame.deck(seat)
        val lost = table[deck].indices.reversed().take(penalty)
        val said = if (lost.size == 1) "a card" else "${lost.size} cards"
        val paid = copy(table = table.moveUnder(deck, lost, to), notice = Notice("slaps wrong and loses $said", seat))

        return if (seat == turn && !paid.hasCards(seat)) paid.passedFrom(seat) else paid
    }

    fun dropping(seats: Set<Seat>) = copy(contenders = contenders.without(seats))

    /** The next seat with cards after [seat] is in turn, which is [seat] itself if no other has any. */
    fun passedFrom(seat: Seat) = copy(turn = contenders.stillIn.inTurnAfter(seat).firstOrNull(::hasCards))
}

/**
 * A game in which seats turn cards in turn from decks they may not look at onto one pile, which any seat may slap at any
 * moment: the first slap made counts. A slap is [Move.Take], and is always offered, so that a seat's moves stay
 * the same, and its slap good, whatever the others do. What makes a slap right is each game's own.
 */
abstract class SlapGame<S> : CardGame<S> {
    final override val hasHands = false
    final override val takesTurns = false
    final override val isReplayed = false

    /** The house rule on what a wrong slap costs, for the game whose keys start with [game]. */
    protected fun penaltyOption(game: String) = RuleOption.Pick("$game.penalty", "Cards a wrong slap costs", choices = listOf(1, 2, 3), default = 1)

    protected fun howPenaltyIsPaid(cards: Int, to: String = "to the bottom of the pile") = "your top ${if (cards == 1) "card goes" else "$cards cards go"} $to."

    protected abstract fun slaps(state: S): SlapTable

    protected abstract fun withSlaps(state: S, slaps: SlapTable): S

    override fun table(state: S): Table = slaps(state).table

    override fun notice(state: S, seat: Seat): Notice? = outcome(state)?.lastWord() ?: slaps(state).notice

    override fun outcome(state: S): Outcome? = slaps(state).contenders.outcome

    /** What every game of slaps has to tell, with what is each game's [own]. */
    protected fun slapStats(vararg own: Stat<S>): Stats<S> = Stats(
        count("Slaps won") { seat -> this.seat == seat && isPileTaken && slaps(after).times != null },
        count("Wrong slaps") { seat -> moveOf(seat) is Move.Take && before.isWrongToSlap(seat) },
        most("Most won at once") { seat -> if (isPileTaken) slaps(before).pile.size.takeIf { after.held(seat) > before.held(seat) } else null },
        fewest("Fastest slap", Measure.MILLIS) { seat -> slaps(after).times?.get(seat)?.inWholeMilliseconds?.toInt() },
        *own,
        rounds = Rounds("pile", label = "Cards held", points = { state -> slaps(state).contenders.seats.associate { setOf(it) to state.held(it) } }) { isPileTaken },
    )

    private val Change<S>.isPileTaken get() = starts { slaps(it).pile.isEmpty() }

    private fun S.held(seat: Seat) = slaps(this).table[deck(seat)].size

    /** A pile that waits for [seat] alone is theirs to take without a slap. */
    private fun S.isWrongToSlap(seat: Seat) = slaps(this).run { pile.isNotEmpty() && (turn != null || inTurn(this@isWrongToSlap) != seat) } && !isSlappable(this)

    override fun choices(state: S, seat: Seat): List<Choice<S>> {
        val slaps = slaps(state)

        if (seat !in slaps.contenders.stillIn) {
            return emptyList()
        }

        val flip = Move.Flip(deck(seat), pile).then { flipped(state, seat) }
        // It is at the card turned last, even once another seat has slapped that: those it beat are timed too, and cost nothing
        val slap = Move.Take(pile, deck(seat), "Slap").then(prompt = slaps.turned.takeIf { it > 0 }) { if (slaps.pile.isEmpty()) state else slapped(state, seat) }

        return listOfNotNull(flip.takeIf { seat == slaps.turn }, slap)
    }

    /** Every seat has one from the start, so that the table always keeps room for them. */
    override fun facts(state: S, seat: Seat): List<Fact> =
        slaps(state).run { contenders.stillIn.map { Fact("Slap", times?.get(it)?.inSeconds() ?: "–", setOf(it)) } }

    override fun clocked(state: S, seat: Seat, took: Duration): S = withSlaps(state, slaps(state).clocked(seat, took))

    /** Once a pile has been slapped, the slaps that were beaten to it are still to be timed. */
    final override fun isContested(state: S) = slaps(state).run { if (pile.isEmpty()) times != null else isSlappable(state) }

    /** Whose move it is, apart from slaps: nobody's in particular while the pile is only there to be slapped. */
    protected open fun inTurn(state: S): Seat? = slaps(state).turn

    override fun waitingOn(state: S, able: Set<Seat>): Set<Seat> = able.filterTo(mutableSetOf()) { it == inTurn(state) }.ifEmpty { able }

    /** Whether a slap is right. The pile has cards in it. */
    protected abstract fun isSlappable(state: S): Boolean

    protected abstract fun flipped(state: S, seat: Seat): S

    /** The pile has cards in it. */
    protected abstract fun slapped(state: S, seat: Seat): S

    companion object {
        val pile = PileId("pile")

        fun deck(seat: Seat) = PileId("deck", seat)

        /** A table laid with decks as given, bottom card first, and the first seat to turn a card. */
        fun deal(decks: List<List<Card>>, pile: List<Card> = emptyList(), penalty: Int = 1): SlapTable {
            val contenders = Contenders(decks.size)
            val piles = contenders.seats.associate { deck(it) to Pile(decks[it.index], Faces.DOWN, "Deck") } +
                (SlapGame.pile to Pile(pile, Faces.UP, "Pile", PileLayout.HEAP))

            return SlapTable(Table(piles), contenders, turn = contenders.seats.first(), penalty = penalty)
        }
    }
}

private fun Duration.inSeconds() = toString(DurationUnit.SECONDS, decimals = 2)
