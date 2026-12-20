package com.sqftware.gamenight.games.dicejiujitsu

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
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
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.fewest
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/**
 * A seat's dice: the [hat] it throws from, the [graveyard] that goes into the hat once that is empty, and what it has [thrown] in this
 * bout, of which the last one counts. The [pick] lies in the hat until it is thrown.
 */
data class Side(val hat: List<Sort>, val graveyard: List<Sort> = emptyList(), val thrown: List<Thrown> = emptyList(), val pick: Sort? = null) {
    val size get() = hat.size + graveyard.size + thrown.size
}

/** What a bout has come to. */
sealed interface Step {
    /** The seats that are [due] another throw each need a die picked. */
    data class Picking(val due: Set<Seat>) : Step

    /** Every die is picked, and lies on the table a moment before it is thrown. */
    data object Picked : Step

    data object Rolling : Step

    /** In a square-off from a hat of nothing but card dice, its owner has thrown one. */
    data object LastResort : Step

    data class Won(val by: Seat) : Step

    /** The winner chooses which of two cards comes first. */
    data object Ordering : Step

    /** By a jack, the winner takes one of the lowest of [dice], which come first. */
    data class Taking(val dice: List<Thrown>) : Step

    /** By an ace, the winner swaps the hats or the graveyards. */
    data object Swapping : Step

    /** By two aces, each seat [calls] what the first die [left] in the other's hat will show. */
    data class Calling(val left: Map<Seat, List<Sort>>, val calls: Map<Seat, String> = emptyMap()) : Step {
        /** The next die of each seat that has one left. */
        val dice get() = left.filterValues { it.isNotEmpty() }.mapValues { it.value.first() }

        val isThrown get() = calls.size == dice.size
    }
}

data class DiceJiuJitsuState(
    val sides: Map<Seat, Side>,
    val rules: Rules,
    /** Feeds each throw and moves on with every use, so a replay throws the same. */
    val seed: Long,
    val step: Step = Step.Picking(seats(2).toSet()),
    /** Whose hat both seats throw from, in the square-off of a queen. */
    val squareOff: Seat? = null,
    /** The seat that picks the other's next die and then its own, by a king. */
    val king: Seat? = null,
    /** The cards that [winner] has yet to see to. */
    val owed: List<String> = emptyList(),
    val winner: Seat? = null,
    val said: Notice? = null,
    /** Dice that a war's winner put out of the game, by house rule. */
    val executed: List<Sort> = emptyList(),
)

/**
 * Dice Jiu-Jitsu: two seats with the same odd dice each pick one in secret, and throw them against each other. The winner of a bout takes
 * its dice, and the winner of them all the game.
 */
object DiceJiuJitsu : Game<DiceJiuJitsuState> {
    val diceOption = RuleOption.Pick("dicejiujitsu.dice", "Dice each", choices = listOf(10, 20), default = 20)
    val cardsOption = RuleOption.Switch("dicejiujitsu.cards", "Card dice in a queen's square-off", default = true)
    val executionOption = RuleOption.Switch("dicejiujitsu.execution", "War execution", default = false)

    override val name = "Dice Jiu-Jitsu"
    override val players = 2..2
    override val options = listOf(diceOption, cardsOption, executionOption)
    override val category = GameCategory.DICE
    override val inPlay = MidGame(50)
    override val hasHands = true
    override val wire = 124

