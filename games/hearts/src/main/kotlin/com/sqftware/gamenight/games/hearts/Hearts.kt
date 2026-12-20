package com.sqftware.gamenight.games.hearts

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.tricksTaken
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.random.Random

data class HeartsState(
    val tricks: Tricks,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    val handsDealt: Int,
    /** Whether seats are still picking the cards they pass. */
    val passing: Boolean,
    val scores: Scores,
)

/** Hearts: take no trick with a heart or the queen of spades in it, or else take them all. The lowest score wins. */
object Hearts : CardGame<HeartsState> {
    val targetOption = RuleOption.Pick("hearts.target", "Points that end the game", choices = listOf(50, 100), default = 100)
    val passingOption = RuleOption.Switch("hearts.passing", "Pass cards", default = true)
    val jackOption = RuleOption.Switch("hearts.jack", "Jack of diamonds takes off 10", default = false)
    val queenBreaks = RuleOption.Switch("hearts.queenBreaks", "Queen of spades breaks hearts", default = false)
    val moonTakesOff = RuleOption.Switch("hearts.moonTakesOff", "Shooting the moon takes off 26", default = false)

    override val name = "Hearts"
    override val players = 3..5
    override val options = listOf(targetOption, passingOption, jackOption, queenBreaks, moonTakesOff)
    override val hasHands = true
    override val isSortedBySuit = true
    override val inPlay get() = recorded

    /** How many cards a seat passes. */
    private const val PASS = 3

    /** What all the hearts and the queen of spades come to. */
    private const val MOON = 26

    /** What the jack of diamonds takes off, at a table that plays so. */
    private const val JACK = 10

    private val queenOfSpades = Card(Rank.QUEEN, Suit.SPADES)
    private val jackOfDiamonds = Card(Rank.JACK, Suit.DIAMONDS)

    private val order = CardOrder()

    override fun howToPlay(rules: Rules) = paragraphs(
        "Score as few points as you can. Every heart you win costs you 1 point, and the queen of spades costs 13." +
            if (rules[jackOption]) " Winning the jack of diamonds takes $JACK points off." else "",
        "Before most hands, pick three cards to pass to another player. A different player gets them each time.".takeIf { rules[passingOption] },
        "Each trick, everyone plays one card. Play the suit that was led if you have it, or any card if you don't. " +
            "The highest card of the suit led wins the trick, and its winner leads the next. Aces are high.",
        "The lowest club leads the first trick, and nobody may play a card that costs points on it. " +
            "Nobody may lead a heart until one${if (rules[queenBreaks]) ", or the queen of spades," else ""} has been played. Both rules give way if you have nothing else.",
        "Win every heart and the queen of spades and you shoot the moon: " +
            if (rules[moonTakesOff]) "$MOON points come off your score, and nobody scores any." else "everyone else scores $MOON and you score nothing.",
        "When someone reaches ${rules[targetOption]} points, the lowest score wins.",
    )

    /** The cards a seat is passing, until every seat has picked its own. */
    fun passed(seat: Seat) = PileId("passed", seat)

    override fun start(players: Int, rules: Rules, seed: Long): HeartsState =
        deal(List(players) { emptyList() }, undealt = standardDeck(), rules, seed).dealtAgain()

