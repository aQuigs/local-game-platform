package com.sqftware.gamenight.games.regicide

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.twoJokers
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Regicide: everyone together against the four jacks, then the queens, then the kings of a pack of cards, whose every suit has a power. */
object Regicide : CardGame<RegicideState> {
    override val name = "Regicide"
    override val overview = "Team up to defeat every jack, queen and king in the deck. Each suit has a power, but every enemy left standing hits back."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = RegicideState.serializer()
    override val players = 1..4
    override val isNiche = true
    override val options = emptyList<RuleOption<*>>()
    override val hasHands = true
    override val inPlay get() = recorded
    // Its attacks lie in a row at the foot of its board
    override val wire = 304

    override fun howToPlay(rules: Rules) = lessons()

    val castle = PileId("castle deck")
    val tavern = PileId("tavern deck")
    val enemy = PileId("enemy")
    val played = PileId("played")
    val discards = PileId("discard")

    /** Played alone, the Jesters are set aside, and turned down once used. */
    val jesters = PileId("jesters")
    val used = PileId("used jesters")

    val yielding = Move.Say("Yield")
    val refilling = Move.Say("Use a Jester", listOf(jesters))

    fun hand(seat: Seat) = PileId("hand", seat)

    /** The most cards that each of so many [players] holds. */
    internal fun held(players: Int) = 9 - players

    internal fun pack(players: Int): List<Card> = standardDeck() + when (players) {
        2 -> emptyList()
        3 -> twoJokers.take(1)
        else -> twoJokers
    }

    override fun start(players: Int, rules: Rules, seed: Long): RegicideState {
        val random = Random(seed)
        val (court, others) = pack(players).shuffled(random).partition { it.isEnemy }
        val (jesters, cards) = others.partition { it.isJoker && players == 1 }

        // The jacks come up first
        return laidOut(court.sortedByDescending { it.value }, cards, List(players) { emptyList() }, jesters, random.nextLong()).run { copy(table = table.dealt(tavern, seats.map(::hand), held(players))) }
    }

    /** With the top of [castle] turned up, where cards come from the end of each deck first. */
    internal fun laidOut(castle: List<Card>, tavern: List<Card>, hands: List<List<Card>>, jesters: List<Card> = emptyList(), seed: Long = 0): RegicideState {
        fun pile(id: PileId, cards: List<Card>, faces: Faces, label: String, layout: PileLayout = PileLayout.STACK) = id to PileOf(cards, faces, label, layout, places[id] ?: PilePlace.AtSeat)

        val piles = seats(hands.size).associate { pile(hand(it), hands[it.index], Faces.OWNER, "Hand", PileLayout.SPREAD) } + mapOf(
            pile(this.castle, castle.dropLast(1), Faces.DOWN, "Castle"),
            pile(enemy, castle.takeLast(1), Faces.UP, "Enemy"),
            pile(this.tavern, tavern, Faces.DOWN, "Tavern"),
            pile(discards, emptyList(), Faces.TOP, "Discards"),
            pile(played, emptyList(), Faces.UP, "Attacks", PileLayout.FAN),
        ) + if (hands.size > 1) emptyMap() else mapOf(
            pile(this.jesters, jesters, Faces.UP, "Jesters"),
            pile(used, emptyList(), Faces.DOWN, "Used Jesters"),
        )

        return RegicideState(TableOf(piles), seed)
    }

    override fun table(state: RegicideState): Table = state.table

    override fun notice(state: RegicideState, seat: Seat): Notice? = state.said

    override fun hasLowAces(state: RegicideState) = true

    override fun facts(state: RegicideState, seat: Seat): List<Fact> = if (state.isOver) listOf(Fact("Defeated", "${state.defeated} of $ENEMIES", state.seats.toSet())) else emptyList()

    override fun view(state: RegicideState, seat: Seat): TableView = super.view(state, seat).let { it.copy(piles = state.arranged(it.piles), ask = state.ask) }

    /** Of several cards discarded at once, only the last is seen on the pile. */
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play || move.to != discards || move.positions.size == 1

    override fun choices(state: RegicideState, seat: Seat): List<Choice<RegicideState>> = with(state) {
        if (seat != turn) return emptyList()

        when (stage) {
            Stage.ATTACK -> refills() + listOfNotNull(yielding.then { _ -> yielded() }.takeIf { mayYield }) + hand.attacks().map { positions ->
                val attack = Attack.of(positions.map(hand::get))

                if (hand[positions.first()].isJoker) Move.Play(hand(seat), positions, played, word = "Play the Jester").then { _ -> jesting(positions) }
                else Move.Play(hand(seat), positions, played, word = "Attack for ${damageOf(attack)}").then { _ -> attacking(positions, attack) }
            }
            Stage.DEFEND -> refills() + hand.covers(threat).map { positions ->
                Move.Play(hand(seat), positions, discards, word = "Discard ${positions.sumOf { hand[it].value }}").then { _ -> covering(positions) }
            }
            Stage.NAME -> seats.map { next -> Move.Point(next).then { named(next) } }
            else -> emptyList()
        }
    }

    private fun RegicideState.refills() = listOfNotNull(refilling.then { _ -> refilled() }.takeIf { mayRefill })

    override fun onward(state: RegicideState): RegicideState? = when (state.stage) {
        Stage.HEAL -> state.healed()
        Stage.DRAW -> state.drawn()
        Stage.STRIKE -> state.struck()
        Stage.DEFEATED -> state.swept()
        else -> null
    }

    override fun pause(state: RegicideState): Duration = when {
        state.stage != Stage.DEFEATED -> 800
        state.table[played].isNotEmpty() -> 1200
        else -> 500
    }.milliseconds

    /** Everyone wins or loses together. */
    override fun outcome(state: RegicideState): Outcome? = if (state.isOver) drawn(state.seats.size) else null

    override val stats: Stats<RegicideState> = Stats(
        sum("Damage dealt") { seat -> if (before.turn == seat && before.stage == Stage.STRIKE) added { it.damage } else 0 },
        sum("Damage taken") { seat -> if (moveOf(seat) is Move.Play && before.stage == Stage.DEFEND && after.stage != Stage.DEFEND) before.threat else 0 },
        count("Final blows") { seat -> before.turn == seat && defeats() },
        count("Defeated exactly") { seat -> before.turn == seat && defeats() && after.health == 0 },
        totals = listOf(Total("enemy defeated", "enemies defeated") { if (defeats()) 1 else 0 }),
    )

    private fun Change<RegicideState>.defeats() = before.stage == Stage.STRIKE && after.health <= 0
}
