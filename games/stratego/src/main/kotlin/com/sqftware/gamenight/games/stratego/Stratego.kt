package com.sqftware.gamenight.games.stratego

import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Resigning
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Soldier
import com.sqftware.gamenight.table.SoldierRole
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Talk
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.turnedFor
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

internal val board = SquareBoard(10)

/** What each army is painted, clockwise from the one that goes first, and where there are only two. */
internal val colors = listOf(Dye.RED, Dye.GREEN, Dye.BLUE, Dye.YELLOW)
private val colorsOfTwo = listOf(Dye.RED, Dye.BLUE)

/** A soldier of [seat]'s army. */
@Serializable
data class Man(val seat: Seat, val role: SoldierRole)

/** A soldier's move, or its attack on the one at [to]. */
@Serializable
data class Step(val from: Square, val to: Square) {
    val back get() = Step(to, from)
}

@Serializable
data class StrategoState(
    /** The seat that goes first. */
    val red: Seat,
    val rules: Rules,
    val men: Map<Square, Man>,
    /** What the armies are shuffled by. */
    val seed: Long,
    /** Who is done setting up. */
    val ready: Set<Seat> = emptySet(),
    val turn: Seat = red,
    /** The last few steps of each seat, up to its last attack. */
    val steps: List<List<Step>> = listOf(emptyList(), emptyList()),
    val last: Step? = null,
    /** What each seat has lost. */
    val lost: List<List<SoldierRole>> = listOf(emptyList(), emptyList()),
    /** How many turns there have been since an attack. */
    val quiet: Int = 0,
    val talk: Talk = Talk(),
    /** Every seat, if it is a draw. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", red),
    /** Only where there is a castle. */
    val siege: Siege? = null,
    /** Who is out among more than two, whose soldiers stay where they are, the first first. */
    val out: List<Seat> = emptyList(),
) {
    val seats: List<Seat> get() = seats(lost.size)
    val isReady: Boolean get() = ready.size == lost.size

    /** The attack that is yet to be settled, whose soldiers are there for all to see. */
    val fight: Step? get() = last?.takeIf { it.from in men }
}

/**
 * Stratego: seats move armies whose soldiers only their own side can tell apart, to find and take the others' flags. By a house rule, three or four play Stratego 4
 * instead, where each tries to be first to put its own flag on the castle in the middle ([Siege]).
 */
object Stratego : Game<StrategoState> {
    val lowOption = RuleOption.Switch("stratego.low", "Low numbers win, as in old sets", default = false)
    val teamsOption = RuleOption.Switch("stratego.teams", "Teams of two, with 4 players", default = false, before = Before.As(false))
    // Three and four always had it before, and two never did
    val castleOption = RuleOption.Switch("stratego.castle", "Castle, with 3 or 4 players", default = false, before = Before.Omitted)

    override val name = "Stratego"
    override val overview = "Hidden armies face each other. Find and capture the flag, without knowing which piece is a scout, a bomb or the marshal until you attack it."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = StrategoState.serializer()
    override val wire = 299
    override val players = 2..4
    override val options = listOf(lowOption, teamsOption, castleOption)
    override val category = GameCategory.BOARD
    override val inPlay get() = recorded
    override val hasHands = true

    internal val shuffle = Move.Say("Shuffle")
    internal val start = Move.Say("Ready")
    internal val leave = Move.Say("Leave the flag")
    internal val keep = Move.Say("Keep the flag")
    internal val skip = Move.Say("Skip")

    /** How many turns of each seat without an attack are a draw. */
    internal const val QUIET = 100

    internal fun lost(seat: Seat) = PileId("lost", seat)

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    override fun teams(players: Int, rules: Rules): Teams? = if (players == 4 && rules[teamsOption]) teamsAcross(2, each = 2) else null

    override fun start(players: Int, rules: Rules, seed: Long): StrategoState {
        val random = Random(seed)
        val seats = seats(players)
        val none = seats.map { emptyList<Nothing>() }
        val field = StrategoState(seats.random(random), rules, emptyMap(), seed, steps = none, lost = none)
        val state = if (players > 2 && rules[castleOption]) field.copy(siege = Siege(seats.map { Ground.of(players, hasCastle = true).flag(field.army(it)) })) else field
        val armies = seats.fold(emptyMap<Square, Man>()) { men, seat -> men + state.mustered(seat, random) }

        return state.copy(men = armies, seed = random.nextLong())
    }

