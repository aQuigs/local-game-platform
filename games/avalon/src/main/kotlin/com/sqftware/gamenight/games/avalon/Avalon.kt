package com.sqftware.gamenight.games.avalon

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Mission
import com.sqftware.gamenight.table.MissionGame
import com.sqftware.gamenight.table.MissionStage
import com.sqftware.gamenight.table.MissionStages
import com.sqftware.gamenight.table.MissionState
import com.sqftware.gamenight.table.MissionWords
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** What the table waits for between quests and after the last. */
@Serializable
sealed interface CourtStage : MissionStage {
    /** For everyone to have seen how a quest went, before what comes of it. */
    @Serializable
    data object Told : CourtStage

    /** For whoever has the Lady of the Lake to choose who shows them their side, and once someone has, to look [at] it and pass her on. */
    @Serializable
    data class Looking(val at: Seat? = null) : CourtStage {
        override val isBetween get() = true
    }

    /** For the Assassin to name Merlin, and then for everyone to wonder whether that is right. */
    @Serializable
    data object Naming : CourtStage

    @Serializable
    data object Named : CourtStage
}

internal object QuestStages : MissionStages(
    "avalon.Stage",
    CourtStage.Told::class to CourtStage.Told.serializer(), CourtStage.Looking::class to CourtStage.Looking.serializer(),
    CourtStage.Naming::class to CourtStage.Naming.serializer(), CourtStage.Named::class to CourtStage.Named.serializer(),
)

@Serializable
data class AvalonState(
    override val roles: List<Print>,
    override val leader: Seat,
    override val seed: Long,
    @Serializable(with = QuestStages::class)
    override val stage: MissionStage = MissionStage.Choosing,
    override val team: Set<Seat> = emptySet(),
    override val votes: Map<Seat, Boolean> = emptyMap(),
    override val cards: List<Print> = emptyList(),
    override val rejections: Int = 0,
    override val results: List<Mission> = emptyList(),
    override val notice: Notice? = null,
    /** Who has had the Lady of the Lake, in turn, each of whom saw which side the next is on. None in a game without her. */
    val ladies: List<Seat> = emptyList(),
    /** Whom the Assassin takes for Merlin, which may change until they say so. */
    val named: Seat? = null,
) : MissionState

/** The Resistance: Avalon: Merlin knows who is evil, and has to help good win without being found out, since evil still wins if its Assassin then names him. */
object Avalon : MissionGame<AvalonState>(MissionWords("quest", "Evil", "evil wins", "Good wins"), Deck.CAMELOT, Deck.QUEST, Deck.REGALIA) {
    override val name = "Avalon"
    override val overview = "A game of lies at King Arthur's court. The good side sends knights on quests, a few traitors sabotage them, and Merlin knows who they are but doesn't dare say so."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = AvalonState.serializer()
    override val inPlay get() = recorded
    override val glimpse = MidGame(25, deal = 3)
    override val wire = 229

    internal val SERVANTS = listOf(Print.SERVANT_A, Print.SERVANT_B, Print.SERVANT_C, Print.SERVANT_D, Print.SERVANT_E)
    internal val MINIONS = listOf(Print.MINION_A, Print.MINION_B, Print.MINION_C)
    internal val EVIL = listOf(Print.MERLINS_ASSASSIN, Print.MORGANA, Print.MORDRED, Print.OBERON) + MINIONS

    private val casts = listOf(
        listOf(Print.MORGANA), listOf(Print.MORDRED), listOf(Print.OBERON),
        listOf(Print.MORGANA, Print.MORDRED), listOf(Print.MORGANA, Print.OBERON), listOf(Print.MORDRED, Print.OBERON),
        listOf(Print.MORGANA, Print.MORDRED, Print.OBERON), emptyList(),
    )

    val percivalOption = RuleOption.Switch("avalon.percival", "Percival", default = true)

    val evilOption = RuleOption.Pick(
        "avalon.evil", "Evil characters", choices = casts.indices.toList(), default = 0,
        words = casts.indices.associateWith { choice -> casts[choice].run { if (isEmpty()) "None" else if (size == 3) "All three" else map { it.word }.listed() } },
        // Beside the Assassin
        least = casts.indices.associateWith { choice -> players.first { spies(it) > casts[choice].size } }.filterValues { it > players.first },
    )

    val ladyOption = RuleOption.Switch("avalon.lady", "Lady of the Lake", default = false)

    override val options = listOf(percivalOption, evilOption, ladyOption)

    override val stats = missionStats(count("Named as Merlin") { seat -> starts { it.stage == CourtStage.Named } && after.named == seat })

    fun loyalty(seat: Seat) = PileId("loyalty", seat)

    internal val assassinate = Move.Say("Assassinate")
    internal fun pass(to: Seat) = Move.Say("Pass the Lady to ${to.named}")

    override fun howToPlay(rules: Rules) = howToPlay(rules, missionLessons("Good has to play Success. Evil can play Fail."))

    /** Who [rules] have play beside Merlin, the Assassin, and servants and minions. */
    internal fun cast(rules: Rules) = listOfNotNull(Print.PERCIVAL.takeIf { rules[percivalOption] }) + casts[rules[evilOption]]

