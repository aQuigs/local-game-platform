package com.sqftware.gamenight.games.dicejiujitsu

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Resigning
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.fewest
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

/**
 * A seat's dice: the [hat] it throws from, the [graveyard] that goes into the hat once that is empty, and what it has [thrown] in this
 * bout, of which the last one counts. The [pick] lies in the hat until it is thrown.
 */
@Serializable
data class Side(val hat: List<Sort>, val graveyard: List<Sort> = emptyList(), val thrown: List<Thrown> = emptyList(), val pick: Sort? = null) {
    val size get() = hat.size + graveyard.size + thrown.size
}

/** What a bout has come to. */
@Serializable
sealed interface Step {
    /** The seats that are [due] another throw each need a die picked, as the two of a war do, which may surrender it where that is the rule. */
    @Serializable
    data class Picking(val due: Set<Seat>, val isWar: Boolean = false) : Step

    /** Every die is picked, and lies on the table a moment before it is thrown. */
    @Serializable
    data object Picked : Step

    @Serializable
    data object Rolling : Step

    /** In a square-off from a hat of nothing but card dice, its owner has thrown one. */
    @Serializable
    data object LastResort : Step

    /** Two dice have come to the ring, and are seen there a moment before one wins. */
    @Serializable
    data object Meeting : Step

    /** A die has won its meeting, and stands a moment before it meets the next. */
    @Serializable
    data object Standing : Step

    /** [by] has won the bout, and [beaten] is the last die it beat, if any. */
    @Serializable
    data class Won(val by: Seat, val beaten: Thrown? = null) : Step

    /** The winner picks which of those [among] its cards work on. */
    @Serializable
    data class Aiming(val among: List<Seat>) : Step

    /** The winner chooses which of two cards comes first. */
    @Serializable
    data object Ordering : Step

    /** By a jack, the winner takes one of the lowest of [dice], which come first. */
    @Serializable
    data class Taking(val dice: List<Thrown>) : Step

    /** By an ace, the winner swaps the hats or the graveyards. */
    @Serializable
    data object Swapping : Step

    /** By two aces, each of their seats [calls] what the first die [left] in the other's hat will show. */
    @Serializable
    data class Calling(val left: Map<Seat, List<Sort>>, val calls: Map<Seat, String> = emptyMap()) : Step {
        /** The next die of each seat that has one left. */
        val dice get() = left.filterValues { it.isNotEmpty() }.mapValues { it.value.first() }

        val isThrown get() = calls.size == dice.size

        /** Whose dice [seat], one of the two, calls. */
        fun other(seat: Seat) = left.keys.single { it != seat }
    }
}

@Serializable
data class DiceJiuJitsuState(
    val sides: Map<Seat, Side>,
    val rules: Rules,
    /** Feeds each throw and moves on with every use, so a replay throws the same. */
    val seed: Long,
    val step: Step = Step.Picking(sides.keys),
    /** The seats still in this bout, from the one whose die stands: the first two meet, and the one that loses drops out. */
    val order: List<Seat> = seats(sides.size),
    /** Whose die meets another first in a bout, a seat on each time. */
    val starter: Seat = Seat(0),
    /** The seats whose dice are in the ring, on its left and its right. */
    val ring: List<Seat?> = NOBODY,
    /** Those at war in this bout, whose card that wins it does nothing, each with the die it had when that began. */
    val warred: Map<Seat, Thrown> = emptyMap(),
    /** Those who give up the war that dice are being picked for, which nobody is told until all are. */
    val surrendered: Set<Seat> = emptySet(),
    /** The die that the first seat of [order] goes on with, where that is not its last, as after a war by house rule. */
    val standing: Thrown? = null,
    /** Whose hat both seats throw from, in the square-off of a queen. */
    val squareOff: Seat? = null,
    /** The seat that picks the next die of [loser] and then its own, by a king. */
    val king: Seat? = null,
    /** The seat that the cards of [winner] work on. */
    val loser: Seat? = null,
    /** The cards that [winner] has yet to see to. */
    val owed: List<String> = emptyList(),
    val winner: Seat? = null,
    val said: Notice? = null,
    /** Dice that a war's winner put out of the game, by house rule. */
    val executed: List<Sort> = emptyList(),
    val contenders: Contenders = Contenders(sides.size),
)

private val NOBODY = listOf(null, null)

/** Without the rest of a ring. */
private fun List<Seat?>.only(stays: (Seat) -> Boolean) = map { seat -> seat?.takeIf(stays) }

/**
 * Dice Jiu-Jitsu: seats with the same odd dice each pick one in secret, and throw them. From the starter's around the table, each die meets
 * the one that stands, and the last to stand wins the bout and its dice. Whoever has dice left when nobody else does wins the game.
 */
