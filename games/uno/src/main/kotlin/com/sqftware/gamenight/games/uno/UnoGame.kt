package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.cards.playedBy
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** What the seat in turn has to do. */
enum class Stage {
    PLAY,

    /** Nothing, as the rest of a color follows the card just played by itself. */
    SWEEP,

    /** Play the card just drawn, or keep it. */
    DREW,
    NAME_COLOR,
    SWAP_HANDS,

    /** Nothing, as whole hands change seats by themselves once the card that has them do so is seen. */
    HAND_ON,

    /** Take the cards that a draw card gives it, or find a way not to. */
    ANSWER,

    /** Say of which color it will turn cards over until one comes, and then do so. */
    CALL,
    REVEAL,
    OVER,
}

/** So many [cards] that [seat] has yet to draw, one at a time, before play goes on. */
@Serializable
data class Debt(val seat: Seat, val cards: Int)

/** Which draw cards a seat may add to another rather than draw. */
internal enum class Stacking { NONE, ALIKE, AS_MUCH }

/** How a deck of Uno is played. */
internal class House(
    val stacks: Stacking,
    val drawsUntil: Boolean,
    val sevenZero: Boolean,

    /** Whether a wild draw card may only be played without the color asked for, and be challenged. */
    val challenges: Boolean = false,

    /** How many cards in hand put a seat out. */
    val limit: Int = Int.MAX_VALUE,
)

@Serializable
data class UnoState(
    val table: TableOf<ColorCard>,
    val rules: Rules,
    val scores: Scores,
    /** Who is still in this hand. */
    val contenders: Contenders,
    val turn: Seat,
    /** Feeds the next shuffle. */
    val seed: Long,
    val starter: Seat? = null,
    val stage: Stage = Stage.PLAY,
    val clockwise: Boolean = true,
    /** The color named for a wild that is the last card, or by whoever it hit. */
    val named: CardColor? = null,
    /** What the draw cards that the seat in turn has to answer come to. */
    val penalty: Int = 0,
    val debt: Debt? = null,
    /** Whether the last card was a wild +4 that should not have been played. Null where that cannot be challenged. */
    val bluff: Boolean? = null,
    /** The seat that can be caught with one card, not having said so. */
    val silent: Seat? = null,
    /** Whether the seat in turn has said Uno. */
    val said: Boolean = false,
    /** Whose hand each seat has come to hold since the last card was played. */
    val came: Map<Seat, Seat> = emptyMap(),
    val notice: Notice? = null,
)

/** Uno, with any deck of it: be rid of every card, each of which has to match the last by its color, number or symbol. */
abstract class UnoGame : DeckGame<UnoState, ColorCard> {
    internal abstract val cards: List<ColorCard>

    /** The points that win the game, or 0 where one hand does. */
    abstract val target: RuleOption.Pick

    internal abstract fun house(rules: Rules): House

    internal abstract fun decks(players: Int, rules: Rules): Int

    internal fun pack(players: Int, rules: Rules): List<ColorCard> = List(decks(players, rules)) { cards }.flatten()

    private val UnoState.house get() = house(rules)

    /** From which a hand says where it came from. */
    override val wire = 221
    override val serializer = UnoState.serializer()
    override val hasHands = true
    override val isSortedBySuit = true
    override val takesTurns = false

    val deck = PileId("deck")
    val discard = PileId("discard")

    /** The cards turned over until one of a color comes. */
    val turnedUp = PileId("turnedUp")

    fun hand(seat: Seat) = PileId("hand", seat)

    override fun start(players: Int, rules: Rules, seed: Long) = deal(List(players) { emptyList() }, deck = pack(players, rules), rules = rules, seed = seed).dealtAgain()

