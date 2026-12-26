package com.sqftware.gamenight.games.secrethitler

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.ORDINALS
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** What a tile is of, and how many of those passed win the game. */
enum class Policy(val word: String, val toWin: Int, val print: Print) {
    LIBERAL("Liberal", 5, Print.LIBERAL_POLICY),
    FASCIST("Fascist", 6, Print.FASCIST_POLICY),
}

/** What a President who passes a Fascist policy may have to do: what it [does], as everyone is told, and where that is to a player of their choice, what it [asks] them first and what the button [says]. */
enum class Power(val does: String, val asks: String = "", val says: String = "") {
    PEEK("looks at the next three policies"),
    INVESTIGATE("investigates a player", "Whose party card will you see?", "Investigate"),
    SPECIAL_ELECTION("calls a special election", "Who runs for President next?", "Nominate"),
    EXECUTION("executes a player", "Who will you execute?", "Execute"),
    ;

    companion object {
        /** What comes with so many Fascist policies [passed]. */
        fun of(players: Int, passed: Int): Power? = when (passed) {
            1 -> INVESTIGATE.takeIf { players >= 9 }
            2 -> INVESTIGATE.takeIf { players >= 7 }
            3 -> if (players >= 7) SPECIAL_ELECTION else PEEK
            4, 5 -> EXECUTION
            else -> null
        }
    }
}

/** What the table waits for. */
@Serializable
sealed interface Stage {
    /** For whoever runs for President to pick a Chancellor. */
    @Serializable
    data object Nominating : Stage

    /** For everyone's vote, and then for them to be turned up together. */
    @Serializable
    data object Voting : Stage

    /** For everyone to wonder whether the new Chancellor is Hitler. */
    @Serializable
    data object Asked : Stage

    /** For the President to discard one of three tiles. */
    @Serializable
    data object Discarding : Stage

    /** For the Chancellor to enact one of two, or to ask for a veto unless one [isRefused]. */
    @Serializable
    data class Enacting(val isRefused: Boolean = false) : Stage

    /** For the President to agree to a veto or refuse it. */
    @Serializable
    data object Vetoing : Stage

    /** For everyone to have seen who voted a government down, or that it agreed on a veto. */
    @Serializable
    data object Failed : Stage

    /** For everyone to have seen a policy pass, before what comes of it. */
    @Serializable
    data object Told : Stage

    /** For the President to pick someone to use a [power] on, now [at] one, which may change. */
    @Serializable
    data class Using(val power: Power, val at: Seat? = null) : Stage

    /** For the President to have seen the next three tiles. */
    @Serializable
    data object Peeking : Stage

    /** For the President to have seen the party card of the one [at] whom they looked. */
    @Serializable
    data class Looking(val at: Seat) : Stage

    /** For everyone to wonder whether whoever was just executed was Hitler. */
    @Serializable
    data class Executed(val seat: Seat) : Stage

    /** For everyone to have seen how it ended, and then who was who. */
    @Serializable
    enum class Ending : Stage { WON, REVEALED, OVER }
}

@Serializable
data class Government(val president: Seat, val chancellor: Seat)

/** A policy on its track, and the two who passed it, or nobody where the people did or the game started with it. */
@Serializable
data class Enacted(val policy: Policy, val by: Set<Seat> = emptySet())

@Serializable
data class SecretHitlerState(
    /** Of each seat in turn. */
    val roles: List<Print>,
    /** Who is President, or runs for it. */
    val president: Seat,
    /** Feeds each shuffle. */
    val seed: Long,
    /** The tiles to draw, the next one first. */
    val deck: List<Policy>,
    val discarded: List<Policy> = emptyList(),
    /** Those that the President or then the Chancellor holds. */
    val tiles: List<Policy> = emptyList(),
    val enacted: List<Enacted> = emptyList(),
    val stage: Stage = Stage.Nominating,
    /** Who is Chancellor, or may be. */
    val chancellor: Seat? = null,
    /** Who votes for them, of those who have voted. They stay in sight until the next vote. */
    val votes: Map<Seat, Boolean> = emptyMap(),
    /** How many governments in a row have come to nothing. */
    val failures: Int = 0,
    /** The last to be elected, unless the people have passed a policy since. */
    val last: Government? = null,
    /** Whose turn it last was to run, from whom the next is counted, also after a special election. */
    val turn: Seat = president,
    val dead: Set<Seat> = emptySet(),
    /** Whose party card has been seen, and by whom. */
    val investigated: Map<Seat, Seat> = emptyMap(),
    /** Who became Chancellor when Hitler would have won by it. */
    val cleared: Set<Seat> = emptySet(),
    val notice: Notice? = null,
) {
    val everyone: List<Seat> get() = seats(roles.size)
    val living: List<Seat> get() = everyone - dead
    val government: Set<Seat> get() = setOfNotNull(president, chancellor)

    /** Who can't be Chancellor for having just been in office. */
    val limited: Set<Seat> get() = last?.run { setOfNotNull(chancellor, president.takeIf { living.size > FEW }) }.orEmpty() - dead
    val eligible: List<Seat> get() = living - president - limited

    val hasVeto: Boolean get() = passed(Policy.FASCIST) >= FOR_VETO

    /** Whether Hitler wins by being elected Chancellor. */
    val isDangerous: Boolean get() = passed(Policy.FASCIST) >= FOR_HITLER

    /** Whether so many governments in a row have failed that the people pass a policy. */
    val isInChaos: Boolean get() = failures == TO_CHAOS

    val isWhoSeen: Boolean get() = stage is Stage.Ending && stage > Stage.Ending.WON

    /** The tiles as they lie in a hand, in no order that tells anything to a President who saw them on the pile. */
    val held: List<Policy> get() = tiles.shuffled(Random(seed))

    /** Whether a track is full, and so the game won by policies and not by who Hitler was. */
    val isTrackFull: Boolean get() = Policy.entries.any { passed(it) == it.toWin }

    /** Whose win it is, once the game is won. */
    val isLiberalWin: Boolean get() = passed(Policy.LIBERAL) == Policy.LIBERAL.toWin || dead.any(::isHitler)

    fun passed(policy: Policy): Int = enacted.count { it.policy == policy }
    fun passed(policy: Policy, by: Seat): Int = enacted.count { it.policy == policy && by in it.by }
    fun isHitler(seat: Seat): Boolean = roles[seat.index] == Print.HITLER
    fun isFascist(seat: Seat): Boolean = roles[seat.index] !in SecretHitler.LIBERALS

    companion object {
        const val FEW = 5
        const val FOR_HITLER = 3
        const val FOR_VETO = 5
        const val TO_CHAOS = 3
        const val DRAWN = 3
    }
}