object DiceJiuJitsu : Game<DiceJiuJitsuState> {
    internal const val WINNING = 0
    internal const val FIRST = 1

    val diceOption = RuleOption.Pick("dicejiujitsu.dice", "Dice each", choices = listOf(10, 20), default = 20)
    val cardsOption = RuleOption.Switch("dicejiujitsu.cards", "Card dice in a queen's square-off", default = true)
    val executionOption = RuleOption.Switch("dicejiujitsu.execution", "War execution", default = false)
    val surrenderOption = RuleOption.Switch("dicejiujitsu.surrender", "War surrender", default = false)

    val everyoneOption = RuleOption.Switch("dicejiujitsu.everyone", "Everyone fights in a war", default = false)

    // With two, a war's winner has won the bout and meets nobody after it, as where everyone fights
    val goesOnOption = RuleOption.Pick(
        "dicejiujitsu.goesOn", "Die after a war", choices = listOf(WINNING, FIRST), default = WINNING,
        words = mapOf(WINNING to "The winning die", FIRST to "The original die"), least = mapOf(FIRST to 3),
        onlyWith = { !it[everyoneOption] },
    )

    override val name = "Dice Jiu-Jitsu"
    override val overview = "Everyone has a hat of the same odd dice, picks one in secret, and rolls it against the others. The higher roll takes the dice, until one player has them all."
    override val traits = Traits(Length.LONG, Difficulty.MODERATE)
    override val serializer = DiceJiuJitsuState.serializer()
    override val players = 2..6
    override val options = listOf(diceOption, cardsOption, executionOption, surrenderOption, everyoneOption, goesOnOption)
    override val category = GameCategory.DICE
    override val inPlay = MidGame(50)
    override val hasHands = true
    override val wire = 254

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    fun hand(seat: Seat) = PileId("hand", seat)

    fun graveyard(seat: Seat) = PileId("discard", seat)

    fun dice(seat: Seat) = PileId("dice", seat)

    /** What was thrown of a graveyard, by a jack. */
    val raised = PileId("drawn")

    val lost = PileId("lost")

    /** The ring in the middle of the table, where dice meet two at a time. With two players theirs face each other as they lie. */
    internal val corners = listOf(PileId("left"), PileId("right"))

    /** What the starter of a bout has in front of them. */
    internal val chip = Token(TokenSheet.FIRSTCHIP.picture(0), "chip of whoever goes first")

    /** Taking all that was thrown, wherever it lies. */
    internal fun collect(state: DiceJiuJitsuState) = with(state) {
        val home = sides.filter { (seat, side) -> side.thrown.size > if (seat in ring) 1 else 0 }.keys.map(::dice)

        Move.Say("Collect", home + corners.filterIndexed { at, _ -> ring[at] != null })
    }

    internal val swapHats = Move.Say("Swap hats")
    internal val swapGraveyards = Move.Say("Swap graveyards")
    internal val execute = Move.Say("Execute")
    internal val surrender = Move.Say("Surrender")

    override fun start(players: Int, rules: Rules, seed: Long): DiceJiuJitsuState {
        val hat = Sort.entries.flatMap { sort -> List(if (rules[diceOption] == 10) sort.ten else sort.twenty) { sort } }

        return DiceJiuJitsuState(seats(players).associateWith { Side(hat) }, rules, seed)
    }

    override fun choices(state: DiceJiuJitsuState, seat: Seat): List<Choice<DiceJiuJitsuState>> = with(state) {
        when (step) {
            is Step.Picking -> picks(seat)
            is Step.Calling -> calls(step, seat)
            is Step.Won -> if (seat == step.by) listOfNotNull(execution(seat), collect(this).then { collected(step) }) else emptyList()
            else -> if (seat == winner) effects(seat) else emptyList()
        }
    }

    override fun onward(state: DiceJiuJitsuState): DiceJiuJitsuState? = with(state) {
        when (step) {
            Step.Picked -> thrownAsPicked()
            Step.Rolling, Step.Standing -> goingOn()
            Step.Meeting -> judged()
            Step.LastResort -> afterLastResort()
            is Step.Calling -> if (step.isThrown) called(step) else null
            else -> null
        }
    }

    override fun outcome(state: DiceJiuJitsuState): Outcome? = state.contenders.outcome

    override val resigning = Resigning<DiceJiuJitsuState>(stillIn = { it.contenders.stillIn }, isTogether = true) { state, by ->
        state.copy(contenders = state.contenders.wonBy(by) { state.side(it).size })
    }