    override fun choices(state: StrategoState, seat: Seat): List<Choice<StrategoState>> = when {
        !state.isReady -> if (seat in state.ready) emptyList() else state.arranging(seat)
        state.siege?.recruiter != null -> if (seat == state.siege.recruiter) state.recruits(seat) else emptyList()
        else -> {
            // A draw is for two to agree on
            val talk = if (state.lost.size > 2) emptyList() else state.talk.choices(seat, state.turn, said = { talk, how -> state.copy(talk = talk, said = how) }, agreed = { state.drawn("It's a draw") })

            if (seat != state.turn || state.talk.isOffered) talk else state.open(seat).map { step -> Move.Play(step.from.pile, listOf(0), step.to.pile).then { state.stepped(step) } } + state.leaving(seat) + talk
        }
    }

    override fun onward(state: StrategoState): StrategoState? =
        state.fight?.let { if (it.to in state.men) state.fought(it) else state.advanced(it) } ?: if (state.isStuck) state.run { copy(out = out + turn, said = Notice("can't move, and is out", turn)).passed() } else null

    /** For long enough to see who fought whom. */
    override fun pause(state: StrategoState): Duration = if (state.last?.to in state.men) 2.5.seconds else 0.5.seconds

    override fun outcome(state: StrategoState): Outcome? =
        if (state.isInTeams) state.sides.wonBy(state.winners) else wonBy(state.winners, state.lost.size) { seat -> state.out.indexOf(seat).takeIf { it >= 0 } ?: state.out.size }

    override val resigning = Resigning<StrategoState>(room = { it.isReady && !it.talk.isOffered }, stillIn = { it.stillIn }) { state, by -> state.copy(winners = state.side(by)) }

    override val stats: Stats<StrategoState> = Stats(
        count("Attacks") { seat -> before.turn == seat && fight != null },
        count("Attacks won") { seat -> before.turn == seat && fight?.let { it.from in after.men && it.to !in after.men } == true },
        count("Walked into bombs") { seat -> before.turn == seat && fight?.let { before.men.getValue(it.to).role == SoldierRole.BOMB && it.from !in after.men } == true },
        count("Bombs defused") { seat -> before.turn == seat && fight?.let { before.men.getValue(it.to).role == SoldierRole.BOMB && it.from in after.men } == true },
        count("Pieces brought back") { seat -> before.siege?.recruiter == seat && before.lost != after.lost },
        atTheEnd("Pieces lost") { seat -> lost[seat.index].size },
    )

    /** The attack that has just been settled, if one has. */
    private val Change<StrategoState>.fight: Step? get() = before.fight?.takeIf { it.to in before.men }

    // An attacker moves up to whom it attacks, and the two fight
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play || view.pile(move.to)?.pieces.isNullOrEmpty()

    override fun view(state: StrategoState, seat: Seat): TableView {
        val lost = state.seats.map { owner ->
            val counts = state.gone(owner)

            PileView(lost(owner), "", PileLayout.ROW, counts.map { (role) -> state.soldier(owner, role) }, counts = counts.map { it.second }, kind = PieceKind.SOLDIER)
        }
        val ground = state.ground

        return TableView(
            state.field.spaces.map { state.seen(it, seat) } + state.flags(seat) + lost,
            state.heard(seat),
            state.seats.map { Fact(state.color(it).title, seats = setOf(it)) } + state.siege?.wins.orEmpty().mapIndexed { index, wins -> Fact("Wins", "$wins/${Siege.ENOUGH}", setOf(Seat(index))) } + state.out.map { Fact("Out", seats = setOf(it)) },
            partners = state.side(seat) - seat,
            board = ground?.print,
            turned = ground?.print?.turnedFor(state.army(seat)) ?: 0,
            ask = if (state.isReady) "" else "Swap any two pieces",
        )
    }

    private fun StrategoState.seen(space: Square, seat: Seat): PileView {
        val man = men[space]
        val isLast = space == last?.from || space == last?.to
        val isFighting = isLast && fight != null
        val isShown = man != null && (man.seat == seat || isFighting || winners.isNotEmpty())
        val glow = if (isFighting) Glow.THREATENED else Glow.MOVED.takeIf { isLast }
        val cell = ground?.cell(space, army(seat)) ?: board.cell(space, isTurned = seat.index == 1, Shade.FIELD)

        return space.holding(man?.let { soldier(it.seat, it.role.takeIf { isShown }) }, PieceKind.SOLDIER, cell, glow).copy(faded = if (man?.seat in out) setOf(0) else emptySet())
    }