    /** A hand from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<ColorCard>>, deck: List<ColorCard>, discard: List<ColorCard> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): UnoState {
        val everyone = seats(hands.size)
        val piles = everyone.associate { hand(it) to PileOf(hands[it.index], Faces.OWNER, "Hand", PileLayout.SPREAD) } +
            (this.deck to PileOf(deck, Faces.DOWN, "Deck")) +
            (this.discard to PileOf(discard, Faces.UP, "Discard", PileLayout.HEAP)) +
            (turnedUp to PileOf(emptyList<ColorCard>(), Faces.UP, "Turned over", PileLayout.ROW))

        return UnoState(TableOf(piles), rules, everyone.associate { setOf(it) to 0 }, Contenders(hands.size), turn = everyone.first(), seed)
    }

    override fun table(state: UnoState) = state.table

    override fun notice(state: UnoState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: UnoState, seat: Seat): List<Fact> = with(state) {
        val direction = if (clockwise) "↻ Clockwise" else "↺ Counterclockwise"
        val next = if (isDuel || stage == Stage.OVER) emptyList() else listOf(Fact(direction), Fact("Next", seats = setOf(if (toAct == turn) after(turn) else turn)))
        val stacked = listOf(Fact("+$penalty", seats = setOf(turn))).filter { stage == Stage.ANSWER && house.stacks != Stacking.NONE }
        val unos = everyone.filter { table[hand(it)].size == 1 && it != silent && it != debt?.seat }.map { Fact("Uno!", seats = setOf(it)) }
        val out = contenders.out.flatten().map { Fact("Out", seats = setOf(it)) }

        listOf(Fact(color?.word ?: "–")) + next + stacked + unos + out + if (rules[target] == 0) emptyList() else scores.facts()
    }

    /** A wild shows the color named for it. */
    override fun view(state: UnoState, seat: Seat): TableView = with(state) {
        val absent = contenders.out.flatten().map(::hand) + listOf(turnedUp).filter { table[it].isEmpty() }

        super.view(state, seat).run {
            copy(
                piles = piles.filter { it.id !in absent }.map { pile ->
                    if (pile.id == discard) pile.copy(pieces = table[discard].dropLast(1) + listOfNotNull(top?.copy(color = color))) else pile.copy(sources = listOfNotNull(came[pile.id.seat]?.let(::hand)))
                },
                ask = when (stage.takeIf { debt == null && seat == turn }) {
                    Stage.NAME_COLOR -> "Name a color"
                    Stage.CALL -> "Draw until…"
                    else -> ""
                },
                // A tap too many can only draw what has to be drawn anyway
                holdsTaps = choices(state, seat).singleOrNull()?.move?.isDraw != true,
            )
        }
    }

    override fun choices(state: UnoState, seat: Seat): List<Choice<UnoState>> = with(state) {
        val own = when {
            stage == Stage.OVER -> listOf(nextHand.together { dealtAgain() })
            seat != toAct -> emptyList()
            debt != null -> listOf(draw("Draw (${debt.cards} to go)") { paying(debt) })
            else -> inTurn()
        }

        // First, so that the rest stay where they are once it is over
        listOfNotNull(silent?.takeIf { seat in contenders.stillIn }?.let { race(seat, it) }) + own
    }

    override fun waitingOn(state: UnoState, able: Set<Seat>) = if (state.stage == Stage.OVER || state.isWon) able else setOf(state.toAct)

    override fun onward(state: UnoState): UnoState? = with(state) {
        val overwhelmed = contenders.stillIn.firstOrNull { table[hand(it)].size >= house.limit }

        when {
            stage == Stage.OVER -> null
            // Even by the last card of whoever wins
            overwhelmed != null -> knockedOut(overwhelmed)
            isWon -> won()
            stage == Stage.SWEEP -> swept()
            stage == Stage.HAND_ON -> if (top?.number == 0) handsPassed() else swapping(after(turn))
            stage == Stage.REVEAL && isRevealed -> gathered()
            table[deck].isEmpty() && hasMore -> reshuffled()
            else -> null
        }
    }

    override fun isStudied(state: UnoState) = false

    override fun outcome(state: UnoState): Outcome? = with(state) {
        when {
            stage != Stage.OVER -> null
            rules[target] == 0 -> contenders.placed { if (it == turn) 1 else -pointsHeld(it) }
            else -> scores.outcome().takeIf { scores.values.max() >= rules[target] }
        }
    }

    /** What there is to tell of any deck, with what is each one's [own]. */
    protected fun statsWith(vararg own: Stat<UnoState>): Stats<UnoState> = Stats(
        count("Cards drawn") { seat -> moveOf(seat)?.isDraw == true },
        most("Most cards held") { seat -> after.table[hand(seat)].size },
        count("Draw cards played") { seat -> playedBy(seat, UnoState::table).any { it.draws > 0 } },
        *own,
        count("Forgot Uno") { seat -> (move as? Move.Say)?.at == listOf(hand(seat)) },
        rounds = Rounds("hand", points = UnoState::scores) { starts { it.stage == Stage.OVER } },
    )

    private val UnoState.everyone get() = contenders.seats

    private val UnoState.isDuel get() = contenders.stillIn.size == 2

    private val UnoState.toAct get() = debt?.seat ?: turn

    /** The seat so many [steps] on from [seat] the way play goes, past any that are out. */
    private fun UnoState.after(seat: Seat, steps: Int = 1): Seat {
        val around = (contenders.stillIn + seat).inTurnAfter(seat)

        return around[((if (clockwise) steps else -steps) - 1).mod(around.size)]
    }

