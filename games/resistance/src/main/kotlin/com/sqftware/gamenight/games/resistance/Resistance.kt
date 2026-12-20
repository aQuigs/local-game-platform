package com.sqftware.gamenight.games.resistance

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** What the table waits for. */
sealed interface Stage {
    /** For the leader to choose a team. */
    data object Choosing : Stage

    /** For everyone's vote, and then for them to be turned up together. */
    data object Voting : Stage

    /** For each of the team to play a card: what they have [played]. */
    data class OnMission(val played: Map<Seat, Print> = emptyMap()) : Stage

    /** For everyone to have seen the cards that were played, of which so many have been [turned] up. */
    data class Turning(val turned: Int = 0) : Stage

    /** For everyone to have seen how it ended, and then who was who. */
    enum class Ending : Stage { WON, REVEALED, OVER }
}

/** Who went on a mission, how many Fails they played, and whether it was a success all the same. */
data class Mission(val team: Set<Seat>, val fails: Int, val isSuccess: Boolean)

data class ResistanceState(
    /** Of each seat in turn. */
    val roles: List<Print>,
    val leader: Seat,
    /** Feeds each shuffle. */
    val seed: Long,
    val stage: Stage = Stage.Choosing,
    /** It stays in sight, with its votes and cards, until the next leader picks someone. */
    val team: Set<Seat> = emptySet(),
    /** Who approves of the team, of those who have voted. */
    val votes: Map<Seat, Boolean> = emptyMap(),
    /** What the team played, shuffled. */
    val cards: List<Print> = emptyList(),
    /** How many teams have been turned down for this mission. */
    val rejections: Int = 0,
    /** Each mission so far, as it went. */
    val results: List<Mission> = emptyList(),
    val notice: Notice? = null,
)

/** The Resistance: most players are loyal and some are spies, who know each other and want three of five missions to fail. */
object Resistance : Game<ResistanceState> {
    override val name = "The Resistance"
    override val players = 5..10
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.SOCIAL
    override val inPlay = MidGame(25)
    override val hasHands = true
    override val takesTurns = false

    private const val TO_WIN = 3
    private const val VOTES = 5

    /** How many go on each mission. */
    private fun teams(players: Int) = when (players) {
        5 -> listOf(2, 3, 2, 3, 3)
        6 -> listOf(2, 3, 4, 3, 4)
        7 -> listOf(2, 3, 3, 4, 4)
        else -> listOf(3, 4, 4, 5, 5)
    }

    /** From this many players, the fourth mission only fails with two. */
    private const val MANY = 7
    private const val HARD_TO_FAIL = 3

    internal val SPIES = listOf(Print.SPY_A, Print.SPY_B, Print.SPY_C, Print.SPY_D)
    internal val LOYAL = Print.sheets.getValue(Deck.LOYALTY) - SPIES.toSet()

    internal fun spies(players: Int) = (players + 2) / 3

    override fun howToPlay(rules: Rules) = paragraphs(
        "Most of you are in the Resistance, and the rest are spies. Peek at your card to see which you are. The spies see who the other spies are, too.",
        "There are five missions. The Resistance wins if three succeed, and the spies win if three fail.",
        "The leader picks a team for the mission: the number on it says how many. Tap players to add them or take them off, yourself included. Talk about it first. You can say anything, and lie.",
        "Then everyone votes on the team. If more than half approve, it goes. If not, the next player leads, and picks another. If five teams in a row are turned down, the spies win.",
        "Everyone on the team peeks and plays a card in secret. The Resistance has to play Success. A spy can play Fail.",
        "The cards are shuffled and turned up. One Fail, and the mission fails. With seven players or more, it takes two on the fourth mission.",
        "The table keeps count: at the top, how many Fails each mission had, and under each name, which missions they were on.",
    )

    val missions = PileId("missions")
    val played = PileId("played")