    /** The flags as [seat] sees them, over whoever has them. */
    private fun StrategoState.flags(seat: Seat): List<PileView> {
        val ground = ground ?: return emptyList()
        val flags = siege?.flags.orEmpty()

        return flags.mapIndexed { index, space ->
            val owner = Seat(index)
            val flag = Token(TokenSheet.ARMYFLAGS.picture(army(owner)), "${color(owner).word} flag")
            val cell = ground.flagCell(space, army(seat), before = flags.take(index).count { it == space }, isAlone = space !in men && flags.count { it == space } == 1)

            PileView(PileId("flag", owner), "", PileLayout.STACK, listOf(flag), cell, kind = PieceKind.TOKEN)
        }
    }

    private fun StrategoState.heard(seat: Seat): Notice? = when {
        seat == siege?.recruiter -> Notice("Bring back a piece")
        isReady -> said
        seat !in ready -> Notice("Arrange your army")
        else -> (seats - ready).let { if (it.size == 1) Notice("is still arranging", it.single()) else Notice("The others are still arranging") }
    }

    private val StrategoState.ground get() = if (lost.size > 2) Ground.of(lost.size, hasCastle = siege != null) else null

    private val StrategoState.field: Field get() = ground ?: Meadow

    /** Which it is of the armies around the field, clockwise from the one that goes first. */
    private fun StrategoState.army(seat: Seat) = (seat.index - red.index).mod(lost.size)

    private fun StrategoState.color(seat: Seat) = (if (lost.size == 2) colorsOfTwo else colors)[army(seat)]

    private val StrategoState.isInTeams get() = lost.size == 4 && rules[teamsOption]

    /** Those who win together. */
    private val StrategoState.sides: List<Set<Seat>> get() = if (isInTeams) partners else seats.map(::setOf)

    private fun StrategoState.side(seat: Seat): Set<Seat> = sides.first { seat in it }

    /** Who has any soldiers left, and is not out. */
    private val StrategoState.stillIn: Set<Seat> get() = men.values.mapTo(mutableSetOf()) { it.seat } - out.toSet()

    /** The sides that may still win. */
    private val StrategoState.sidesLeft: List<Set<Seat>> get() = stillIn.let { seats -> sides.filter { side -> side.any(seats::contains) } }

    private fun StrategoState.soldier(seat: Seat, role: SoldierRole?) = Soldier(color(seat), role, rules[lowOption])

    /** How many of each kind [seat] has lost, the highest first. */
    private fun StrategoState.gone(seat: Seat): List<Pair<SoldierRole, Int>> = lost[seat.index].groupingBy { it }.eachCount().toList().sortedByDescending { (role) -> role }

    private fun StrategoState.mustered(seat: Seat, random: Random): Map<Square, Man> {
        val home = ground?.home(army(seat)) ?: return arranged(seat, army, board.squares.take(army.values.sum()).map { if (seat.index == 0) it else Square(it.column, 9 - it.row) }, files = 10, random)

        return if (siege == null) arranged(seat, smallArmy, home, FILES, random) else arranged(seat, besiegers, home, FILES, random, empty = camp(seat))
    }

    private fun StrategoState.arranging(seat: Seat): List<Choice<StrategoState>> {
        val own = men.filterValues { it.seat == seat }.toList()
        val swaps = own.flatMapIndexed { at, (one, man) ->
            own.drop(at + 1).filter { (_, other) -> other != man }.map { (two, other) -> Move.Swap(one.pile, 0, two.pile, 0).then { copy(men = men + (one to other) + (two to man)) } }
        }

        return swaps + shuffle.then { Random(seed).let { copy(men = men + mustered(seat, it), seed = it.nextLong()) } } + start.then { copy(ready = ready + seat) }
    }

    /** How far a cannon shoots: over so many spaces, at the next. */
    private const val SHOT = 2

    /** Which way the next soldier goes that has a flag. */
    private fun StrategoState.leaving(seat: Seat): List<Choice<StrategoState>> =
        if (siege == null || siege.flags.none { men[it]?.seat == seat }) emptyList() else listOf((if (siege.isLeaving) keep else leave).then { copy(siege = siege.copy(isLeaving = !siege.isLeaving)) })

