package com.sqftware.gamenight.games.spoons

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.cardsPlayed
import com.sqftware.gamenight.cards.decksFor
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
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Spoon
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlinx.serialization.Serializable

@Serializable
data class SpoonsState(
    val table: Table,
    val contenders: Contenders,
    /** Feeds each round's shuffle and moves on with every use, so a replay deals the same cards. */
    val seed: Long,
    /** The seat that draws from the deck. */
    val dealer: Seat,
    /** The seats with a spoon this round, quickest first. */
    val spooned: List<Seat>,
    /** How many rounds a seat loses before it is out, and how many each has. */
    val lives: Int,
    val lost: Map<Seat, Int> = emptyMap(),
    /** The seat left without a spoon, once the round is over. */
    val loser: Seat? = null,
) {
    val stillIn: Set<Seat> get() = contenders.stillIn

    val roundOver: Boolean get() = loser != null
}

/**
 * Spoons: cards go around the table, everyone drawing and passing at once, until a seat has four of a kind and grabs a
 * spoon. Then everyone grabs for one, and as there is one too few, a seat loses each round.
 */
object Spoons : CardGame<SpoonsState> {
    val livesOption = RuleOption.Pick("spoons.lives", "Rounds lost before you're out", choices = listOf(1, 3, 5), default = 1)
    val jokers = RuleOption.Switch("spoons.jokers", "Jokers are wild", default = false)

    override val name = "Spoons"
    override val overview = "Pass cards around the table until someone has four of a kind and grabs a spoon. Then everyone grabs, and one player is left without."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = SpoonsState.serializer()
    override val wire = 71
    override val players = 3..MOST_SEATED
    override val usualMost = 10
    override val options = listOf(livesOption, jokers)
    override val inPlay get() = recorded
    override val hasHands = true
    override val takesTurns = false
    override val isReplayed = false

    private const val HAND = 4

    /** One deck is enough for so many players. */
    internal const val ONE_DECK = 10

    internal fun packFor(players: Int, rules: Rules) = pack(decksFor(players, ONE_DECK), rules[jokers])

    override fun howToPlay(rules: Rules) = lessons(rules)

    fun hand(seat: Seat) = PileId("hand", seat)

    /** The cards passed to a seat that it has yet to draw. */
    fun passed(seat: Seat) = PileId("passed", seat)

    /** Those still to be grabbed, in one pile, so that no grab is stale because another spoon went first. */
    internal val spoons = PileId("spoons")

    /** Where a seat keeps the one it has. */
    internal fun spoon(seat: Seat) = PileId("spoon", seat)

    internal fun grab(seat: Seat) = Move.Take(spoons, spoon(seat))

    val deck = PileId("deck")

    /** The cards that have been all the way around. */
    val discards = PileId("discards")

    override fun start(players: Int, rules: Rules, seed: Long) =
        deal(List(players) { emptyList() }, packFor(players, rules), seed, rules[livesOption]).withNextRoundDealt()

