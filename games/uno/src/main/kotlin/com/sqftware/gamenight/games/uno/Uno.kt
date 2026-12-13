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
import com.sqftware.gamenight.table.Deck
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
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.random.Random

/** What the seat in turn has to do. */
enum class Stage {
    PLAY,

    /** Play the card just drawn, or keep it. */
    DREW,
    NAME_COLOR,
    SWAP_HANDS,

    /** Take the cards that a draw card gives it, or find a way not to. */
    ANSWER,
    OVER,
}

/** So many [cards] that [seat] has yet to draw, one at a time, before play goes on. */
data class Debt(val seat: Seat, val cards: Int)

data class UnoState(
    val table: TableOf<ColorCard>,
    val rules: Rules,
    val scores: Scores,
    val turn: Seat,
    /** Feeds the next shuffle. */
    val seed: Long,
    val starter: Seat? = null,
    val stage: Stage = Stage.PLAY,
    val clockwise: Boolean = true,
    /** The color named for a wild that is the last card. */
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
    val notice: Notice? = null,
)

/** Uno: be rid of every card, each of which has to match the last by its color, number or symbol. */
object Uno : DeckGame<UnoState, ColorCard> {
    val stack = RuleOption.Switch("uno.stack", "Stack draw cards", default = false)
    val drawUntil = RuleOption.Switch("uno.drawUntil", "Draw until you can play", default = false)
    val sevenZero = RuleOption.Switch("uno.sevenZero", "7 swaps hands, 0 passes them", default = false)
    val target = RuleOption.Pick("uno.target", "Points that win the game", choices = listOf(0, 200, 500), default = 0, words = mapOf(0 to "One hand"))

    override val name = "Uno"
    override val players = 2..8
    override val playedWith = Deck.OVAL
    override val options = listOf(stack, drawUntil, sevenZero, target)
    override val hasHands = true
    override val isSortedBySuit = true
    override val takesTurns = false

    private const val DEALT = 7
    private const val CAUGHT = 2
    private const val WRONG = 2

    internal val cards: List<ColorCard> = CardColor.entries.flatMap { color ->
        val numbers = (0..9).map { ColorCard(CardSign.NUMBER, it, color) }
        val actions = listOf(ColorCard(CardSign.SKIP, color = color), ColorCard(CardSign.REVERSE, color = color), ColorCard(CardSign.PLUS, 2, color))

        numbers + numbers.drop(1) + actions + actions
    } + List(4) { listOf(ColorCard(CardSign.WILD), ColorCard(CardSign.WILD_DRAW, 4)) }.flatten()

    override fun howToPlay(rules: Rules) = listOfNotNull(
        if (rules[target] == 0) {
            "Be the first to get rid of all your cards. The others place by what they still hold, the fewest points first: "
        } else {
            "Be the first to reach ${rules[target]} points. Get rid of all your cards, and you score for every card the others still hold: "
        } + "50 for a wild, 20 for a skip, reverse or +2, and its number for any other.",
        "On your turn, play a card that matches the last one's color, number or symbol. A wild goes on anything, and you name the color to play next.",
        if (rules[drawUntil]) {
            "If you can't play, draw until you can, and play that card."
        } else {
            "If you can't play, or don't want to, draw a card. If it can be played, you can play it right away or keep it. If not, your turn is over."
        },
        "A skip makes the next player miss a turn. A reverse turns the direction of play around, or with two players is a skip. " +
            "A +2 or a wild +4 makes the next player draw that many cards and miss a turn.",
        "You can answer a +2 with a +2, or a wild +4 with a wild +4. Then the next player draws all of it, or adds another.".takeIf { rules[stack] },
        "You aren't supposed to play a wild +4 if you have the color that was asked for, but you can bluff. If one is played on you, you can challenge it. " +
            "If they were bluffing, they draw 4. If not, you draw 6." + if (rules[stack]) " You can't challenge one that was added to another." else "",
        "When you play a 7, you swap hands with a player of your choice. When anyone plays a 0, everyone passes their hand to the next player.".takeIf { rules[sevenZero] },
        "Say Uno when you're about to have one card left: tap Uno!, then play. If you forget, say it right after. Until the next player moves, anyone can catch you, and you draw 2.",
    )

    val deck = PileId("deck")
    val discard = PileId("discard")

    fun hand(seat: Seat) = PileId("hand", seat)

    override fun start(players: Int, rules: Rules, seed: Long) = deal(List(players) { emptyList() }, deck = cards, rules = rules, seed = seed).dealtAgain()