    override val stats: Stats<DiceJiuJitsuState> = Stats(
        count("Bouts won") { seat -> winsBout(seat) },
        count("Wars won") { seat -> winsBout(seat) && seat in before.warred },
        count("Won with a card") { seat -> winsBout(seat) && before.isPlain(seat) && before.counting(seat).isCard },
        most("Biggest haul") { seat -> if (winsBout(seat)) before.sides.values.sumOf { it.thrown.size } else null },
        // Dice on the table have yet to be won
        fewest("Fewest dice held") { seat -> if (after.sides.values.all { it.thrown.isEmpty() }) after.side(seat).size else null },
        rounds = Rounds("bout", label = "Dice after each bout", points = { state -> state.sides.entries.associate { (seat, side) -> setOf(seat) to side.size } }) {
            before.endsBout(move) || outcome(after) != null
        },
    )

    private fun DiceJiuJitsuState.endsBout(move: Move?) = move == execute || move == collect(this)

    private fun Change<DiceJiuJitsuState>.winsBout(seat: Seat) = before.endsBout(moveOf(seat))

    override fun pause(state: DiceJiuJitsuState) = when (state.step) {
        Step.Picked -> 400.milliseconds
        Step.Meeting, Step.Standing -> 500.milliseconds
        else -> super.pause(state)
    }

    // A picked die lies there as the view says, but only the host knows where a taken one goes, and whether a call is the last, which throws the dice
    override fun showsAtOnce(move: Move, view: TableView) = move is Move.Play && move.positions.all { it in view.pile(move.to)?.turned.orEmpty() }

    // The die for the next bout, set aside until this one is won, but not once it goes on, as to a war, or a card wins it, which changes what is picked from
    override fun premoves(state: DiceJiuJitsuState, seat: Seat): List<Premove> = with(state) {
        val next = when (step) {
            is Step.Picking -> takeIf { toPickFor(seat) == null }
            Step.Picked -> this
            Step.Rolling, Step.Standing, Step.Meeting -> return premoves(checkNotNull(onward(this)), seat)
            is Step.Won -> collected(step).takeIf { seat != step.by && it.step is Step.Picking }
            else -> null
        }
        // From the hat it sees, and the next bout throws from
        if (next == null || listOf(this, next).any { it.squareOff != null || it.king != null }) return emptyList()

        sortsFor(seat).indices.map { Premove(pick(seat, it)) }
    }

    override fun view(state: DiceJiuJitsuState, seat: Seat): TableView {
        val piles = state.sides.keys.flatMap { owner ->
            val buried = state.side(owner).graveyard.map { it.unthrown }
            // A die another picks from it in a square-off still lies there, for nobody to tell by what is left which it was, nor whether any was where one may surrender
            val left = state.side(owner).hat.size - if (state.ownPick(owner) != null && !state.maySurrender) 1 else 0

            listOf(
                if (owner == seat) state.rack(seat) else pile(hand(owner), "Hat", PileLayout.STACK, List(left) { null }),
                pile(graveyard(owner), "Graveyard", PileLayout.STACK, buried),
            ) + listOfNotNull(state.chipOf(owner), state.onTable(owner, seat))
        }
        val taking = (state.step as? Step.Taking)?.let { step -> pile(raised, "", PileLayout.SPREAD, step.dice.map { it.shown }).copy(rolls = step.dice.map { 1 }) }
        val out = pile(lost, "Out of play", PileLayout.ASIDE, state.executed.map { it.unthrown }).takeIf { state.rules[executionOption] }

        return TableView(
            piles + state.inRing() + listOfNotNull(taking, out),
            outcome(state)?.lastWord() ?: state.said,
            state.sides.map { (owner, side) -> if (side.size > 0) Fact("Dice", "${side.size}", setOf(owner)) else Fact("Out", seats = setOf(owner)) },
            // Their buttons come up where the one to collect was, or beside it, and a second tap there would choose for good. So would a tap on
            // a die, which throws it from a hat that may have just changed, as by a swap or a queen
            holdsTaps = when (state.step) {
                Step.Ordering, Step.Swapping, is Step.Aiming, is Step.Picking -> true
                is Step.Won -> choices(state, seat).size > 1
                else -> false
            },
        )
    }

    private fun pile(id: PileId, label: String, layout: PileLayout, dice: List<OddDie?>) = PileView(id, label, layout, dice, kind = PieceKind.DIE)

