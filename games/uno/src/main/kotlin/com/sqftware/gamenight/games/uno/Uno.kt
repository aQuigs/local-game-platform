package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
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
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** What happens next by itself, or what the seat in turn has to do. */
enum class Stage {
    TURN_UP,
    PLAY,

    /** Draw again, until there is a card to play. */
    DRAWING,

    /** Play the card just drawn, or keep it. */
    DREW,
    NAME_COLOR,
    SWAP_HANDS,

    /** Take the cards that a draw card gives it, or find a way not to. */
    ANSWER,
    CHALLENGE,
    OVER,
}

/** The [cards] that [seat] has to draw before anyone plays on. Once it [isDrawing], they come one after another. */
data class Debt(val seat: Seat, val cards: Int, val isDrawing: Boolean = false)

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
    /** The color named for each wild in the discards, by its position there. */
    val named: Map<Int, CardColor> = emptyMap(),
    /** What the draw cards that the seat in turn has to answer come to. */
    val penalty: Int = 0,
    /** Whether the last card was a wild +4 that should not have been played. Null where that cannot be challenged, as once its player's hand has changed. */
    val bluff: Boolean? = null,
    /** How many moments more a challenger looks at a hand before anything comes of it, which its owner could otherwise cut short. */
    val look: Int = 0,
    val debt: Debt? = null,
    /** The seat that can be caught with one card, not having said so. */
    val silent: Seat? = null,
    /** The seats that have said Uno. */
    val said: Set<Seat> = emptySet(),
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
    private const val LOOK = 3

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
        "You aren't supposed to play a wild +4 if you have the color that was asked for, but you can bluff. If one is played on you, you can challenge it and see their hand. " +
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
        val direction = if (everyone.size == 2 || stage == Stage.OVER) emptyList() else listOf(Fact(if (clockwise) "↻ Clockwise" else "↺ Counterclockwise"), Fact("Next", seats = setOf(if (debt == null) after(turn) else turn)))
        val unos = said.filter { table[hand(it)].size == 1 }.map { Fact("Uno!", seats = setOf(it)) }

        listOf(Fact(color?.word ?: "–")) + direction + unos + if (rules[target] == 0) emptyList() else scores.facts()
    }

    /** A wild shows the color named for it. */
    override fun view(state: UnoState, seat: Seat): TableView = super.view(state, seat).run {
        val discards = state.table[discard].mapIndexed { at, card -> card.copy(color = state.named[at] ?: card.color) }

        copy(piles = piles.map { if (it.id == discard) it.copy(pieces = discards) else it })
    }

    override fun choices(state: UnoState, seat: Seat): List<Choice<UnoState>> = with(state) {
        val own = when {
            stage == Stage.OVER -> listOf(nextHand.then { dealtAgain() })
            debt != null -> listOf(drawing("Draw ${debt.cards}") { copy(debt = debt.copy(isDrawing = true)) }).filter { seat == debt.seat }
            seat == turn -> inTurn()
            else -> emptyList()
        }

        // First, so that the rest stay where they are once it is over
        listOfNotNull(silent?.let { race(seat, it) }) + own
    }

    override fun waitingOn(state: UnoState, able: Set<Seat>) = if (state.stage == Stage.OVER || state.table[hand(state.turn)].isEmpty()) able else setOf(state.debt?.seat ?: state.turn)

    override fun onward(state: UnoState): UnoState? = with(state) {
        val winner = everyone.firstOrNull { table[hand(it)].isEmpty() }

        when {
            stage == Stage.OVER -> null
            stage == Stage.TURN_UP -> turnedUp()
            look > 1 -> copy(look = look - 1)
            stage == Stage.CHALLENGE -> judged()
            winner != null && debt == null -> wonBy(winner)
            table[deck].isEmpty() && table[discard].size > 1 -> reshuffled()
            table[deck].isEmpty() && debt != null -> copy(table = handsShownTo(emptySet()), debt = null)
            debt != null && (debt.isDrawing || winner != null) -> paid(debt)
            stage == Stage.DRAWING -> if (table[deck].isEmpty()) passing("passes") else drawn()
            else -> null
        }
    }

    override fun isQuick(state: UnoState) = state.debt?.isDrawing == true || state.stage == Stage.DRAWING

    override fun outcome(state: UnoState): Outcome? = with(state) {
        when {
            stage != Stage.OVER -> null
            rules[target] == 0 -> placedByLowest(everyone.size) { if (table[hand(it)].isEmpty()) -1 else pointsHeld(it) }
            else -> scores.outcome().takeIf { scores.values.max() >= rules[target] }
        }
    }

    private val UnoState.everyone get() = seats(scores.size)

    private fun UnoState.after(seat: Seat, steps: Int = 1) = Seat((seat.index + if (clockwise) steps else -steps).mod(scores.size))

    /** The color to match, once there is one. */
    private val UnoState.color get() = named[table[discard].lastIndex] ?: table[discard].lastOrNull()?.color

    private fun UnoState.pointsHeld(seat: Seat) = table[hand(seat)].sumOf { card ->
        when {
            card.color == null -> 50
            card.sign == CardSign.NUMBER -> card.number
            else -> 20
        }
    }

    private fun UnoState.dealtAgain(): UnoState {
        val random = Random(seed)
        val dealt = handsShownTo(emptySet()).gathered(deck).shuffle(deck, random).dealt(deck, everyone.map(::hand), DEALT)
        // Another seat starts each hand
        val first = if (starter == null) everyone.random(random) else everyone[(starter.index + 1) % scores.size]

        return UnoState(dealt, rules, scores, first, random.nextLong(), first, Stage.TURN_UP)
    }

    private fun UnoState.turnedUp(): UnoState {
        val turned = copy(table = table.moveTop(deck, 1, discard))

        return if (turned.table[discard].last().sign == CardSign.NUMBER) turned.copy(stage = Stage.PLAY, notice = Notice("starts", turn)) else turned.copy(notice = Notice("The first card has to be a number"))
    }

    private fun UnoState.reshuffled(): UnoState {
        val random = Random(seed)
        val top = table[discard].lastIndex
        val shuffled = table.move(discard, (0 until top).toList(), deck).shuffle(deck, random)

        return copy(table = shuffled, seed = random.nextLong(), named = listOfNotNull(named[top]).associateBy { 0 }, notice = Notice("The discards are reshuffled"))
    }

    private fun UnoState.inTurn(): List<Choice<UnoState>> = when (stage) {
        Stage.NAME_COLOR -> CardColor.entries.map { color -> Move.Say(color.word, color = color).then { naming(color) } }
        Stage.SWAP_HANDS -> (everyone - turn).map { other -> Move.Take(hand(other), hand(turn)).then { swapping(other) } }
        Stage.ANSWER -> plays() + listOfNotNull(bluff?.let { Move.Say("Challenge").then { challenged() } }) + drawing("Draw $penalty") { taking() }
        Stage.DREW -> plays() + listOfNotNull(Move.Say("Keep").then { passing("keeps it") }.takeUnless { rules[drawUntil] })
        else -> plays().let { plays ->
            when {
                table[deck].isEmpty() -> plays + Move.Say("Pass").then { passing("passes") }
                rules[drawUntil] && plays.isNotEmpty() -> plays
                else -> plays + drawing("Draw") { drawn() }
            }
        }
    }

    private fun drawing(word: String, effect: () -> UnoState) = Move.Say(word, at = listOf(deck)).then { effect() }

    /** The cards that the seat in turn may play, with the word to say before its last but one. */
    private fun UnoState.plays(): List<Choice<UnoState>> {
        val held = table[hand(turn)]
        val playable = held.indices.filter { at ->
            when (stage) {
                Stage.ANSWER -> rules[stack] && held[at].isLike(table[discard].last())
                Stage.DREW -> at == held.lastIndex
                else -> fits(held[at])
            }
        }
        val plays = playable.map { at -> Move.Play(hand(turn), listOf(at), discard, word = "Play").then { played(at) } }

        return if (plays.isNotEmpty() && held.size == 2 && turn !in said) plays + uno.then { saidBy(turn) } else plays
    }

    private val uno = Move.Say("Uno!")

    /** Whether [silent] says Uno before anyone points out that it has not. */
    private fun UnoState.race(seat: Seat, silent: Seat): Choice<UnoState> =
        if (seat == silent) uno.then(prompt = silent) { saidBy(seat) } else Move.Say("Didn't say Uno!", at = listOf(hand(silent))).then(prompt = silent) { caught(silent) }

    private fun UnoState.saidBy(seat: Seat) = copy(silent = silent.takeIf { it != seat }, said = said + seat, notice = Notice("says Uno!", seat, Sound.CHEER))

    private fun UnoState.caught(seat: Seat) = copy(silent = null, bluff = null, debt = Debt(seat, CAUGHT), notice = Notice("forgot Uno and has to draw $CAUGHT", seat, Sound.BUST))

    private fun ColorCard.isLike(other: ColorCard) = sign == other.sign && number == other.number

    private fun UnoState.fits(card: ColorCard) = card.color == null || card.color == color || card.isLike(table[discard].last())

    private fun UnoState.turnTo(seat: Seat) =
        copy(turn = seat, stage = Stage.PLAY, penalty = 0, bluff = null, said = said.filterTo(mutableSetOf()) { table[hand(it)].size == 1 })

    private fun UnoState.passing(did: String) = copy(silent = null, notice = Notice(did, turn)).turnTo(after(turn))

    private fun UnoState.drawn(): UnoState {
        val drawn = copy(table = table.moveTop(deck, 1, hand(turn)), silent = null, notice = Notice("draws a card", turn))

        return when {
            fits(table[deck].last()) -> drawn.copy(stage = Stage.DREW)
            rules[drawUntil] -> drawn.copy(stage = Stage.DRAWING)
            else -> drawn.turnTo(after(turn))
        }
    }

    private fun UnoState.played(at: Int): UnoState {
        val card = table[hand(turn)][at]
        val left = table[hand(turn)] - card
        val next = after(turn)
        val laid = copy(
            table = table.move(hand(turn), listOf(at), discard),
            penalty = penalty + if (card.sign == CardSign.PLUS || card.sign == CardSign.WILD_DRAW) card.number else 0,
            bluff = if (card.sign == CardSign.WILD_DRAW && penalty == 0) left.any { it.color == color } else null,
            notice = Notice("plays a $card", turn),
        )

        val done = when {
            left.isEmpty() -> laid.copy(debt = Debt(next, laid.penalty).takeIf { it.cards > 0 }, notice = Notice("is out of cards!", turn, Sound.CHEER))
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

        return done.laidBy(turn)
    }

    /** Whatever [seat] laid has left it able to be caught, or not. */
    private fun UnoState.laidBy(seat: Seat) = copy(silent = seat.takeIf { table[hand(it)].size == 1 && it !in said })

    private fun UnoState.naming(color: CardColor): UnoState {
        val named = copy(named = named + (table[discard].lastIndex to color), notice = Notice("says ${color.word.lowercase()}", turn))

        return if (penalty > 0) named.penalizing() else named.turnTo(after(turn))
    }

    private fun UnoState.penalizing() = copy(turn = after(turn), stage = Stage.ANSWER, notice = Notice("has to draw $penalty" + if (bluff == null) "" else " or challenge", after(turn)))

    private fun UnoState.taking() = turnTo(after(turn)).copy(silent = null, debt = Debt(turn, penalty, isDrawing = true))

    /** With one card fewer to draw. From then on nobody may see any hand but its own. */
    private fun UnoState.paid(debt: Debt): UnoState {
        val left = debt.cards - 1

        return copy(
            table = handsShownTo(emptySet()).moveTop(deck, 1, hand(debt.seat)),
            debt = if (left == 0) null else Debt(debt.seat, left, isDrawing = true),
            notice = Notice(if (left == 0) "draws the last of them" else "has $left more to draw", debt.seat),
        )
    }

    private fun UnoState.handsShownTo(seats: Set<Seat>) = everyone.fold(table) { table, seat -> table.shown(hand(seat), seats) }

    private fun UnoState.challenged() =
        copy(table = table.shown(hand(after(turn, -1)), setOf(turn)), stage = Stage.CHALLENGE, look = LOOK, silent = null, notice = Notice("challenges the wild +4", turn, Sound.KNOCK))

    private fun UnoState.judged(): UnoState {
        val accused = after(turn, -1)
        val lost = penalty + WRONG

        return if (bluff == true) {
            turnTo(turn).copy(debt = Debt(accused, penalty), notice = Notice("bluffed and has to draw $penalty", accused, Sound.BUST))
        } else {
            turnTo(after(turn)).copy(debt = Debt(turn, lost), notice = Notice("was wrong and has to draw $lost", turn, Sound.BUST))
        }
    }

    private fun UnoState.swapping(other: Seat) = copy(table = table.swapped(turn, other), notice = Notice("swaps hands", turn)).turnTo(after(turn)).laidBy(turn)

    private fun UnoState.handsPassed(): UnoState {
        val passed = (1 until scores.size).fold(table) { table, steps -> table.swapped(turn, after(turn, steps)) }

        return copy(table = passed, notice = Notice("Every hand goes to the next player")).turnTo(after(turn))
    }

    private fun TableOf<ColorCard>.swapped(one: Seat, other: Seat): TableOf<ColorCard> =
        moveAll(hand(one), hand(other)).move(hand(other), this[hand(other)].indices.toList(), hand(one))

    private fun UnoState.wonBy(seat: Seat): UnoState {
        val points = everyone.sumOf { pointsHeld(it) }

        return copy(table = handsShownTo(everyone.toSet()), stage = Stage.OVER, scores = scores.adding { if (seat in it) points else 0 }, notice = Notice("goes out and scores $points", seat))
    }
}