    /** A hand from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<ColorCard>>, deck: List<ColorCard>, discard: List<ColorCard> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): UnoState {
        val everyone = seats(hands.size)
        val piles = everyone.associate { hand(it) to PileOf(hands[it.index], Faces.OWNER, "Hand", PileLayout.SPREAD) } +
            (Uno.deck to PileOf(deck, Faces.DOWN, "Deck")) +
            (Uno.discard to PileOf(discard, Faces.UP, "Discard", PileLayout.HEAP))

        return UnoState(TableOf(piles), rules, everyone.associate { setOf(it) to 0 }, turn = everyone.first(), seed)
    }

    override fun table(state: UnoState) = state.table

    override fun notice(state: UnoState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: UnoState, seat: Seat): List<Fact> = with(state) {
        val direction = if (clockwise) "↻ Clockwise" else "↺ Counterclockwise"
        val next = if (everyone.size == 2 || stage == Stage.OVER) emptyList() else listOf(Fact(direction), Fact("Next", seats = setOf(if (toAct == turn) after(turn) else turn)))
        val unos = everyone.filter { table[hand(it)].size == 1 && it != silent && it != debt?.seat }.map { Fact("Uno!", seats = setOf(it)) }

        listOf(Fact(color?.word ?: "–")) + next + unos + if (rules[target] == 0) emptyList() else scores.facts()
    }

    /** A wild shows the color named for it. */
    override fun view(state: UnoState, seat: Seat): TableView = super.view(state, seat).run {
        copy(
            piles = piles.map { if (it.id == discard) it.copy(pieces = state.table[discard].dropLast(1) + listOfNotNull(state.top?.copy(color = state.color))) else it },
            ask = if (state.stage == Stage.NAME_COLOR && state.debt == null && seat == state.turn) "Name a color" else "",
        )
    }

    override fun choices(state: UnoState, seat: Seat): List<Choice<UnoState>> = with(state) {
        val own = when {
            stage == Stage.OVER -> listOf(nextHand.together { dealtAgain() })
            seat != toAct -> emptyList()
            debt != null -> listOf(draw("Draw (${debt.cards} to go)") { paying(debt) })
            else -> inTurn()
        }

        // First, so that the rest stay where they are once it is over
        listOfNotNull(silent?.let { race(seat, it) }) + own
    }

    override fun waitingOn(state: UnoState, able: Set<Seat>) = if (state.stage == Stage.OVER || state.isOut) able else setOf(state.toAct)

    override fun onward(state: UnoState): UnoState? = with(state) {
        when {
            stage == Stage.OVER -> null
            isOut -> won()
            table[deck].isEmpty() && table[discard].size > 1 -> reshuffled()
            else -> null
        }
    }

    override fun outcome(state: UnoState): Outcome? = with(state) {
        when {
            stage != Stage.OVER -> null
            rules[target] == 0 -> placedByLowest(everyone.size) { if (table[hand(it)].isEmpty()) -1 else pointsHeld(it) }
            else -> scores.outcome().takeIf { scores.values.max() >= rules[target] }
        }
    }

    override val stats: Stats<UnoState> = Stats(
        count("Cards drawn") { seat -> (moveOf(seat) as? Move.Say)?.at == listOf(deck) },
        most("Most cards held") { seat -> after.table[hand(seat)].size },
        count("Draw cards played") { seat -> playedBy(seat, UnoState::table).any { it.sign == CardSign.PLUS || it.sign == CardSign.WILD_DRAW } },
        count("Bluffs") { seat -> this.seat == seat && starts { it.bluff == true } },
        count("Bluffs caught") { seat -> moveOf(seat) == challenge && before.bluff == true },
        count("Forgot Uno") { seat -> (move as? Move.Say)?.at == listOf(hand(seat)) },
        rounds = Rounds("hand", points = UnoState::scores) { starts { it.stage == Stage.OVER } },
    )

    private val UnoState.everyone get() = seats(scores.size)

    private val UnoState.toAct get() = debt?.seat ?: turn

    private fun UnoState.after(seat: Seat, steps: Int = 1) = Seat((seat.index + if (clockwise) steps else -steps).mod(scores.size))

    private val UnoState.isOut get() = table[hand(turn)].isEmpty()

    private val UnoState.top get() = table[discard].lastOrNull()

    /** The color to match, once there is one. */
    private val UnoState.color get() = named ?: top?.color

    private fun UnoState.pointsHeld(seat: Seat) = table[hand(seat)].sumOf { card ->
        when {
            card.color == null -> 50
            card.sign == CardSign.NUMBER -> card.number
            else -> 20
        }
    }

