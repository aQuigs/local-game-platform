package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PoolTable.Reach
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlinx.serialization.Serializable

internal const val EIGHT = 8
internal val Solids = 1..7
internal val Stripes = 9..15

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

@Serializable
data class Eight(
    /** What the first seat has, and the other the other, or null while the table is open. */
    val group: Group? = null,

    /** What may be done about the break that was just made, where that is asked. */
    val after: List<After> = emptyList(),
) : Kept {
    override val asks get() = if (after.isEmpty()) null else "What now?"

    fun groupOf(seat: Seat): Group? = if (seat.index == 0) group else group?.other
}

/** Pool as most play it, by the rules of the World Pool-Billiard Association of 2025. */
object EightBall : Pool<Eight>(Eight()) {
    override val callOption = calling("pool.call", EIGHT, default = EVERY)

    val weakOption = RuleOption.Switch("pool.weak", "Weak break can be played over", default = true)
    val groupOption = RuleOption.Switch("pool.group", "Break gives you your group", default = false)
    val eightOption = RuleOption.Switch("pool.eight", "8 on the break wins", default = false)

    val scratchOption = RuleOption.Switch("pool.scratch", "Scratch plays from behind the line", default = false)

    const val IF_SUNK = 0
    const val ALWAYS = 1
    const val NEVER = 2
    val endOption = RuleOption.Pick("pool.end", "Scratch on the 8 loses", listOf(IF_SUNK, ALWAYS, NEVER), IF_SUNK, words = mapOf(IF_SUNK to "If the 8 falls", ALWAYS to "Always", NEVER to "Never"))

    override val name = "8-Ball Pool"
    override val overview = "One player has the solids, the other the stripes. Clear yours off the table, then sink the 8 to win."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = PoolState.serializer(Eight.serializer())
    override val wire = 278
    override val options = listOf(callOption, lineOption, strayOption, weakOption, groupOption, eightOption, missOption, cushionOption, scratchOption, endOption)
    // Two go in, one after the other
    override val inPlay = MidGame(11, deal = 3)

    override fun howToPlay(rules: Rules) = howToPlayEightBall(rules)

    /** Fifteen in a triangle whose front ball lies on the foot spot: the 8 in the middle, a solid and a stripe in the corners at the back, and the rest as they come. */
    override fun racked(seed: Long): List<Ball> {
        val random = Random(seed)
        val corners = listOf(Solids.random(random), Stripes.random(random)).shuffled(random)
        val rest = ((Solids + Stripes) - corners.toSet()).shuffled(random)

        return (rest.take(4) + EIGHT + rest.subList(4, 9) + corners.first() + rest.drop(9) + corners.last()).racked(rows = 1..5, random)
    }

    private val PoolState<Eight>.group get() = kept.groupOf(seat)

    /** Its own, then the 8. On an open table any but the 8, unless all of a group are gone, which can then be claimed. */
    override fun PoolState<Eight>.targets(): List<Int> {
        val left = this.left
        val own = group

        return when {
            own != null -> left.filter { it in own.numbers }.ifEmpty { left.filter { it == EIGHT } }
            Group.entries.any { group -> left.none { it in group.numbers } } -> left
            else -> left - EIGHT
        }
    }

    override fun PoolState<Eight>.calls() = if (rules[callOption] == NOTHING) emptyList() else targets().filter { it == EIGHT || rules[callOption] == EVERY }

    override fun PoolState<Eight>.missing() = listOf(EIGHT) - left.toSet()

    override fun PoolState<Eight>.sayings() = kept.after.map { it.says.then { _ -> goingOn(it) } }

    override fun PoolState<Eight>.judged(shot: Shot): PoolState<Eight> {
        // A break has no more to do than to hit the rack
        if (isBreak) return broken(shot, shot.scratch ?: "fouls: ${shot.miss}".takeIf { shot.first == null })

        val foul = shot.foul(rules)
        val hasFinished = EIGHT in shot.made && shot.first == EIGHT && isAsCalled(EIGHT, shot)
        val isAtEnd = shot.targets == listOf(EIGHT) || cue.ball == EIGHT

        return when {
            shot.isScratched && isAtEnd && rules[endOption] == ALWAYS -> over(seat.other, shot, foul)
            shot.isScratched && hasFinished && rules[endOption] == NEVER -> missed("scratches", shot)
            EIGHT in shot.made -> over(if (foul == null && hasFinished) seat else seat.other, shot, foul)
            foul != null -> missed(foul, shot)
            shot.miss != null -> handed(seat.other, Notice(shot.miss.orEmpty(), seat))
            else -> played(shot)
        }
    }