    /** What [seat] has to choose from: the dice of a hat, each sort once, or in calling the faces of a die. */
    private fun DiceJiuJitsuState.rack(seat: Seat): PileView {
        val die = (step as? Step.Calling)?.takeIf { seat in it.left }?.let { it.dice[it.other(seat)] }
        val hat = hatFor(seat)
        val sorts = sortsFor(seat)

        return if (die == null) {
            pile(hand(seat), "Hat", PileLayout.SPREAD, sorts.map { it.unthrown }).copy(counts = sorts.map { sort -> hat.count { it == sort } }, playsAtTouch = true)
        } else {
            pile(hand(seat), "", PileLayout.SPREAD, die.faces.map(die::showing))
        }
    }

    /** Where the chip lies while [owner] is the starter, which is seen to pass from one to the next. */
    private fun DiceJiuJitsuState.chipOf(owner: Seat) =
        PileView(PileId("chip", owner), "", PileLayout.STACK, listOfNotNull(chip.takeIf { owner == starter }), PilePlace.InMiddle, kind = PieceKind.TOKEN).takeIf { hasRing }

    /** What [owner] has thrown and is not in the ring, as [seat] sees it, where what it has lost by is dimmed, or else what no longer meets another. */
    private fun DiceJiuJitsuState.onTable(owner: Seat, seat: Seat): PileView {
        val (_, _, thrown, pick) = side(owner)
        val call = (step as? Step.Calling)?.takeIf { owner != seat && !it.isThrown }?.let { calling -> calling.dice[owner]?.let { die -> calling.calls[seat]?.let(die::showing) } }
        val picked = if (pick == null && owner !in surrendered) listOfNotNull(call) else listOf(pick?.showing("").takeIf { owner == seat || king == seat && owner == loser })
        val blank = if (toPickFor(seat) == owner && source(owner) == owner) sortsFor(seat).withIndex().associate { (at, sort) -> at to sort.showing("") } else emptyMap()
        val counts = if (thrown.isEmpty()) -1 else thrown.lastIndexOf(counting(owner))
        val away = counts.takeIf { owner in ring }
        val dice = thrown.filterIndexed { at, _ -> at != away }
        // A die that is picked lies in the last one's place at once
        val gap = away.takeIf { it != dice.size || picked.isEmpty() }
        val faded = when {
            owner !in order || away != null -> dice.indices.toSet()
            hasRing -> dice.indices.toSet() - counts
            else -> emptySet()
        }

        return pile(dice(owner), "", PileLayout.ROW, dice.map { it.shown } + picked).copy(
            place = PilePlace.InMiddle, rolls = thrown.map { 1 }, turned = blank, faded = faded,
            sources = if (hasRing) corners else emptyList(), gaps = setOfNotNull(gap),
        )
    }

    /** What is in each corner of the ring, which is seen to come from whoever threw it. */
    private fun DiceJiuJitsuState.inRing(): List<PileView> = if (!hasRing || step is Step.Taking) emptyList() else corners.zip(ring) { corner, fighter ->
        pile(corner, "", PileLayout.STACK, listOfNotNull(fighter).map { counting(it).shown }).copy(sources = sides.keys.sortedBy { it != fighter }.map(::dice))
    }

    private val DiceJiuJitsuState.hasRing get() = sides.size > 2

    private val Thrown.shown get() = sort.showing(face)

    /** The hat that [seat] picks from now, but for the die it has picked from it where that is its own. */
    private fun DiceJiuJitsuState.hatFor(seat: Seat) = side(source(toPickFor(seat) ?: seat)).hat.let { hat -> ownPick(seat)?.let { hat - it } ?: hat }

    /** The die [seat] has picked from its own hat, which a square-off partner's never is. */
    private fun DiceJiuJitsuState.ownPick(seat: Seat) = side(seat).pick?.takeIf { source(seat) == seat }

    /** Each sort of that hat once, in the order [seat] sees them, by which its moves name them. */
    private fun DiceJiuJitsuState.sortsFor(seat: Seat) = hatFor(seat).distinct().sorted()

    private fun pick(seat: Seat, at: Int, thrower: Seat = seat, word: String = "Throw") = Move.Play(hand(seat), listOf(at), dice(thrower), word = word)

    private fun DiceJiuJitsuState.side(seat: Seat) = sides.getValue(seat)

    private fun DiceJiuJitsuState.with(seat: Seat, change: Side.() -> Side) = copy(sides = sides + (seat to side(seat).change()))

    /** Whose hat [seat] throws from: in a square-off, that of its owner, for the two in it. */
    private fun DiceJiuJitsuState.source(seat: Seat) = squareOff?.takeIf { seat in order } ?: seat

    /** The die of [seat] that meets another: its last, but where another stands. */
    private fun DiceJiuJitsuState.counting(seat: Seat) = standing?.takeIf { seat == order.first() } ?: side(seat).thrown.last()

