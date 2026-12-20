package com.sqftware.gamenight.games.bunco

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random

data class BuncoState(
    /** Feeds each roll and moves on with every use, so a replay rolls the same. */
    val seed: Long,
    val turn: Seat,
    val said: Notice,
    /** Each seat's points in this round. */
    val points: Scores,
    /** What each seat has rolled in the whole game, and its buncos, which settle a tie. */
    val total: List<Int>,
    val buncos: List<Int>,
    /** Who won each round so far. */
    val won: List<Seat> = emptyList(),
    /** Whoever rolled the last Bunco, who holds the fuzzy die until somebody else rolls one. */
    val fuzzy: Seat? = null,
    val dice: List<Int> = listOf(6, 5, 4),
    /** In this game. */
    val rolls: Int = 0,
    /** Rolled in this turn. */
    val turnPoints: Int = 0,
    /** Whether the dice are in the air, and yet to come to anything. */
    val isRolling: Boolean = false,
) {
    val round: Int get() = won.size + 1

    val isBunco: Boolean get() = dice.all { it == round }

    val isBaby: Boolean get() = !isBunco && dice.distinct().size == 1

    /** Whether whoever's turn it is has reached 21, and is to ring the bell. */
    val isWon: Boolean get() = points.getValue(setOf(turn)) >= Bunco.TARGET

    /** The rounds each seat has won. */
    val wins: Scores get() = seats(points.size).associate { seat -> setOf(seat) to won.count { it == seat } }
}

/** Bunco, as one table plays it: six rounds, each for one number, in which seats roll three dice in turn for as long as they roll it, until one reaches 21 and rings the bell. */
object Bunco : Game<BuncoState> {
    override val name = "Bunco"
    override val players = 2..4
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.DICE
    override val inPlay = MidGame(50)
    override val hasHands = false
    override val isPassedAround = true
    override val hasChoices = false

    val dice = PileId("dice")

    internal val roll = Move.Roll(dice)
    internal val bell = Move.Say("Ring the bell")

    internal const val ROUNDS = 6
    internal const val TARGET = 21
    private const val BABY = 5

    override fun howToPlay(rules: Rules) = paragraphs(
        "Win the most of six rounds. In round 1 you roll for 1s, in round 2 for 2s, and so on up to 6s.",
        "On your turn, roll the three dice. Each die showing the round's number scores a point, and you roll again for as long as you score. When a roll scores nothing, the dice go to the next player.",
        "Three of the round's number is a Bunco, worth $TARGET points, and you take the fuzzy die. Three of any other number is a baby bunco, worth $BABY.",
        "The first to $TARGET points wins the round, and rings the bell.",
        "The most rounds won wins the game. A tie goes to whoever rolled more Buncos, then more points.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): BuncoState {
        val random = Random(seed)
        val first = seats(players).random(random)
        val none = List(players) { 0 }

        return BuncoState(random.nextLong(), first, Notice("rolls first", first), points = seats(players).associate { setOf(it) to 0 }, total = none, buncos = none)
    }

    override fun choices(state: BuncoState, seat: Seat): List<Choice<BuncoState>> = when {
        seat != state.turn -> emptyList()
        state.isWon -> listOf(bell.then { state.rung() })
        else -> listOf(roll.then { state.rolled() })
    }

    /** A turn always starts with a roll, as no turn ends at 21 before its bell. */
    override fun premoves(state: BuncoState, seat: Seat): List<Premove> = if (seat == state.turn) emptyList() else listOf(Premove(roll))

    /** What a roll comes to, which nobody is to be told before the dice are still. */
    override fun onward(state: BuncoState): BuncoState? = if (state.isRolling) state.counted() else null

    override fun waitingOn(state: BuncoState, able: Set<Seat>) = if (state.isRolling) setOf(state.turn) else able

    override fun outcome(state: BuncoState): Outcome? = if (state.won.size < ROUNDS) null else placedByHighest(
        state.points.size,
        Tiebreaker("more Buncos") { state.buncos[it.index] },
        Tiebreaker("more points") { state.total[it.index] },
    ) { state.wins.getValue(setOf(it)) }

    override val stats: Stats<BuncoState> = Stats(
        atTheEnd("Buncos") { buncos[it.index] },
        count("Baby buncos") { seat -> before.turn == seat && before.isRolling && before.isBaby },
        most("Best turn") { seat -> before.turnPoints.takeIf { it > 0 && before.turn == seat && after.turn != seat } },
        atTheEnd("Points") { total[it.index] },
        rounds = Rounds("round", label = "Wins after each round", points = BuncoState::wins) { after.won.size > before.won.size },
    )

    override fun view(state: BuncoState, seat: Seat): TableView {
        // Until this turn scores, the dice lie as the last turn or round left them
        val faded = when {
            state.isRolling || state.isBaby && state.turnPoints > 0 -> emptySet()
            state.turnPoints == 0 -> state.dice.indices.toSet()
            else -> state.dice.indices.filter { state.dice[it] != state.round }.toSet()
        }
        val pile = PileView(dice, "", PileLayout.ROW, state.dice.map(::Die), kind = PieceKind.DIE, faded = faded, rolls = state.dice.map { state.rolls }, tally = if (state.turnPoints > 0) "+${state.turnPoints}" else "")
        val outcome = outcome(state)

        val round = listOf(Fact("Round", "${state.round} of $ROUNDS"), Fact("Rolling for", "${state.round}s")) + state.points.facts("Points")
        val fuzzy = listOfNotNull(state.fuzzy?.let { Fact("Fuzzy die", seats = setOf(it)) })
        val facts = state.wins.facts("Wins") + (if (outcome == null) round else emptyList()) + fuzzy

        // The last bell rings with the last word
        return TableView(listOf(pile), outcome?.lastWord()?.copy(sound = Sound.TIME_UP) ?: state.said, facts, holdsTaps = false)
    }

    private fun BuncoState.rolled(): BuncoState {
        val random = Random(seed)

        return copy(seed = random.nextLong(), dice = List(3) { Die.faces.random(random) }, rolls = rolls + 1, isRolling = true, said = Notice("is rolling", turn))
    }

    private fun BuncoState.counted(): BuncoState {
        val matching = dice.count { it == round }
        val (scored, text) = when {
            isBunco -> TARGET to "rolls a BUNCO!"
            isBaby -> BABY to "rolls three ${dice.first()}s for a baby bunco"
            else -> matching to listOf("rolls no ${round}s", "rolls a $round", "rolls two ${round}s")[matching]
        }
        if (scored == 0) return copy(isRolling = false).passed(Notice(text, turn))

        val reached = points.getValue(setOf(turn)) + scored

        return copy(
            points = points.adding { if (turn in it) scored else 0 },
            total = total.with(turn, total[turn.index] + scored),
            buncos = if (isBunco) buncos.with(turn, buncos[turn.index] + 1) else buncos,
            fuzzy = if (isBunco) turn else fuzzy,
            turnPoints = turnPoints + scored,
            isRolling = false,
            said = Notice(if (reached >= TARGET && !isBunco) "$text and reaches $reached" else text, turn, Sound.CHEER.takeIf { isBunco }),
        )
    }

    private fun BuncoState.rung(): BuncoState = copy(won = won + turn, points = points.mapValues { 0 }).passed(Notice("wins round $round and rings the bell", turn, Sound.TIME_UP))

    private fun BuncoState.passed(said: Notice) = copy(turn = Seat((turn.index + 1) % points.size), turnPoints = 0, said = said)
}
