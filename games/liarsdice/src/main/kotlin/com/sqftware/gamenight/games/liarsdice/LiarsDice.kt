package com.sqftware.gamenight.games.liarsdice

import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Chosen
import com.sqftware.gamenight.table.Contenders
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
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** The dice are shown once a bid is called: the [losers] lose one each, for the reason [said]. */
data class Reveal(val losers: Set<Seat>, val said: Notice)

data class LiarsDiceState(
    val dice: Map<Seat, List<Die>>,
    val contenders: Contenders,
    /** Feeds each round's roll and moves on with every use, so a replay rolls the same dice. */
    val seed: Long,
    /** Who bids or calls next, or once the dice are shown, who rolls them again. */
    val turn: Seat,
    val rules: Rules,
    /** None until the dice are first rolled. */
    val rounds: Int,
    /** This round's, each higher than the one before. */
    val bids: List<Pair<Seat, Bid>> = emptyList(),
    val reveal: Reveal? = null,
) {
    val inPlay: Int get() = dice.values.sumOf { it.size }

    val lastBid: Bid? get() = bids.lastOrNull()?.second
}

/**
 * Liar's Dice: everyone rolls in secret, then bids in turn on how many dice of a face there are in all. Each bid is higher
 * than the last, until someone calls it a lie. Whoever is wrong loses a die, and the last seat with any wins.
 */
object LiarsDice : Game<LiarsDiceState> {
    val diceOption = RuleOption.Pick("liarsdice.dice", "Dice each", choices = listOf(3, 4, 5, 6), default = 5)
    val wildOption = RuleOption.Switch("liarsdice.wild", "1s are wild", default = true)
    val onesOption = RuleOption.Switch("liarsdice.ones", "Bids on 1s", default = false, onlyWith = Chosen(wildOption) { it })
    val spotOnOption = RuleOption.Switch("liarsdice.spoton", "Bids can be called spot on", default = false)

    override val name = "Liar's Dice"
    override val players = 2..6
    override val options = listOf(diceOption, wildOption, onesOption, spotOnOption)
    override val category = GameCategory.DICE
    override val inPlay = MidGame(25, deal = 1)
    override val hasHands = true

    internal val liar = Move.Say("Liar!")
    internal val spotOn = Move.Say("Spot on")
    internal val roll = Move.Say("Roll the dice")

