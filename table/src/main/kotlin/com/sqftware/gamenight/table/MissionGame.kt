package com.sqftware.gamenight.table

import kotlin.random.Random
import kotlin.reflect.KClass
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable

/** What the table of a [MissionGame] waits for. A game may have stages of its own beside these. */
@Serializable(with = SharedStages::class)
interface MissionStage {
    /** Whether the last team is done, and only lies in sight until the next is chosen. */
    val isBetween: Boolean get() = false

    /** For the leader to choose a team. */
    @Serializable
    data object Choosing : MissionStage {
        override val isBetween get() = true
    }

    /** For everyone's vote, and then for them to be turned up together. */
    @Serializable
    data object Voting : MissionStage

    /** For each of the team to play a card: what they have [played]. */
    @Serializable
    data class OnMission(val played: Map<Seat, Print> = emptyMap()) : MissionStage

    /** For everyone to have seen the cards that were played, of which so many have been [turned] up. */
    @Serializable
    data class Turning(val turned: Int = 0) : MissionStage

    /** For everyone to have seen how it ended, and then who was who. */
    @Serializable
    enum class Ending : MissionStage { WON, REVEALED, OVER }
}

/** Who went on a mission, how many Fails they played, and whether it was a success all the same. */
@Serializable
data class Mission(val team: Set<Seat>, val fails: Int, val isSuccess: Boolean)

/** Writes the stages of a [MissionGame], and any that a game has [more] of its own. */
abstract class MissionStages(name: String, vararg more: Pair<KClass<out MissionStage>, KSerializer<out MissionStage>>) : OneOf<MissionStage>(
    name, MissionStage::class,
    MissionStage.Choosing::class to MissionStage.Choosing.serializer(), MissionStage.Voting::class to MissionStage.Voting.serializer(),
    MissionStage.OnMission::class to MissionStage.OnMission.serializer(), MissionStage.Turning::class to MissionStage.Turning.serializer(),
    MissionStage.Ending::class to MissionStage.Ending.serializer(), *more,
)

internal object SharedStages : MissionStages("table.MissionStage")

/** Where a [MissionGame] stands. */
interface MissionState {
    /** Of each seat in turn. */
    val roles: List<Print>
    val leader: Seat

    /** Feeds each shuffle. */
    val seed: Long
    val stage: MissionStage

    /** It stays in sight, with its votes and cards, until the next leader picks someone. */
    val team: Set<Seat>

    /** Who approves of the team, of those who have voted. */
    val votes: Map<Seat, Boolean>

    /** What the team played, shuffled. */
    val cards: List<Print>

    /** How many teams have been turned down for this mission. */
    val rejections: Int

    /** Each mission so far, as it went. */
    val results: List<Mission>
    val notice: Notice?

    val everyone: List<Seat> get() = seats(roles.size)
}

/** What a game calls each mission and those who want them to fail, and how it says that they win, within a sentence, or that the others do, as one. */
class MissionWords(val mission: String, val spies: String, val spiesWin: String, val othersWin: String)

/** What lies on the table of a [MissionGame], in the order it is on the sheet of its deck: each mission by its size, how it went, and what tells of a seat. */
private enum class MissionMarker { TWO, THREE, FOUR, FIVE, FOUR_TWICE, FIVE_TWICE, SUCCEEDED, FAILED, LEADER, TEAM, APPROVE, REJECT }

/**
 * A game of secret sides and five missions. For each, the leader picks a team, which goes if more than half approve. Those on it play Success or
 * Fail in secret, and only a spy may play Fail. The spies win if three missions fail, or if five teams in a row are turned down.
 * Its decks are of the roles, of those two cards, and of what else lies on the table.
 */
abstract class MissionGame<S : MissionState>(private val words: MissionWords, private val roleDeck: Deck, private val cardDeck: Deck, private val tokenDeck: Deck) : Game<S> {
    final override val players = 5..10
    final override val category = GameCategory.SOCIAL
    final override val hasHands = true
    final override val takesTurns = false

    private val success = Print.sheets.getValue(cardDeck)[0]
    private val fail = Print.sheets.getValue(cardDeck)[1]

    private val MissionMarker.print get() = Print.sheets.getValue(tokenDeck)[ordinal]

    val missions = PileId("missions")
    val played = PileId("played")

    fun tokens(seat: Seat) = PileId("tokens", seat)
    fun vote(seat: Seat) = PileId("vote", seat)
    fun role(seat: Seat) = PileId("role", seat)
    fun cards(seat: Seat) = PileId("cards", seat)

    val callVote = Move.Say("Call the vote")
    val approve = Move.Say("Approve")
    val reject = Move.Say("Reject")