    override fun start(players: Int, rules: Rules, seed: Long): AvalonState {
        val random = Random(seed)
        val (evil, good) = cast(rules).partition { it in EVIL }
        val roles = (listOf(Print.MERLINS_ASSASSIN) + evil + MINIONS.shuffled(random)).take(spies(players)) + (listOf(Print.MERLIN) + good + SERVANTS.shuffled(random)).take(players - spies(players))
        val leader = seats(players).random(random)

        return AvalonState(
            roles.shuffled(random), leader, random.nextLong(),
            notice = Notice("leads first. Peek at your card!", leader, Sound.NIGHTFALL),
            ladies = listOfNotNull(leader.after(players, clockwise = false).takeIf { rules[ladyOption] }),
        )
    }

    override fun AvalonState.having(leader: Seat, seed: Long, stage: MissionStage, team: Set<Seat>, votes: Map<Seat, Boolean>, cards: List<Print>, rejections: Int, results: List<Mission>, notice: Notice?) =
        copy(leader = leader, seed = seed, stage = stage, team = team, votes = votes, cards = cards, rejections = rejections, results = results, notice = notice)

    override fun isSpy(role: Print) = role in EVIL

    private val AvalonState.assassin get() = Seat(roles.indexOf(Print.MERLINS_ASSASSIN))

    private val AvalonState.succeeded get() = super.spiesWon(this) == false

    /** Whether everyone knows who is evil, since only the last chance is left. */
    private val AvalonState.isLate get() = succeeded && stage != CourtStage.Told

    override fun spiesWon(state: AvalonState) = super.spiesWon(state)?.let { it || state.named?.let { named -> state.roles[named.index] } == Print.MERLIN }

    override fun choices(state: AvalonState, seat: Seat): List<Choice<AvalonState>> = with(state) {
        when (val stage = stage) {
            is CourtStage.Looking if seat == ladies.last() ->
                if (stage.at == null) (everyone - ladies.toSet()).map { shown -> Move.Point(shown).then { copy(stage = CourtStage.Looking(shown), notice = Notice("shows ${seat.named} a loyalty card", shown)) } }
                else listOf(pass(stage.at).then { copy(stage = MissionStage.Choosing, ladies = ladies + stage.at, notice = Notice("passes the Lady of the Lake to ${stage.at.named}", seat)) })

            CourtStage.Naming if seat == assassin -> everyone.filter { !isSpy(it) && it != named }.map { Move.Point(it).then { copy(named = it.seat) } } +
                listOfNotNull(named?.let { whom -> assassinate.then { copy(stage = CourtStage.Named, notice = Notice("names ${whom.named}. Is ${whom.named} Merlin?", seat)) } })

            else -> super.choices(state, seat)
        }
    }

    override fun goneOn(state: AvalonState): AvalonState {
        val isLooked = state.ladies.isNotEmpty() && state.results.size in LOOKS && super.spiesWon(state) == null

        return if (state.stage is MissionStage.Turning && (state.succeeded || isLooked)) state.copy(stage = CourtStage.Told) else super.goneOn(state)
    }

    override fun onward(state: AvalonState): AvalonState? = with(state) {
        when (stage) {
            CourtStage.Told if succeeded ->
                copy(stage = CourtStage.Naming, team = emptySet(), votes = emptyMap(), cards = emptyList(), notice = Notice("Evil has one last chance: ${assassin.named} names Merlin!", sound = Sound.NIGHTFALL))

            CourtStage.Told -> super.goneOn(state).copy(stage = CourtStage.Looking(), notice = Notice("has the Lady of the Lake", ladies.last()))
            CourtStage.Named -> copy(stage = MissionStage.Ending.WON, notice = if (spiesWon(state) == true) Notice("is Merlin. Evil wins!", named, Sound.BLAST) else Notice("isn't Merlin. Good wins!", named, Sound.CHEER))
            else -> super.onward(state)
        }
    }

    override fun pause(state: AvalonState) = when (state.stage) {
        CourtStage.Told -> 3.seconds
        CourtStage.Named -> 2.seconds
        MissionStage.Ending.WON if state.named != null -> 4.seconds
        else -> super.pause(state)
    }

    override fun isSeen(state: AvalonState, seat: Seat) = super.isSeen(state, seat) || state.stage == MissionStage.Ending.WON && seat == state.named

    /** The Lady of the Lake in a place that is free, or in one more, since three abreast are small. */
    override fun marks(state: AvalonState, seat: Seat): List<Print?> {
        val marks = super.marks(state, seat)

        return if (seat != state.ladies.lastOrNull()) marks else if (null !in marks) marks + Print.LADY_OF_THE_LAKE else marks.toMutableList().also { it[marks.indexOf(null)] = Print.LADY_OF_THE_LAKE }
    }