    /** The steps there are for [seat] to choose from, of which going back and forth is only one if there is no other. */
    private fun StrategoState.open(seat: Seat): List<Step> {
        val all = men.filterValues { it.seat == seat && it.role.isMovable }.keys.flatMap { from -> reached(from).map { Step(from, it) } }
        val made = steps[seat.index]
        val isBackAndForth = made.size == mostBackAndForth && made.zipWithNext().all { (one, next) -> next == one.back }

        return if (isBackAndForth) all.filter { it != made.last().back || it.to in men }.ifEmpty { all } else all
    }

    /** How often a soldier may go between the same two spaces. */
    private val StrategoState.mostBackAndForth get() = if (siege == null) 3 else 5

    private fun StrategoState.isEmpty(space: Square) = space !in men && (siege == null || space !in siege.flags)

    /** Whether a soldier can go on from there. */
    private fun StrategoState.isFree(space: Square) = space in field.beside && space != field.tower && isEmpty(space)

    private fun StrategoState.isRival(space: Square, seat: Seat) = men[space]?.let { it.seat !in side(seat) } == true

    /** What lies [beside][Field.beside] a space, but for the tower, where a soldier goes only to put its own flag there. */
    private fun StrategoState.steps(from: Square, seat: Seat): List<Square> =
        field.beside.getValue(from).filter { if (it == field.tower) siege != null && !siege.isLeaving && siege.on(from).any(side(seat)::contains) else it !in men || isRival(it, seat) }

    /** Where the soldier on [from] can go, or attack. */
    internal fun StrategoState.reached(from: Square): List<Square> {
        val (seat, role) = men.getValue(from)
        val steps = steps(from, seat)

        return when {
            role == SoldierRole.CANNON -> steps - men.keys + field.lines.getValue(from).filter { it.size > SHOT && isShotOver(it.take(SHOT)) && isRival(it[SHOT], seat) }.map { it[SHOT] }
            // One with a flag goes a single step, whoever it is
            siege != null && !siege.isLeaving && siege.on(from).isNotEmpty() -> steps
            role == SoldierRole.SCOUT -> (steps + field.lines.getValue(from).flatMap { line -> line.take(run(line)) + listOfNotNull(line.getOrNull(run(line))?.takeIf { isRival(it, seat) }) }).distinct()
            role == SoldierRole.CAPTAIN && siege != null -> (steps + steps.filter { isFree(it) }.flatMap { steps(it, seat) } - from).distinct()
            else -> steps
        }
    }

    /** How many of the spaces of [line] a scout can go before anything is in its way, as the castle is. */
    private fun StrategoState.run(line: List<Square>) = line.takeWhile { isFree(it) && it != field.wall }.size

    /** Over lakes too. */
    private fun StrategoState.isShotOver(spaces: List<Square>) = spaces.none { it == field.wall || !isEmpty(it) }

    /** Where the soldier on [from] fights the one on [to] from: up to it, but for a cannon. */
    private fun StrategoState.near(from: Square, to: Square): Square {
        val beside = field.beside.getValue(from)
        val role = men.getValue(from).role

        return when {
            role == SoldierRole.CANNON || to in beside -> from
            role == SoldierRole.SCOUT -> field.lines.getValue(from).first { it.getOrNull(run(it)) == to }.let { it[run(it) - 1] }
            else -> beside.first { isFree(it) && to in field.beside.getValue(it) }
        }
    }

    private fun StrategoState.stepped(step: Step): StrategoState {
        val man = men.getValue(step.from)
        val set = copy(siege = siege?.left(step.from, turn))
        val other = men[step.to] ?: return set.copy(
            men = men - step.from + (step.to to man),
            last = step,
            steps = steps.with(turn, (steps[turn.index] + step).takeLast(mostBackAndForth)),
            quiet = quiet + 1,
            said = null,
        ).entered(step, hasWon = false)
        val near = near(step.from, step.to)
        val isBlast = man.role == SoldierRole.CANNON || other.role == SoldierRole.BOMB && man.role != SoldierRole.MINER

        return set.copy(men = men - step.from + (near to man), last = Step(near, step.to), quiet = 0, steps = steps.map { emptyList() }, said = Notice("attacks: ${man.role.word} against ${other.role.word}", turn, Sound.BLAST.takeIf { isBlast }))
    }