    private const val WILD = 1

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the last player with any dice.",
        "Everyone rolls ${numeral(rules[diceOption])} dice, and you see only your own. Take turns bidding on how many dice of one number there are among everyone's, such as four 5s.",
        "Each bid has to be higher than the last: more dice of any number, or just as many of a higher number.",
        "1s are wild: they count as whatever number is bid${if (rules[onesOption]) "" else ", so nobody bids on 1s"}.".takeIf { rules[wildOption] },
        (
            "You can bid on 1s too. Half as many of them, rounded up, beat a bid on another number. " +
                "To go back, bid more than twice as many. A round can't start with a bid on 1s, unless it's from a player with one die left."
            ).takeIf { rules[wildOption] && rules[onesOption] },
        "If you don't believe the last bid, call its player a liar instead of bidding. Everyone's dice are shown. If there are fewer than were bid, the bidder loses a die. " +
            "If there are as many or more, you do.",
        "Or call the bid spot on. If there are exactly as many as were bid, everyone else loses a die. If not, you do.".takeIf { rules[spotOnOption] },
        "Whoever loses a die rolls everyone's again and bids first.${if (rules[spotOnOption]) " So does whoever was right to call a bid spot on." else ""}",
    )

    fun dice(seat: Seat) = PileId("dice", seat)

    val bidOn = PileId("bid")

    override fun start(players: Int, rules: Rules, seed: Long): LiarsDiceState {
        val random = Random(seed)
        val unrolled = List(players) { List(rules[diceOption]) { Die(Die.faces.first) } }

        return round(unrolled, rounds = 0, rules, random.nextLong(), first = seats(players).random(random))
    }

    /** A round from dice as given, for [start] and for tests that need to know every one. */
    internal fun round(dice: List<List<Die>>, rounds: Int, rules: Rules = Rules.DEFAULT, seed: Long = 0, first: Seat = Seat(0)) =
        LiarsDiceState(seats(dice.size).associateWith { dice[it.index] }, Contenders(dice.size), seed, first, rules, rounds)

    override fun choices(state: LiarsDiceState, seat: Seat): List<Choice<LiarsDiceState>> = when {
        seat != state.turn -> emptyList()
        state.reveal != null -> listOf(roll.then { state.rolled() })
        state.lastBid == null -> state.higherBids()
        else -> state.calls() + state.higherBids()
    }

    /** The first roll, so that it is seen to happen as any other is. */
    override fun onward(state: LiarsDiceState): LiarsDiceState? = if (state.rounds == 0) state.rolled() else null

    override fun outcome(state: LiarsDiceState): Outcome? = state.contenders.outcome

    override val stats: Stats<LiarsDiceState> = Stats(
        count("Lies told") { seat -> bids(seat)?.let { after.there < it.count } },
        count("Caught lying") { seat -> isCalled && move == liar && before.bids.last().first == seat && after.isLosing(seat) },
        count("Right calls") { seat -> isCalled && this.seat == seat && !after.isLosing(seat) },
        count("Wrong calls") { seat -> isCalled && this.seat == seat && after.isLosing(seat) },
        most("Highest bid") { seat -> bids(seat)?.count },
        rounds = Rounds("round", label = "Dice after each round", points = { state -> state.dice.entries.associate { (seat, dice) -> setOf(seat) to dice.size - if (state.isLosing(seat)) 1 else 0 } }) { isCalled },
    )

    private val Change<LiarsDiceState>.isCalled get() = starts { it.reveal != null }

    private fun Change<LiarsDiceState>.bids(seat: Seat): Bid? = after.lastBid.takeIf { this.seat == seat && after.bids.size > before.bids.size }

    /** Whether [seat] is about to lose a die, as the next are rolled. */
    private fun LiarsDiceState.isLosing(seat: Seat) = seat in reveal?.losers.orEmpty()

    /** How many dice there are of those bid on. */
    private val LiarsDiceState.there: Int get() = dice.values.flatten().count { counts(it) }

    override fun view(state: LiarsDiceState, seat: Seat): TableView {
        val shown = state.reveal != null
        val held = state.dice.filterValues { it.isNotEmpty() }.map { (owner, dice) ->
            val faded = dice.indices.filterTo(mutableSetOf()) { shown && !state.counts(dice[it]) }

            val seen = shown || owner == seat && state.rounds > 0

            PileView(dice(owner), "", PileLayout.ROW, dice.map { die -> die.takeIf { seen } }, kind = PieceKind.DIE, faded = faded, rolls = dice.map { state.rounds })
        }
        val lastBid = PileView(bidOn, "Bid", PileLayout.STACK, state.lastBid?.let { bid -> List(bid.count) { Die(checkNotNull(bid.face)) } }.orEmpty(), kind = PieceKind.DIE)
        val facts = listOfNotNull(Fact("Dice in play:", "${state.inPlay}"), Fact("1s are wild").takeIf { state.wild }) + state.bids.toMap().map { (bidder, bid) -> Fact(bid.said, seats = setOf(bidder)) }

        // What the last call came to is the last word too: who won shows in how the game ended
        return TableView(held + lastBid, state.reveal?.said ?: state.said(), facts)
    }

    private fun LiarsDiceState.said(): Notice = bids.lastOrNull()?.let { (bidder, bid) -> Notice("bids ${bid.said}", bidder) } ?: Notice("bids first", turn)

    internal fun bidding(bid: Bid) = Move.Say("Bid ${bid.said}", bid = bid)

    private val LiarsDiceState.wild get() = rules[wildOption]

    private fun LiarsDiceState.calls(): List<Choice<LiarsDiceState>> {
        val asLie = liar.then { called(turn, asSpotOn = false) }
        val asSpotOn = LiarsDice.spotOn.then { called(turn, asSpotOn = true) }

        return listOfNotNull(asLie, asSpotOn.takeIf { rules[spotOnOption] })
    }

    /**
     * From the lowest. There are half as many wild dice as of any other face, with those counted in, so a bid on them ranks
     * as one on twice as many, above every other face.
     */
    private fun LiarsDiceState.higherBids(): List<Choice<LiarsDiceState>> {
        fun isWild(bid: Bid) = wild && bid.face == WILD

        val mayBidWild = rules[onesOption] && (lastBid != null || dice.getValue(turn).size == 1)
        val all = (1..inPlay).flatMap { count -> Die.faces.map { Bid(count, it) } }
            .filter { mayBidWild || !isWild(it) }
            .sortedWith(compareBy({ if (isWild(it)) it.count * 2 else it.count }, { isWild(it) }, { it.face }))

        return all.drop(all.indexOf(lastBid) + 1).map { bid ->
            bidding(bid).then { copy(bids = bids + (turn to bid), turn = contenders.stillIn.inTurnAfter(turn).first()) }
        }
    }

    /** Whether [die] is one of those bid on. */
    private fun LiarsDiceState.counts(die: Die): Boolean = die.face == lastBid?.face || wild && die.face == WILD

    private fun LiarsDiceState.called(caller: Seat, asSpotOn: Boolean): LiarsDiceState {
        val (bidder, bid) = bids.last()
        val right = if (asSpotOn) there == bid.count else there < bid.count

        val losers = when {
            !right -> setOf(caller)
            asSpotOn -> contenders.stillIn - caller
            else -> setOf(bidder)
        }
        val out = losers.filterTo(mutableSetOf()) { dice.getValue(it).size == 1 }
        val left = contenders.without(out)
        val first = if (right && asSpotOn) caller else losers.single()

        val said = when (first) {
            !in losers -> Notice("is spot on! Everyone else loses a die", first)
            else -> Notice("${if (first in out) "is out" else "loses a die"}: there ${if (there == 1) "is" else "are"} ${counted(there, checkNotNull(bid.face))}", first)
        }

        return copy(contenders = left, turn = if (first in out) left.stillIn.inTurnAfter(first).first() else first, reveal = Reveal(losers, said))
    }

    /** A new round, with everyone's dice rolled but for those lost in the last. */
    private fun LiarsDiceState.rolled(): LiarsDiceState {
        val random = Random(seed)
        val lost = reveal?.losers.orEmpty()
        val rolled = dice.mapValues { (seat, held) -> held.drop(if (seat in lost) 1 else 0).map { Die(Die.faces.random(random)) } }

        return copy(dice = rolled, seed = random.nextLong(), bids = emptyList(), reveal = null, rounds = rounds + 1)
    }

    private val Bid.said get() = counted(count, checkNotNull(face))

    private fun counted(count: Int, face: Int) = "${numeral(count)} $face${if (count == 1) "" else "s"}"

    private val ones = "no one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(" ")

    /** In words, since beside the number on the dice a figure would be read as part of it. No table has forty dice. */
    private fun numeral(count: Int): String = ones.getOrNull(count) ?: (listOf("twenty", "thirty")[count / 10 - 2] + if (count % 10 == 0) "" else "-${ones[count % 10]}")
}
