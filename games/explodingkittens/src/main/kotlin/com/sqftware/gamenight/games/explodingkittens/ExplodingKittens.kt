package com.sqftware.gamenight.games.explodingkittens

import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.cards.oneOfEach
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.NO_CLOCK
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.timeToRespond
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** How many different cards get one from the discards. */
private const val FIVE = 5

/** So many choices of those are more than a table should be sent. */
private const val TOO_MANY = 1000

internal const val OKAY = "OK"

/** What does something at once, for nobody in particular. */
private val Alone = setOf(Card.ATTACK, Card.SKIP, Card.SHUFFLE, Card.SEE_THE_FUTURE)

/** Exploding Kittens, in its original edition: whoever draws a kitten is out, unless they can defuse it, and the last one left wins. */
object ExplodingKittens : Game<KittensState> {
    override val name = "Exploding Kittens"
    override val overview = "Russian roulette with kittens. Draw cards until someone draws an Exploding Kitten and is out, and use everything else you hold to make sure that it isn't you."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = KittensState.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 5
    override val category = GameCategory.CARDS
    override val isNiche = true
    override val wire = 292
    override val hasHands = true
    override val deals = true
    override val takesTurns = false

    val fives = RuleOption.Switch("explodingkittens.fives", "Five different cards", default = true)
    val faster = RuleOption.Switch("explodingkittens.faster", "Faster game", default = false)
    val clock = timeToRespond("explodingkittens.clock").copy(default = 3)
    override val options = listOf(fives, faster, clock)

    override val inPlay get() = recorded

    override val stats = Stats<KittensState>(
        count("Kittens defused") { seat -> before.turn == seat && starts { it.stage is Stage.Hiding } },
        count("Nopes played") { seat -> before.stage is Stage.Pending && moveOf(seat) is Move.Play },
        count("Cards taken from others") { seat -> before.turn == seat && added { it[seat].size } > 0 && added { state -> state.hands.sumOf { it.size } } == 0 },
    )

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): KittensState = dealt(players, seed, rules[clock].takeIf { it != NO_CLOCK }, rules[fives], rules[faster])

    override fun choices(state: KittensState, seat: Seat): List<Choice<KittensState>> = with(state) {
        when (stage) {
            // A Nope stops what another player did, as it says on the card. One more makes both of these stale, but someone's OK does not
            is Stage.Pending if seat in contenders.stillIn && seat != stage.last ->
                positions(seat, Card.NOPE).map { Move.Play(handPile(seat), listOf(it), playedPile).then(stage.nopes) { _ -> nopes(seat, it) } } +
                    listOfNotNull(Move.Say(OKAY).takeIf { seat in waitsFor }?.then(stage.nopes, isPassing = true) { okays(seat) })

            is Stage.Giving if seat == stage.of -> this[seat].indices.map { Move.Play(handPile(seat), listOf(it), handPile(turn), word = "Give").then { _ -> gives(seat, it) } }

            else -> if (seat == turn) choices() else emptyList()
        }
    }

    /** Of the seat in turn. */
    private fun KittensState.choices(): List<Choice<KittensState>> = when (stage) {
        Stage.Playing -> plays() + Move.Flip(deckPile, handPile(turn)).then { draws() }

        is Stage.Naming -> nameable.mapIndexed { index, card -> Move.PointAt(laidPile(index), 0, "Ask for it").then { means(Deed.Ask(stage.of, card)) } }
        Stage.Peeking -> listOf(Move.Say("Done").then { copy(stage = Stage.Playing, notice = null) })
        is Stage.Stealing -> listOf(Move.Flip(handPile(stage.of), handPile(turn), word = "Take one").then { stealsFrom(stage.of) })
        Stage.Retrieving -> retrievable.mapIndexed { index, copy -> Move.PointAt(laidPile(index), 0, "Take it").then { retrieves(copy) } }

        is Stage.Drawn -> positions(turn, Card.DEFUSE).map { Move.Play(handPile(turn), listOf(it), playedPile, word = "Defuse it").then { _ -> defuses(it) } }

        is Stage.Hiding -> listOfNotNull(Move.Say("Bottom").takeIf { deck.isNotEmpty() }?.then { hides(deck.size) }) +
            (1 until deck.size).map { above -> Move.Say("Under ${Count(above, "card", "cards")}", bid = Bid(above)).then { hides(above) } } +
            Move.Say("On top").then { hides(0) }

        is Stage.Pending, is Stage.Giving -> emptyList()
    }

    private fun KittensState.plays(): List<Choice<KittensState>> {
        val hand = this[turn]
        val alike = hand.indices.groupBy { hand[it].card }
        val twos = alike.values.flatMap { it.choose(2) }
        val threes = alike.values.flatMap { it.choose(3) }
        fun lays(positions: List<Int>, deed: Deed, on: PileId = playedPile) = Move.Play(handPile(turn), positions, on).then { plays(positions, deed) }

        return alike.filterKeys { it in Alone }.flatMap { (card, at) -> at.map { lays(listOf(it), Deed.Alone(card)) } } +
            withCards(besides = turn).flatMap { seat ->
                val theirs = handPile(seat)

                alike[Card.FAVOR].orEmpty().map { lays(listOf(it), Deed.Favor(seat), theirs) } +
                    twos.map { lays(it, Deed.Steal(seat), theirs) } +
                    threes.map { Move.Play(handPile(turn), it, theirs).then { _ -> playsThree(it, seat) } }
            } +
            (if (hasFives) fives(alike.values.toList()) else emptyList()).map { lays(it, Deed.Retrieve) }
    }

    /** Every five different cards of those [alike], or where they are too many, as with a very large hand, those of one copy of each. */
    private fun fives(alike: List<List<Int>>): List<List<Int>> {
        fun List<List<Int>>.fives() = choose(FIVE).asSequence().flatMap { it.oneOfEach() }.map { it.sorted() }

        return alike.fives().take(TOO_MANY + 1).toList().takeIf { it.size <= TOO_MANY } ?: alike.map { it.take(1) }.fives().toList()
    }

    private fun KittensState.positions(seat: Seat, card: Card) = this[seat].indices.filter { this[seat][it].card == card }

    override fun waitingOn(state: KittensState, able: Set<Seat>) = state.waitsFor
    override fun isStudied(state: KittensState) = state.seconds != null

    override fun isContested(state: KittensState) = state.stage is Stage.Pending

    /** A kitten that is drawn goes to no hand, and what is played on someone lies in the middle for as long as it can be stopped. */
    override fun showsAtOnce(move: Move, view: TableView) = !(move is Move.Flip || move is Move.Play && move.to.name == HAND)

    override fun onward(state: KittensState): KittensState? = when {
        state.stage is Stage.Pending && state.waitsFor.isEmpty() -> state.settled()
        state.stage is Stage.Drawn && state[state.turn].none { it.card == Card.DEFUSE } -> state.explodes()
        else -> null
    }

    override fun pause(state: KittensState): Duration = if (state.stage is Stage.Drawn) 2500.milliseconds else 1500.milliseconds

    override fun timer(state: KittensState): Duration? = state.seconds?.seconds.takeIf { state.asked.isNotEmpty() }
    override fun timerFrom(state: KittensState): Any? = (state.stage as? Stage.Pending)?.nopes
    override fun timeUp(state: KittensState): KittensState = state.settled()

    override fun view(state: KittensState, seat: Seat): TableView = state.seen(seat)

    override fun outcome(state: KittensState): Outcome? = state.contenders.outcome
}