    fun tokens(seat: Seat) = PileId("tokens", seat)
    fun vote(seat: Seat) = PileId("vote", seat)
    fun role(seat: Seat) = PileId("role", seat)
    fun cards(seat: Seat) = PileId("cards", seat)

    internal val callVote = Move.Say("Call the vote")
    internal val approve = Move.Say("Approve")
    internal val reject = Move.Say("Reject")

    override fun start(players: Int, rules: Rules, seed: Long): ResistanceState {
        val random = Random(seed)
        val roles = SPIES.shuffled(random).take(spies(players)) + LOYAL.shuffled(random).take(players - spies(players))
        val leader = seats(players).random(random)

        return ResistanceState(roles.shuffled(random), leader, random.nextLong(), notice = Notice("leads first. Peek at your card!", leader))
    }

    override fun choices(state: ResistanceState, seat: Seat): List<Choice<ResistanceState>> = with(state) {
        when (stage) {
            Stage.Choosing if seat == leader -> everyone.filter { it in picked || !isFull }.map { Move.Point(it).then { pointed -> toggled(pointed.seat) } } +
                listOfNotNull(callVote.takeIf { isFull }?.then { copy(stage = Stage.Voting, notice = Notice("calls a vote", leader)) })

            Stage.Voting if seat !in votes -> listOf(approve.then { copy(votes = votes + (seat to true)) }, reject.then { copy(votes = votes + (seat to false)) })

            is Stage.OnMission if isPlaying(seat) -> hand(seat).withIndex().filter { (_, card) -> card == Print.SUCCESS || isSpy(seat) }.map { (position, card) ->
                Move.Play(cards(seat), listOf(position), played, word = "Play").then { withPlayed(stage.played + (seat to card)) }
            }

            else -> emptyList()
        }
    }

    override fun onward(state: ResistanceState): ResistanceState? = with(state) {
        when (stage) {
            Stage.Voting if votes.size == roles.size -> counted()
            is Stage.Turning if stage.turned < cards.size -> copy(stage = Stage.Turning(stage.turned + 1))
            is Stage.Turning -> finished(cards.count { it == Print.FAIL })
            Stage.Ending.WON -> copy(stage = Stage.Ending.REVEALED)
            Stage.Ending.REVEALED -> copy(stage = Stage.Ending.OVER)
            else -> null
        }
    }

    override fun pause(state: ResistanceState) = if (state.isWhoSeen) 4.seconds else 1.5.seconds

    override fun outcome(state: ResistanceState) = with(state) { if (stage == Stage.Ending.OVER) everyone.groupBy { isSpy(it) }.values.wonBy(everyone.filter { isSpy(it) == spiesWon }) else null }

    override val stats: Stats<ResistanceState> = Stats(
        count("Went on missions") { seat -> finished?.team.orEmpty().contains(seat) },
        count("Missions failed") { seat -> finished?.takeIf { !it.isSuccess }?.team.orEmpty().contains(seat) },
        count("Fails played") { seat -> this.seat == seat && before.isPlaying(seat) && before.hand(seat)[(move as Move.Play).positions.single()] == Print.FAIL },
        count("Teams rejected") { seat -> moveOf(seat) == reject },
        count("Spies approved") { seat -> moveOf(seat) == approve && (before.team - seat).any { before.isSpy(it) } },
        rounds = Rounds("mission", label = "Missions won", points = { state -> state.everyone.groupBy { state.isSpy(it) }.entries.associate { (areSpies, side) -> side.toSet() to state.results.count { it.isSuccess != areSpies } } }) { finished != null },
        totals = listOf(Total("team turned down", "teams turned down") { if (after.rejections > before.rejections) 1 else 0 }),
    )

    /** The mission that is over with this, if one is. */
    private val Change<ResistanceState>.finished get() = after.results.lastOrNull()?.takeIf { after.results.size > before.results.size }