    /** A game with hands as given and no pass, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, undealt: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): HeartsState {
        val everyone = seats(hands.size)
        val passed = everyone.associate { passed(it) to Pile(emptyList(), Faces.OWNER, "To pass", PileLayout.ROW, PilePlace.InMiddle) }
        val tricks = Tricks(Tricks.table(hands, undealt, "Out of play", passed), everyone, leader = Seat(0))

        return HeartsState(tricks, rules, seed, handsDealt = 0, passing = false, scores = everyone.associate { setOf(it) to 0 }).led()
    }

    override fun table(state: HeartsState) = state.tricks.table

    override fun notice(state: HeartsState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.mayPass(seat) -> Notice("gets the $PASS cards you pick", state.receiver(seat))
        state.tricks.over -> state.shooter?.let { Notice("shoots the moon!", it) }
            ?: state.tricks.playing.maxBy { state.points(it) }.let { worst -> Notice("takes ${state.points(worst)} points", worst) }
        else -> state.tricks.winner?.let { Notice(state.trickWord(), it) }
    }

    override fun facts(state: HeartsState, seat: Seat) = state.scores.facts() + state.tricks.playing.map { Fact("This hand", "${state.points(it)}", setOf(it)) }

    // Once the last has passed, the passed cards change hands
    override fun showsAtOnce(move: Move, view: TableView) = (move as? Move.Play)?.word != "Pass"

    override fun view(state: HeartsState, seat: Seat): TableView = super.view(state, seat).copy(ask = state.ask(seat))

    override fun choices(state: HeartsState, seat: Seat): List<Choice<HeartsState>> = when {
        state.tricks.over -> listOf(nextHand.together { state.dealtAgain() })
        state.passing -> if (state.mayPass(seat)) state.passes(seat) else emptyList()
        else -> state.tricks.choices(seat, order, { state.isBarred(seat, it) }) { state.after(it) }
    }

    override fun premoves(state: HeartsState, seat: Seat): List<Premove> = if (state.passing) emptyList() else state.tricks.premoves(seat, order) { state.tricks.firstTrick && points(it) > 0 }

    override fun outcome(state: HeartsState): Outcome? =
        if (state.scores.values.any { it >= state.rules[targetOption] }) state.scores.outcome(lowestWins = true) else null

    override val stats: Stats<HeartsState> = Stats(
        count("Hands won") { seat -> isHandOver && after.scored(seat) == after.tricks.playing.minOf { after.scored(it) } },
        tricksTaken { it.tricks },
        sum("Hearts taken") { seat -> if (isHandOver) after.tricks.captured(seat).count { it.suit == Suit.HEARTS } else 0 },
        count("Queen of spades") { seat -> isHandOver && queenOfSpades in after.tricks.captured(seat) },
        count("Shot the moon") { seat -> isHandOver && after.shooter == seat },
        mostScored("Worst hand", HeartsState::scores),
        rounds = Rounds("hand", points = HeartsState::scores) { isHandOver },
    )

    private val Change<HeartsState>.isHandOver get() = starts { it.tricks.over }

    private fun points(card: Card) = when {
        card.suit == Suit.HEARTS -> 1
        card == queenOfSpades -> 13
        else -> 0
    }

    /** What the trick on the table does to its winner. */
    private fun HeartsState.trickWord(): String {
        val cards = tricks.playing.flatMap { tricks.table[Tricks.played(it)] }
        val cost = cards.sumOf { points(it) }

        return when {
            queenOfSpades in cards -> "takes the queen of spades!"
            cost == 0 -> "wins the trick"
            else -> "takes $cost point${if (cost == 1) "" else "s"}"
        }
    }

    private fun HeartsState.cost(seat: Seat) = tricks.captured(seat).sumOf { points(it) }

    private fun HeartsState.bonus(seat: Seat) = if (rules[jackOption] && jackOfDiamonds in tricks.captured(seat)) JACK else 0

    private fun HeartsState.points(seat: Seat) = cost(seat) - bonus(seat)

    /** The seat that has taken every card that costs points. */
    private val HeartsState.shooter: Seat? get() = tricks.playing.firstOrNull { cost(it) == MOON }

    /** The cards left out so that the rest deal evenly. */
    private fun leftOut(players: Int): Set<Card> = when (players) {
        3 -> setOf(Card(Rank.TWO, Suit.DIAMONDS))
        5 -> setOf(Card(Rank.TWO, Suit.DIAMONDS), Card(Rank.TWO, Suit.CLUBS))
        else -> emptySet()
    }