    private fun UnoState.dealtAgain(): UnoState {
        val random = Random(seed)
        // Another seat starts each hand
        val first = if (starter == null) everyone.random(random) else everyone[(starter.index + 1) % scores.size]
        val fresh = deal(everyone.map { emptyList() }, cards.shuffled(random), rules = rules, seed = random.nextLong())
        val dealt = fresh.table.dealt(deck, everyone.map(::hand), DEALT)
        val turnedUp = generateSequence(dealt) { it.moveTop(deck, 1, discard) }.first { it[discard].lastOrNull()?.sign == CardSign.NUMBER }

        return fresh.copy(table = turnedUp, scores = scores, turn = first, starter = first, notice = Notice("starts", first))
    }

    /** With the discards under the last of them at the bottom of the deck. */
    private fun UnoState.reshuffled(): UnoState {
        val random = Random(seed)

        return copy(table = table.moveUnder(discard, (0 until table[discard].lastIndex).shuffled(random), deck), seed = random.nextLong())
    }

    /** As many cards as there are. */
    private fun UnoState.drawing(seat: Seat, count: Int): UnoState {
        val stocked = if (table[deck].size < count) reshuffled() else this

        return stocked.copy(table = stocked.table.moveTop(deck, minOf(count, stocked.table[deck].size), hand(seat)))
    }

    private fun UnoState.inTurn(): List<Choice<UnoState>> = when (stage) {
        Stage.NAME_COLOR -> CardColor.entries.map { color -> Move.Say(color.word, color = color).then { naming(color) } }
        Stage.SWAP_HANDS -> (everyone - turn).map { other -> Move.Take(hand(other), hand(turn)).then { swapping(other) } }
        Stage.ANSWER -> plays() + listOfNotNull(bluff?.let { challenge.then { challenged() } }) + drawOrPass("Draw ($penalty to go)") { taking() }
        Stage.DREW -> plays() + Move.Say("Keep").then { passing("keeps it") }
        else -> plays().let { plays -> if (plays.isNotEmpty() && rules[drawUntil]) plays else plays + drawOrPass("Draw") { drawn() } }
    }

    private fun UnoState.drawOrPass(word: String, effect: () -> UnoState) = if (table[deck].isEmpty()) Move.Say("Pass").then { passing("passes") } else draw(word, effect)

    private fun draw(word: String, effect: () -> UnoState) = Move.Say(word, at = listOf(deck)).then { effect() }

    /** The cards that the seat in turn may play, with the word to say before its last but one. */
    private fun UnoState.plays(): List<Choice<UnoState>> {
        val held = table[hand(turn)]
        val playable = held.indices.filter { at ->
            when (stage) {
                Stage.ANSWER -> rules[stack] && held[at].isLike(top)
                Stage.DREW -> at == held.lastIndex
                else -> fits(held[at])
            }
        }
        val plays = playable.map { at -> Move.Play(hand(turn), listOf(at), discard, word = "Play").then { played(at) } }

        return if (plays.isNotEmpty() && held.size == 2 && !said) plays + uno.then { saidBy(turn) } else plays
    }

    private val uno = Move.Say("Uno!")
    private val challenge = Move.Say("Challenge")

    /** Whether [silent] says Uno before anyone points out that it has not. */
    private fun UnoState.race(seat: Seat, silent: Seat): Choice<UnoState> =
        if (seat == silent) uno.then(prompt = silent) { saidBy(seat) } else Move.Say("Didn't say Uno!", at = listOf(hand(silent))).then(prompt = silent) { caught(silent) }

    private fun UnoState.saidBy(seat: Seat) = copy(silent = silent.takeIf { it != seat }, said = said || seat == turn, notice = Notice("says Uno!", seat, Sound.CHEER))

    private fun UnoState.caught(seat: Seat) = punished(seat, CAUGHT, "forgot Uno")

    private fun ColorCard.isLike(other: ColorCard?) = sign == other?.sign && number == other.number

    private fun UnoState.fits(card: ColorCard) = card.color == null || card.color == color || card.isLike(top)

    private fun UnoState.turnTo(seat: Seat) = copy(turn = seat, stage = Stage.PLAY, penalty = 0, bluff = null, silent = null, said = false)

    private fun UnoState.passing(did: String) = copy(notice = Notice(did, turn)).turnTo(after(turn))