    override fun view(state: ResistanceState, seat: Seat): TableView = with(state) {
        val held = held(seat)
        val atSeats = everyone.flatMap { if (isWhoSeen && it != seat) listOf(pile(role(it), listOf(roles[it.index]), Deck.LOYALTY)) else lyingBefore(it) }

        TableView(
            listOf(pile(missions, panels).copy(faded = (mission + 1 until panels.size).toSet()), pile(played, laid, Deck.MISSION).copy(place = PilePlace.InMiddle)) + atSeats + if (isWhoSeen) held.copy(pieces = held.secret, secret = emptyList()) else held,
            notice,
            if (isWhoSeen) emptyList() else known(seat),
            deck = Deck.TABLEAU,
            ask = ask,
        )
    }

    private fun pile(id: PileId, prints: List<Print?>, deck: Deck? = null) = PileView(id, "", PileLayout.ROW, prints.faces, deck = deck)

    private val List<Print?>.faces: List<Piece?> get() = map { it?.let(::PrintedCard) }

    private val ResistanceState.everyone get() = seats(roles.size)

    private fun ResistanceState.isSpy(seat: Seat) = roles[seat.index] in SPIES

    private val ResistanceState.mission get() = results.size

    private val ResistanceState.teamSize get() = teams(roles.size)[mission]

    /** Those on the team so far, where the last one may still be in sight. */
    private val ResistanceState.picked get() = if (votes.isEmpty()) team else emptySet()

    private val ResistanceState.isFull get() = picked.size == teamSize

    private val ResistanceState.isWhoSeen get() = stage is Stage.Ending && stage > Stage.Ending.WON

    private fun ResistanceState.isPlaying(seat: Seat) = stage is Stage.OnMission && seat in team && seat !in stage.played

    /** Whether it was the spies who won, once anyone has. */
    private val ResistanceState.spiesWon: Boolean?
        get() = when {
            results.count { it.isSuccess } == TO_WIN -> false
            results.count { !it.isSuccess } == TO_WIN || rejections == VOTES -> true
            else -> null
        }

    private fun ResistanceState.failsNeeded(mission: Int) = if (mission == HARD_TO_FAIL && roles.size >= MANY) 2 else 1

    /** The two cards that [seat] chooses between, either way around, so that which of them it touches tells nothing. */
    private fun ResistanceState.hand(seat: Seat) = listOf(Print.SUCCESS, Print.FAIL).shuffled(Random(seed + seat.index))

    /** Each mission as it went, or how many it takes. */
    private val ResistanceState.panels
        get() = teams(roles.size).mapIndexed { mission, size ->
            when (results.getOrNull(mission)?.isSuccess) {
                true -> Print.SUCCEEDED
                false -> Print.FAILED
                null -> Print.valueOf("MISSION_$size${if (failsNeeded(mission) > 1) "_TWICE" else ""}")
            }
        }

    private val ResistanceState.laid: List<Print?>
        get() = when (stage) {
            is Stage.OnMission -> stage.played.map { null }
            is Stage.Turning -> cards.mapIndexed { at, card -> card.takeIf { at < stage.turned } }
            else -> cards
        }

    /** What lies before [seat], each in a place of its own: that it leads and that it is on the team, or was on the last, over how it voted. */
    private fun ResistanceState.lyingBefore(seat: Seat): List<PileView> {
        val tokens = listOf(Print.LEADER.takeIf { seat == leader }, Print.TEAM.takeIf { seat in team })
        val votes = listOfNotNull(votes[seat]).map { isFor -> (if (isFor) Print.APPROVE else Print.REJECT).takeUnless { stage == Stage.Voting } }

        return listOf(
            pile(tokens(seat), tokens.filterNotNull()).copy(
                gaps = tokens.indices.filter { tokens[it] == null }.toSet(),
                faded = if (stage == Stage.Choosing && seat in team - picked) setOf(tokens.filterNotNull().lastIndex) else emptySet(),
            ),
            pile(vote(seat), votes).copy(gaps = (votes.size until 1).toSet()),
        )
    }