    /** Whom [seat], one of the first two of [order], meets now. */
    private fun DiceJiuJitsuState.facing(seat: Seat) = order.take(2).first { it != seat }

    /** Whether cards do what they do for [seat]: not in a square-off, nor once it has been at war in this bout. */
    private fun DiceJiuJitsuState.isPlain(seat: Seat) = squareOff == null && seat !in warred

    private val DiceJiuJitsuState.isUnderWay get() = sides.values.any { it.thrown.isNotEmpty() }

    private fun DiceJiuJitsuState.mayPick(sort: Sort) = squareOff == null || rules[cardsOption] || sort != Sort.CARDS

    /** With each of [dice] thrown from the hat of its seat. */
    private fun DiceJiuJitsuState.thrown(dice: List<Pair<Seat, Sort>>): Pair<DiceJiuJitsuState, List<Thrown>> {
        val random = Random(seed)
        val thrown = dice.map { (from, sort) -> Thrown(sort, sort.faces.random(random), from) }

        return copy(seed = random.nextLong()) to thrown
    }

    /** With these [dice] thrown by their seats. */
    private fun DiceJiuJitsuState.throwing(dice: Map<Seat, Sort>): DiceJiuJitsuState {
        val (next, thrown) = thrown(dice.map { (seat, sort) -> source(seat) to sort })

        return dice.keys.zip(thrown).fold(next.copy(standing = standing.takeIf { order.first() !in dice }, ring = ring.only { it !in dice })) { state, (seat, die) ->
            state.with(source(seat)) { copy(hat = hat - die.sort) }.with(seat) { copy(thrown = this.thrown + die, pick = null) }
        }
    }

    /** The seat that [seat] is to pick a die for, if any: by a king first the loser, and then itself. */
    private fun DiceJiuJitsuState.toPickFor(seat: Seat): Seat? {
        val left = (step as? Step.Picking)?.due.orEmpty().filterNot { hasPicked(it) }

        return if (king != null && seat == loser) null else listOfNotNull(loser.takeIf { king == seat }, seat).firstOrNull { it in left }
    }

    private fun DiceJiuJitsuState.picks(seat: Seat): List<Choice<DiceJiuJitsuState>> {
        val thrower = toPickFor(seat) ?: return emptyList()
        val sorts = sortsFor(seat)
        // Only a bout's first die from its own hat may be a premove, so any other is worded apart, as a slow line may skip what drops one
        val word = when {
            thrower != seat -> "Throw theirs"
            squareOff != null || isUnderWay -> "Throw again"
            else -> "Throw"
        }
        val picks = sorts.filter { mayPick(it) }.map { sort ->
            pick(seat, sorts.indexOf(sort), thrower, word).then {
                val picked = with(thrower) { copy(pick = sort) }

                if (thrower == seat) picked.pickedOnceAllAre() else picked.copy(said = Notice("now picks their own die", seat))
            }
        }

        if (!maySurrender) return picks

        return picks + surrender.then { copy(surrendered = surrendered + seat).pickedOnceAllAre() }
    }

    private val DiceJiuJitsuState.maySurrender get() = rules[surrenderOption] && (step as? Step.Picking)?.isWar == true

    private fun DiceJiuJitsuState.hasPicked(seat: Seat) = side(seat).pick != null || seat in surrendered

    private fun DiceJiuJitsuState.pickedOnceAllAre() = if ((step as Step.Picking).due.all { hasPicked(it) }) copy(step = Step.Picked) else this

    // A king sees the die it picked for the loser until it is thrown
    private fun DiceJiuJitsuState.thrownAsPicked(): DiceJiuJitsuState = copy(king = null).run {
        val picks = sides.mapNotNull { (seat, side) -> side.pick?.let { seat to it } }.toMap()
        val same = picks.values.distinct().singleOrNull()

        if (surrendered.containsAll(order)) {
            cleared().copy(said = Notice("Everyone surrendered, so all dice go back")).next()
        } else if (squareOff != null && picks.size > 1 && same != null && side(squareOff).hat.count { it == same } == 1) {
            with(squareOff) { copy(hat = hat - same, graveyard = graveyard + same) }.cleared().copy(said = Notice("Both picked the same die, so nobody gets it")).next()
        } else {
            throwing(picks).withoutSurrendered().copy(step = Step.Rolling)
        }
    }

    /** With those who surrendered out of the bout, for all to be told. */
    private fun DiceJiuJitsuState.withoutSurrendered(): DiceJiuJitsuState {
        if (surrendered.isEmpty()) return copy(said = null)
        val left = order - surrendered

        return copy(
            order = left, ring = ring.only { it in left }, warred = warred - surrendered, surrendered = emptySet(), standing = originalOf(left.first()).takeIf { left.size > 1 },
            said = surrendered.singleOrNull()?.let { Notice("surrenders", it) } ?: Notice("${surrendered.named} surrender"),
        )
    }