    override fun howToPlay(rules: Rules) = paragraphs(
        "Win all the dice. You each start with the same ${rules[diceOption]} odd dice in a hat.",
        "In each bout you both pick a die in secret, then throw them. The higher number wins both dice, which go to your graveyard. When your hat is empty, your graveyard goes into it.",
        "A tie is war: you each throw another die, and the winner takes them all, as does anyone against a player who has run out. But of two dice with spots, the larger wins a tie." +
            if (rules[executionOption]) " Or the winner of a war executes the other player's dice from it, which leave the game." else "",
        "A color counts as 0, but beats the highest face of another die. If it's the color of the other die, it's war. Orange counts as red, and purple as blue.",
        "A consonant beats dice with spots and the doubling cube, and loses to the rest. With a vowel, you throw another die against the same one, and the winner takes them all. A vowel beats a consonant.",
        "On a card die an ace is 1, a jack 11, a queen 12 and a king 13. If a jack, queen or king wins, but not in a war, more happens. " +
            "Jack: the loser's graveyard is thrown, and you take the lowest, or a letter or a color if there is one. King: you pick the loser's next die, and then your own.",
        "Queen: the loser's graveyard goes into their hat. You both pick a die from it, and the winner of that gets both. If you both pick the only one of its kind, nobody does. " +
            "Whoever throws a letter throws another die too, and with a vowel so does the other. If the hat has only card dice, one is thrown: a queen turns it all around, and otherwise nobody gets anything. ${if (rules[cardsOption]) "Card dice only count as their number." else "Card dice can't be picked."}",
        "If both dice are cards, the winner gets what both of them do. An ace beats any other card, and lets you swap hats or graveyards. " +
            "With two aces, you each call what the other's dice will show, one at a time, and keep those you get right.",
    )

    fun hand(seat: Seat) = PileId("hand", seat)

    fun graveyard(seat: Seat) = PileId("discard", seat)

    fun dice(seat: Seat) = PileId("dice", seat)

    /** What was thrown of a graveyard, by a jack. */
    val raised = PileId("drawn")

    val lost = PileId("lost")

    internal val collect = Move.Say("Collect", seats(2).map(::dice))
    internal val swapHats = Move.Say("Swap hats")
    internal val swapGraveyards = Move.Say("Swap graveyards")
    internal val execute = Move.Say("Execute")
    private val boutEnds = setOf(collect, execute)

    private val both = seats(2).toSet()

    override fun start(players: Int, rules: Rules, seed: Long): DiceJiuJitsuState {
        val hat = Sort.entries.flatMap { sort -> List(if (rules[diceOption] == 10) sort.ten else sort.twenty) { sort } }

        return DiceJiuJitsuState(both.associateWith { Side(hat) }, rules, seed)
    }

    override fun choices(state: DiceJiuJitsuState, seat: Seat): List<Choice<DiceJiuJitsuState>> = with(state) {
        when (step) {
            is Step.Picking -> picks(seat)
            is Step.Calling -> calls(step, seat)
            is Step.Won -> if (seat == step.by) listOfNotNull(collect.then { collected(seat) }, execution(seat)) else emptyList()
            else -> if (seat == winner) effects(seat) else emptyList()
        }
    }

    override fun onward(state: DiceJiuJitsuState): DiceJiuJitsuState? = with(state) {
        when (step) {
            Step.Picked -> thrownAsPicked()
            Step.Rolling -> judged()
            Step.LastResort -> afterLastResort()
            is Step.Calling -> if (step.isThrown) called(step) else null
            else -> null
        }
    }

    override fun outcome(state: DiceJiuJitsuState): Outcome? = wonBy(both.filter { state.side(it.other).size == 0 }.toSet())

    override val stats: Stats<DiceJiuJitsuState> = Stats(
        count("Bouts won") { seat -> winsBout(seat) },
        count("Wars won") { seat -> winsBout(seat) && before.isWar },
        count("Won with a card") { seat -> winsBout(seat) && before.isOrdinary && before.side(seat).thrown.last().isCard },
        most("Biggest haul") { seat -> if (winsBout(seat)) before.sides.values.sumOf { it.thrown.size } else null },
        // Dice on the table have yet to be won
        fewest("Fewest dice held") { seat -> if (after.sides.values.all { it.thrown.isEmpty() }) after.side(seat).size else null },
        rounds = Rounds("bout", label = "Dice after each bout", points = { state -> state.sides.entries.associate { (seat, side) -> setOf(seat) to side.size } }) { move in boutEnds || outcome(after) != null },
    )

    private fun Change<DiceJiuJitsuState>.winsBout(seat: Seat) = moveOf(seat) in boutEnds

