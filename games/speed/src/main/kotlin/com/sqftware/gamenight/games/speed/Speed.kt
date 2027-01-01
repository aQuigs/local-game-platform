package com.sqftware.gamenight.games.speed

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Race
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class SpeedState(
    val table: Table,
    /** Feeds each shuffle of a new reserve and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    val rules: Rules,
    /** The seats that have asked for new middle cards, while neither can do anything else. */
    val asked: Set<Seat> = emptySet(),
)

/**
 * Speed: two seats play at once, each card one rank above or below either of the two in the middle, and draw back up to
 * five. The first seat with no cards wins.
 */
object Speed : CardGame<SpeedState> {
    val sameRank = RuleOption.Switch("speed.sameRank", "Play the same rank too", default = false)
    val acesOnKings = RuleOption.Switch("speed.acesOnKings", "Aces go next to kings", default = true)
    val jokers = RuleOption.Switch("speed.jokers", "Jokers are wild", default = false)

    override val name = "Speed"
    override val overview = "No turns, just two players throwing cards onto the same two piles, one up or one down, as fast as they can."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = SpeedState.serializer()
    override val players = 2..2
    override val options = listOf(sameRank, acesOnKings, jokers)
    override val inPlay get() = recorded
    override val glimpse = MidGame(2, deal = 5)
    override val hasHands = true
    override val takesTurns = false
    override val isReplayed = false

    internal const val HAND = 5
    private const val STOCK = 15
    private const val RESERVE = 5

    /** How far apart the two are with aces low. */
    private const val KING_TO_ACE = 12

    private val everyone = seats(2)

    val ask = Move.Say("Flip")

    override fun howToPlay(rules: Rules) = lessons(rules)

    fun hand(seat: Seat) = PileId("hand", seat)

    fun stock(seat: Seat) = PileId("stock", seat)

    val left = PileId("left")
    val right = PileId("right")
    val leftReserve = PileId("leftReserve")
    val rightReserve = PileId("rightReserve")

    private val reserves = mapOf(left to leftReserve, right to rightReserve)

    override fun start(players: Int, rules: Rules, seed: Long): SpeedState {
        val random = Random(seed)
        val cards = pack(jokers = rules[jokers]).shuffled(random).iterator()
        fun take(count: Int) = List(count) { cards.next() }

        return deal(
            hands = everyone.map { take(HAND) },
            stocks = everyone.map { take(if (rules[jokers]) STOCK + 1 else STOCK) },
            middle = listOf(take(1), take(1)),
            reserves = listOf(take(RESERVE), take(RESERVE)),
            rules,
            random.nextLong(),
        )
    }

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, stocks: List<List<Card>>, middle: List<List<Card>>, reserves: List<List<Card>>, rules: Rules = Rules.DEFAULT, seed: Long = 0): SpeedState {
        val piles = buildMap {
            for (seat in everyone) {
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(stock(seat), Pile(stocks[seat.index], Faces.DOWN, "Deck"))
            }
            put(leftReserve, Pile(reserves[0], Faces.DOWN, "Reserve"))
            put(left, Pile(middle[0], Faces.UP, "Left"))
            put(right, Pile(middle[1], Faces.UP, "Right"))
            put(rightReserve, Pile(reserves[1], Faces.DOWN, "Reserve"))
        }

        return SpeedState(Table(piles), seed, rules)
    }

    override fun table(state: SpeedState) = state.table

    override fun notice(state: SpeedState, seat: Seat) = outcome(state)?.lastWord() ?: if (state.isStuck) Notice("Nobody can play") else null

    override fun isStudied(state: SpeedState) = true

    override fun outcome(state: SpeedState): Outcome? = wonBy(setOfNotNull(state.winner))

    override val stats: Stats<SpeedState> = Stats(
        count("Cards played") { seat -> moveOf(seat) is Move.Play && after.table != before.table },
        count("Wrong plays") { seat -> moveOf(seat) is Move.Play && after.table == before.table },
        rounds = Rounds("flip") { before.asked.isNotEmpty() && after.asked.isEmpty() },
        race = Race("Cards left", points = { state -> everyone.associate { setOf(it) to state.table[hand(it)].size + state.table[stock(it)].size } }),
    )

    override fun choices(state: SpeedState, seat: Seat): List<Choice<SpeedState>> = when {
        state.isStuck -> listOf(ask.then { state.asking(seat) }).filter { seat !in state.asked }
        else -> state.plays(seat).map { state.trying(it) } + state.draws(seat)
    }

    /** Any card may be tried, so a seat with none that fits is still able to move, and nothing may tell it that it waits for the other. */
    override fun standIn(state: SpeedState, seat: Seat): Move? =
        if ((everyone - seat).any { state.canGoOn(it) }) null else state.draws(seat).firstOrNull()?.move ?: state.plays(seat).firstOrNull { state.fits(it) }

    private val SpeedState.winner: Seat? get() = everyone.firstOrNull { table[hand(it)].isEmpty() && table[stock(it)].isEmpty() }

    private fun SpeedState.draws(seat: Seat) = listOf(Move.Flip(stock(seat), hand(seat)).then { copy(table = table.moveTop(stock(seat), 1, hand(seat))) }).filter { mayDraw(seat) }

    private val SpeedState.isStuck get() = everyone.none { canGoOn(it) }

    private fun SpeedState.canGoOn(seat: Seat) = mayDraw(seat) || plays(seat).any { fits(it) }

    private fun SpeedState.mayDraw(seat: Seat) = table[hand(seat)].size < HAND && table[stock(seat)].isNotEmpty()

    /**
     * Any card may be tried on either pile. Were only those that fit offered, every card one seat played would change what
     * the other is offered, and so refuse a play already on its way.
     */
    private fun SpeedState.plays(seat: Seat) = table[hand(seat)].indices.flatMap { position -> reserves.keys.map { Move.Play(hand(seat), listOf(position), it) } }

    /** A card is played on the one that lies where it goes, whatever goes on beside it. */
    private fun SpeedState.trying(play: Move.Play) =
        play.then(prompt = table[play.to].last()) { if (fits(play)) copy(table = table.move(play.from, play.positions, play.to)) else this }

    private fun SpeedState.asking(seat: Seat) = if (asked.isEmpty()) copy(asked = setOf(seat)) else withNewMiddleCards()

    private fun SpeedState.fits(play: Move.Play) = rules.areNeighbors(table[play.from][play.positions.single()].rank, table[play.to].last().rank)

    internal fun Rules.areNeighbors(one: Rank, other: Rank): Boolean {
        if (Rank.JOKER in listOf(one, other)) {
            return true
        }

        return when (abs(one.aceLow - other.aceLow)) {
            0 -> this[sameRank]
            1 -> true
            KING_TO_ACE -> this[acesOnKings]
            else -> false
        }
    }

    /** A reserve that has run out is first made again from the middle pile beside it. */
    private fun SpeedState.withNewMiddleCards(): SpeedState {
        val random = Random(seed)
        val turned = reserves.toList().fold(table) { table, (middle, reserve) ->
            val stocked = if (table[reserve].isEmpty()) table.shuffle(middle, random).moveAll(middle, reserve) else table

            stocked.moveTop(reserve, 1, middle)
        }

        return copy(table = turned, seed = random.nextLong(), asked = emptySet())
    }
}
