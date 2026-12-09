package com.sqftware.gamenight.games.fs

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.placedByHighest
import com.sqftware.gamenight.cards.positionsInSets
import com.sqftware.gamenight.cards.positionsOf
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

data class Ask(val asked: Seat, val rank: Rank)

/** What the seat whose turn it is has got to. */
sealed interface Step {
    /** It asks, and where there are several to ask, for a [rank] it has settled on first. */
    data class Asking(val rank: Rank? = null) : Step

    /** The seat it asked answers, which can call it only once. */
    data class Answering(val ask: Ask, val called: Boolean = false) : Step

    /** It was given the last so many cards of its hand, and takes that for all there were or calls it. */
    data class Weighing(val ask: Ask, val given: Int) : Step

    /** It has fished the last card of its hand, and says whether that is the [rank] it asked for. */
    data class Telling(val rank: Rank) : Step
}

/** What [seat] said of the [card] it fished: that it is of [rank], or that it is not. */
data class Claim(val seat: Seat, val rank: Rank, val card: Card, val caught: Boolean)

data class FsState(
    val table: Table,
    val players: Int,
    val turn: Seat,
    val step: Step,
    /** The last word on a fished card, while it can be called. */
    val claim: Claim?,
    val lastAsks: Map<Seat, Ask>,
    /** The cards each seat was due once the deck had run out, at half a point each. */
    val undrawn: Map<Seat, Int>,
    val notice: Notice?,
    val rules: Rules,
)

/**
 * FS: Go Fish with lies. A seat may ask for what it does not hold, keep back what it is asked for, and say what it likes of
 * the card it fishes. A lie that is called pays the caller, and the truth pays whoever told it.
 */
object Fs : CardGame<FsState> {
    val setOption = RuleOption.Pick("fs.set", "Cards in a set", choices = listOf(2, 4), default = 4)
    val laysItself = RuleOption.Switch("fs.laysItself", "Lay sets down automatically", default = true)
    val fishingScores = RuleOption.Switch("fs.fishingScores", "Half a point to go fish with no deck", default = true)

    override val name = "FS"
    override val players = 2..5
    override val options = listOf(setOption, laysItself, fishingScores)
    override val hasHands = true
    override val takesTurns = false

    private const val PRIZE = 2

    // A word for each, so that a call which comes too late is never taken for a call of something else
    private val callAsk = CardMove.Say("FS on the ask")
    private val callAnswer = CardMove.Say("FS on the answer")
    private val callDraw = CardMove.Say("FS on the draw")

    private val goFish = CardMove.Say("Go fish")
    private val keep = CardMove.Say("Keep")
    private val denial = CardMove.Say("I didn't")

    override fun howToPlay(rules: Rules) = listOf(
        "It's Go Fish, but you can lie. Score the most points by collecting sets: a set is ${if (rules[setOption] == 4) "all four" else "two"} cards of one rank, and each card in it is a point. " +
            if (rules[laysItself]) "Sets are laid down for you." else "Lay your sets down on your turn. Any you still have at the end are laid down for you.",
        "On your turn, ask another player for a rank, even one you don't have: choose the rank, then tap the player. You can't ask the same player for the same rank twice in a row.",
        "If you're asked, give all, some or none of your cards of that rank. Or call FS if you think they have none themselves. " +
            "If you're right, you draw two cards and their turn is over. If you're wrong, they draw two and you still have to answer.",
        "If you think you weren't given everything, call FS. If you're right, you get the rest, draw a card for each one, and go again. " +
            "If you're wrong, you give back what you got, they draw two cards, and your turn is over.",
        "If you were given any cards, you go again. If not, go fish: draw a card, then say whether it's what you asked for. If you say it is, you go again.",
        "Anyone else can call FS on that until the next player asks or, if you go again, until you're answered. If you said it was and it wasn't, the caller draws two cards and your turn is over. " +
            "If you said it wasn't and it was, the caller takes it. If you told the truth, you draw two.",
        "Once the deck runs out, each card you would have drawn is half a bonus point instead${if (rules[fishingScores]) "" else ", except when you go fish"}. " +
            "The game is over when any player's hand is empty.",
    )