    protected abstract fun S.having(
        leader: Seat = this.leader,
        seed: Long = this.seed,
        stage: MissionStage = this.stage,
        team: Set<Seat> = this.team,
        votes: Map<Seat, Boolean> = this.votes,
        cards: List<Print> = this.cards,
        rejections: Int = this.rejections,
        results: List<Mission> = this.results,
        notice: Notice? = this.notice,
    ): S

    protected abstract fun isSpy(role: Print): Boolean

    /** What only [seat] is told: which side it is on, and what it knows of the others. */
    protected abstract fun S.known(seat: Seat): List<Fact>

    fun spies(players: Int) = (players + 2) / 3

    protected fun S.isSpy(seat: Seat) = isSpy(roles[seat.index])

    /** Whether it was the spies who won, once anyone has. */
    protected open fun spiesWon(state: S): Boolean? = with(state) {
        when {
            results.count { it.isSuccess } == TO_WIN -> false
            results.count { !it.isSuccess } == TO_WIN || rejections == VOTES -> true
            else -> null
        }
    }

    override fun choices(state: S, seat: Seat): List<Choice<S>> = with(state) {
        when (val stage = stage) {
            MissionStage.Choosing if seat == leader -> everyone.filter { it in picked || !isFull }.map { Move.Point(it).then { pointed -> toggled(pointed.seat) } } +
                listOfNotNull(callVote.takeIf { isFull }?.then { having(stage = MissionStage.Voting, notice = Notice("calls a vote", leader)) })

            MissionStage.Voting if seat !in votes -> listOf(reject.then { having(votes = votes + (seat to false)) }, approve.then { having(votes = votes + (seat to true)) })

            is MissionStage.OnMission if isPlaying(seat) -> hand(seat).withIndex().filter { (_, card) -> card == success || isSpy(seat) }.map { (position, card) ->
                Move.Play(cards(seat), listOf(position), played, word = "Play").then { withPlayed(stage.played + (seat to card)) }
            }

            else -> emptyList()
        }
    }

    override fun onward(state: S): S? = with(state) {
        when (val stage = stage) {
            MissionStage.Voting if votes.size == roles.size -> counted()
            is MissionStage.Turning if stage.turned < cards.size -> having(stage = MissionStage.Turning(stage.turned + 1))
            is MissionStage.Turning -> finished(cards.count { it == fail })
            MissionStage.Ending.WON -> having(stage = MissionStage.Ending.REVEALED)
            MissionStage.Ending.REVEALED -> having(stage = MissionStage.Ending.OVER)
            else -> null
        }
    }

    override fun pause(state: S): Duration = if (state.isWhoSeen) 4.seconds else 1.5.seconds

    final override fun outcome(state: S): Outcome? = with(state) { if (stage == MissionStage.Ending.OVER) everyone.groupBy { isSpy(it) }.values.wonBy(everyone.filter { isSpy(it) == spiesWon(this) }) else null }

    /** What every such game has to tell, with what is each game's [own]. */
    protected fun missionStats(vararg own: Stat<S>): Stats<S> = Stats(
        count("Went on ${words.mission}s") { seat -> finished?.team.orEmpty().contains(seat) },
        count("${capitalized(words.mission)}s failed") { seat -> finished?.takeIf { !it.isSuccess }?.team.orEmpty().contains(seat) },
        count("Fails played") { seat -> this.seat == seat && before.isPlaying(seat) && before.hand(seat)[(move as Move.Play).positions.single()] == fail },
        count("Teams rejected") { seat -> moveOf(seat) == reject },
        count("${words.spies} approved") { seat -> moveOf(seat) == approve && (before.team - seat).any { before.isSpy(it) } },
        *own,
        rounds = Rounds(words.mission, label = "${capitalized(words.mission)}s won", points = { state -> state.everyone.groupBy { state.isSpy(it) }.entries.associate { (areSpies, side) -> side.toSet() to state.results.count { it.isSuccess != areSpies } } }) { finished != null },
        totals = listOf(Total("team turned down", "teams turned down") { if (after.rejections > before.rejections) 1 else 0 }),
    )

    /** The mission that is over with this, if one is. */
    private val Change<S>.finished get() = after.results.lastOrNull()?.takeIf { after.results.size > before.results.size }

    final override fun view(state: S, seat: Seat): TableView = with(state) {
        val held = held(state, seat)
        val panels = panels

        TableView(
            listOf(pile(missions, panels).copy(faded = (results.size + 1 until panels.size).toSet()), pile(played, laid, cardDeck).copy(place = PilePlace.InMiddle)) +
                everyone.flatMap { if (!isSeen(state, it)) lyingBefore(state, it) else if (it == seat) emptyList() else listOf(pile(role(it), listOf(roles[it.index]), roleDeck)) } +
                if (isSeen(state, seat)) held.copy(pieces = held.secret, secret = emptyList()) else held,
            notice,
            facts(state, seat),
            deck = tokenDeck,
            ask = ask(state),
        )
    }

