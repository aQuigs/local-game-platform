package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Reach
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.mostInARow
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.toldAsSpin
import com.sqftware.gamenight.table.wonBy
import kotlin.math.atan2
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

enum class Group(val told: String, internal val numbers: IntRange) {
    SOLIDS("Solids", Solids),
    STRIPES("Stripes", Stripes);

    val other: Group get() = entries[1 - ordinal]
}

/** What may be done about a break that was no good, or that sank the 8, from what gives up the most to what is picked most often. */
enum class After(val says: Move.Say) {
    SEND_BACK(Move.Say("They break")),
    BREAK(Move.Say("I break")),
    PLAY_ON(Move.Say("Play on")),
    IN_HAND(Move.Say("Ball in hand")),
}

/** The table with the [cue] in the hands of whoever's turn it is, at [seat], or once that has struck, so many ticks into the [shot]. */
data class PoolState(
    val rules: Rules,
    val seat: Seat,

    /** All that are still on the table, but for a cue ball [inHand]. */
    val balls: List<Ball>,
    val cue: PoolCue,
    val isBreak: Boolean = true,
    val inHand: Reach? = Reach.BEHIND_LINE,

    /** What the first seat has, and the other the other, or null while the table is open. */
    val group: Group? = null,
    val shot: Shot? = null,
    val tick: Int = 0,
    val hits: List<PoolTable.Hit> = emptyList(),
    val bends: Map<Int, List<PoolTable.Bend>> = emptyMap(),

    /** What may be done about the break that was just made, where that is asked. */
    val after: List<After> = emptyList(),

    /** What was wrong with the last shot, if anything. */
    val foul: String? = null,
    val winner: Seat? = null,
    val said: Notice? = null,
) {
    val isRolling: Boolean get() = shot != null

    val isAiming: Boolean get() = !isRolling && after.isEmpty() && winner == null

    fun groupOf(seat: Seat): Group? = if (seat.index == 0) group else group?.other

    /** Those that [seat] may hit first: its own, then the 8. On an open table any but the 8, unless all of a group are gone, which can then be claimed. */
    fun targets(seat: Seat): List<Int> {
        val left = balls.map { it.number }.filter { it != 0 }.sorted()
        val own = groupOf(seat)

        return when {
            own != null -> left.filter { it in own.numbers }.ifEmpty { left.filter { it == EIGHT } }
            Group.entries.any { group -> left.none { it in group.numbers } } -> left
            else -> left - EIGHT
        }
    }
}

/**
 * Pool as most play it, 8-ball, by the rules of the World Pool-Billiard Association of 2025. The host rolls the balls. Whoever's turn it is has the cue, which their own screen moves and says here how it is
 * held, for all to see how they line up, and is only checked.
 */
object Pool : Game<PoolState> {
    val board = PileId("table")

    const val EVERY = 2
    const val ONLY_EIGHT = 1
    const val NOTHING = 0
    val callOption = RuleOption.Pick("pool.call", "Call your shots", listOf(EVERY, ONLY_EIGHT, NOTHING), EVERY, words = mapOf(EVERY to "All", ONLY_EIGHT to "Only the 8", NOTHING to "None"))
    val lineOption = RuleOption.Switch("pool.line", "Aiming line", default = true)

    val weakOption = RuleOption.Switch("pool.weak", "Weak break can be played over", default = true)
    val groupOption = RuleOption.Switch("pool.group", "Break gives you your group", default = false)
    val eightOption = RuleOption.Switch("pool.eight", "8 on the break wins", default = false)

    val missOption = RuleOption.Switch("pool.miss", "Table scratch if you miss your ball", default = true)
    val cushionOption = RuleOption.Switch("pool.cushion", "Table scratch if no cushion is hit", default = true)
    val scratchOption = RuleOption.Switch("pool.scratch", "Scratch plays from behind the line", default = false)

    const val IF_SUNK = 0
    const val ALWAYS = 1
    const val NEVER = 2
    val endOption = RuleOption.Pick("pool.end", "Scratch on the 8 loses", listOf(IF_SUNK, ALWAYS, NEVER), IF_SUNK, words = mapOf(IF_SUNK to "If the 8 falls", ALWAYS to "Always", NEVER to "Never"))