    /** A round under way from cards as given, for tests that need to know every card. The last seat deals, and cards are drawn in the order given. */
    internal fun deal(hands: List<List<Card>>, deck: List<Card>, seed: Long = 0, lives: Int = livesOption.default): SpoonsState {
        val contenders = Contenders(hands.size)
        val piles = buildMap {
            for (seat in contenders.seats) {
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(passed(seat), Pile(emptyList(), Faces.DOWN, "Passed", place = PilePlace.InMiddle))
            }
            put(Spoons.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(discards, Pile(emptyList(), Faces.DOWN, "Discards"))
        }

        return SpoonsState(Table(piles), contenders, seed, dealer = contenders.seats.last(), spooned = emptyList(), lives)
    }

    override fun table(state: SpoonsState) = state.table

    override fun notice(state: SpoonsState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.roundOver -> Notice(if (state.loser in state.stillIn) "has no spoon" else "has no spoon and is out", state.loser)
        else -> state.spooned.lastOrNull()?.let { Notice("grabs a spoon!", it) }
    }

    override fun facts(state: SpoonsState, seat: Seat): List<Fact> {
        val lost = if (state.lives == 1) emptyList() else state.lost.map { (loser, rounds) -> if (rounds == state.lives) Fact("Out", seats = setOf(loser)) else Fact("Lost", "$rounds of ${state.lives}", setOf(loser)) }

        return listOf(Fact("Dealer", seats = setOf(state.dealer))) + lost
    }

    // A card is passed face down
    override fun showsAtOnce(move: Move, view: TableView) = (move as? Move.Play)?.word != "Pass"

    override fun view(state: SpoonsState, seat: Seat): TableView = super.view(state, seat).run {
        fun pile(id: PileId, spoons: Int, place: PilePlace = PilePlace.AtSeat, gaps: IntRange = IntRange.EMPTY) =
            PileView(id, label = "", PileLayout.ROW, List(spoons) { Spoon }, place, gaps.toSet(), kind = PieceKind.SPOON)

        val left = if (state.roundOver) 0 else state.stillIn.size - 1 - state.spooned.size
        val middle = pile(spoons, left, gaps = left until left + state.spooned.size)

        // Another's lies on the last card of its hand, so that nothing moves while others reach for theirs
        val grabbed = state.stillIn.map {
            val has = if (it in state.spooned) 1 else 0

            if (it == seat) pile(spoon(it), has, PilePlace.InMiddle) else pile(spoon(it), has, PilePlace.Over(hand(it)), gaps = 0 until state.table[hand(it)].size - 1)
        }

        copy(piles = piles + middle + grabbed, ask = if (state.canGrab(seat)) "Grab a spoon!" else "")
    }

    override fun choices(state: SpoonsState, seat: Seat): List<Choice<SpoonsState>> = when {
        seat !in state.stillIn && seat != state.loser -> emptyList()
        state.roundOver -> listOf(nextRound.together { state.withNextRoundDealt() })
        seat in state.spooned -> emptyList()
        // And nothing else, so that whatever other seats do meanwhile, its grab is never stale
        state.canGrab(seat) -> listOf(grab(seat).then(prompt = spoons) { state.withSpoonGrabbedBy(seat) })
        else -> state.cardMoves(seat)
    }

    override fun isStudied(state: SpoonsState) = true

    override fun outcome(state: SpoonsState): Outcome? = state.contenders.outcome

    // Nothing is said of one that lost no round
    override fun meritOf(score: String): Double? = null

    override val stats: Stats<SpoonsState> = Stats(
        count("First to a spoon") { seat -> starts { it.spooned.firstOrNull() == seat } },
        count("Got the last spoon") { seat -> this.seat == seat && isRoundOver },
        cardsPlayed("Cards passed"),
        rounds = Rounds("round") { isRoundOver },
    )

    private val Change<SpoonsState>.isRoundOver get() = starts { it.roundOver }

    private fun SpoonsState.canGrab(seat: Seat) = !roundOver && seat in stillIn && seat !in spooned && (spooned.isNotEmpty() || hasFourOfAKind(seat))

    private fun SpoonsState.hasFourOfAKind(seat: Seat) = isFourOfAKind(table[hand(seat)])

    internal fun isFourOfAKind(held: List<Card>): Boolean {
        val (jokers, real) = held.partition { it.isJoker }

        return jokers.size + (real.groupBy { it.rank }.values.maxOfOrNull { it.size } ?: 0) >= HAND
    }

    /** Other seats' moves change these only for a seat that had none, so they never make its tap stale. */
    private fun SpoonsState.cardMoves(seat: Seat): List<Choice<SpoonsState>> {
        val cards = table[hand(seat)]
        val source = if (seat == dealer) deck else passed(seat)

        return when {
            cards.size > HAND -> cards.indices.map { at -> Move.Play(hand(seat), listOf(at), passesTo(seat), word = "Pass").then { moving(hand(seat), at, passesTo(seat)) } }
            // The bottom card is the one passed first, so no card lies under newer ones for good
            table[source].isNotEmpty() -> listOf(Move.Flip(source, hand(seat)).then { moving(source, 0, hand(seat)) })
            else -> emptyList()
        }
    }

    private fun SpoonsState.following(seat: Seat) = stillIn.inTurnAfter(seat).first()

    private fun SpoonsState.passesTo(seat: Seat): PileId = following(seat).let { if (it == dealer) discards else passed(it) }

    /** A deck that runs out is made again of the discards. */
    private fun SpoonsState.moving(from: PileId, position: Int, to: PileId): SpoonsState {
        val moved = table.move(from, listOf(position), to)

        return copy(table = if (moved[deck].isEmpty()) moved.moveAll(discards, deck) else moved)
    }

    private fun SpoonsState.withSpoonGrabbedBy(seat: Seat): SpoonsState {
        val grabbed = copy(spooned = spooned + seat)
        val loser = (stillIn - grabbed.spooned.toSet()).singleOrNull() ?: return grabbed
        val rounds = (lost[loser] ?: 0) + 1

        return grabbed.copy(loser = loser, lost = lost + (loser to rounds), contenders = if (rounds == lives) contenders.without(setOf(loser)) else contenders)
    }

    private fun SpoonsState.withNextRoundDealt(): SpoonsState {
        val (shuffled, next) = table.gathered(deck).shuffled(deck, seed)

        return copy(table = shuffled.dealt(deck, stillIn.map(::hand), HAND), seed = next, dealer = following(dealer), spooned = emptyList(), loser = null)
    }
}