    protected fun pile(id: PileId, prints: List<Print?>, deck: Deck? = null) = PileView(id, "", PileLayout.ROW, prints.faces, deck = deck)

    protected fun secret(id: PileId, prints: List<Print>, deck: Deck) = pile(id, prints.map { null }, deck).copy(layout = PileLayout.SPREAD, secret = prints.faces)

    protected val S.isWhoSeen: Boolean get() = stage.let { it is MissionStage.Ending && it > MissionStage.Ending.WON }

    /** Whether everyone now sees who [seat] is. */
    protected open fun isSeen(state: S, seat: Seat): Boolean = state.isWhoSeen

    /** Those on the team so far, where the last one may still be in sight. */
    private val S.picked get() = if (votes.isEmpty()) team else emptySet()

    private val S.teamSize get() = teams(roles.size)[results.size]

    private val S.isFull get() = picked.size == teamSize

    protected fun S.isPlaying(seat: Seat) = stage.let { it is MissionStage.OnMission && seat in team && seat !in it.played }

    private fun S.failsNeeded(mission: Int) = if (mission == HARD_TO_FAIL && roles.size >= MANY) 2 else 1

    /** The two cards that [seat] chooses between, either way around, so that which of them it touches tells nothing. */
    private fun S.hand(seat: Seat) = listOf(success, fail).shuffled(Random(seed + seat.index))

    /** Each mission as it went, or how many it takes. */
    private val S.panels
        get() = teams(roles.size).mapIndexed { mission, size ->
            when (results.getOrNull(mission)?.isSuccess) {
                true -> MissionMarker.SUCCEEDED
                false -> MissionMarker.FAILED
                null -> MissionMarker.entries[size - 2 + if (failsNeeded(mission) > 1) 2 else 0]
            }.print
        }

    private val S.laid: List<Print?>
        get() = when (val stage = stage) {
            is MissionStage.OnMission -> stage.played.map { null }
            is MissionStage.Turning -> cards.mapIndexed { at, card -> card.takeIf { at < stage.turned } }
            else -> cards
        }

    /** What marks [seat], each in a place of its own: that it leads, and that it is on the team or was on the last. */
    protected open fun marks(state: S, seat: Seat): List<Print?> = listOf(MissionMarker.LEADER.print.takeIf { seat == state.leader }, MissionMarker.TEAM.print.takeIf { seat in state.team })

    /** What lies before [seat]: its [marks] over how it voted. */
    protected open fun lyingBefore(state: S, seat: Seat): List<PileView> = with(state) {
        val marks = marks(state, seat)
        val votes = listOfNotNull(votes[seat]).map { isFor -> (if (isFor) MissionMarker.APPROVE else MissionMarker.REJECT).takeUnless { stage == MissionStage.Voting } }

        listOf(
            pile(tokens(seat), marks.filterNotNull()).copy(
                gaps = marks.indices.filter { marks[it] == null }.toSet(),
                faded = if (stage.isBetween && seat in team - picked) setOf(marks.filterNotNull().indexOf(MissionMarker.TEAM.print)) else emptySet(),
            ),
            pile(vote(seat), votes.map { it?.print }).copy(gaps = (votes.size until 1).toSet()),
        )
    }

    /** What [seat] holds: its role, or on a mission the cards to choose between. The one it does not play is never seen again. */
    protected open fun held(state: S, seat: Seat): PileView = with(state) { if (isPlaying(seat)) secret(cards(seat), hand(seat), cardDeck) else secret(role(seat), listOf(roles[seat.index]), roleDeck) }

    /** What is left of the game, how each mission went and who was on it, and what [seat] knows. */
    protected open fun facts(state: S, seat: Seat): List<Fact> = with(state) {
        if (isWhoSeen) return emptyList()

        listOfNotNull(
            Fact(words.spies, "${spies(roles.size)}"),
            Fact("Vote", "${minOf(rejections + 1, VOTES)} of $VOTES"),
            failed,
            Fact("Two Fails needed").takeIf { failsNeeded(results.size) > 1 && spiesWon(state) == null },
        ) + known(seat) + went
    }

    protected val S.failed: Fact? get() = Fact("Fails by ${words.mission}:", results.joinToString { "${it.fails}" }).takeIf { results.isNotEmpty() }

    /** Which missions each seat has been on. */
    protected val S.went: List<Fact>
        get() = everyone.associateWith { on -> results.indices.filter { on in results[it].team }.map { it + 1 } }.filterValues { it.isNotEmpty() }.map { (on, missions) -> Fact("On", missions.joinToString(), setOf(on)) }

    protected open fun ask(state: S): String = with(state) {
        when (stage) {
            MissionStage.Choosing -> if (isFull) "Call the vote?" else "Pick ${teamSize - picked.size} for ${words.mission} ${results.size + 1}"
            MissionStage.Voting -> if (rejections == VOTES - 1) "Reject it, and ${words.spiesWin}!" else "Send this team?"
            is MissionStage.OnMission -> "Peek, and play a card"
            else -> ""
        }
    }