    /** At the last chance, a place for the Assassin's card before everyone, so that nothing moves as they change whom they mean. */
    override fun lyingBefore(state: AvalonState, seat: Seat): List<PileView> {
        if (!state.isLate) return super.lyingBefore(state, seat)

        val isMeant = seat == state.named && state.stage is CourtStage

        return listOf(pile(tokens(seat), listOf(Print.MERLINS_ASSASSIN).filter { isMeant }, Deck.CAMELOT).copy(gaps = if (isMeant) emptySet() else setOf(0)))
    }

    private val AvalonState.shown get() = (stage as? CourtStage.Looking)?.at

    private fun AvalonState.sideOf(seat: Seat) = if (isSpy(seat)) Print.EVIL else Print.GOOD

    override fun held(state: AvalonState, seat: Seat): PileView =
        state.shown?.takeIf { seat == state.ladies.last() }?.let { secret(loyalty(seat), listOf(state.sideOf(it)), Deck.REGALIA) } ?: super.held(state, seat)

    override fun facts(state: AvalonState, seat: Seat): List<Fact> = with(state) {
        when {
            isWhoSeen -> everyone.map { Fact(roles[it.index].word.removePrefix("Loyal ").substringBefore(" of "), seats = setOf(it)) }
            isLate -> listOfNotNull(failed) + known(seat) + Fact("Evil", seats = everyone.filter { isSpy(it) }.toSet()) + went.filterNot { (_, _, on) -> on.any { isSpy(it) } }
            else -> super.facts(state, seat) + listOfNotNull(playing.takeIf { it.isNotEmpty() }?.let { cast -> Fact("With", cast.joinToString { it.word }) })
        }
    }

    /** Who plays beside Merlin, the Assassin, and servants and minions, as everyone knows. */
    private val AvalonState.playing get() = (listOf(Print.PERCIVAL) + casts.maxBy { it.size }).filter { it in roles }

    override fun AvalonState.known(seat: Seat): List<Fact> {
        if (isSeen(this, seat)) return emptyList()

        val role = roles[seat.index]
        val seen = everyone.filter { it != seat && roles[it.index] in sees(role) }.toSet()
        val mark = if (role != Print.PERCIVAL) "Evil" else if (seen.size > 1) "Merlin?" else "Merlin"
        val looked = (ladies + listOfNotNull(shown)).run { getOrNull(indexOf(seat) + 1).takeIf { seat in this } }
        val marks = listOfNotNull(mark to seen, looked?.let { sideOf(it).word to setOf(it) }).groupBy({ it.first }, { it.second }).mapValues { (_, seats) -> seats.flatten().toSet() }

        val line = when {
            isPlaying(seat) -> if (isSpy(seat)) "You're evil: play Success or Fail" else "You're good: play Success"
            shown != null && seat == ladies.last() -> "${looked?.named} is ${sideOf(looked!!).word.lowercase()}. Say what you like"
            else -> "You're ${if (isSpy(seat)) "evil" else "good"}: ${who(role)}${if (isLate) "" else ". ${about(role, playing)}"}"
        }

        return listOf(Fact(line, isSecret = true)) + marks.filterValues { it.isNotEmpty() && !isLate }.map { (mark, seats) -> Fact(mark, seats = seats, isSecret = true) }
    }

    override fun ask(state: AvalonState): String = when (val stage = state.stage) {
        is CourtStage.Looking -> if (stage.at == null) "Whose loyalty will you see?" else "Peek, then pass the Lady on"
        CourtStage.Naming -> state.named?.let { "Assassinate ${it.named}?" } ?: "Talk it over. Who is Merlin?"
        else -> super.ask(state)
    }

    /** After how many quests the Lady of the Lake is used. */
    private val LOOKS = 2..4
}

/** Those whom [role] is shown as the game starts, of all who may play. */
internal fun sees(role: Print): Set<Print> = when (role) {
    Print.MERLIN -> Avalon.EVIL - Print.MORDRED
    Print.PERCIVAL -> listOf(Print.MERLIN, Print.MORGANA)
    Print.OBERON -> emptyList()
    in Avalon.EVIL -> Avalon.EVIL - Print.OBERON
    else -> emptyList()
}.toSet()

private fun who(role: Print) = when (role) {
    Print.MERLINS_ASSASSIN -> "the ${role.word}"
    in Avalon.SERVANTS + Avalon.MINIONS -> "a ${role.word}"
    else -> role.word
}

/** What whoever is [role] has to make of it with these others [playing], until the last chance. */
private fun about(role: Print, playing: List<Print>) = when (role) {
    Print.MERLIN -> "${if (Print.MORDRED in playing) "All of evil but Mordred is marked" else "Evil is marked"}. Don't let them find you out"
    Print.PERCIVAL -> if (Print.MORGANA in playing) "Of the two marked, one is Merlin and the other Morgana" else "Merlin is marked. Keep him safe"
    Print.MERLINS_ASSASSIN -> "If good wins three quests, you can still name Merlin"
    Print.MORGANA -> if (Print.PERCIVAL in playing) "Percival can't tell you from Merlin" else "Find out who Merlin is"
    Print.MORDRED -> "Merlin doesn't know that you're evil"
    Print.OBERON -> "You and the rest of evil don't know each other"
    in Avalon.MINIONS -> "Find out who Merlin is"
    else -> "Find out whom to trust"
}