    fun hand(seat: Seat) = PileId("hand", seat)

    fun sets(seat: Seat) = PileId("laid", seat)

    val deck = PileId("deck")

    override fun start(players: Int, rules: Rules, seed: Long): FsState {
        val cards = standardDeck().shuffled(Random(seed))
        val each = if (players <= 3) 7 else 5

        return deal(cards.chunked(each).take(players), cards.drop(players * each), rules)
    }

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, deck: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT): FsState {
        val everyone = seats(hands.size)
        val piles = buildMap {
            for (seat in everyone) {
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(sets(seat), Pile(emptyList(), Faces.UP, "Laid"))
            }
            put(Fs.deck, Pile(deck, Faces.DOWN, "Deck"))
        }
        val laid = if (rules[laysItself]) everyone.fold(Table(piles)) { table, seat -> table.withSetsLaid(seat, rules) } else Table(piles)

        return FsState(laid, hands.size, everyone.first(), Step.Asking(), claim = null, lastAsks = emptyMap(), undrawn = emptyMap(), notice = null, rules)
    }

    override fun table(state: FsState) = state.table

    override fun notice(state: FsState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: state.toldOnly(seat) ?: state.notice

    override fun facts(state: FsState, seat: Seat) = seats(state.players).flatMap { owner ->
        val sum = "${inPoints(state.laid(owner))} + ${inPoints(state.bonus(owner))} bonus"

        listOfNotNull(Fact("Points", inPoints(state.halves(owner)), setOf(owner)), Fact(sum, seats = setOf(owner)).takeIf { state.bonus(owner) > 0 })
    }

    override fun legalMoves(state: FsState, seat: Seat): List<CardMove> = when {
        outcome(state) != null -> emptyList()
        else -> (if (seat == state.toAct) state.choices() else emptyList()) + listOfNotNull(callDraw.takeIf { state.claim != null && seat != state.claim.seat })
    }

    override fun waitingOn(state: FsState, able: Set<Seat>) = able intersect setOf(state.toAct)

    /** To call a fished card before anyone else does, and before it is too late to. */
    override fun prompt(state: FsState, move: CardMove): Any? = state.claim.takeIf { move == callDraw }

    override fun play(state: FsState, seat: Seat, move: CardMove): FsState = if (move == callDraw) state.drawCalled(caller = seat) else when (val step = state.step) {
        is Step.Asking -> when (move) {
            is CardMove.Say -> state.settlingOn(Rank.inSuit.first { it.plural == move.word })
            is CardMove.Take -> state.asking(Ask(checkNotNull(move.from.seat), checkNotNull(step.rank)))
            is CardMove.Play -> state.copy(table = state.table.move(move.from, move.positions, move.to), notice = Notice("lays down a set", seat))
            is CardMove.Flip, is CardMove.Swap -> throw IllegalArgumentException("FS has no $move to ask with")
        }
        is Step.Answering -> with(state.copy(claim = null)) { if (move == callAsk) askCalled(step) else answered(step.ask, (move as? CardMove.Play)?.positions.orEmpty()) }
        is Step.Weighing -> if (move == callAnswer) state.answerCalled(step) else state.accepted(step)
        is Step.Telling -> state.told(step, caught = move != denial)
    }

    /**
     * A set is laid once its seat has seen the cards that make it. A seat whose draw can still be called lays none, since that
     * would tell a truth from a lie.
     */
    override fun onward(state: FsState): FsState? {
        val laying = when {
            state.isOver -> seats(state.players)
            state.step is Step.Asking && state.rules[laysItself] -> seats(state.players) - setOfNotNull(state.claim?.seat)
            else -> emptyList()
        }

        return laying.firstNotNullOfOrNull { seat ->
            val laid = state.table.withSetsLaid(seat, state.rules)

            if (laid == state.table) null else state.copy(table = laid, notice = Notice("lays down a set of ${laid[sets(seat)].last().rank.plural}", seat))
        }
    }

    override fun outcome(state: FsState): Outcome? = if (state.isOver && onward(state) == null) placedByHighest(state.players) { state.halves(it) } else null

    /** A seat that has just given its last cards may yet get them back. */
    private val FsState.isOver get() = step !is Step.Weighing && seats(players).any { table[hand(it)].isEmpty() }

    private val FsState.toAct get() = (step as? Step.Answering)?.ask?.asked ?: turn

    /** Scores are counted in half points. */
    private fun FsState.halves(seat: Seat) = laid(seat) + bonus(seat)

    private fun FsState.laid(seat: Seat) = 2 * table[sets(seat)].size

    private fun FsState.bonus(seat: Seat) = undrawn[seat] ?: 0

    private fun inPoints(halves: Int) = "${if (halves == 1) "" else halves / 2}${if (halves % 2 == 1) "½" else ""}"

    private fun FsState.choices(): List<CardMove> = when (step) {
        is Step.Asking -> {
            val asks = (seats(players) - turn).flatMap { other -> Rank.inSuit.map { Ask(other, it) } } - setOfNotNull(lastAsks[turn])
            val toLay = if (rules[laysItself] || claim?.seat == turn) emptyList() else table.setsIn(turn, rules).groupBy { table[hand(turn)][it].rank }.values

            asks.filter { it.rank == step.rank }.map { CardMove.Take(hand(it.asked), hand(turn)) } +
                toLay.map { CardMove.Play(hand(turn), it, sets(turn)) } +
                asks.map { it.rank }.distinct().filter { it != step.rank }.map { CardMove.Say(it.plural) }
        }
        is Step.Answering -> {
            val held = table[hand(step.ask.asked)].positionsOf(step.ask.rank)

            listOfNotNull(CardMove.Play(hand(step.ask.asked), held, hand(turn), held.size, "Give").takeIf { held.isNotEmpty() }, goFish, callAsk.takeIf { !step.called })
        }
        is Step.Weighing -> (if (step.given > 0) listOf(keep) else listOfNotNull(CardMove.Flip(deck, hand(turn)).takeIf { table[deck].isNotEmpty() }, goFish)) + callAnswer
        is Step.Telling -> listOf(CardMove.Say("I drew ${step.rank.counted(1)}"), denial)
    }

    /** What [seat] alone is told, of its own part in the turn. */
    private fun FsState.toldOnly(seat: Seat): Notice? = when {
        seat != toAct -> null
        step is Step.Asking && step.rank != null -> Notice("Tap the player to ask for ${step.rank.plural}")
        step is Step.Answering && !step.called -> Notice("asks you for ${step.ask.rank.plural}", turn)
        step is Step.Telling -> Notice("drew ${table[hand(turn)].last()}", turn)
        else -> null
    }

    private fun FsState.settlingOn(rank: Rank): FsState {
        val other = (seats(players) - turn).singleOrNull()

        return if (other == null) copy(step = Step.Asking(rank)) else asking(Ask(other, rank))
    }

    /** A seat that goes again cannot outrun a call by asking fast: its draw can be called until it is answered. */
    private fun FsState.asking(ask: Ask): FsState {
        val settled = if (claim == null || claim.seat == turn) this else copy(claim = null, table = if (rules[laysItself]) table.withSetsLaid(claim.seat, rules) else table)

        return settled.copy(step = Step.Answering(ask), lastAsks = lastAsks + (turn to ask), notice = Notice("asks for ${ask.rank.plural}", turn))
    }

    private fun FsState.answered(ask: Ask, positions: List<Int>): FsState {
        val said = if (positions.isEmpty()) "has ${ask.rank.counted(0)}: go fish!" else "gives ${ask.rank.counted(positions.size)}"

        return copy(table = table.move(hand(ask.asked), positions, hand(turn)), step = Step.Weighing(ask, positions.size), notice = Notice(said, ask.asked))
    }

    private fun FsState.accepted(step: Step.Weighing): FsState = when {
        step.given > 0 -> turnTo(turn)
        table[deck].isNotEmpty() -> drawing(turn, 1).copy(step = Step.Telling(step.ask.rank), notice = Notice("goes fishing", turn))
        else -> drawing(turn, if (rules[fishingScores]) 1 else 0).copy(notice = Notice("has no deck to fish in", turn)).turnTo(next)
    }

    private fun FsState.told(step: Step.Telling, caught: Boolean): FsState {
        val said = "says they ${if (caught) "drew" else "didn't draw"} ${step.rank.counted(1)}"

        return copy(claim = Claim(turn, step.rank, table[hand(turn)].last(), caught), notice = Notice(said, turn)).turnTo(if (caught) turn else next)
    }

    private fun FsState.askCalled(step: Step.Answering): FsState {
        val (asked, rank) = step.ask

        return if (table[hand(turn)].any { it.rank == rank }) {
            drawing(turn, PRIZE).copy(step = step.copy(called = true), notice = Notice("does have ${rank.plural}, ${prize()} and still asks for them", turn))
        } else {
            drawing(asked, PRIZE).copy(notice = Notice("is right to call FS on ${rank.plural} and ${prize()}", asked)).turnTo(next)
        }
    }

    private fun FsState.answerCalled(step: Step.Weighing): FsState {
        val (asked, rank) = step.ask
        val kept = table[hand(asked)].positionsOf(rank)

        return if (kept.isEmpty()) {
            val given = table[hand(turn)].indices.toList().takeLast(step.given)

            copy(table = table.move(hand(turn), given, hand(asked)), notice = Notice("kept back no ${rank.plural} and ${prize()}", asked)).drawing(asked, PRIZE).turnTo(next)
        } else {
            copy(table = table.move(hand(asked), kept, hand(turn)), notice = Notice("is caught keeping back ${rank.counted(kept.size)}", asked)).drawing(turn, kept.size).turnTo(turn)
        }
    }

    private fun FsState.drawCalled(caller: Seat): FsState {
        val (seat, rank, card, caught) = checkNotNull(claim)
        val called = copy(claim = null)

        return when {
            caught == (card.rank == rank) -> called.drawing(seat, PRIZE).copy(notice = Notice("told the truth and ${prize()}", seat))
            caught -> called.drawing(caller, PRIZE).copy(notice = Notice("is caught: it wasn't ${rank.counted(1)}", seat)).turnTo(next)
            else -> called.copy(table = table.move(hand(seat), listOf(table[hand(seat)].indexOf(card)), hand(caller)), notice = Notice("is caught and loses $card", seat))
        }
    }

    private fun FsState.drawing(seat: Seat, count: Int): FsState {
        val drawn = minOf(count, table[deck].size)

        return copy(table = table.moveTop(deck, drawn, hand(seat)), undrawn = undrawn + (seat to bonus(seat) + count - drawn))
    }

    /** What a seat is about to do that is paid for a call. */
    private fun FsState.prize() = if (table[deck].isEmpty()) "scores a point" else "draws two"

    private fun FsState.turnTo(seat: Seat) = copy(turn = seat, step = Step.Asking())

    private val FsState.next get() = seats(players).inTurnAfter(turn).first()

    private fun Table.setsIn(seat: Seat, rules: Rules) = this[hand(seat)].positionsInSets(rules[setOption])

    private fun Table.withSetsLaid(seat: Seat, rules: Rules) = move(hand(seat), setsIn(seat, rules), sets(seat))
}