    override fun pause(state: DiceJiuJitsuState) = if (state.step == Step.Picked) 400.milliseconds else super.pause(state)

    // A picked die lies there as the view says, but only the host knows where a taken one goes, and whether a call is the last, which throws the dice
    override fun showsAtOnce(move: Move, view: TableView) = move is Move.Play && move.positions.all { it in view.pile(move.to)?.turned.orEmpty() }

    // The die for the next bout, set aside until this one is won, but not once it goes on, as to a war, or a card wins it, which changes what is picked from
    override fun premoves(state: DiceJiuJitsuState, seat: Seat): List<Premove> = with(state) {
        val next = when (step) {
            is Step.Picking -> takeIf { toPickFor(seat) == null }
            Step.Picked -> this
            Step.Rolling -> return premoves(judged(), seat)
            is Step.Won -> collected(step.by).takeIf { seat != step.by && it.step is Step.Picking }
            else -> null
        }
        // From the hat it sees, and the next bout throws from
        if (next == null || listOf(this, next).any { it.squareOff != null || it.king != null }) return emptyList()

        sortsFor(seat).indices.map { Premove(pick(seat, it)) }
    }

    override fun view(state: DiceJiuJitsuState, seat: Seat): TableView {
        val piles = both.flatMap { owner ->
            val buried = state.side(owner).graveyard.map { it.unthrown }

            listOf(
                if (owner == seat) state.rack(seat) else pile(hand(owner), "Hat", PileLayout.STACK, List(state.side(owner).hat.size - both.count { state.side(it).pick != null && state.source(it) == owner }) { null }),
                pile(graveyard(owner), "Graveyard", PileLayout.STACK, buried),
                state.onTable(owner, seat),
            )
        }
        val taking = (state.step as? Step.Taking)?.let { step -> pile(raised, "", PileLayout.SPREAD, step.dice.map { it.sort.showing(it.face) }).copy(rolls = step.dice.map { 1 }) }
        val out = pile(lost, "Out of play", PileLayout.ASIDE, state.executed.map { it.unthrown }).takeIf { state.rules[executionOption] }

        return TableView(
            piles + listOfNotNull(taking, out),
            outcome(state)?.lastWord() ?: state.said,
            both.map { Fact("Dice", "${state.side(it).size}", setOf(it)) },
            // Their buttons come up where the one to collect was, or beside it, and a second tap there would choose for good. So would a tap on
            // a die, which throws it from a hat that may have just changed, as by a swap or a queen
            holdsTaps = when (state.step) {
                Step.Ordering, Step.Swapping, is Step.Picking -> true
                is Step.Won -> choices(state, seat).size > 1
                else -> false
            },
        )
    }

    private fun pile(id: PileId, label: String, layout: PileLayout, dice: List<OddDie?>) = PileView(id, label, layout, dice, kind = PieceKind.DIE)

    /** What [seat] has to choose from: the dice of a hat, each sort once, or in calling the faces of a die. */
    private fun DiceJiuJitsuState.rack(seat: Seat): PileView {
        val die = (step as? Step.Calling)?.dice?.get(seat.other)
        val hat = hatFor(seat)
        val sorts = sortsFor(seat)

        return if (die == null) {
            pile(hand(seat), "Hat", PileLayout.SPREAD, sorts.map { it.unthrown }).copy(counts = sorts.map { sort -> hat.count { it == sort } }, playsAtTouch = true)
        } else {
            pile(hand(seat), "", PileLayout.SPREAD, die.faces.map(die::showing))
        }
    }