    private fun UnoState.drawn(): UnoState {
        val card = table[deck].last()
        val drawn = drawing(turn, 1).copy(silent = null, notice = Notice("draws a card", turn))

        return when {
            rules[drawUntil] -> drawn
            fits(card) -> drawn.copy(stage = Stage.DREW)
            else -> drawn.turnTo(after(turn))
        }
    }

    private fun UnoState.played(at: Int): UnoState {
        val card = table[hand(turn)][at]
        val left = table[hand(turn)] - card
        val next = after(turn)
        val laid = copy(
            table = table.move(hand(turn), listOf(at), discard),
            named = null,
            penalty = penalty + if (card.sign == CardSign.PLUS || card.sign == CardSign.WILD_DRAW) card.number else 0,
            bluff = if (card.sign == CardSign.WILD_DRAW && penalty == 0) left.any { it.color == color } else null,
            notice = Notice("plays a $card", turn),
        )

        val done = when {
            left.isEmpty() -> laid.drawing(next, laid.penalty).copy(notice = Notice("is out of cards!", turn, Sound.CHEER))
            card.color == null -> laid.copy(stage = Stage.NAME_COLOR)
            laid.penalty > 0 -> laid.penalizing()
            card.sign == CardSign.SKIP || card.sign == CardSign.REVERSE && scores.size == 2 -> laid.copy(notice = Notice("is skipped", next)).turnTo(after(turn, 2))
            card.sign == CardSign.REVERSE -> laid.copy(clockwise = !clockwise, notice = Notice("reverses the direction", turn)).turnTo(after(turn, -1))
            !rules[sevenZero] -> laid.turnTo(next)
            card.number == 7 && scores.size == 2 -> laid.swapping(next)
            card.number == 7 -> laid.copy(stage = Stage.SWAP_HANDS, notice = Notice("is picking a hand to swap", turn))
            card.number == 0 -> laid.handsPassed()
            else -> laid.turnTo(next)
        }

        return done.copy(silent = turn.takeIf { left.size == 1 && left == done.table[hand(turn)] && !said }, said = false)
    }

    private fun UnoState.naming(color: CardColor): UnoState {
        val named = copy(named = color, notice = Notice("says ${color.word.lowercase()}", turn))

        return if (penalty > 0) named.penalizing() else named.turnTo(after(turn)).copy(silent = silent)
    }

    private fun UnoState.penalizing() = copy(turn = after(turn), stage = Stage.ANSWER, said = false, notice = Notice("has to draw $penalty" + if (bluff == null) "" else " or challenge", after(turn)))

    private fun UnoState.taking() = turnTo(after(turn)).paying(Debt(turn, penalty))

    /** Nothing once there are no cards left to draw. */
    private fun UnoState.owing(seat: Seat, cards: Int) = copy(debt = Debt(seat, cards).takeIf { cards > 0 && (table[deck].isNotEmpty() || table[discard].size > 1) })

    private fun UnoState.paying(debt: Debt): UnoState {
        val paid = drawing(debt.seat, 1).owing(debt.seat, debt.cards - 1)

        return paid.copy(notice = Notice("draws a card" + paid.debt?.let { ", ${it.cards} to go" }.orEmpty(), debt.seat))
    }

    private fun UnoState.punished(seat: Seat, cards: Int, why: String) = owing(seat, cards).copy(silent = null, notice = Notice("$why and has to draw $cards", seat, Sound.BUST))

    private fun UnoState.challenged() =
        if (bluff == true) punished(after(turn, -1), penalty, "bluffed").turnTo(turn) else punished(turn, penalty + WRONG, "was wrong").turnTo(after(turn))

    private fun UnoState.swapping(other: Seat) = copy(table = table.swapped(turn, other), notice = Notice("swaps hands", turn)).turnTo(after(turn))

    private fun UnoState.handsPassed(): UnoState {
        val passed = (1 until scores.size).fold(table) { table, steps -> table.swapped(turn, after(turn, steps)) }

        return copy(table = passed, notice = Notice("Every hand goes to the next player")).turnTo(after(turn))
    }

    private fun TableOf<ColorCard>.swapped(one: Seat, other: Seat): TableOf<ColorCard> =
        moveAll(hand(one), hand(other)).move(hand(other), this[hand(other)].indices.toList(), hand(one))

    private fun UnoState.won(): UnoState {
        val points = everyone.sumOf { pointsHeld(it) }
        val shown = everyone.fold(table) { table, each -> table.turned(hand(each), Faces.UP, PileLayout.ROW) }

        return copy(table = shown, stage = Stage.OVER, scores = scores.adding { if (turn in it) points else 0 }, notice = Notice("goes out and scores $points", turn))
    }
}
