package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import kotlin.math.max
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** Risk: conquer the world, one roll of the dice at a time. */
object Risk : Game<RiskState> {
    val thirty = RuleOption.Switch("risk.thirty", "30 territories win", default = false)
    val rising = RuleOption.Switch("risk.rising", "Sets rise in value", default = true)
    val anywhere = RuleOption.Switch("risk.anywhere", "Fortify any distance", default = true)
    val defense = RuleOption.Switch("risk.defense", "Defender picks dice", default = false)
    val claim = RuleOption.Switch("risk.claim", "Claim territories in turn", default = false)
    val fortieth = RuleOption.Switch("risk.fortieth", "40th Anniversary map", default = false)

    override val name = "Risk"
    override val wire = 50
    override val players = 2..6
    override val options = listOf(thirty, rising, anywhere, defense, claim, fortieth)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(50)
    override val hasHands = true

    override fun howToPlay(rules: Rules) = paragraphs(
        if (rules[thirty]) "Conquer the world. The first to hold 30 of its 42 territories wins." else "Conquer the world. The last player with any territory wins.",
        "${if (rules[claim]) "Take turns claiming a territory until they're all taken." else "The territories are dealt out."} Then everyone places the rest of their armies on their own.",
        "Your turn starts with new armies: one for every three territories you hold, but at least three, and more for each whole continent. Tap your territories to place them.",
        "Then attack as often as you like. Tap a territory of yours with two or more armies, and one it borders or has a line to.${if (rules[fortieth]) " As on the 40th Anniversary map, East Africa and the Middle East don't border each other." else ""} You roll up to three dice, or fewer if you tap them first, and the defender up to two.${if (rules[defense]) " They pick how many after seeing yours." else ""} Your highest is compared with theirs, then the next highest. Each time the lower one loses an army, and you lose ties. Blitz keeps rolling until you win or are down to three armies.",
        "When you take a territory, at least as many armies move in as you rolled dice. One always stays behind.",
        "Last, you can fortify: move armies once to ${if (rules[anywhere]) "any territory you can get to through your own" else "a territory of yours next to them"}. If you took a territory this turn, you get a card.",
        "At the start of your turn, you can trade in three cards that are alike or all different for armies. A wild card can be anything. ${if (rules[rising]) "Each set anyone trades in is worth more than the last." else "Three infantry are worth 4, three cavalry 6, three artillery 8, and one of each 10."} If you hold a territory they show, two more armies go there. With five cards, you have to trade.",
        "When you take a player's last territory, they're out and you get their cards. If you then have six or more, you trade right away. With two players, a neutral army that never attacks is in your way.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): RiskState {
        val random = Random(seed)
        val first = seats(players).random(random)
        val shares = max(players, 3)
        val dealt = if (rules[claim]) emptyList() else Territory.entries.shuffled(random)
        // From whoever goes last, to make up for it
        val owners = (seats(players) - first).inTurnAfter(first).reversed() + first
        val deal = dealt.mapIndexed { index, territory -> territory to (owners.getOrNull(index % shares)?.let { Army(it) } ?: neutral(index / shares)) }
        val each = if (players == 2) 40 else 50 - 5 * players

        return RiskState(
            rules,
            emptyMap(),
            seats(players).map { seat -> Reserve(each - deal.count { (_, army) -> army.owner == seat }) },
            (Territory.entries.map(::RiskCard) + List(2) { RiskCard() }).shuffled(random),
            turn = first,
            seed = random.nextLong(),
            deal = deal,
        )
    }

    override fun choices(state: RiskState, seat: Seat): List<Choice<RiskState>> = state.choices(seat)

    override fun onward(state: RiskState): RiskState? = state.battle?.let { state.fought(it.blitz) } ?: state.dealtOn()

    /** Each army is dealt as fast as Mancala sows a stone, and the last stays lit as long as the others. Dice take most of it to lie still. */
    override fun pause(state: RiskState) = when {
        state.deal.isNotEmpty() -> 350.milliseconds * if (state.armies.size < state.deal.size) 1 else LIT
        (state.phase as? Phase.Rolled)?.blitz == 0 -> 900.milliseconds
        else -> 700.milliseconds
    }

    override fun waitingOn(state: RiskState, able: Set<Seat>) = if (state.phase is Phase.Rolled) setOf(state.defender ?: state.turn) else able

    override fun view(state: RiskState, seat: Seat): TableView = state.seenBy(seat)

    override fun outcome(state: RiskState): Outcome? = state.outcome

    override val stats: Stats<RiskState> = Stats(
        count("Territories taken") { seat -> before.turn == seat && before.battle?.let { after.owner(it.route.to) == seat } == true },
        most("Most territories") { seat -> after.ownedBy(seat).size },
        sum("Armies killed") { seat -> killed(seat) },
        sum("Armies lost") { seat -> lost(seat) },
        count("Sets traded") { seat -> this.seat == seat && after.sets > before.sets },
        rounds = Rounds("turn", label = "Territories after each turn", points = { state -> state.contenders.seats.associate { setOf(it) to state.ownedBy(it).size } }) {
            before.phase !is Phase.Setup && after.turn != before.turn || starts { it.outcome != null }
        },
    )

    /** The armies that [owner], or nobody, has just lost in battle. */
    private fun Change<RiskState>.lost(owner: Seat?): Int {
        fun RiskState.armiesOf(owner: Seat?) = armies.values.sumOf { if (it.owner == owner) it.count else 0 }

        return if (before.battle == null) 0 else before.armiesOf(owner) - after.armiesOf(owner)
    }

    private fun Change<RiskState>.killed(seat: Seat): Int {
        val defender = before.battle?.let { before.owner(it.route.to) }

        return when (seat) {
            before.turn -> lost(defender)
            defender -> lost(before.turn)
            else -> 0
        }
    }
}