    private fun PoolState<Eight>.over(winner: Seat, shot: Shot, foul: String?) = copy(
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

    private fun PoolState<Eight>.missed(foul: String, shot: Shot) =
        handed(seat.other, Notice(foul, seat), inHand = if (shot.isScratched && rules[scratchOption]) Reach.BEHIND_LINE else Reach.ANYWHERE, foul = foul)

    /** After a shot with nothing wrong with it: whoever sank what they called goes on, and on an open table that gives them their group. */
    private fun PoolState<Eight>.played(shot: Shot): PoolState<Eight> {
        val own = group
        val sunk = when {
            rules[callOption] == EVERY -> cue.ball?.takeIf { hasSunkCall(shot) }
            else -> shot.made.firstOrNull { own == null || it in own.numbers }
        }
        val claimed = if (own == null) Group.entries.firstOrNull { sunk in it.numbers } else null
        val said = when {
            claimed != null -> Notice("sinks the $sunk and has ${claimed.told.lowercase()}", seat)
            sunk != null -> Notice("sinks the $sunk", seat)
            shot.made.isEmpty() -> null
            rules[callOption] == EVERY -> Notice(uncalled(shot), seat)
            else -> Notice("sinks the ${shot.made.first()}, one of the other's", seat)
        }

        return handed(if (sunk != null) seat else seat.other, said, kept = Eight(grouped(claimed)))
    }

    /** What the first seat has once whoever's turn it is has [claimed] a group, if they have. */
    private fun PoolState<Eight>.grouped(claimed: Group?) = if (claimed == null || seat.index == 0) claimed ?: kept.group else claimed.other

    /** After a break: what is asked of whom, if anything is, or else the next shot on an open table. */
    private fun PoolState<Eight>.broken(shot: Shot, foul: String?): PoolState<Eight> {
        val hasSunkEight = EIGHT in shot.made
        if (hasSunkEight && rules[eightOption]) return over(if (foul == null) seat else seat.other, shot, foul)
        val weakness = shot.weakness.takeIf { rules[weakOption] }
        val (solids, stripes) = Group.entries.map { group -> shot.made.count { it in group.numbers } }
        val claimed = (if (solids > stripes) Group.SOLIDS else Group.STRIPES).takeIf { rules[groupOption] && foul == null && solids != stripes }
        val after = listOfNotNull(
            After.SEND_BACK.takeIf { weakness != null },
            After.BREAK.takeIf { weakness != null || hasSunkEight },
            After.PLAY_ON.takeUnless { shot.isScratched || hasSunkEight && foul != null },
            After.IN_HAND.takeIf { foul != null },
        )
        val now = copy(
            seat = if (foul == null && shot.made.isNotEmpty()) seat else seat.other,
            kept = Eight(grouped(claimed), after),
            foul = foul,
            said = when {
                foul != null -> Notice(if (hasSunkEight) "sinks the 8 but $foul" else foul, seat)
                weakness != null -> Notice(weakness, seat)
                hasSunkEight -> Notice("sinks the 8 on the break", seat)
                shot.made.isNotEmpty() -> Notice("sinks ${shot.made.size} on the break" + claimed?.let { " and has ${it.told.lowercase()}" }.orEmpty(), seat)
                else -> null
            },
        )

        return if (after.size > 1) now else now.goingOn(after.single())
    }

    private fun PoolState<Eight>.goingOn(chosen: After): PoolState<Eight> = when (chosen) {
        After.PLAY_ON -> handed(seat, said, kept = Eight(kept.group), foul = foul)
        After.IN_HAND -> handed(seat, said, kept = Eight(kept.group), inHand = Reach.BEHIND_LINE, foul = foul)
        After.BREAK -> rackedAgain(seat)
        After.SEND_BACK -> rackedAgain(seat.other)
    }

    private fun PoolState<Eight>.rackedAgain(breaks: Seat) = opened(rules, breaks, balls.sumOf { it.at.x.toBits() })

    override fun PoolState<Eight>.facts() = seats(2).map { each -> kept.groupOf(each)?.let { Fact(it.told, told(it), setOf(each)) } ?: Fact("Open table", seats = setOf(each)) }

    private fun PoolState<Eight>.told(group: Group) = left(group).let { if (it == 0) "all sunk" else "$it left" }

    override fun PoolState<Eight>.described() = Group.entries.joinToString(" and ") { "${left(it)} ${it.told.lowercase()}" }

    private fun PoolState<Eight>.left(group: Group) = balls.count { it.number in group.numbers }

    override fun PoolState<Eight>.goal() = when (group?.takeUnless { targets() == listOf(EIGHT) }) {
        Group.SOLIDS -> "Sink a solid"
        Group.STRIPES -> "Sink a stripe"
        null -> if (kept.group == null) "Sink a solid or a stripe" else "Sink the 8"
    }
}