    /** Has each seat that is [due] one pick another die, from a hat that is filled again first if it has run out. */
    private fun DiceJiuJitsuState.picking(due: Set<Seat>, isWar: Boolean = false): DiceJiuJitsuState {
        val owners = due.map { source(it) }.distinct()
        val filled = owners.fold(this) { state, owner -> state.with(owner) { if (hat.isEmpty()) copy(hat = graveyard, graveyard = emptyList()) else this } }
        // Only to begin with can two seats have the same die to pick
        val out = owners.firstOrNull { owner -> filled.side(owner).hat.count { mayPick(it) } < if (isUnderWay) due.count { source(it) == owner } else 1 }

        return when {
            squareOff != null && filled.side(squareOff).hat.run { isNotEmpty() && all { it == Sort.CARDS } } ->
                filled.throwing(mapOf(squareOff to Sort.CARDS)).copy(step = Step.LastResort, said = Notice("has only card dice, and throws one", squareOff))
            out != null -> filled.met(facing(out), Notice("has too few dice left to throw", out))
            else -> filled.copy(step = Step.Picking(due, isWar))
        }
    }

    /** The next two of [order] meet, which with more than two at the table they do in the ring, unless all but one have surrendered. */
    private fun DiceJiuJitsuState.goingOn(): DiceJiuJitsuState {
        if (order.size == 1) return copy(step = Step.Won(order.single()))
        if (!hasRing) return judged()
        val (first, second) = order

        // Whichever is there already stays on its side
        return copy(step = Step.Meeting, ring = if (ring[1] == first || ring[0] == second) listOf(second, first) else listOf(first, second), said = null)
    }

    /** What the first two of [order] come to. */
    private fun DiceJiuJitsuState.judged(): DiceJiuJitsuState {
        val pair = order.take(2)
        val dice = pair.map { counting(it) }
        fun seatOf(die: Thrown) = pair[dice.indexOf(die)]
        // Or a war there looks like any other, thrown from a hat each
        val still = squareOff?.let { " Still from ${it.named}'s hat" }.orEmpty()

        return when (val verdict = verdict(dice[0], dice[1], squareOff != null)) {
            is Verdict.Won -> met(seatOf(verdict.die), Notice(verdict.why, seatOf(verdict.die)))
            is Verdict.Again -> copy(said = Notice(verdict.why + still, seatOf(verdict.die))).picking(setOf(seatOf(verdict.die)))
            is Verdict.War -> if (pair.all { isPlain(it) } && dice.all { it.isAce }) {
                copy(ring = NOBODY).calling(pair.associateWith { side(it).hat }, Notice("Two aces"))
            } else {
                copy(said = Notice(verdict.why + still)).atWar()
            }
        }
    }

    /** With a war of the first two of [order], which goes on from the same dice if it ties again. */
    private fun DiceJiuJitsuState.atWar(): DiceJiuJitsuState {
        if (rules[everyoneOption] && squareOff == null) allAtWar()?.let { return it }
        val pair = order.take(2)

        return copy(warred = pair.associateWith { counting(it) } + warred).picking(pair.toSet(), isWar = true)
    }

    /** By house rule, with a war of everyone in the bout, where only what they throw now counts, or null if nobody has a die left to throw. */
    private fun DiceJiuJitsuState.allAtWar(): DiceJiuJitsuState? {
        // Whoever surrendered one before this stays out
        val all = (setOf(starter) + contenders.stillIn.inTurnAfter(starter)).filter { warred.isEmpty() || it in warred }
        val able = all.filter { side(it).run { size > thrown.size } }
        val war = copy(order = able, standing = null, ring = ring.only { it in able }, warred = all.associateWith { counting(it) })

        return when (able.size) {
            0 -> null
            1 -> war.copy(step = Step.Won(able.single()), said = Notice("has the only die left to throw", able.single()))
            else -> war.picking(able.toSet(), isWar = true)
        }
    }

    /** The die that [seat] goes on with after a war, where that is the one it had when that began. */
    private fun DiceJiuJitsuState.originalOf(seat: Seat) = warred[seat].takeIf { rules[goesOnOption] == FIRST && !rules[everyoneOption] }

