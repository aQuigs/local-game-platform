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
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.placedByHighest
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

    /** It has fished [card], and says whether that is of the [rank] it asked for. */
    data class Telling(val rank: Rank, val card: Card) : Step

    /** [seat] took the last of another's cards, and lays the so many [sets] of [rank] that completed. Then the game is over. */
    data class Closing(val seat: Seat, val rank: Rank, val sets: Int) : Step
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
    val fishingScores = RuleOption.Switch("fs.fishingScores", "Half a point to go fish with no deck", default = true)

    override val name = "FS"
    override val players = 2..5
    override val options = listOf(setOption, fishingScores)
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
            "At any time on your turn, even just after you go fish, you can lay a set down: pick its cards, then tap Lay down or your laid pile.",
        "On your turn, ask another player for a rank, even one you don't have: choose the rank, then tap the player. You can't ask the same player for the same rank twice in a row.",
        "If you're asked, give all, some or none of your cards of that rank. Or call FS if you think they have none themselves. " +
            "If you're right, you draw two cards and their turn is over. If you're wrong, they draw two and you still have to answer.",
        "If you think you weren't given everything, call FS. If you're right, you get the rest, draw a card for each one, and go again. " +
            "If you're wrong, you give back what you got, they draw two cards, and your turn is over.",
        "If you were given any cards, you go again. If not, go fish: draw a card, then say whether it's what you asked for. If you say it is, you go again.",
        "Anyone else can call FS on that until the next player asks or, if you go again, until you're answered. If you said it was and it wasn't, the caller draws two cards and your turn is over. " +
            "If you said it wasn't and it was, the caller takes it. If you told the truth, you draw two.",
        "Once the deck runs out, each card you would have drawn is half a bonus point instead${if (rules[fishingScores]) "" else ", except when you go fish"}. " +
            "The game is over when any player's hand is empty. Any set you haven't laid down scores nothing, except one you complete by taking a player's last card: you lay that down first.",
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

        return FsState(Table(piles), hands.size, everyone.first(), Step.Asking(), claim = null, lastAsks = emptyMap(), undrawn = emptyMap(), notice = null, rules)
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

    override fun play(state: FsState, seat: Seat, move: CardMove): FsState = when {
        move is CardMove.Play && move.to == sets(seat) -> state.laying(seat, move)
        move == callDraw -> state.drawCalled(caller = seat)
        else -> state.stepping(move)
    }

    override fun outcome(state: FsState): Outcome? = if (state.isOver) placedByHighest(state.players) { state.halves(it) } else null

    /** A seat that has just given its last cards may yet get them back. */
    private val FsState.isOver get() = step !is Step.Weighing && step !is Step.Closing && anyHandIsEmpty

    private val FsState.anyHandIsEmpty get() = seats(players).any { table[hand(it)].isEmpty() }

    private val FsState.toAct get() = when (step) {
        is Step.Answering -> step.ask.asked
        is Step.Closing -> step.seat
        is Step.Asking, is Step.Weighing, is Step.Telling -> turn
    }

    /** Scores are counted in half points. */
    private fun FsState.halves(seat: Seat) = laid(seat) + bonus(seat)

    private fun FsState.laid(seat: Seat) = 2 * table[sets(seat)].size

    private fun FsState.bonus(seat: Seat) = undrawn[seat] ?: 0

    private fun inPoints(halves: Int) = "${if (halves == 1) "" else halves / 2}${if (halves % 2 == 1) "½" else ""}"

    private fun FsState.stepping(move: CardMove): FsState = when (val step = step) {
        is Step.Asking -> when (move) {
            is CardMove.Say -> settlingOn(Rank.inSuit.first { it.plural == move.word })
            is CardMove.Take -> asking(Ask(checkNotNull(move.from.seat), checkNotNull(step.rank)))
            is CardMove.Play, is CardMove.Flip, is CardMove.Swap -> throw IllegalArgumentException("FS has no $move to ask with")
        }
        is Step.Answering -> with(copy(claim = null)) { if (move == callAsk) askCalled(step) else answered(step.ask, (move as? CardMove.Play)?.positions.orEmpty()) }
        is Step.Weighing -> if (move == callAnswer) answerCalled(step) else accepted(step)
        is Step.Telling -> told(step, caught = move != denial)
        is Step.Closing -> throw IllegalArgumentException("FS has no $move to close with")
    }

    private fun FsState.choices(): List<CardMove> = when (step) {
        is Step.Asking -> {
            val asks = (seats(players) - turn).flatMap { other -> Rank.inSuit.map { Ask(other, it) } } - setOfNotNull(lastAsks[turn])

            asks.filter { it.rank == step.rank }.map { CardMove.Take(hand(it.asked), hand(turn)) } +
                asks.map { it.rank }.distinct().filter { it != step.rank }.map { CardMove.Say(it.plural) } +
                lays(turn)
        }
        is Step.Answering -> {
            val held = table[hand(step.ask.asked)].positionsOf(step.ask.rank)

            listOfNotNull(CardMove.Play(hand(step.ask.asked), held, hand(turn), held.size, "Give").takeIf { held.isNotEmpty() }, goFish, callAsk.takeIf { !step.called })
        }
        is Step.Weighing -> (if (step.given > 0) listOf(keep) else listOfNotNull(CardMove.Flip(deck, hand(turn)).takeIf { table[deck].isNotEmpty() }, goFish)) + callAnswer
        is Step.Telling -> {
            // A caller wins a card that was denied, so it must still be in the hand
            val deniable = step.card.rank != step.rank || step.card in table[hand(turn)]

            lays(turn) + listOfNotNull(CardMove.Say("I drew ${step.rank.counted(1)}"), denial.takeIf { deniable })
        }
        is Step.Closing -> lays(step.seat, listOf(step.rank))
    }

    private fun FsState.lays(seat: Seat, ranks: List<Rank> = Rank.inSuit): List<CardMove> =
        ranks.flatMap { table[hand(seat)].positionsOf(it).choose(rules[setOption]) }.map { CardMove.Play(hand(seat), it, sets(seat), word = "Lay down") }

    /** What was said of a draw stays on show while it can be called. */
    private fun FsState.laying(seat: Seat, set: CardMove.Play): FsState {
        val said = if (claim == null) Notice("lays down a set of ${table[set.from][set.positions.first()].rank.plural}", seat) else notice
        val next = if (step is Step.Closing) step.copy(sets = step.sets - 1).takeIf { it.sets > 0 } ?: Step.Asking() else step

        return copy(table = table.move(set.from, set.positions, set.to), step = next, notice = said)
    }

    /** Where [seat], which held so many of [rank] [before], has just taken cards. */
    private fun FsState.taken(seat: Seat, rank: Rank, before: Int): FsState {
        val completed = held(seat, rank) / rules[setOption] - before / rules[setOption]

        return if (anyHandIsEmpty && completed > 0) copy(step = Step.Closing(seat, rank, completed)) else this
    }

    /** What [seat] alone is told, of its own part in the turn. */
    private fun FsState.toldOnly(seat: Seat): Notice? = when {
        seat != toAct -> null
        step is Step.Asking && step.rank != null -> Notice("Tap the player to ask for ${step.rank.plural}")
        step is Step.Answering && !step.called -> Notice("asks you for ${step.ask.rank.plural}", turn)
        step is Step.Telling -> Notice("drew ${step.card}", turn)
        step is Step.Closing -> Notice("Lay down your ${step.rank.plural} to end the game")
        else -> null
    }

    private fun FsState.settlingOn(rank: Rank): FsState {
        val other = (seats(players) - turn).singleOrNull()

        return if (other == null) copy(step = Step.Asking(rank)) else asking(Ask(other, rank))
    }

    /** A seat that goes again cannot outrun a call by asking fast: its draw can be called until it is answered. */
    private fun FsState.asking(ask: Ask): FsState {
        val callable = claim?.takeIf { it.seat == turn }

        return copy(claim = callable, step = Step.Answering(ask), lastAsks = lastAsks + (turn to ask), notice = Notice("asks for ${ask.rank.plural}", turn))
    }

    private fun FsState.answered(ask: Ask, positions: List<Int>): FsState {
        val said = if (positions.isEmpty()) "has ${ask.rank.counted(0)}: go fish!" else "gives ${ask.rank.counted(positions.size)}"

        return copy(table = table.move(hand(ask.asked), positions, hand(turn)), step = Step.Weighing(ask, positions.size), notice = Notice(said, ask.asked))
    }

    private fun FsState.accepted(step: Step.Weighing): FsState = when {
        step.given > 0 -> turnTo(turn).taken(turn, step.ask.rank, before = held(turn, step.ask.rank) - step.given)
        table[deck].isNotEmpty() -> drawing(turn, 1).copy(step = Step.Telling(step.ask.rank, table[deck].last()), notice = Notice("goes fishing", turn))
        else -> drawing(turn, if (rules[fishingScores]) 1 else 0).copy(notice = Notice("has no deck to fish in", turn)).turnTo(next)
    }

    private fun FsState.told(step: Step.Telling, caught: Boolean): FsState {
        val said = "says they ${if (caught) "drew" else "didn't draw"} ${step.rank.counted(1)}"

        return copy(claim = Claim(turn, step.rank, step.card, caught), notice = Notice(said, turn)).turnTo(if (caught) turn else next)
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
            copy(table = table.move(hand(asked), kept, hand(turn)), notice = Notice("is caught keeping back ${rank.counted(kept.size)}", asked))
                .drawing(turn, kept.size).turnTo(turn).taken(turn, rank, before = held(turn, rank) - step.given)
        }
    }

    private fun FsState.drawCalled(caller: Seat): FsState {
        val (seat, rank, card, caught) = checkNotNull(claim)
        val called = copy(claim = null)

        return when {
            caught == (card.rank == rank) -> called.drawing(seat, PRIZE).copy(notice = Notice("told the truth and ${prize()}", seat))
            caught -> called.drawing(caller, PRIZE).copy(notice = Notice("is caught: it wasn't ${rank.counted(1)}", seat)).turnTo(next)
            else -> called.copy(table = table.move(hand(seat), listOf(table[hand(seat)].indexOf(card)), hand(caller)), notice = Notice("is caught and loses $card", seat))
                .taken(caller, rank, before = held(caller, rank))
        }
    }

    private fun FsState.drawing(seat: Seat, count: Int): FsState {
        val drawn = minOf(count, table[deck].size)

        return copy(table = table.moveTop(deck, drawn, hand(seat)), undrawn = undrawn + (seat to bonus(seat) + count - drawn))
    }

    /** What a seat is about to do that is paid for a call. */
    private fun FsState.prize() = if (table[deck].isEmpty()) "scores a point" else "draws two"

    private fun FsState.held(seat: Seat, rank: Rank) = table[hand(seat)].positionsOf(rank).size

    private fun FsState.turnTo(seat: Seat) = copy(turn = seat, step = Step.Asking())

    private val FsState.next get() = seats(players).inTurnAfter(turn).first()
}