    override val name = "8-Ball Pool"
    override val overview = "One player has the solids, the other the stripes. Clear yours off the table, then sink the 8 to win."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val wire = 276
    override val players = 2..2
    override val options = listOf(callOption, lineOption, weakOption, groupOption, eightOption, missOption, cushionOption, scratchOption, endOption)
    override val category = GameCategory.COORDINATION
    // Two go in, one after the other
    override val inPlay = MidGame(11, deal = 3)
    override val hasHands = false

    override fun howToPlay(rules: Rules) = howToPlayBy(rules)

    override fun start(players: Int, rules: Rules, seed: Long): PoolState {
        val breaks = Seat(Random(seed).nextInt(players))

        return PoolState(rules, breaks, racked(seed), PoolCue(breaks)).toAim().copy(said = Notice("breaks", breaks))
    }

    override fun choices(state: PoolState, seat: Seat): List<Choice<PoolState>> = when {
        seat != state.seat || state.isRolling || state.winner != null -> emptyList()
        state.after.isNotEmpty() -> state.after.map { it.says.then { _ -> state.goingOn(it) } }
        else -> listOf(Move.Hold(board).then { state.held(it.held as? PoolCue) })
    }

    override fun onward(state: PoolState) = state.shot?.let { state.rolledOn(it) }

    override fun pause(state: PoolState) = TICK.seconds

    private fun PoolState.canHold(told: PoolCue) =
        told.seat == seat && told.isHeldRight && (told.ball == null || told.ball in table.calls) && (inHand == null || table.isFree(told.at))

    /** With the cue as its holder says they hold it, where they can. Once it is struck, all it takes to set the balls rolling is there. */
    private fun PoolState.held(told: PoolCue?): PoolState {
        if (told == null || !canHold(told)) return this
        val cueBall = balls.firstOrNull { it.number == 0 } ?: Ball(0, told.at)
        val held = told.with(cueBall.at)
        if (!held.isStruck) return copy(cue = held)

        val lying = balls - cueBall + cueBall.struckWith(held)

        return copy(
            balls = lying,
            cue = table.struck(held),
            shot = Shot(targets(seat), inHand == Reach.BEHIND_LINE, lying.frozen()),
            tick = 0,
            hits = emptyList(),
            bends = emptyMap(),
            foul = null,
            said = null,
        )
    }

    private fun PoolState.rolledOn(shot: Shot): PoolState {
        val roll = balls.rolled()
        // Heard as the cue has come to the ball, which it does while the table is seen as it was struck
        val strike = if (tick == 0) listOf(PoolTable.Hit(PoolTable.On.CUE, 0, PoolTable.On.CUE.loudness(balls.last().speed.length))) else emptyList()
        val on = copy(balls = roll.balls, tick = tick + 1, hits = strike + roll.hits, bends = roll.bends)
        val now = shot.on(roll)

        return if (roll.balls.any(Ball::isMoving)) on.copy(shot = now) else on.copy(shot = null, inHand = null).judged(now)
    }

    /** Once all lie still, with what [shot] comes to by the rules. */
    private fun PoolState.judged(shot: Shot): PoolState {
        if (isBreak) return broken(shot, shot.foulOnBreak)

        val foul = shot.foul(rules)
        val hasFinished = EIGHT in shot.made && shot.first == EIGHT && (rules[callOption] == NOTHING || cue.ball == EIGHT && hasSunkCall(shot))
        val isAtEnd = shot.targets == listOf(EIGHT) || cue.ball == EIGHT

        return when {
            shot.isScratched && isAtEnd && rules[endOption] == ALWAYS -> over(seat.other, shot, foul)
            shot.isScratched && hasFinished && rules[endOption] == NEVER -> withEightSpotted().missed("scratches", shot)
            EIGHT in shot.made -> over(if (foul == null && hasFinished) seat else seat.other, shot, foul)
            foul != null -> missed(foul, shot)
            shot.miss != null -> copy(seat = seat.other, said = Notice(shot.miss.orEmpty(), seat)).toAim()
            else -> played(shot)
        }
    }

    private fun PoolState.hasSunkCall(shot: Shot) = shot.sunk.any { (ball, pocket) -> ball == cue.ball && pocket.ordinal == cue.pocket }