    /** With the meeting of the first two of [order] won [by] one, which stands to meet the next, or else has won the bout. */
    private fun DiceJiuJitsuState.met(by: Seat, said: Notice): DiceJiuJitsuState {
        val (first, second) = order
        val over = facing(by)
        // The second has met nobody else in this bout
        val stands = if (second in warred) originalOf(by).takeIf { order.size > 2 } else standing.takeIf { by == first }
        // One that goes on with another die takes back the one that won
        val stays = by.takeIf { stands == null || stands == counting(by) }
        val next = copy(order = order - over, standing = stands, ring = ring.only { it == stays }, said = said)

        return next.copy(step = if (next.order.size > 1) Step.Standing else Step.Won(by, counting(over)))
    }

    private fun DiceJiuJitsuState.collected(won: Step.Won): DiceJiuJitsuState {
        val (by, theirs) = won
        val mine = counting(by)
        val cards = listOfNotNull(mine, theirs).filter { it.face in setOf("J", "Q", "K") || it.isAce && theirs?.isCard == true }
        val losers = sides.filter { (seat, side) -> seat != by && side.thrown.isNotEmpty() }.keys
        val cleared = cleared(by)

        return if (isPlain(by) && mine.isCard) cleared.copy(owed = cards.map { it.face }, winner = by).aimed(losers.filter { cleared.side(it).size > 0 }) else cleared.next()
    }

    /** With the cards of [DiceJiuJitsuState.winner] to work on one of [losers], which it picks where there is more than one. */
    private fun DiceJiuJitsuState.aimed(losers: List<Seat>): DiceJiuJitsuState = if (owed.isEmpty() || losers.size < 2) {
        copy(loser = losers.singleOrNull()).next()
    } else {
        copy(step = Step.Aiming(losers), said = Notice("picks a player for the ${owed.joinToString(" and ") { ranks.getValue(it).word }}", winner))
    }

    /** By house rule, the winner of a war may put the others' dice from it out of the game, rather than take them. */
    private fun DiceJiuJitsuState.execution(by: Seat): Choice<DiceJiuJitsuState>? {
        val theirs = sides.values.flatMap { it.thrown }.filter { it.from != by }
        if (!rules[executionOption] || by !in warred || theirs.isEmpty()) return null

        return execute.then {
            val kept = sides.mapValues { (_, side) -> side.copy(thrown = side.thrown.filter { it.from == by }) }

            copy(sides = kept, executed = executed + theirs.map { it.sort }).cleared(by).next()
        }
    }

    /** With the table cleared: every die goes to the graveyard of the seat they were won [by], or else of whoever it came from. */
    private fun DiceJiuJitsuState.cleared(by: Seat? = null): DiceJiuJitsuState {
        val dice = sides.values.flatMap { it.thrown }

        return copy(
            sides = sides.mapValues { (seat, side) ->
                side.copy(graveyard = side.graveyard + dice.filter { (by ?: it.from) == seat }.map { it.sort }, thrown = emptyList(), pick = null)
            },
            squareOff = null,
            ring = NOBODY,
            warred = emptyMap(),
            surrendered = emptySet(),
            standing = null,
            said = null,
        )
    }

    /** With any seat that has no dice left out, the next card that the winner has to see to, or the next bout. */
    private fun DiceJiuJitsuState.next(): DiceJiuJitsuState {
        val left = contenders.without(contenders.stillIn.filter { side(it).size == 0 }.toSet())
        // A card works for and on seats still in: every loser may be out, or a swap or a queen's square-off that came first may have put one out
        val bothIn = winner in left.stillIn && loser in left.stillIn
        val now = copy(contenders = left, owed = owed.takeIf { bothIn }.orEmpty(), king = king.takeIf { bothIn })

        return now.run {
            when {
                outcome(this) != null -> this
                owed.isEmpty() -> bout()
                owed.size > 1 -> copy(step = Step.Ordering, said = Notice("chooses which card comes first", winner))
                else -> seenTo(owed.single())
            }
        }
    }

    /** The next bout, which starts with the next seat still in. */
    private fun DiceJiuJitsuState.bout(): DiceJiuJitsuState {
        val order = contenders.stillIn.inTurnAfter(starter)

        return copy(starter = order.first(), order = order).picking(order.toSet())
    }

    private fun DiceJiuJitsuState.seenTo(card: String): DiceJiuJitsuState {
        val by = checkNotNull(winner)
        val loser = checkNotNull(loser)
        val left = copy(owed = owed - card)

        return when (card) {
            "J" -> left.jack(by, loser)
            "Q" -> left.squareOffFrom(loser, by)
            "K" -> left.copy(king = by, said = Notice("picks ${loser.named}'s next die", by)).next()
            else -> left.copy(step = Step.Swapping, said = Notice("swaps hats or graveyards with ${loser.named}", by))
        }
    }