    private val UnoState.isOut get() = table[hand(turn)].isEmpty()

    /** By the seat in turn, which is out of cards or the only one left. */
    private val UnoState.isWon get() = isOut || contenders.stillIn.size == 1

    private val UnoState.top get() = table[discard].lastOrNull()

    /** The color to match, once there is one. */
    private val UnoState.color get() = named ?: top?.color

    /** Whether there is a card left to draw, once the discards are shuffled in. */
    private val UnoState.hasMore get() = table[deck].isNotEmpty() || table[discard].size > 1

    /** Whom the last card makes draw, which with two left is whoever played one that reverses. */
    private val UnoState.struck get() = if (top?.sign == CardSign.WILD_REVERSE_DRAW && isDuel) turn else after(turn)

    private fun UnoState.pointsHeld(seat: Seat) = table[hand(seat)].sumOf { it.points }

    private fun UnoState.dealtAgain(): UnoState {
        val random = Random(seed)
        // Another seat starts each hand
        val first = if (starter == null) everyone.random(random) else everyone[(starter.index + 1) % scores.size]
        val fresh = deal(everyone.map { emptyList() }, pack(everyone.size, rules).shuffled(random), rules = rules, seed = random.nextLong())
        val dealt = fresh.table.dealt(deck, everyone.map(::hand), DEALT)
        val turnedUp = generateSequence(dealt) { it.moveTop(deck, 1, discard) }.first { it[discard].lastOrNull()?.sign == CardSign.NUMBER }

        return fresh.copy(table = turnedUp, scores = scores, turn = first, starter = first, notice = Notice("starts", first))
    }

    /** With the discards under the last of them at the bottom of the deck. */
    private fun UnoState.reshuffled(): UnoState = table.restocked(deck, discard, seed).let { (table, seed) -> copy(table = table, seed = seed) }

    /** As many cards as there are. */
    private fun UnoState.drawing(seat: Seat, count: Int): UnoState = table.drawn(count, deck, discard, hand(seat), seed).let { (table, seed) -> copy(table = table, seed = seed) }

    private fun UnoState.inTurn(): List<Choice<UnoState>> = when (stage) {
        Stage.NAME_COLOR, Stage.CALL -> CardColor.entries.map { color -> Move.Say(color.word, color = color).then { naming(color) } }
        Stage.SWAP_HANDS -> (contenders.stillIn - turn).map { other -> Move.Take(hand(other), hand(turn)).then { swapping(other) } }
        Stage.ANSWER -> plays() + listOfNotNull(bluff?.let { challenge.then { challenged() } }) + drawOrPass("Draw ($penalty to go)") { taking() }
        Stage.DREW -> plays() + Move.Say("Keep").then { passing("keeps it") }
        Stage.REVEAL -> listOf(draw("Turn one over") { revealing() })
        else -> plays() + drawOrPass("Draw") { drawn() }
    }

    private fun UnoState.drawOrPass(word: String, effect: () -> UnoState) = if (table[deck].isEmpty()) Move.Say("Pass").then { passing("passes") } else draw(word, effect)

    private fun draw(word: String, effect: () -> UnoState) = Move.Say(word, at = listOf(deck)).then { effect() }

    protected val Move.isDraw get() = this is Move.Say && at == listOf(deck)

    /** The cards that the seat in turn may play, with the word to say before its last but one. */
    private fun UnoState.plays(): List<Choice<UnoState>> {
        val held = table[hand(turn)]
        val playable = held.indices.filter { at ->
            when (stage) {
                Stage.ANSWER -> answers(held[at])
                Stage.DREW -> at == held.lastIndex
                else -> fits(held[at])
            }
        }
        val plays = playable.map { at -> Move.Play(hand(turn), listOf(at), discard, word = "Play").then { played(at) } }

        return if (!said && playable.any { held.leftBy(it).size == 1 }) plays + uno.then { saidBy(turn) } else plays
    }

    private val uno = Move.Say("Uno!")
    protected val challenge = Move.Say("Challenge")

    /** Whether [silent] says Uno before anyone points out that it has not. */
    private fun UnoState.race(seat: Seat, silent: Seat): Choice<UnoState> =
        if (seat == silent) uno.then(prompt = silent) { saidBy(seat) } else Move.Say("Didn't say Uno!", at = listOf(hand(silent))).then(prompt = silent) { caught(silent) }

    private fun UnoState.saidBy(seat: Seat) = copy(silent = silent.takeIf { it != seat }, said = said || seat == turn, notice = Notice("says Uno!", seat, Sound.CHEER))

