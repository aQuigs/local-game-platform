package com.sqftware.gamenight.games.secrethitler

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** Secret Hitler: most players are Liberals, and the rest are secretly Fascists, who want six Fascist policies passed or their Hitler elected Chancellor. */
object SecretHitler : Game<SecretHitlerState> {
    override val name = "Secret Hitler"
    override val overview = "Liberals and Fascists elect governments and pass policies in 1930s Germany. The Fascists know each other, the Liberals don't, and one player is secretly Hitler."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = SecretHitlerState.serializer()
    override val players = 5..10
    override val category = GameCategory.SOCIAL
    override val hasHands = true
    override val takesTurns = false
    override val wire = 260
    override val inPlay get() = recorded
    override val glimpse = MidGame(44)

    val rebalanced = RuleOption.Switch("secrethitler.rebalanced", "Rebalanced", default = false)
    override val options = listOf(rebalanced)

    internal val callVote = Move.Say("Call the vote")
    internal val nein = Move.Say("Nein")
    internal val ja = Move.Say("Ja!")
    internal val veto = Move.Say("Veto this agenda")
    internal val refuse = Move.Say("Refuse the veto")
    internal val agree = Move.Say("Agree to the veto")
    internal val putBack = Move.Say("Put them back")
    internal val giveBack = Move.Say("Give it back")

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): SecretHitlerState {
        val random = Random(seed)
        val fascists = (players - 3) / 2
        val roles = FASCISTS.shuffled(random).take(fascists) + Print.HITLER + LIBERALS.shuffled(random).take(players - fascists - 1)
        val president = seats(players).random(random)
        val isRebalanced = rules[rebalanced]
        val head = if (isRebalanced && players == 6) 1 else 0
        val left = if (isRebalanced && players in listOf(7, 9)) 1 else 0

        return SecretHitlerState(
            roles.shuffled(random),
            president,
            random.nextLong(),
            deck = (List(LIBERAL_TILES) { Policy.LIBERAL } + List(FASCIST_TILES - head - left) { Policy.FASCIST }).shuffled(random),
            enacted = List(head) { Enacted(Policy.FASCIST) },
            notice = Notice("runs for President first. Peek at your cards!", president, Sound.NIGHTFALL),
        )
    }

    override fun choices(state: SecretHitlerState, seat: Seat): List<Choice<SecretHitlerState>> = with(state) {
        when (stage) {
            Stage.Nominating if seat == president -> pointing(eligible - setOfNotNull(chancellor)) { copy(chancellor = it) } +
                listOfNotNull(chancellor?.let { picked -> callVote.then { copy(stage = Stage.Voting, votes = emptyMap(), notice = Notice("wants ${picked.named} as Chancellor. Vote!", president)) } })

            Stage.Voting if seat in living - votes.keys -> listOf(nein to false, ja to true).map { (say, isFor) -> say.then { copy(votes = votes + (seat to isFor)) } }

            Stage.Discarding if seat == president -> held.mapIndexed { at, policy -> Move.Play(tiles(seat), listOf(at), discards, word = "Discard").then { passingOn(policy) } }

            is Stage.Enacting if seat == chancellor -> listOfNotNull(veto.takeIf { hasVeto && !stage.isRefused }?.then { copy(stage = Stage.Vetoing, notice = Notice("wishes to veto this agenda", seat)) }) +
                held.mapIndexed { at, policy -> Move.Play(tiles(seat), listOf(at), space(policy, passed(policy)), word = "Enact").then { enacting(policy) } }

            Stage.Vetoing if seat == president -> listOf(
                refuse.then { copy(stage = Stage.Enacting(isRefused = true), notice = Notice("refuses the veto", seat)) },
                agree.then { copy(tiles = emptyList(), discarded = discarded + tiles).failed(Notice("agrees to the veto", seat)) },
            )

            is Stage.Using if seat == president -> pointing(targets(stage.power) - setOfNotNull(stage.at)) { copy(stage = stage.copy(at = it)) } +
                listOfNotNull(stage.at?.let { at -> Move.Say(stage.power.says).then { using(stage.power, at) } })

            Stage.Peeking if seat == president -> listOf(putBack.then { nextRound().copy(notice = Notice("puts the three policies back", seat)) })

            is Stage.Looking if seat == president -> listOf(giveBack.then { nextRound().copy(notice = Notice("gives ${stage.at.named} the card back", seat)) })

            else -> emptyList()
        }
    }

    /** A pick of any of [those], which may change until a button is pressed. */
    private fun pointing(those: Collection<Seat>, picking: (Seat) -> SecretHitlerState) = those.map { Move.Point(it).then { (at) -> picking(at) } }

    override fun onward(state: SecretHitlerState): SecretHitlerState? = with(state) {
        when (stage) {
            Stage.Voting if votes.keys == living.toSet() -> counted()
            Stage.Asked -> if (isHitler(chancellor!!)) won(Notice("is Hitler", chancellor)) else inSession(Notice("isn't Hitler", chancellor))
            Stage.Failed -> afterFailing()
            Stage.Told -> settled()
            is Stage.Executed -> if (isHitler(stage.seat)) won(Notice("was Hitler", stage.seat)) else nextRound().copy(notice = Notice("wasn't Hitler", stage.seat))
            Stage.Ending.WON -> copy(stage = Stage.Ending.REVEALED)
            Stage.Ending.REVEALED -> copy(stage = Stage.Ending.OVER)
            else -> null
        }
    }

    override fun pause(state: SecretHitlerState) = when (state.stage) {
        Stage.Voting -> 1.5.seconds
        Stage.Asked, Stage.Failed, is Stage.Executed -> 3.seconds
        is Stage.Ending -> 4.seconds
        else -> 2.5.seconds
    }

    override fun outcome(state: SecretHitlerState) = with(state) {
        if (stage == Stage.Ending.OVER) everyone.groupBy { isFascist(it) }.values.wonBy(everyone.filter { isFascist(it) != isLiberalWin }) else null
    }

    override fun view(state: SecretHitlerState, seat: Seat) = state.seenBy(seat)

    override val stats: Stats<SecretHitlerState> = Stats(
        count("Times elected") { seat -> isElection && seat in after.government },
        atTheEnd("Liberal policies passed") { seat -> passed(Policy.LIBERAL, seat) },
        atTheEnd("Fascist policies passed") { seat -> passed(Policy.FASCIST, seat) },
        count("Ja! to a Fascist") { seat -> moveOf(seat) == ja && (before.government - seat).any { before.isFascist(it) } },
        rounds = Rounds("policy", "policies", "Policies passed", points = { state -> state.passedBySide() }) { after.enacted.size > before.enacted.size },
        totals = listOf(Total("government voted down", "governments voted down") { if (before.stage == Stage.Voting && after.stage == Stage.Failed) 1 else 0 }),
    )

    /** With the Liberals second, whose line is then blue, as their policies are. */
    private fun SecretHitlerState.passedBySide(): Map<Set<Seat>, Int> =
        listOf(Policy.FASCIST, Policy.LIBERAL).associate { policy -> everyone.filter { isFascist(it) == (policy == Policy.FASCIST) }.toSet() to passed(policy) }

    private val Change<SecretHitlerState>.isElection get() = before.stage == Stage.Voting && (after.stage == Stage.Asked || after.stage == Stage.Discarding)

    val deck = PileId("deck")
    val discards = PileId("discard")
    val tracker = PileId("tracker")

    /** Where the policy that comes after so many of its kind goes. */
    fun space(policy: Policy, after: Int) = PileId("${policy.word} ${after + 1}")
    fun sign(seat: Seat) = PileId("sign", seat)
    fun ballot(seat: Seat) = PileId("vote", seat)
    fun tiles(seat: Seat) = PileId("tiles", seat)
    fun envelope(seat: Seat) = PileId("role", seat)
    fun lent(seat: Seat) = PileId("passed", seat)

    private const val LIBERAL_TILES = 6
    private const val FASCIST_TILES = 11
    internal val LIBERALS = listOf(Print.LIBERAL_A, Print.LIBERAL_B, Print.LIBERAL_C, Print.LIBERAL_D, Print.LIBERAL_E, Print.LIBERAL_F)
    internal val FASCISTS = listOf(Print.FASCIST_A, Print.FASCIST_B, Print.FASCIST_C)
}