    private fun DiceJiuJitsuState.onTable(owner: Seat, seat: Seat): PileView {
        val (_, _, thrown, pick) = side(owner)
        val call = (step as? Step.Calling)?.takeIf { owner != seat && !it.isThrown }?.let { calling -> calling.calls[seat]?.let { calling.dice.getValue(owner).showing(it) } }
        val picked = if (pick == null) listOfNotNull(call) else listOf(pick.showing("").takeIf { owner == seat || king == seat })
        val blank = if (toPickFor(seat) == owner) sortsFor(seat).withIndex().associate { (at, sort) -> at to sort.showing("") } else emptyMap()

        return pile(dice(owner), "", PileLayout.ROW, thrown.map { it.sort.showing(it.face) } + picked).copy(place = PilePlace.InMiddle, rolls = thrown.map { 1 }, turned = blank)
    }

    /** The hat that [seat] picks from now, but for the die it has picked from it. */
    private fun DiceJiuJitsuState.hatFor(seat: Seat) = side(source(toPickFor(seat) ?: seat)).hat.let { hat -> side(seat).pick?.let { hat - it } ?: hat }

    /** Each sort of that hat once, in the order [seat] sees them, by which its moves name them. */
    private fun DiceJiuJitsuState.sortsFor(seat: Seat) = hatFor(seat).distinct().sorted()

    private fun pick(seat: Seat, at: Int, thrower: Seat = seat, word: String = "Throw") = Move.Play(hand(seat), listOf(at), dice(thrower), word = word)

    private fun DiceJiuJitsuState.side(seat: Seat) = sides.getValue(seat)

    private fun DiceJiuJitsuState.with(seat: Seat, change: Side.() -> Side) = copy(sides = sides + (seat to side(seat).change()))

    /** Whose hat [seat] throws from. */
    private fun DiceJiuJitsuState.source(seat: Seat) = squareOff ?: seat

    /** Whether cards do what they do: not in a square-off, nor in a war, the only time both throw more than once. */
    private val DiceJiuJitsuState.isOrdinary get() = squareOff == null && sides.values.any { it.thrown.size == 1 }

    private val DiceJiuJitsuState.isWar get() = sides.values.all { it.thrown.size > 1 }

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