    private fun PoolState.over(winner: Seat, shot: Shot, foul: String?) = copy(
        winner = winner,
        foul = foul,
        said = when {
            winner == seat -> Notice("sinks the 8 and wins", seat)
            EIGHT !in shot.made -> Notice("scratches on the 8 and loses", seat)
            foul != null || shot.miss != null -> Notice("sinks the 8 but ${foul ?: shot.miss}", seat)
            cue.ball == EIGHT -> Notice("sinks the 8 in the wrong pocket", seat)
            else -> Notice("sinks the 8 too soon", seat)
        },
    )

    private fun PoolState.missed(foul: String, shot: Shot) =
        copy(seat = seat.other, inHand = if (shot.isScratched && rules[scratchOption]) Reach.BEHIND_LINE else Reach.ANYWHERE, foul = foul, said = Notice(foul, seat)).toAim()

    /** After a shot with nothing wrong with it: whoever sank what they called goes on, and on an open table that gives them their group. */
    private fun PoolState.played(shot: Shot): PoolState {
        val own = groupOf(seat)
        val sunk = when {
            rules[callOption] == EVERY -> cue.ball?.takeIf { hasSunkCall(shot) }
            else -> shot.made.firstOrNull { own == null || it in own.numbers }
        }
        val claimed = if (own == null) Group.entries.firstOrNull { sunk in it.numbers } else null
        val said = when {
            claimed != null -> Notice("sinks the $sunk and has ${claimed.told.lowercase()}", seat)
            sunk != null -> Notice("sinks the $sunk", seat)
            cue.ball in shot.made -> Notice("sinks the ${cue.ball}, but in the wrong pocket", seat)
            shot.made.isNotEmpty() -> Notice("sinks the ${shot.made.first()}" + if (rules[callOption] == EVERY) " without calling it" else ", one of the other's", seat)
            else -> null
        }

        return copy(
            seat = if (sunk != null) seat else seat.other,
            group = grouped(claimed),
            said = said,
        ).toAim()
    }

    /** What the first seat has once whoever's turn it is has [claimed] a group, if they have. */
    private fun PoolState.grouped(claimed: Group?) = if (claimed == null || seat.index == 0) claimed ?: group else claimed.other

    /** After a break: what is asked of whom, if anything is, or else the next shot on an open table. */
    private fun PoolState.broken(shot: Shot, foul: String?): PoolState {
        val hasSunkEight = EIGHT in shot.made
        if (hasSunkEight && rules[eightOption]) return over(if (foul == null) seat else seat.other, shot, foul)
        val isWeak = rules[weakOption] && shot.made.isEmpty() && shot.railed.size < DRIVEN
        val (solids, stripes) = Group.entries.map { group -> shot.made.count { it in group.numbers } }
        val claimed = (if (solids > stripes) Group.SOLIDS else Group.STRIPES).takeIf { rules[groupOption] && foul == null && solids != stripes }
        val after = listOfNotNull(
            After.SEND_BACK.takeIf { isWeak },
            After.BREAK.takeIf { isWeak || hasSunkEight },
            After.PLAY_ON.takeUnless { shot.isScratched || hasSunkEight && foul != null },
            After.IN_HAND.takeIf { foul != null },
        )
        val now = copy(
            seat = if (foul == null && shot.made.isNotEmpty()) seat else seat.other,
            group = grouped(claimed),
            foul = foul,
            said = when {
                foul != null -> Notice(if (hasSunkEight) "sinks the 8 but $foul" else foul, seat)
                isWeak -> Notice("drives fewer than four balls to a cushion", seat)
                hasSunkEight -> Notice("sinks the 8 on the break", seat)
                shot.made.isNotEmpty() -> Notice("sinks ${shot.made.size} on the break" + claimed?.let { " and has ${it.told.lowercase()}" }.orEmpty(), seat)
                else -> null
            },
        )

        return if (after.size > 1) now.copy(after = after) else now.goingOn(after.single())
    }

    private fun PoolState.goingOn(chosen: After): PoolState = when (chosen) {
        After.PLAY_ON -> copy(after = emptyList(), isBreak = false).withEightSpotted().toAim()
        After.IN_HAND -> copy(after = emptyList(), isBreak = false, inHand = Reach.BEHIND_LINE, balls = balls.filter { it.number != 0 }).withEightSpotted().toAim()
        After.BREAK -> rackedAgain(seat)
        After.SEND_BACK -> rackedAgain(seat.other)
    }