    /** What [seat] holds: its role, or on a mission the cards to choose between. The one it does not play is never seen again. */
    private fun ResistanceState.held(seat: Seat) = if (isPlaying(seat)) secret(cards(seat), hand(seat), Deck.MISSION) else secret(role(seat), listOf(roles[seat.index]), Deck.LOYALTY)

    private fun secret(id: PileId, prints: List<Print>, deck: Deck) = pile(id, prints.map { null }, deck).copy(layout = PileLayout.SPREAD, secret = prints.faces)

    /** What is left of the game, how each mission went and who was on it, which side [seat] is on, and for a spy who the others are. */
    private fun ResistanceState.known(seat: Seat): List<Fact> {
        val (side, plays) = if (isSpy(seat)) "You're a spy" to "play Success or Fail" else "You're in the Resistance" to "play Success"
        val went = everyone.associateWith { on -> results.indices.filter { on in results[it].team }.map { it + 1 } }.filterValues { it.isNotEmpty() }

        return listOfNotNull(
            Fact("Spies", "${spies(roles.size)}"),
            Fact("Vote", "${minOf(rejections + 1, VOTES)} of $VOTES"),
            Fact("Fails by mission:", results.joinToString { "${it.fails}" }).takeIf { results.isNotEmpty() },
            Fact("Two Fails needed").takeIf { failsNeeded(mission) > 1 && spiesWon == null },
            Fact(if (isPlaying(seat)) "$side: $plays" else side, isSecret = true),
            Fact("Spy", seats = everyone.filter { it != seat && isSpy(it) }.toSet(), isSecret = true).takeIf { isSpy(seat) },
        ) + went.map { (on, missions) -> Fact("On", missions.joinToString(), setOf(on)) }
    }

    private val ResistanceState.ask
        get() = when (stage) {
            Stage.Choosing -> if (isFull) "Call the vote?" else "Pick ${teamSize - picked.size} for mission ${mission + 1}"
            Stage.Voting -> if (rejections == VOTES - 1) "Reject it, and the spies win!" else "Send this team?"
            is Stage.OnMission -> "Peek, and play a card"
            is Stage.Turning, is Stage.Ending -> ""
        }

    private fun ResistanceState.toggled(seat: Seat) = copy(team = if (seat in picked) picked - seat else picked + seat, votes = emptyMap(), cards = emptyList())

    private fun ResistanceState.counted(): ResistanceState {
        val ayes = votes.values.count { it }
        val noes = votes.size - ayes

        return if (ayes > noes) copy(stage = Stage.OnMission(), notice = Notice("The team is approved, $ayes to $noes"))
        else copy(rejections = rejections + 1).led(Notice("The team is turned down, $ayes to $noes"))
    }

    private fun ResistanceState.withPlayed(played: Map<Seat, Print>): ResistanceState {
        if (played.size < team.size) return copy(stage = Stage.OnMission(played))

        val random = Random(seed)

        return copy(stage = Stage.Turning(), cards = played.values.shuffled(random), seed = random.nextLong(), notice = Notice("The cards are shuffled. How did it go?"))
    }

    private fun ResistanceState.finished(fails: Int): ResistanceState {
        val isSuccess = fails < failsNeeded(mission)
        val (went, sound) = if (isSuccess) "succeeds" to Sound.CHEER else "fails" to Sound.BUST
        val because = listOf("", ", with one Fail").getOrElse(fails) { ", with $fails Fails" }

        return copy(results = results + Mission(team, fails, isSuccess), rejections = 0).led(Notice("Mission ${mission + 1} $went$because", sound = sound))
    }

    /** With the next seat to lead, unless that was the end. */
    private fun ResistanceState.led(notice: Notice): ResistanceState {
        val winners = spiesWon?.let { if (it) "The spies win" else "The Resistance wins" } ?: return copy(leader = everyone.inTurnAfter(leader).first(), stage = Stage.Choosing, notice = notice)

        return copy(stage = Stage.Ending.WON, notice = notice.copy(text = "${notice.text}. $winners!"))
    }
}