    private fun UnoState.caught(seat: Seat) = punished(seat, CAUGHT, "forgot Uno")

    private fun ColorCard.isLike(other: ColorCard?) = sign == other?.sign && number == other.number

    /** Whether [card] can be added to the draw card that is the last one. */
    internal fun UnoState.answers(card: ColorCard) = when (house.stacks) {
        Stacking.NONE -> false
        Stacking.ALIKE -> card.isLike(top)
        Stacking.AS_MUCH -> card.draws >= (top?.draws ?: 0)
    }

    internal fun UnoState.fits(card: ColorCard) = card.color == null || card.color == color || card.isLike(top)

    private fun UnoState.turnTo(seat: Seat) = copy(turn = seat, stage = Stage.PLAY, penalty = 0, bluff = null, silent = null, said = false)

    private fun UnoState.passing(did: String) = copy(notice = Notice(did, turn)).turnTo(after(turn))

    private fun UnoState.drawn(): UnoState {
        val card = table[deck].last()
        val drawn = drawing(turn, 1).copy(silent = null, said = false, notice = Notice("draws a card", turn))

        return when {
            house.drawsUntil -> drawn
            fits(card) -> drawn.copy(stage = Stage.DREW)
            else -> drawn.turnTo(after(turn))
        }
    }

    private fun UnoState.played(at: Int): UnoState {
        val held = table[hand(turn)]
        val card = held[at]
        val left = held.leftBy(at)
        val next = after(turn)
        val number = card.number.takeIf { card.sign == CardSign.NUMBER && house.sevenZero }
        val laid = copy(
            table = table.move(hand(turn), listOf(at), discard),
            named = null,
            came = emptyMap(),
            clockwise = clockwise != (card.sign == CardSign.WILD_REVERSE_DRAW),
            penalty = penalty + card.draws,
            bluff = if (house.challenges && card.sign == CardSign.WILD_DRAW && penalty == 0) left.any { it.color == color } else null,
            notice = Notice("plays a $card", turn),
        )

        val done = when {
            left.size < held.size - 1 -> return laid.copy(stage = Stage.SWEEP, silent = null, notice = Notice("discards every ${card.color?.word?.lowercase()} card", turn))
            left.isNotEmpty() && (number == 0 || number == 7 && isDuel) -> return laid.copy(stage = Stage.HAND_ON, silent = null)
            left.isEmpty() -> (if (laid.struck == turn) laid else laid.drawing(laid.struck, laid.penalty)).copy(notice = goesOut)
            card.sign == CardSign.WILD_ROULETTE -> laid.turnTo(next).copy(stage = Stage.CALL, notice = Notice("has to name a color", next))
            card.color == null -> laid.copy(stage = Stage.NAME_COLOR)
            laid.penalty > 0 -> laid.penalizing()
            card.sign == CardSign.SKIP || card.sign == CardSign.REVERSE && isDuel -> laid.copy(notice = Notice("is skipped", next)).turnTo(after(turn, 2))
            card.sign == CardSign.SKIP_ALL -> laid.copy(notice = Notice("skips everyone", turn)).turnTo(turn)
            card.sign == CardSign.REVERSE -> laid.copy(clockwise = !clockwise, notice = Notice("reverses the direction", turn)).turnTo(after(turn, -1))
            number == 7 -> laid.copy(stage = Stage.SWAP_HANDS, notice = Notice("is picking a hand to swap", turn))
            else -> laid.turnTo(next)
        }

        return done.leaving(turn, left, said)
    }

    private val UnoState.goesOut get() = Notice("is out of cards!", turn, Sound.CHEER)

    /** After [seat] has played with these cards [left], which can be caught if that is one, unless it [said] so. */
    private fun UnoState.leaving(seat: Seat, left: List<ColorCard>, said: Boolean) = copy(silent = seat.takeIf { left.size == 1 && !said }, said = false)

    /** The rest of its color goes under the card that takes it along, which is on top as it was. */
    private fun UnoState.swept(): UnoState {
        val taken = table.moveTop(discard, 1, hand(turn))
        val held = taken[hand(turn)]
        val swept = copy(table = taken.move(hand(turn), held.indices.filter { held[it].color == color }, discard))
        val left = swept.table[hand(turn)]

        return if (left.isEmpty()) swept.copy(notice = goesOut) else swept.turnTo(after(turn)).leaving(turn, left, said)
    }

    private fun UnoState.naming(color: CardColor): UnoState {
        val named = copy(named = color, notice = Notice("says ${color.word.lowercase()}", turn))

        return when {
            stage == Stage.CALL -> named.copy(stage = Stage.REVEAL, silent = null)
            penalty > 0 -> named.penalizing()
            else -> named.turnTo(after(turn)).copy(silent = silent)
        }
    }