    /** Once everyone has seen who fought whom. */
    private fun StrategoState.fought(step: Step): StrategoState {
        val attacker = men.getValue(step.from)
        val defender = men.getValue(step.to)
        val wins = attacker.role.beaten(defender.role)
        val out = listOfNotNull(step.from.takeIf { wins != true }, step.to.takeIf { wins != false }).associateWith { men.getValue(it) }
        val after = copy(
            men = men - out.keys,
            lost = lost.mapIndexed { index, roles -> roles + out.values.filter { it.seat.index == index }.map { it.role } },
            said = when {
                wins == null -> Notice("A ${attacker.role.word} for a ${defender.role.word}")
                wins -> Notice("loses a ${defender.role.word} to a ${attacker.role.word}", defender.seat)
                else -> Notice("loses a ${attacker.role.word} to a ${defender.role.word}", attacker.seat)
            },
        )

        return when (wins) {
            true -> after
            false -> after.copy(siege = siege?.carried(step.from, step.to)).rewarded(defender.seat, hasWon = true, hasFlag = siege?.isLeaving == false && siege.on(step.from).any { it !in side(defender.seat) })
            null -> after.passed()
        }
    }

    private fun StrategoState.advanced(step: Step): StrategoState = copy(men = men - step.from + (step.to to men.getValue(step.from))).entered(step, hasWon = true)

    /** Once the soldier of the turn stands where its [step] ends, for which it may have [won][hasWon] a fight. */
    private fun StrategoState.entered(step: Step, hasWon: Boolean): StrategoState {
        if (siege == null) {
            val fallen = seats.firstOrNull { SoldierRole.FLAG in lost[it.index] && it !in out } ?: return passed()

            return if (lost.size == 2) copy(winners = setOf(turn), said = Notice("captures the flag!", turn, Sound.CHEER)) else copy(out = out + fallen, said = Notice("captures the ${color(fallen).word} flag!", turn, Sound.CHEER)).passed()
        }

        // A rival's from its carrier, or anyone's that a rival left there
        val hasFlag = siege.on(step.to).any { (hasWon && it !in side(turn)) || siege.leftBy[it]?.let { by -> by !in side(turn) } == true }
        val after = copy(siege = siege.carried(step.from, step.to))

        return if (step.to == field.tower) after.copy(winners = side(turn), said = Notice("puts the flag on the castle!", turn, Sound.CHEER)) else after.rewarded(turn, hasWon, hasFlag)
    }

    private fun StrategoState.camp(seat: Seat) = checkNotNull(ground).camp(army(seat))

    /** Before anyone goes on, [seat] may bring back a soldier for having won a fight, or for the flag it now has. */
    private fun StrategoState.rewarded(seat: Seat, hasWon: Boolean, hasFlag: Boolean): StrategoState {
        if (siege == null) return passed()
        val after = copy(siege = siege.rewarded(seat, hasWon, hasFlag, canRecruit = camp(seat) !in men && lost[seat.index].isNotEmpty()))

        return if (after.siege?.recruiter == null) after.passed() else after
    }

    private fun StrategoState.recruits(seat: Seat): List<Choice<StrategoState>> = gone(seat).mapIndexed { index, (role) ->
        Move.Play(lost(seat), listOf(index), camp(seat).pile).then {
            copy(men = men + (camp(seat) to Man(seat, role)), lost = lost.with(seat, lost[seat.index] - role), last = null, said = Notice("brings back a ${role.word}", seat)).passed()
        }
    } + skip.then { passed() }

    private fun StrategoState.passed(): StrategoState {
        val next = copy(talk = Talk(), siege = siege?.run { copy(leftBy = leftBy.filterKeys { flags[it.index] !in men }, isLeaving = false, recruiter = null) })
        val order = stillIn.inTurnAfter(turn)
        val able = order.firstOrNull { next.open(it).isNotEmpty() }

        return when {
            sidesLeft.size == 1 -> next.copy(winners = sidesLeft.single(), said = Notice("wins, with the others out", stillIn.first(), Sound.CHEER))
            able == null -> next.drawn("It's a draw, since nobody can move")
            lost.size == 2 && able == turn -> next.copy(winners = setOf(turn), said = Notice("wins, since ${color(turn.other).title} can't move", turn))
            quiet >= QUIET * stillIn.size -> next.drawn("It's a draw, after $QUIET turns each without an attack")
            // Over a castle, whoever can't move only misses their turn
            else -> next.copy(turn = if (siege == null) order.first() else able)
        }
    }

    /** Whether whoever's turn it is can't move, and so goes out. */
    private val StrategoState.isStuck get() = isReady && winners.isEmpty() && siege == null && open(turn).isEmpty()

    /** Of those still in, or of everyone where the last of them took each other. */
    private fun StrategoState.drawn(how: String) = copy(winners = sidesLeft.ifEmpty { sides }.flatten().toSet(), said = Notice(how))
}