    private fun S.toggled(seat: Seat) = having(team = if (seat in picked) picked - seat else picked + seat, votes = emptyMap(), cards = emptyList())

    private fun S.counted(): S {
        val ayes = votes.values.count { it }
        val noes = votes.size - ayes

        return if (ayes > noes) having(stage = MissionStage.OnMission(), notice = Notice("The team is approved, $ayes to $noes"))
        else goneOn(having(rejections = rejections + 1, notice = Notice("The team is turned down, $ayes to $noes")))
    }

    private fun S.withPlayed(played: Map<Seat, Print>): S {
        if (played.size < team.size) return having(stage = MissionStage.OnMission(played))

        val random = Random(seed)

        return having(stage = MissionStage.Turning(), cards = played.values.shuffled(random), seed = random.nextLong(), notice = Notice("The cards are shuffled. How did it go?"))
    }

    private fun S.finished(fails: Int): S {
        val isSuccess = fails < failsNeeded(results.size)
        val (went, sound) = if (isSuccess) "succeeds" to Sound.CHEER else "fails" to Sound.BUST
        val because = listOf("", ", with one Fail").getOrElse(fails) { ", with $fails Fails" }

        return goneOn(having(results = results + Mission(team, fails, isSuccess), rejections = 0, notice = Notice("${capitalized(words.mission)} ${results.size + 1} $went$because", sound = sound)))
    }

    /** [state], in which a mission is over or a team was turned down, with the next seat to lead, unless that was the end. */
    protected open fun goneOn(state: S): S = with(state) {
        val winners = spiesWon(state)?.let { if (it) capitalized(words.spiesWin) else words.othersWin } ?: return having(leader = everyone.inTurnAfter(leader).first(), stage = MissionStage.Choosing)

        having(stage = MissionStage.Ending.WON, notice = notice?.run { copy(text = "$text. $winners!") })
    }

    /** How the missions go, for its [howToPlay], where [plays] says who may play what. */
    protected fun missionLessons(plays: String): List<Lesson> = with(start(5, Rules.DEFAULT, seed = 1)) {
        val votes = listOf(3, 2).map { ayes ->
            val next = onward(having(stage = MissionStage.Voting, votes = everyone.associateWith { it.index < ayes }))
            val balls = everyone.map { if (it.index < ayes) MissionMarker.APPROVE.print else MissionMarker.REJECT.print }

            Scene(laid(balls.faces, deck = tokenDeck), "${if (ayes == 3) "Three" else "Two"} of five approve: the team ${if (next?.stage is MissionStage.OnMission) "goes" else "is turned down"}.")
        }

        val went = listOf(listOf(success, success), listOf(success, fail)).map { cards ->
            val next = checkNotNull(onward(having(stage = MissionStage.Turning(cards.size), cards = cards)))

            Scene(laid(cards.faces, deck = cardDeck), "The ${words.mission} ${if (next.results.single().isSuccess) "succeeds" else "fails"}.")
        }

        listOf(
            Lesson(
                "The leader picks a team for the ${words.mission}: the number on it says how many. Tap players to add them or take them off, yourself included. Talk about it first. You can say anything, and lie.",
                title = "The team",
            ),
            Lesson(
                "Then everyone votes on the team. If more than half approve, it goes. If not, the next player leads, and picks another. If five teams in a row are turned down, ${words.spiesWin}.",
                title = "The vote",
                shows = Illustration(votes, "Of five players, three approve and two reject: the team goes. Two approve and three reject: the team is turned down."),
            ),
            Lesson(
                "Everyone on the team peeks and plays a card in secret. $plays The cards are shuffled and turned up. One Fail, and the ${words.mission} fails. With seven players or more, it takes two on the fourth ${words.mission}. " +
                    "The table keeps count: at the top, how many Fails each ${words.mission} had, and under each name, which ${words.mission}s they were on.",
                title = "The ${words.mission}",
                shows = Illustration(went, "Two cards that both say Success: the ${words.mission} succeeds. One that says Success and one that says Fail: the ${words.mission} fails."),
            ),
        )
    }

    private companion object {
        const val TO_WIN = 3
        const val VOTES = 5

        /** From this many players, the fourth mission only fails with two. */
        const val MANY = 7
        const val HARD_TO_FAIL = 3

        /** How many go on each mission. */
        fun teams(players: Int) = when (players) {
            5 -> listOf(2, 3, 2, 3, 3)
            6 -> listOf(2, 3, 4, 3, 4)
            7 -> listOf(2, 3, 3, 4, 4)
            else -> listOf(3, 4, 4, 5, 5)
        }
    }
}