/** With enough tiles to draw, for which the discards are shuffled in where they have to be. */
internal fun SecretHitlerState.replenished(): SecretHitlerState {
    if (deck.size >= SecretHitlerState.DRAWN) return this
    val random = Random(seed)

    return copy(deck = (deck + discarded).shuffled(random), discarded = emptyList(), seed = random.nextLong())
}

/** Where the next in turn runs for President. */
internal fun SecretHitlerState.nextRound(): SecretHitlerState {
    val next = living.inTurnAfter(turn).first()

    return replenished().copy(stage = Stage.Nominating, president = next, turn = next, chancellor = null)
}

internal fun SecretHitlerState.counted(): SecretHitlerState {
    val ayes = votes.values.count { it }
    val noes = votes.size - ayes
    val elected = checkNotNull(chancellor)
    val said = "Elected, $ayes to $noes"

    return when {
        ayes <= noes -> failed(Notice("Voted down, $ayes to $noes"))
        isDangerous && elected !in cleared -> copy(last = Government(president, elected), stage = Stage.Asked, notice = Notice("$said. Is ${elected.named} Hitler?"))
        else -> copy(last = Government(president, elected)).inSession(Notice(said))
    }
}

/** With one government more that came to nothing, as [notice] tells. */
internal fun SecretHitlerState.failed(notice: Notice): SecretHitlerState = copy(failures = failures + 1, stage = Stage.Failed).run {
    if (isInChaos) copy(notice = notice.copy(text = "${notice.text}. The top policy passes!", sound = Sound.BUST)) else copy(notice = notice)
}

/** What comes of that. */
internal fun SecretHitlerState.afterFailing(): SecretHitlerState =
    if (isInChaos) replenished().run { copy(deck = deck.drop(1), last = null).with(Enacted(deck.first())) } else nextRound()

internal fun SecretHitlerState.inSession(notice: Notice): SecretHitlerState = copy(
    stage = Stage.Discarding,
    tiles = deck.take(SecretHitlerState.DRAWN),
    deck = deck.drop(SecretHitlerState.DRAWN),
    cleared = if (isDangerous) cleared + chancellor!! else cleared,
    notice = notice,
)

/** With the other two in the hand of the Chancellor. */
internal fun SecretHitlerState.passingOn(discard: Policy): SecretHitlerState = copy(
    stage = Stage.Enacting(),
    tiles = tiles - discard,
    discarded = discarded + discard,
    seed = Random(seed).nextLong(),
    notice = Notice("hands ${chancellor!!.named} two policies", president),
)

internal fun SecretHitlerState.enacting(policy: Policy): SecretHitlerState =
    copy(tiles = emptyList(), discarded = discarded + (tiles - policy)).with(Enacted(policy, government))

internal fun SecretHitlerState.with(passed: Enacted): SecretHitlerState = copy(enacted = enacted + passed, failures = 0).run {
    val policy = passed.policy
    val said = "A ${policy.word} policy passes"

    if (isTrackFull) won(Notice("$said, the ${ORDINALS[policy.toWin - 1]}")) else copy(stage = Stage.Told, notice = Notice(said))
}

/** What comes of the policy just passed: a power that its President has to use, or the next round. */
internal fun SecretHitlerState.settled(): SecretHitlerState {
    val (policy, by) = enacted.last()
    val power = Power.of(roles.size, passed(policy))?.takeIf { policy == Policy.FASCIST && by.isNotEmpty() } ?: return nextRound()

    return replenished().copy(stage = if (power == Power.PEEK) Stage.Peeking else Stage.Using(power), notice = Notice(power.does, president))
}

internal fun SecretHitlerState.targets(power: Power): List<Seat> = living - president - if (power == Power.INVESTIGATE) investigated.keys else emptySet()

internal fun SecretHitlerState.using(power: Power, at: Seat): SecretHitlerState = when (power) {
    Power.PEEK -> error("It is used on nobody")
    Power.INVESTIGATE -> copy(stage = Stage.Looking(at), investigated = investigated + (at to president), notice = Notice("looks at ${at.named}'s party card", president))
    Power.SPECIAL_ELECTION -> copy(stage = Stage.Nominating, president = at, chancellor = null, notice = Notice("has ${at.named} run for President next", president))
    Power.EXECUTION -> copy(stage = Stage.Executed(at), dead = dead + at, notice = Notice("formally executes ${at.named}", president, Sound.BLAST))
}

internal fun SecretHitlerState.won(why: Notice): SecretHitlerState = copy(
    stage = Stage.Ending.WON,
    notice = why.copy(text = "${why.text}. The ${if (isLiberalWin) "Liberals" else "Fascists"} win!", sound = if (isLiberalWin) Sound.CHEER else Sound.BUST),
)