    private fun PoolState.rackedAgain(breaks: Seat) =
        copy(seat = breaks, balls = racked(balls.sumOf { it.at.x.toBits() }), group = null, after = emptyList(), inHand = Reach.BEHIND_LINE, said = Notice("breaks", breaks)).toAim()

    private fun PoolState.withEightSpotted() = if (balls.any { it.number == EIGHT }) this else copy(balls = balls.withSpotted(EIGHT))

    /** With the cue in the hands of whoever is next, at the nearest ball that they may hit, and a cue ball in hand near where it is shot from. */
    private fun PoolState.toAim(): PoolState {
        val lying = if (inHand == null) balls else balls.filter { it.number != 0 }
        val next = copy(balls = lying, cue = PoolCue(seat))
        val from = balls.firstOrNull { it.number == 0 && inHand == null }?.at ?: next.table.holding(Vector(0.0, PoolTable.HEAD_STRING))
        val ahead = lying.filter { it.number in next.targets(seat) }.minByOrNull { (it.at - from).length }?.let { it.at - from }

        return next.copy(cue = PoolCue(seat, if (ahead == null) 0 else PoolCue.toward(atan2(ahead.x, ahead.y))).with(from))
    }

    private val PoolState.table
        get() = PoolTable(
            balls.map { PoolTable.Ball(it.number, PoolTable.fine(it.at.x), PoolTable.fine(it.at.y), -PoolTable.fine(it.fallen), it.turned.told, it.spins.toldAsSpin, bends[it.number].orEmpty()) },
            tick,
            hits,
            inHand.takeIf { isAiming },
            calls = if (!isAiming || isBreak || rules[callOption] == NOTHING) emptyList() else targets(seat).filter { it == EIGHT || rules[callOption] == EVERY },
            hasLine = rules[lineOption],
        )

    override fun view(state: PoolState, seat: Seat): TableView {
        val left = Group.entries.joinToString(" and ") { group -> "${state.balls.count { it.number in group.numbers }} ${group.told.lowercase()}" }

        return TableView(
            listOf(PileView(board, "Pool table with $left", PileLayout.STACK, listOf(state.cue, state.table), kind = PieceKind.POOL_TABLE)),
            state.said,
            facts = seats(2).map { each -> state.groupOf(each)?.let { Fact(it.told, state.left(it), setOf(each)) } ?: Fact("Open table", seats = setOf(each)) },
            // Nobody shoots by mistake
            holdsTaps = state.after.isNotEmpty(),
            ask = when {
                seat != state.seat || state.isRolling || state.winner != null -> ""
                state.after.isNotEmpty() -> "What now?"
                state.isBreak -> "Break: place the cue ball behind the line"
                state.inHand == Reach.BEHIND_LINE -> "Ball in hand: place it behind the line"
                state.inHand != null -> "Ball in hand: place it anywhere"
                else -> state.goal
            },
        )
    }

    private fun PoolState.left(group: Group) = balls.count { it.number in group.numbers }.let { if (it == 0) "all sunk" else "$it left" }

    /** What whoever's turn it is tries to do. */
    private val PoolState.goal
        get() = when (groupOf(seat)?.takeUnless { targets(seat) == listOf(EIGHT) }) {
            Group.SOLIDS -> "Sink a solid"
            Group.STRIPES -> "Sink a stripe"
            null -> if (group == null) "Sink a solid or a stripe" else "Sink the 8"
        }

    override fun outcome(state: PoolState): Outcome? = state.winner?.let { wonBy(setOf(it)) }

    override val stats: Stats<PoolState> = Stats(
        sum("Balls sunk") { seat -> if (before.isRolling && before.seat == seat) before.objects - after.objects else 0 },
        mostInARow("Most shots in a row") { seat -> if (before.isRolling && !after.isRolling && before.seat == seat) (after.winner ?: after.seat) == seat else null },
        count("Fouls") { seat -> before.isRolling && before.seat == seat && after.foul != null },
        totals = listOf(Total("shot") { if (!before.isRolling && after.isRolling) 1 else 0 }),
    )

    private val PoolState.objects get() = balls.count { it.number != 0 }

    /** How many object balls a break that sinks none has to drive to a cushion. */
    private const val DRIVEN = 4
}