    private fun HeartsState.dealtAgain(): HeartsState {
        val everyone = tricks.playing
        val without = leftOut(everyone.size)
        val random = Random(seed)
        val dealt = Tricks.dealt(table(this), everyone, (standardDeck().size - without.size) / everyone.size, leader = Seat(0), random, without)
        val next = copy(tricks = dealt, seed = random.nextLong(), handsDealt = handsDealt + 1)

        return next.copy(passing = rules[passingOption] && next.passedOn > 0).led()
    }

    /** How many seats on a seat's cards go this hand: to its left, its right, across where a seat is, then nowhere. */
    private val HeartsState.passedOn: Int get() {
        val ways = listOfNotNull(1, tricks.playing.size - 1, 2.takeIf { tricks.playing.size == 4 }, 0)

        return ways[(handsDealt - 1) % ways.size]
    }

    private fun HeartsState.receiver(seat: Seat) = Seat((seat.index + passedOn) % tricks.playing.size)

    private fun HeartsState.mayPass(seat: Seat) = passing && tricks.table[passed(seat)].isEmpty()

    private fun HeartsState.passes(seat: Seat): List<Choice<HeartsState>> {
        val held = tricks.table[Tricks.hand(seat)].indices
        val picks = held.flatMap { low -> held.filter { it > low }.flatMap { middle -> held.filter { it > middle }.map { listOf(low, middle, it) } } }

        return picks.map { cards -> Move.Play(Tricks.hand(seat), cards, passed(seat), word = "Pass").then { passed(seat, cards) } }
    }

    private fun HeartsState.passed(seat: Seat, cards: List<Int>): HeartsState {
        val picked = copy(tricks = tricks.copy(table = tricks.table.move(Tricks.hand(seat), cards, passed(seat))))

        if (tricks.playing.any { picked.mayPass(it) }) {
            return picked
        }

        val swapped = tricks.playing.fold(table(picked)) { table, seat -> table.moveAll(passed(seat), Tricks.hand(receiver(seat))) }

        return picked.copy(tricks = tricks.copy(table = swapped), passing = false).led()
    }

    /** The hand as play starts, with the lowest club to lead. */
    private fun HeartsState.led() = copy(tricks = tricks.copy(leader = tricks.playing.minBy { lowestClub(it)?.ordinal ?: Int.MAX_VALUE }))

    private fun HeartsState.lowestClub(seat: Seat): Rank? = tricks.table[Tricks.hand(seat)].filter { it.suit == Suit.CLUBS }.minOfOrNull { it.rank }

    private fun HeartsState.isBarred(seat: Seat, card: Card): Boolean = when {
        tricks.led != null -> tricks.firstTrick && points(card) > 0
        tricks.firstTrick -> card.suit != Suit.CLUBS || card.rank != lowestClub(seat)
        else -> card.suit == Suit.HEARTS && !tricks.isBroken { it.suit == Suit.HEARTS || rules[queenBreaks] && it == queenOfSpades }
    }

    /** Why some of what [seat] holds cannot be played, where that is not for having to follow suit. */
    private fun HeartsState.ask(seat: Seat) = when {
        passing || !tricks.holdsBack(seat, order) { isBarred(seat, it) } -> ""
        tricks.led != null -> "No points on the first trick"
        tricks.firstTrick -> "Lead your lowest club"
        else -> "You can't lead a heart yet"
    }

    private fun HeartsState.after(tricks: Tricks): HeartsState {
        val played = copy(tricks = tricks)

        return if (tricks.over) played.copy(scores = scores.adding { played.scored(it.single()) }) else played
    }

    private fun HeartsState.scored(seat: Seat): Int {
        val forHand = when (shooter) {
            null -> cost(seat)
            seat -> if (rules[moonTakesOff]) -MOON else 0
            else -> if (rules[moonTakesOff]) 0 else MOON
        }

        return forHand - bonus(seat)
    }
}