    private fun DiceJiuJitsuState.jack(by: Seat, loser: Seat): DiceJiuJitsuState {
        val (next, thrown) = thrown(side(loser).graveyard.map { loser to it })

        if (thrown.isEmpty()) {
            return copy(said = Notice("has an empty graveyard", loser)).next()
        }

        return next.copy(step = Step.Taking(thrown.sortedBy { it.number }), said = Notice("takes one of the lowest from ${loser.named}'s graveyard", by))
    }

    /** A square-off of [owner] and [rival] alone, from the hat and graveyard of [owner]. */
    private fun DiceJiuJitsuState.squareOffFrom(owner: Seat, rival: Seat): DiceJiuJitsuState {
        val pair = listOf(rival, owner)

        return with(owner) { copy(hat = hat + graveyard, graveyard = emptyList()) }
            .copy(squareOff = owner, order = pair, said = Notice("${pair.named} pick from ${owner.named}'s hat and graveyard"))
            .picking(pair.toSet())
    }

    /** A queen turns the square-off around, with all that was thrown before it still to be won. */
    private fun DiceJiuJitsuState.afterLastResort(): DiceJiuJitsuState {
        val owner = checkNotNull(squareOff)
        val last = side(owner).thrown.last()

        return if (last.face == "Q") {
            with(owner) { copy(graveyard = graveyard + last.sort, thrown = thrown.dropLast(1)) }.squareOffFrom(facing(owner), owner)
        } else {
            cleared().copy(said = Notice("did not throw a queen", owner)).next()
        }
    }

    private fun DiceJiuJitsuState.effects(seat: Seat): List<Choice<DiceJiuJitsuState>> = when (step) {
        is Step.Aiming -> step.among.map { target -> Move.Point(target).then { copy(loser = target, said = null).next() } }
        Step.Ordering -> owed.map { card -> Move.Say("${ranks.getValue(card).word.replaceFirstChar(Char::uppercase)} first").then { seenTo(card) } }
        Step.Swapping -> listOf(
            swapHats.then { swapped { copy(hat = it.hat) } },
            swapGraveyards.then { swapped { copy(graveyard = it.graveyard) } },
        )
        is Step.Taking -> step.dice.takeWhile { it.number == step.dice.first().number }.mapIndexed { at, (sort) ->
            Move.Play(raised, listOf(at), graveyard(seat), word = "Take").then {
                with(checkNotNull(loser)) { copy(graveyard = graveyard - sort) }.with(seat) { copy(graveyard = graveyard + sort) }.copy(said = null).next()
            }
        }
        else -> emptyList()
    }

    private fun DiceJiuJitsuState.swapped(change: Side.(other: Side) -> Side): DiceJiuJitsuState {
        val pair = listOf(checkNotNull(winner), checkNotNull(loser))

        return copy(sides = sides + pair.zip(pair.reversed()) { seat, other -> seat to side(seat).change(side(other)) }, said = null).next()
    }

    private fun DiceJiuJitsuState.calls(step: Step.Calling, seat: Seat): List<Choice<DiceJiuJitsuState>> {
        if (seat !in step.left || seat in step.calls) return emptyList()
        val other = step.other(seat)
        val die = step.dice[other] ?: return emptyList()

        return die.faces.mapIndexed { at, face ->
            Move.Play(hand(seat), listOf(at), dice(other), word = "Call").then {
                val called = step.copy(calls = step.calls + (seat to face))

                if (called.isThrown) throwing(step.dice).copy(step = called, said = null) else copy(step = called)
            }
        }
    }

    /** Dice that were called right change hands, and the others go back in their hats. */
    private fun DiceJiuJitsuState.called(step: Step.Calling): DiceJiuJitsuState {
        val right = step.dice.keys.filter { side(it).thrown.last().face == step.calls[step.other(it)] }
        val given = step.dice.entries.fold(this) { state, (seat, sort) ->
            val back = state.with(seat) { copy(thrown = thrown.dropLast(1)) }

            if (seat in right) back.with(step.other(seat)) { copy(graveyard = graveyard + sort) } else back.with(seat) { copy(hat = hat + sort) }
        }
        val said = when (right.size) {
            0 -> Notice("Nobody called it")
            1 -> Notice("called it and keeps the die", step.other(right.single()))
            else -> Notice("Both called it and keep the dice")
        }

        return given.calling(step.left.mapValues { it.value.drop(1) }, said)
    }

    private fun DiceJiuJitsuState.calling(left: Map<Seat, List<Sort>>, said: Notice): DiceJiuJitsuState {
        if (left.values.any { it.isNotEmpty() }) {
            return copy(step = Step.Calling(left), said = said.copy(text = "${said.text}. Call the next die"))
        }

        return cleared().copy(said = said).next()
    }
}