        return dice.keys.zip(thrown).fold(next) { state, (seat, die) ->
            state.with(source(seat)) { copy(hat = hat - die.sort) }.with(seat) { copy(thrown = this.thrown + die, pick = null) }
        }
    }

    /** The seat that [seat] is to pick a die for, if any: by a king first the other, and then itself. */
    private fun DiceJiuJitsuState.toPickFor(seat: Seat): Seat? {
        val left = (step as? Step.Picking)?.due.orEmpty().filter { side(it).pick == null }

        return if (king == seat.other) null else listOfNotNull(seat.other.takeIf { king == seat }, seat).firstOrNull { it in left }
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

        return sorts.filter { mayPick(it) }.map { sort ->
            pick(seat, sorts.indexOf(sort), thrower, word).then {
                val picked = with(thrower) { copy(pick = sort) }

                if (thrower == seat) picked.pickedOnceAllAre() else picked.copy(said = Notice("now picks their own die", seat))
            }
        }
    }

    private fun DiceJiuJitsuState.pickedOnceAllAre() = if ((step as Step.Picking).due.all { side(it).pick != null }) copy(step = Step.Picked) else this

    // A king sees the die it picked for the other until it is thrown
    private fun DiceJiuJitsuState.thrownAsPicked(): DiceJiuJitsuState = copy(king = null).run {
        val picks = both.mapNotNull { seat -> side(seat).pick?.let { seat to it } }.toMap()
        val same = picks.values.distinct().singleOrNull()

        if (squareOff != null && picks.size > 1 && same != null && side(squareOff).hat.count { it == same } == 1) {
            with(squareOff) { copy(hat = hat - same, graveyard = graveyard + same) }.cleared().copy(said = Notice("Both picked the same die, so nobody gets it")).next()
        } else {
            throwing(picks).copy(step = Step.Rolling, said = null)
        }
    }

    /** Has each seat that is [due] one pick another die, from a hat that is filled again first if it has run out. */
    private fun DiceJiuJitsuState.picking(due: Set<Seat>): DiceJiuJitsuState {
        val owners = due.map { source(it) }.distinct()
        val filled = owners.fold(this) { state, owner -> state.with(owner) { if (hat.isEmpty()) copy(hat = graveyard, graveyard = emptyList()) else this } }
        // Only to begin with can both seats have the same die to pick
        val out = owners.firstOrNull { owner -> filled.side(owner).hat.count { mayPick(it) } < if (isUnderWay) due.count { source(it) == owner } else 1 }

        return when {
            squareOff != null && filled.side(squareOff).hat.run { isNotEmpty() && all { it == Sort.CARDS } } ->
                filled.throwing(mapOf(squareOff to Sort.CARDS)).copy(step = Step.LastResort, said = Notice("has only card dice, and throws one", squareOff))
            out != null -> filled.copy(step = Step.Won(out.other), said = Notice("has too few dice left to throw", out))
            else -> filled.copy(step = Step.Picking(due))
        }
    }

    private fun DiceJiuJitsuState.judged(): DiceJiuJitsuState {
        val dice = both.map { side(it).thrown.last() }
        fun seatOf(die: Thrown) = Seat(dice.indexOf(die))
        // Or a war there looks like any other, thrown from a hat each
        val still = squareOff?.let { " Still from ${it.named}'s hat" }.orEmpty()

        return when (val verdict = verdict(dice[0], dice[1], squareOff != null)) {
            is Verdict.Won -> copy(step = Step.Won(seatOf(verdict.die)), said = Notice(verdict.why, seatOf(verdict.die)))
            is Verdict.Again -> copy(said = Notice(verdict.why + still, seatOf(verdict.die))).picking(setOf(seatOf(verdict.die)))
            is Verdict.War -> if (isOrdinary && dice.all { it.isAce }) calling(both.associateWith { side(it).hat }, Notice("Two aces")) else copy(said = Notice(verdict.why + still)).picking(both)
        }
    }

    private fun DiceJiuJitsuState.collected(by: Seat): DiceJiuJitsuState {
        val (mine, theirs) = listOf(by, by.other).map { side(it).thrown.last() }
        val cards = listOf(mine, theirs).filter { it.face in setOf("J", "Q", "K") || it.isAce && theirs.isCard }
        val cleared = cleared(by)

        return if (isOrdinary && mine.isCard) cleared.copy(owed = cards.map { it.face }, winner = by).next() else cleared.next()
    }

    /** By house rule, the winner of a war may put the other's dice from it out of the game, rather than take them. */
    private fun DiceJiuJitsuState.execution(by: Seat): Choice<DiceJiuJitsuState>? {
        val theirs = sides.values.flatMap { it.thrown }.filter { it.from != by }
        if (!rules[executionOption] || !isWar || theirs.isEmpty()) return null

        return execute.then {
            val kept = sides.mapValues { (_, side) -> side.copy(thrown = side.thrown.filter { it.from == by }) }

            copy(sides = kept, executed = executed + theirs.map { it.sort }).cleared(by).next()
        }
    }

    /** With the table cleared: every die goes to the graveyard of the seat they were won [by], or else of whoever it came from. */
    private fun DiceJiuJitsuState.cleared(by: Seat? = null): DiceJiuJitsuState {
        val dice = both.flatMap { side(it).thrown }

        return copy(
            sides = sides.mapValues { (seat, side) ->
                side.copy(graveyard = side.graveyard + dice.filter { (by ?: it.from) == seat }.map { it.sort }, thrown = emptyList(), pick = null)
            },
            squareOff = null,
            said = null,
        )
    }

    /** The next card that the winner has to see to, or the next bout. */
    private fun DiceJiuJitsuState.next(): DiceJiuJitsuState = when {
        outcome(this) != null -> this
        owed.isEmpty() -> picking(both)
        owed.size > 1 -> copy(step = Step.Ordering, said = Notice("chooses which card comes first", winner))
        else -> seenTo(owed.single())
    }

    private fun DiceJiuJitsuState.seenTo(card: String): DiceJiuJitsuState {
        val by = checkNotNull(winner)
        val left = copy(owed = owed - card)

        return when (card) {
            "J" -> left.jack(by)
            "Q" -> left.squareOffFrom(by.other)
            "K" -> left.copy(king = by, said = Notice("picks the other's next die", by)).next()
            else -> left.copy(step = Step.Swapping, said = Notice("swaps hats or graveyards", by))
        }
    }

    private fun DiceJiuJitsuState.jack(by: Seat): DiceJiuJitsuState {
        val (next, thrown) = thrown(side(by.other).graveyard.map { by.other to it })

        if (thrown.isEmpty()) {
            return copy(said = Notice("has an empty graveyard", by.other)).next()
        }

        return next.copy(step = Step.Taking(thrown.sortedBy { it.number }), said = Notice("takes one of the lowest from ${by.other.named}'s graveyard", by))
    }

    private fun DiceJiuJitsuState.squareOffFrom(owner: Seat) =
        with(owner) { copy(hat = hat + graveyard, graveyard = emptyList()) }.copy(squareOff = owner, said = Notice("Both pick from ${owner.named}'s hat and graveyard")).picking(both)

    /** A queen turns the square-off around, with all that was thrown before it still to be won. */
    private fun DiceJiuJitsuState.afterLastResort(): DiceJiuJitsuState {
        val owner = checkNotNull(squareOff)
        val last = side(owner).thrown.last()

        return if (last.face == "Q") {
            with(owner) { copy(graveyard = graveyard + last.sort, thrown = thrown.dropLast(1)) }.squareOffFrom(owner.other)
        } else {
            cleared().copy(said = Notice("did not throw a queen", owner)).next()
        }
    }

    private fun DiceJiuJitsuState.effects(seat: Seat): List<Choice<DiceJiuJitsuState>> = when (step) {
        Step.Ordering -> owed.map { card -> Move.Say("${ranks.getValue(card).word.replaceFirstChar(Char::uppercase)} first").then { seenTo(card) } }
        Step.Swapping -> listOf(
            swapHats.then { swapped { copy(hat = it.hat) } },
            swapGraveyards.then { swapped { copy(graveyard = it.graveyard) } },
        )
        is Step.Taking -> step.dice.takeWhile { it.number == step.dice.first().number }.mapIndexed { at, (sort) ->
            Move.Play(raised, listOf(at), graveyard(seat), word = "Take").then {
                with(seat.other) { copy(graveyard = graveyard - sort) }.with(seat) { copy(graveyard = graveyard + sort) }.copy(said = null).next()
            }
        }
        else -> emptyList()
    }

    private fun DiceJiuJitsuState.swapped(change: Side.(other: Side) -> Side) =
        copy(sides = sides.mapValues { (seat, side) -> side.change(side(seat.other)) }, said = null).next()

    private fun DiceJiuJitsuState.calls(step: Step.Calling, seat: Seat): List<Choice<DiceJiuJitsuState>> {
        val die = step.dice[seat.other]?.takeIf { seat !in step.calls } ?: return emptyList()

        return die.faces.mapIndexed { at, face ->
            Move.Play(hand(seat), listOf(at), dice(seat.other), word = "Call").then {
                val called = step.copy(calls = step.calls + (seat to face))

                if (called.isThrown) throwing(step.dice).copy(step = called, said = null) else copy(step = called)
            }
        }
    }

    /** Dice that were called right change hands, and the others go back in their hats. */
    private fun DiceJiuJitsuState.called(step: Step.Calling): DiceJiuJitsuState {
        val right = step.dice.keys.filter { side(it).thrown.last().face == step.calls[it.other] }
        val given = step.dice.entries.fold(this) { state, (seat, sort) ->
            val back = state.with(seat) { copy(thrown = thrown.dropLast(1)) }

            if (seat in right) back.with(seat.other) { copy(graveyard = graveyard + sort) } else back.with(seat) { copy(hat = hat + sort) }
        }
        val said = when (right.size) {
            0 -> Notice("Nobody called it")
            1 -> Notice("called it and keeps the die", right.single().other)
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