    private fun UnoState.penalizing() = struck.let { copy(turn = it, stage = Stage.ANSWER, said = false, notice = Notice("has to draw $penalty" + if (bluff == null) "" else " or challenge", it)) }

    private fun UnoState.taking() = turnTo(after(turn)).paying(Debt(turn, penalty))

    /** Nothing once there are no cards left to draw. */
    private fun UnoState.owing(seat: Seat, cards: Int) = copy(debt = Debt(seat, cards).takeIf { cards > 0 && hasMore })

    private fun UnoState.paying(debt: Debt): UnoState {
        val paid = drawing(debt.seat, 1).owing(debt.seat, debt.cards - 1)

        return paid.copy(notice = Notice("draws a card" + paid.debt?.let { ", ${it.cards} to go" }.orEmpty(), debt.seat))
    }

    private fun UnoState.punished(seat: Seat, cards: Int, why: String) = owing(seat, cards).copy(silent = null, notice = Notice("$why and has to draw $cards", seat, Sound.BUST))

    private fun UnoState.revealing() = table[deck].last().let { copy(table = table.moveTop(deck, 1, turnedUp), notice = Notice("turns over a $it", turn)) }

    /** Whether one of the color called for has come, or none can that would matter any more. */
    private val UnoState.isRevealed get() = table[turnedUp].let { it.lastOrNull()?.color == named || it.size + table[hand(turn)].size >= house.limit } || !hasMore

    private fun UnoState.gathered(): UnoState {
        val taken = table[turnedUp].size

        return copy(table = table.moveAll(turnedUp, hand(turn)), notice = Notice(if (taken == 1) "takes that card" else "takes those $taken cards", turn)).turnTo(after(turn))
    }

    /** Its cards wait under the discards for the next shuffle. */
    private fun UnoState.knockedOut(seat: Seat): UnoState {
        val left = copy(
            table = table.moveAllUnder(hand(seat), discard),
            contenders = contenders.without(setOf(seat)),
            debt = debt?.takeIf { it.seat != seat },
            notice = Notice("has ${table[hand(seat)].size} cards and is out!", seat, Sound.BUST),
        )

        return if (turn == seat) left.turnTo(left.after(seat)) else left
    }

    private fun UnoState.challenged() =
        if (bluff == true) punished(after(turn, -1), penalty, "bluffed").turnTo(turn) else punished(turn, penalty + WRONG, "was wrong").turnTo(after(turn))

    private fun UnoState.swapping(other: Seat) = copy(table = table.swapped(turn, other), came = mapOf(turn to other, other to turn), notice = Notice("swaps hands", turn)).turnTo(after(turn))

    private fun UnoState.handsPassed(): UnoState {
        val passed = (1 until contenders.stillIn.size).fold(table) { table, steps -> table.swapped(turn, after(turn, steps)) }

        return copy(table = passed, came = contenders.stillIn.associateBy { after(it) }, notice = Notice("Every hand goes to the next player")).turnTo(after(turn))
    }

    private fun TableOf<ColorCard>.swapped(one: Seat, other: Seat): TableOf<ColorCard> =
        moveAll(hand(one), hand(other)).move(hand(other), this[hand(other)].indices.toList(), hand(one))

    private fun UnoState.won(): UnoState {
        val points = (contenders.stillIn - turn).sumOf { pointsHeld(it) } + KNOCKED_OUT * contenders.out.size
        val shown = everyone.fold(table) { table, each -> table.turned(hand(each), Faces.UP, PileLayout.ROW) }
        val how = if (isOut) "goes out" else "is the last one left"

        return copy(table = shown, stage = Stage.OVER, scores = scores.adding { if (turn in it) points else 0 }, notice = Notice("$how and scores $points", turn))
    }
}

private const val DEALT = 7

internal const val CAUGHT = 2
internal const val WRONG = 2

/** What a seat that is out is worth to whoever wins the hand. */
internal const val KNOCKED_OUT = 250

/** How many cards whoever is hit by it draws. */
internal val ColorCard.draws get() = if (sign == CardSign.PLUS || sign == CardSign.WILD_DRAW || sign == CardSign.WILD_REVERSE_DRAW) number else 0

internal val ColorCard.points get() = when {
    color == null -> 50
    sign == CardSign.NUMBER -> number
    else -> 20
}

/** What is left of this hand once the card [at] is played. */
internal fun List<ColorCard>.leftBy(at: Int) = filterIndexed { other, card -> other != at && !(this[at].sign == CardSign.DISCARD_ALL && card.color == this[at].color) }
